import SwiftUI

struct ReportListView: View {
    var studentId: Int64? = nil
    var initialFilter = AcademicFilter()
    @State private var filter = AcademicFilter()
    @State private var report = "attendance"
    @State private var format = "pdf"
    @State private var url: URL?
    @State private var preview = false
    @StateObject private var vm = AcademicViewModel()
    var body: some View {
        Form {
            DateRangePickerView(filter: $filter); AcademicScopePicker(filter: $filter)
            if studentId == nil { NavigationLink(filter.studentId.map { "Student #\($0)" } ?? "All students / select student") { StudentChooser(selection: $filter.studentId) }; if filter.studentId != nil { Button("Clear student filter") { filter.studentId = nil } } }
            Picker("Report", selection: $report) { ForEach(["attendance","participation","feedback","leave","performance","low-attendance"] + (filter.studentId == nil ? [] : ["student"]), id: \.self) { Text($0 == "student" ? "Complete student profile" : AcademicCategories.label($0)).tag($0) } }
            Picker("Format", selection: $format) { Text("PDF").tag("pdf"); Text("CSV").tag("csv") }.pickerStyle(.segmented)
            Button("Generate report") { Task { await generate() } }.disabled(vm.isSaving || !filter.isValid)
            if vm.isSaving { ProgressView("Generating report…") }
            if let error = vm.error { ErrorView(message: error) }
            if let url { Button("Preview report") { preview = true }; ShareLink("Save or share report", item: url) }
        }.navigationTitle("Reports")
            .task { filter = initialFilter; filter.studentId = studentId; if studentId != nil { report = "student" } }
            .sheet(isPresented: $preview) { if let url { NavigationStack { PDFPreviewView(url: url) } } }
            .onDisappear { if let url { try? FileManager.default.removeItem(at: url.deletingLastPathComponent()) } }
    }
    private func generate() async {
        await vm.perform {
            let data = try await APIClient.shared.download("reports/\(report)/\(format)", query: filter.query)
            let folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString, isDirectory: true)
            try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
            let next = folder.appendingPathComponent("ClassTrack-\(report).\(format)")
            try data.write(to: next, options: [.atomic, .completeFileProtection])
            if let url { try? FileManager.default.removeItem(at: url.deletingLastPathComponent()) }
            url = next; preview = true
        }
    }
}
