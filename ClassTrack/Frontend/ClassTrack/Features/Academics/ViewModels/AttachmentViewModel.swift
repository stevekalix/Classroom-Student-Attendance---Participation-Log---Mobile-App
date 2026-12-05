import Foundation
import Combine
import UniformTypeIdentifiers

@MainActor
final class AttachmentViewModel: AcademicViewModel {
    @Published var attachments: [Attachment] = []
    @Published var pending: [UploadFile] = []
    @Published var progress = 0.0
    @Published var previewURL: URL?
    private var temporaryFiles: [URL] = []
    func load(parentId: Int64, isLeave: Bool) async {
        isLoading = true; defer { isLoading = false }
        do { attachments = try await service.get("\(isLeave ? "leaves" : "participations")/\(parentId)/attachments", query: []) }
        catch { self.error = error.localizedDescription }
    }
    func add(urls: [URL]) async {
        do {
            for url in urls {
                let access = url.startAccessingSecurityScopedResource(); defer { if access { url.stopAccessingSecurityScopedResource() } }
                let size = try url.resourceValues(forKeys: [.fileSizeKey]).fileSize ?? 0
                guard size <= 20 * 1024 * 1024 else { throw APIError.server(413, "Select files up to 20 MB each.") }
                let data = try Data(contentsOf: url)
                let type = UTType(filenameExtension: url.pathExtension)
                pending.append(UploadFile(name: url.lastPathComponent, mime: type?.preferredMIMEType ?? "application/octet-stream", data: data))
            }
        } catch { self.error = error.localizedDescription }
    }
    func upload(parentId: Int64, isLeave: Bool) async {
        guard !pending.isEmpty else { return }
        await perform {
            progress = 0
            let data = try await APIClient.shared.upload("\(isLeave ? "leaves" : "participations")/\(parentId)/attachments", files: pending) { [weak self] progress in Task { @MainActor in self?.progress = progress } }
            let response = try JSONDecoder().decode(APIResponse<[Attachment]>.self, from: data)
            guard response.success, let attachments = response.data else { throw APIError.invalidResponse }
            self.attachments = attachments; pending = []; progress = 1
        }
    }
    func preview(_ attachment: Attachment, isLeave: Bool) async {
        await perform {
            let data = try await APIClient.shared.download("\(isLeave ? "leave-attachments" : "attachments")/\(attachment.id)/download")
            let folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString, isDirectory: true)
            try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
            let url = folder.appendingPathComponent((attachment.originalName as NSString).lastPathComponent)
            try data.write(to: url, options: [.atomic, .completeFileProtection]); temporaryFiles.append(folder); previewURL = url
        }
    }
    func remove(_ attachment: Attachment, isLeave: Bool) async { await perform { try await service.delete("\(isLeave ? "leave-attachments" : "attachments")/\(attachment.id)"); attachments.removeAll { $0.id == attachment.id } } }
    func cleanup() { for url in temporaryFiles { try? FileManager.default.removeItem(at: url) }; temporaryFiles = []; previewURL = nil }
}
