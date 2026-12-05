import SwiftUI
import PhotosUI
import QuickLook
import UniformTypeIdentifiers
import AVFoundation

struct AttachmentPickerView: View {
    let parentId: Int64
    let isLeave: Bool
    @StateObject private var vm = AttachmentViewModel()
    @State private var photos: [PhotosPickerItem] = []
    @State private var files = false
    @State private var camera = false
    @State private var removing: Attachment?
    var body: some View {
        ForEach(vm.attachments) { attachment in
            HStack {
                Button { Task { await vm.preview(attachment, isLeave: isLeave) } } label: {
                    VStack(alignment: .leading) { Text(attachment.originalName); Text("\(attachment.mimeType) · \(ByteCountFormatter.string(fromByteCount: attachment.fileSize, countStyle: .file))").font(.caption).foregroundStyle(.secondary) }
                }
                Spacer()
                Button(role: .destructive) { removing = attachment } label: { Image(systemName: "trash") }.buttonStyle(.borderless)
            }.disabled(vm.isSaving)
        }
        PhotosPicker(selection: $photos, maxSelectionCount: 10, matching: .images) { Label("Photo library", systemImage: "photo.on.rectangle") }.disabled(vm.isSaving)
        Button { files = true } label: { Label("Choose documents", systemImage: "folder") }.disabled(vm.isSaving)
        if UIImagePickerController.isSourceTypeAvailable(.camera) { Button { Task { let allowed = await AVCaptureDevice.requestAccess(for: .video); if allowed { camera = true } else { vm.error = "Camera access is disabled. Enable it in iOS Settings to take a photograph." } } } label: { Label("Take photograph", systemImage: "camera") }.disabled(vm.isSaving) }
        ForEach(vm.pending) { file in HStack { Text(file.name).font(.caption); Spacer(); Button("Remove") { vm.pending.removeAll { $0.id == file.id } }.disabled(vm.isSaving) } }
        if !vm.pending.isEmpty { Button(vm.error == nil ? "Upload selected files" : "Retry upload") { Task { await vm.upload(parentId: parentId, isLeave: isLeave) } }.disabled(vm.isSaving) }
        if vm.isSaving { FileUploadProgressView(progress: vm.progress) }
        if vm.isLoading { ProgressView() }
        if let error = vm.error { ErrorView(message: error) }
        Color.clear.frame(height: 0)
            .task { await vm.load(parentId: parentId, isLeave: isLeave) }
            .onChange(of: photos) { _, selection in Task {
                do { for item in selection { if let data = try await item.loadTransferable(type: Data.self) { guard data.count <= 20 * 1024 * 1024 else { throw APIError.server(413, "Select images up to 20 MB each.") }; let type = item.supportedContentTypes.first ?? .jpeg; vm.pending.append(UploadFile(name: "Photo-\(UUID().uuidString).\(type.preferredFilenameExtension ?? "jpg")", mime: type.preferredMIMEType ?? "image/jpeg", data: data)) } }; photos = [] }
                catch { vm.error = error.localizedDescription }
            } }
            .fileImporter(isPresented: $files, allowedContentTypes: ["pdf","jpg","jpeg","png","heic","webp","gif","tiff","doc","docx","ppt","pptx","xls","xlsx","csv","txt","zip"].compactMap { UTType(filenameExtension: $0) }, allowsMultipleSelection: true) { result in Task { do { await vm.add(urls: try result.get()) } catch { vm.error = error.localizedDescription } } }
            .sheet(isPresented: $camera) { CameraPicker { image in if let data = image.jpegData(compressionQuality: 0.9) { vm.pending.append(UploadFile(name: "Camera-\(UUID().uuidString).jpg", mime: "image/jpeg", data: data)) } } }
            .sheet(isPresented: Binding(get: { vm.previewURL != nil }, set: { if !$0 { vm.previewURL = nil } })) { if let url = vm.previewURL { NavigationStack { AttachmentPreviewView(url: url) } } }
            .confirmationDialog("Remove this attachment?", isPresented: Binding(get: { removing != nil }, set: { if !$0 { removing = nil } })) { Button("Remove", role: .destructive) { if let attachment = removing { Task { await vm.remove(attachment, isLeave: isLeave) } } } }
            .onDisappear { vm.cleanup() }
    }
}
struct FileUploadProgressView: View {
    let progress: Double
    var body: some View { VStack(alignment: .leading) { ProgressView(value: progress); Text(progress < 1 ? "Uploading \(Int(progress * 100))%" : "Processing file…").font(.caption) } }
}
struct AttachmentPreviewView: View {
    let url: URL
    @Environment(\.dismiss) private var dismiss
    var body: some View { QuickLookDocument(url: url).navigationTitle(url.lastPathComponent).navigationBarTitleDisplayMode(.inline).toolbar { ToolbarItem(placement: .cancellationAction) { Button("Done") { dismiss() } }; ToolbarItem(placement: .primaryAction) { ShareLink(item: url) } } }
}
struct PDFPreviewView: View {
    let url: URL
    var body: some View { AttachmentPreviewView(url: url) }
}
private struct QuickLookDocument: UIViewControllerRepresentable {
    let url: URL
    func makeCoordinator() -> Coordinator { Coordinator(url: url) }
    func makeUIViewController(context: Context) -> QLPreviewController { let controller = QLPreviewController(); controller.dataSource = context.coordinator; return controller }
    func updateUIViewController(_ controller: QLPreviewController, context: Context) { context.coordinator.url = url; controller.reloadData() }
    class Coordinator: NSObject, QLPreviewControllerDataSource {
        var url: URL
        init(url: URL) { self.url = url }
        func numberOfPreviewItems(in controller: QLPreviewController) -> Int { 1 }
        func previewController(_ controller: QLPreviewController, previewItemAt index: Int) -> QLPreviewItem { url as NSURL }
    }
}
struct CameraPicker: UIViewControllerRepresentable {
    let onImage: (UIImage) -> Void
    @Environment(\.dismiss) private var dismiss
    func makeCoordinator() -> Coordinator { Coordinator(parent: self) }
    func makeUIViewController(context: Context) -> UIImagePickerController { let picker = UIImagePickerController(); picker.sourceType = .camera; picker.delegate = context.coordinator; return picker }
    func updateUIViewController(_ controller: UIImagePickerController, context: Context) {}
    class Coordinator: NSObject, UINavigationControllerDelegate, UIImagePickerControllerDelegate {
        let parent: CameraPicker
        init(parent: CameraPicker) { self.parent = parent }
        func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) { if let image = info[.originalImage] as? UIImage { parent.onImage(image) }; parent.dismiss() }
        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) { parent.dismiss() }
    }
}
