import Foundation

@MainActor
protocol AcademicServiceProtocol {
    func get<T: Decodable>(_ path: String, query: [URLQueryItem]) async throws -> T
    func save<T: Decodable>(_ path: String, method: HTTPMethod, body: [String: Any]) async throws -> T
    func delete(_ path: String) async throws
}
@MainActor
final class AcademicService: AcademicServiceProtocol {
    private let api: any APIClientProtocol
    init(api: (any APIClientProtocol)? = nil) { self.api = api ?? APIClient.shared }
    func get<T: Decodable>(_ path: String, query: [URLQueryItem] = []) async throws -> T { try await api.request(path, method: .get, query: query, body: nil) }
    func save<T: Decodable>(_ path: String, method: HTTPMethod = .post, body: [String: Any]) async throws -> T { try await api.request(path, method: method, query: [], body: JSONSerialization.data(withJSONObject: body)) }
    func delete(_ path: String) async throws { let _: EmptyResponse = try await api.request(path, method: .delete, query: [], body: nil) }
    func all<T: Decodable>(_ path: String, query: [URLQueryItem] = []) async throws -> [T] {
        var result: [T] = []; var page = 0
        while true {
            let response: PageResponse<T> = try await get(path, query: query + [URLQueryItem(name: "page", value: String(page)), URLQueryItem(name: "size", value: "100")])
            result += response.content; page += 1
            if page >= response.totalPages { return result }
        }
    }
}
