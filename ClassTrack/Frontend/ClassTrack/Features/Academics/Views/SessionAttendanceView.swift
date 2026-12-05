import SwiftUI

struct SessionAttendanceView: View {
    @StateObject private var vm = SessionAttendanceViewModel()
    @State private var scope = AcademicFilter()
    @State private var date = Date()
    @State private var period = "1"
    @State private var discard = false
    var body: some View {
        List {
            AcademicScopePicker(filter: $scope)
            Section("Session") {
                DatePicker("Date", selection: $date, in: ...Date(), displayedComponents: .date)
                TextField("Period", text: $period)
                Button("Load session") { if vm.dirty.isEmpty { Task { await open() } } else { discard = true } }.disabled(scope.classroomId == nil || scope.subjectId == nil || period.isEmpty || vm.isLoading || vm.isSaving)
                if let session = vm.session { Text("Loaded: \(session.sessionDate) · Period \(session.period)").font(.caption).foregroundStyle(.secondary) }
            }
            if vm.session != nil {
                Section {
                    HStack { Button("All present") { vm.all(.present) }; Spacer(); Button("All absent") { vm.all(.absent) } }.disabled(vm.isSaving)
                    ForEach(vm.students) { student in
                        VStack(alignment: .leading) {
                            Text(student.fullName).font(.headline); Text(student.rollId).font(.caption).foregroundStyle(.secondary)
                            Picker("Attendance", selection: Binding(get: { vm.marks[student.id] ?? .unmarked }, set: { if $0 != .unmarked { vm.set($0, student: student.id) } })) {
                                if vm.marks[student.id] == nil { Text("Unmarked").tag(AttendanceStatus.unmarked) }
                                Text("Present").tag(AttendanceStatus.present); Text("Absent").tag(AttendanceStatus.absent); Text("Late").tag(AttendanceStatus.late)
                            }.pickerStyle(.segmented).disabled(vm.isSaving)
                        }
                    }
                    if vm.students.isEmpty { Text("No students were enrolled on this date.").foregroundStyle(.secondary) }
                    Button("Save \(vm.dirty.count) changed marks") { Task { await vm.save() } }.disabled(vm.dirty.isEmpty || vm.isSaving)
                    if vm.saved { Label("Attendance saved", systemImage: "checkmark.circle.fill").foregroundStyle(.green) }
                    Text("Unmarked students stay unmarked and do not reduce attendance percentages.").font(.footnote).foregroundStyle(.secondary)
                }
            }
            if let error = vm.error { ErrorView(message: error) }
            if vm.isLoading || vm.isSaving { ProgressView() }
            Section("Review") {
                NavigationLink("Attendance scores") { AttendanceScoreView() }
                NavigationLink("Attendance history") { SessionAttendanceHistoryView() }
                NavigationLink("Legacy daily attendance") { AttendanceView() }
            }
        }.navigationTitle("Attendance")
            .confirmationDialog("Discard unsaved marks and load the selected session?", isPresented: $discard) { Button("Discard and load", role: .destructive) { Task { await open() } } }
    }
    private func open() async { guard let classroom = scope.classroomId, let subject = scope.subjectId else { return }; await vm.open(classroomId: classroom, subjectId: subject, date: date, period: period) }
}
struct SessionAttendanceHistoryView: View {
    var studentId: Int64? = nil
    var initialFilter = AcademicFilter()
    @StateObject private var vm = AcademicListViewModel<AcademicRecord>()
    @State private var filter = AcademicFilter()
    @State private var correction: AcademicRecord?
    @State private var correctedStatus = AttendanceStatus.present
    var body: some View {
        List {
            DateRangePickerView(filter: $filter); AcademicScopePicker(filter: $filter)
            Picker("Status", selection: $filter.status) { Text("All").tag(""); ForEach(["PRESENT","ABSENT","LATE"], id: \.self) { Text(AcademicCategories.label($0)).tag($0) } }
            ForEach(vm.items) { record in Button { correction = record; correctedStatus = AttendanceStatus(rawValue: record.status ?? "") ?? .present } label: { VStack(alignment: .leading) { Text(record.studentName ?? ""); Text("\(record.attendanceDate ?? "") · \(record.status ?? "")").font(.caption); if let updated = record.updatedAt { Text("Updated \(updated)").font(.caption2).foregroundStyle(.secondary) } } } }
            if vm.hasMore { Button("Load more") { Task { await load(false) } } }
            if vm.isLoading { ProgressView() }; if let error = vm.error { ErrorView(message: error) }
        }.navigationTitle("Attendance history").task { filter = initialFilter; filter.studentId = studentId }.task(id: filter) { await load() }
            .sheet(item: $correction) { record in NavigationStack { Form {
                Text(record.studentName ?? ""); Text(record.attendanceDate ?? "")
                Picker("Status", selection: $correctedStatus) { Text("Present").tag(AttendanceStatus.present); Text("Absent").tag(AttendanceStatus.absent); Text("Late").tag(AttendanceStatus.late) }
                if let error = vm.error { ErrorView(message: error) }
                Button("Save correction") { Task { await vm.perform { guard let student = record.studentId, let date = record.attendanceDate else { throw APIError.invalidResponse }; let _: AcademicRecord = try await vm.service.save("attendance/\(record.id)", method: .put, body: ["studentId": student, "attendanceDate": date, "status": correctedStatus.rawValue]); correction = nil }; await load() } }.disabled(vm.isSaving)
            }.navigationTitle("Correct attendance").toolbar { Button("Cancel") { correction = nil } } } }
    }
    private func load(_ reset: Bool = true) async { guard filter.isValid else { return }; await vm.load("attendance", query: filter.query, reset: reset) }
}
struct AttendanceScoreView: View {
    var studentId: Int64? = nil
    @State private var filter = AcademicFilter()
    @State private var summary: AttendanceScore?
    @State private var preferences: TeacherPreferences?
    @StateObject private var vm = AcademicViewModel()
    var body: some View {
        List {
            DateRangePickerView(filter: $filter, preferences: preferences); AcademicScopePicker(filter: $filter)
            if studentId == nil {
                NavigationLink(filter.studentId.map { "Student #\($0)" } ?? "Choose student (optional)") { StudentChooser(selection: $filter.studentId) }
                if filter.studentId != nil { Button("All students") { filter.studentId = nil } }
            }
            Picker("Attendance status", selection: $filter.status) { Text("All statuses").tag(""); ForEach(["PRESENT", "ABSENT", "LATE", "UNMARKED"], id: \.self) { Text(AcademicCategories.label($0)).tag($0) } }
            if let summary { AttendanceSummarySection(summary: summary) }
            if vm.isLoading { ProgressView() }; if let error = vm.error { ErrorView(message: error) }
        }.navigationTitle("Attendance scores").task { do { preferences = try await vm.service.get("preferences", query: []) } catch { vm.error = error.localizedDescription } }
            .task(id: filter) { guard filter.isValid else { return }; vm.isLoading = true; defer { vm.isLoading = false }; do { let value: AttendanceScore = try await vm.service.get(studentId.map { "attendance/student/\($0)/summary" } ?? "attendance/summary", query: filter.query); try Task.checkCancellation(); summary = value; vm.error = nil } catch is CancellationError {} catch { summary = nil; vm.error = error.localizedDescription } }
    }
}
struct AttendanceSummarySection: View {
    let summary: AttendanceScore
    var body: some View {
        Section("Attendance") {
            ScoreIndicatorView(title: "Attendance", score: summary.status == "NO_DATA" ? nil : summary.attendancePercentage, status: summary.status)
            LabeledContent("Score", value: String(format: "%.2f / %.2f", summary.attendanceScore, summary.maximumScore))
            LabeledContent("Eligible sessions", value: String(summary.totalEligibleSessions)); LabeledContent("Marked sessions", value: String(summary.totalMarkedSessions))
            LabeledContent("Present", value: String(summary.present)); LabeledContent("Absent", value: String(summary.absent)); LabeledContent("Late", value: String(summary.late))
            LabeledContent("Approved leave", value: String(summary.approvedLeave)); LabeledContent("Unmarked", value: String(summary.unmarked))
            LabeledContent("Leave policy", value: AcademicCategories.label(summary.leavePolicy))
            if summary.lowAttendance { Label("Below required attendance", systemImage: "exclamationmark.triangle.fill").foregroundStyle(.orange) }
            ScoreTrendChart(title: "Attendance trend", groups: summary.trends ?? [])
            ForEach(summary.subjectWise ?? []) { item in LabeledContent(item.label, value: String(format: "%.2f%%", item.value)) }
        }
    }
}
