import Foundation
@MainActor
protocol APIClientProtocol: AnyObject {
 func request<T: Decodable>(_ path: String, method: HTTPMethod, query: [URLQueryItem], body: Data?) async throws -> T
}

extension APIClient {
 func download(_ path: String, query: [URLQueryItem] = []) async throws -> Data {
  let request = try authenticatedFileRequest(path, query: query)
  let (data, response) = try await session.data(for: request)
  try validateFileResponse(response, data: data)
  return data
 }
 func upload(_ path: String, files: [UploadFile], field: String = "files", progress: @escaping @Sendable (Double) -> Void) async throws -> Data {
  var request = try authenticatedFileRequest(path)
  let boundary = "ClassTrack-\(UUID().uuidString)"
  request.httpMethod = "POST"; request.timeoutInterval = 180
  request.setValue("multipart/form-data; boundary=\(boundary)", forHTTPHeaderField: "Content-Type")
  var body = Data()
  for file in files {
   let safeName = file.name.replacingOccurrences(of: "\"", with: "_").replacingOccurrences(of: "\r", with: "_").replacingOccurrences(of: "\n", with: "_")
   body.append(Data("--\(boundary)\r\nContent-Disposition: form-data; name=\"\(field)\"; filename=\"\(safeName)\"\r\nContent-Type: \(file.mime)\r\n\r\n".utf8))
   body.append(file.data); body.append(Data("\r\n".utf8))
  }
  body.append(Data("--\(boundary)--\r\n".utf8))
  let delegate = UploadProgressDelegate(progress: progress)
  let (data, response) = try await session.upload(for: request, from: body, delegate: delegate)
  try validateFileResponse(response, data: data)
  return data
 }
 private func authenticatedFileRequest(_ path: String, query: [URLQueryItem] = []) throws -> URLRequest {
  guard let token else { throw APIError.unauthorized }
  guard var parts = URLComponents(url: baseURL.appendingPathComponent(path), resolvingAgainstBaseURL: false) else { throw APIError.invalidResponse }
  parts.queryItems = query.isEmpty ? nil : query
  guard let url = parts.url else { throw APIError.invalidResponse }
  var request = URLRequest(url: url); request.timeoutInterval = 90
  request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
  return request
 }
 private func validateFileResponse(_ response: URLResponse, data: Data) throws {
  guard let http = response as? HTTPURLResponse else { throw APIError.invalidResponse }
  if http.statusCode == 401 { onUnauthorized?(); throw APIError.unauthorized }
  guard (200..<300).contains(http.statusCode) else {
   let error = try? JSONDecoder().decode(APIResponse<EmptyResponse>.self, from: data)
   throw APIError.server(http.statusCode, error?.message ?? "File transfer failed. Please retry.")
  }
 }
}
struct UploadFile: Identifiable {
 let id = UUID()
 let name, mime: String
 let data: Data
}
private final class UploadProgressDelegate: NSObject, URLSessionTaskDelegate, @unchecked Sendable {
 let progress: @Sendable (Double) -> Void
 init(progress: @escaping @Sendable (Double) -> Void) { self.progress = progress }
 func urlSession(_ session: URLSession, task: URLSessionTask, didSendBodyData bytesSent: Int64, totalBytesSent: Int64, totalBytesExpectedToSend: Int64) {
  if totalBytesExpectedToSend > 0 { progress(Double(totalBytesSent) / Double(totalBytesExpectedToSend)) }
 }
}
@MainActor
final class APIClient: APIClientProtocol {
 static let shared = APIClient()
 var token: String?
 var onUnauthorized: (() -> Void)?
 private let session: URLSession
 private let baseURL: URL
 init(session: URLSession = .shared, baseURL: URL = APIConfiguration.baseURL) { self.session = session; self.baseURL = baseURL }
 func request<T: Decodable>(_ path: String, method: HTTPMethod = .get, query: [URLQueryItem] = [], body: Data? = nil) async throws -> T {
 guard var parts = URLComponents(url: baseURL.appendingPathComponent(path), resolvingAgainstBaseURL: false) else { throw APIError.invalidResponse }
 parts.queryItems = query.isEmpty ? nil : query
 guard let url = parts.url else { throw APIError.invalidResponse }
 var request = URLRequest(url: url); request.httpMethod = method.rawValue; request.httpBody = body; request.timeoutInterval = 30
 request.setValue("application/json", forHTTPHeaderField: "Content-Type")
 if let token, !APIEndpoint.publicAuth.contains(path) { request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization") }
 let data: Data; let response: URLResponse
 do { (data, response) = try await session.data(for: request) }
 catch is CancellationError { throw CancellationError() }
 catch let error as URLError where error.code == .cancelled { throw CancellationError() }
 catch { throw APIError.network(error.localizedDescription) }
 try Task.checkCancellation()
 guard let http = response as? HTTPURLResponse else { throw APIError.invalidResponse }
 if http.statusCode == 401 {
 if APIEndpoint.publicAuth.contains(path) {
 let envelope = try? JSONDecoder().decode(APIResponse<EmptyResponse>.self, from: data)
 throw APIError.server(401, envelope?.message ?? "Invalid email or password.")
 }
 onUnauthorized?()
 throw APIError.unauthorized
 }
 guard (200..<300).contains(http.statusCode) else {
 let envelope = try? JSONDecoder().decode(APIResponse<EmptyResponse>.self, from: data)
 throw APIError.server(http.statusCode, envelope?.message ?? "Request failed (\(http.statusCode)).")
 }
 if http.statusCode == 204, let empty = EmptyResponse() as? T { return empty }
 do {
 let envelope = try JSONDecoder().decode(APIResponse<T>.self, from: data)
 guard envelope.success else { throw APIError.invalidResponse }
 if envelope.data == nil, let empty = EmptyResponse() as? T { return empty }
 guard let value = envelope.data else { throw APIError.invalidResponse }
 return value
 } catch let error as APIError { throw error } catch { throw APIError.decoding }
 }
}
