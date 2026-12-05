import SwiftUI
import Charts
import PhotosUI

struct Student360View: View {
    let studentId: Int64
    @StateObject private var vm = StudentPerformanceViewModel()
    @State private var filter = AcademicFilter()
    @State private var preferences: TeacherPreferences?
    @State private var editing = false
    @State private var archive = false
    var body: some View {
        List {
            if let student = vm.summary?.student {
                Section("Personal information") {
                    StudentPhotoView(studentId: student.id)
                    StudentRowView(student: student)
                    LabeledContent("Email", value: student.email ?? "—"); LabeledContent("Phone", value: student.phone ?? "—")
                    LabeledContent("Department", value: student.department ?? "—"); LabeledContent("Section", value: student.section ?? "—"); LabeledContent("Academic year", value: student.academicYear ?? "—")
                    LabeledContent("Joining date", value: student.enrollmentDate)
                    if let notes = student.academicNotes, !notes.isEmpty { Text(notes) }
                    if !student.isActive { Label("Archived student", systemImage: "archivebox"); Button("Restore student") { Task { await vm.perform { let _: Student = try await vm.service.save("students/\(studentId)/restore", method: .patch, body: [:]) }; await vm.load(id: studentId, filter: filter) } }.disabled(vm.isSaving) }
                }
            }
            DateRangePickerView(filter: $filter, preferences: preferences)
            if let summary = vm.summary {
                Section("Performance") {
                    ScoreIndicatorView(title: "Combined performance", score: summary.overallScore, status: summary.status)
                    Text("Attendance \(summary.attendanceWeight.formatted())% · Participation \(summary.participationWeight.formatted())%").font(.caption).foregroundStyle(.secondary)
                    if summary.status == "INCOMPLETE" { Text("Both marked attendance and scored participation are required for a complete performance result.").font(.footnote) }
                }
                AttendanceSummarySection(summary: summary.attendance)
                Section("Participation") {
                    ScoreIndicatorView(title: "Participation", score: summary.participation.status == "NO_DATA" ? nil : summary.participation.participationPercentage, status: summary.participation.status)
                    LabeledContent("Activities", value: String(summary.participation.totalActivities)); LabeledContent("Scored activities", value: String(summary.participation.scoredActivities))
                    LabeledContent("Marks", value: "\(summary.participation.marksObtained.formatted()) / \(summary.participation.maximumMarks.formatted())")
                    ForEach(summary.participation.categoryWise ?? []) { group in LabeledContent(AcademicCategories.label(group.id), value: String(format: "%.2f%%", group.value)) }
                    ForEach(summary.participation.subjectWise ?? []) { group in LabeledContent(group.label, value: String(format: "%.2f%%", group.value)) }
                    ScoreTrendChart(title: "Participation trend", groups: summary.participation.trends ?? [])
                }
                Section("Histories and documents") {
                    NavigationLink("Attendance history") { SessionAttendanceHistoryView(studentId: studentId, initialFilter: filter) }
                    NavigationLink("Participation and attachments") { ParticipationListView(studentId: studentId, filter: filter) }
                    NavigationLink("Teacher feedback") { TeacherFeedbackView(studentId: studentId, filter: filter) }
                    NavigationLink("Leave history") { LeaveListView(studentId: studentId, filter: filter) }
                    NavigationLink("Legacy progress notes") { NotesListView(studentId: studentId) }
                    NavigationLink("Reports and sharing") { ReportListView(studentId: studentId, initialFilter: filter) }
                }
                if summary.student?.isActive == true { Button("Archive student", role: .destructive) { archive = true } }
            }
            if vm.isLoading || vm.isSaving { ProgressView() }
            if let error = vm.error { ErrorView(message: error) { Task { await vm.load(id: studentId, filter: filter) } } }
        }.navigationTitle(vm.summary?.student?.fullName ?? "Student 360").navigationBarTitleDisplayMode(.inline)
            .toolbar { Button("Edit") { editing = true }.disabled(vm.summary?.student == nil) }
            .sheet(isPresented: $editing) { if let student = vm.summary?.student { NavigationStack { EditStudentView(student: student) } } }
            .task(id: filter) { await vm.load(id: studentId, filter: filter) }
            .task { do { preferences = try await vm.service.get("preferences", query: []) } catch { vm.error = error.localizedDescription } }
            .refreshable { await vm.load(id: studentId, filter: filter) }
            .onReceive(NotificationCenter.default.publisher(for: .recordsChanged)) { _ in Task { await vm.load(id: studentId, filter: filter) } }
            .confirmationDialog("Archive student? Attendance and participation are retained.", isPresented: $archive) { Button("Archive", role: .destructive) { Task { await vm.perform { try await vm.service.delete("students/\(studentId)") } } } }
    }
}
struct StudentPerformanceView: View {
    let studentId: Int64
    var body: some View { Student360View(studentId: studentId) }
}
struct StudentPhotoView: View {
    let studentId: Int64
    @State private var image: UIImage?
    @State private var selection: PhotosPickerItem?
    @State private var error: String?
    @State private var loading = false
    var body: some View {
        HStack {
            if let image { Image(uiImage: image).resizable().scaledToFill().frame(width: 72, height: 72).clipShape(Circle()) }
            else { Image(systemName: "person.crop.circle.fill").font(.system(size: 64)).foregroundStyle(.secondary) }
            PhotosPicker("Change photo", selection: $selection, matching: .images).disabled(loading)
            if loading { ProgressView() }
        }.task { do { image = UIImage(data: try await APIClient.shared.download("students/\(studentId)/photo")) } catch APIError.server(404, _) {} catch { self.error = error.localizedDescription } }
            .onChange(of: selection) { _, item in Task {
                loading = true; defer { loading = false }
                do { guard let data = try await item?.loadTransferable(type: Data.self), let photo = UIImage(data: data), let jpeg = photo.jpegData(compressionQuality: 0.85) else { return }; _ = try await APIClient.shared.upload("students/\(studentId)/photo", files: [UploadFile(name: "profile.jpg", mime: "image/jpeg", data: jpeg)], field: "file", progress: { _ in }); image = photo; error = nil }
                catch { self.error = error.localizedDescription }
            } }
        if let error { Text(error).font(.caption).foregroundStyle(.red) }
    }
}
struct AnalyticsView: View {
    var classroomId: Int64? = nil
    var isDashboard = false
    @StateObject private var vm = AnalyticsViewModel()
    @State private var filter = AcademicFilter()
    @State private var preferences: TeacherPreferences?
    @State private var showFilters = false
    var body: some View {
        List {
            if let data = vm.dashboard {
                Section("Overview") {
                    HStack { metric("Students", data.totalActiveStudents); Spacer(); metric("Classrooms", data.totalClassrooms); Spacer(); metric("Subjects", data.totalSubjects) }
                    LabeledContent("Pending leave requests", value: String(data.pendingLeaveRequests))
                    LabeledContent("Today's present / absent / late", value: "\(data.today.present) / \(data.today.absent) / \(data.today.late)")
                    LabeledContent("Today's unmarked sessions", value: String(data.today.unmarked))
                }
                Section("Attendance") {
                    ScoreIndicatorView(title: "Attendance rate", score: data.attendance.status == "NO_DATA" ? nil : data.attendance.attendancePercentage, status: data.attendance.status)
                    Chart {
                        SectorMark(angle: .value("Present", data.attendance.present), innerRadius: .ratio(0.65)).foregroundStyle(by: .value("Status", "Present"))
                        SectorMark(angle: .value("Absent", data.attendance.absent), innerRadius: .ratio(0.65)).foregroundStyle(by: .value("Status", "Absent"))
                        SectorMark(angle: .value("Late", data.attendance.late), innerRadius: .ratio(0.65)).foregroundStyle(by: .value("Status", "Late"))
                    }.frame(height: 200)
                    Chart(Array((data.attendance.daily ?? []).suffix(7))) { group in BarMark(x: .value("Day", group.id), y: .value("Attendance", group.value)) }.chartYScale(domain: 0...100).frame(height: 150)
                    ScoreTrendChart(title: "Monthly attendance", groups: data.attendance.trends ?? [])
                    Chart(data.attendance.subjectWise ?? []) { group in BarMark(x: .value("Subject", group.label), y: .value("Attendance", group.value)) }.chartYScale(domain: 0...100).frame(height: 150)
                }
                Section("Participation") {
                    ScoreIndicatorView(title: "Participation rate", score: data.participation.status == "NO_DATA" ? nil : data.participation.participationPercentage, status: data.participation.status)
                    ScoreTrendChart(title: "Participation trend", groups: data.participation.trends ?? [])
                    NavigationLink("Participation ranking") { ParticipationRankingView(filter: filter) }
                }
                Section("Classroom comparison") { Chart(data.classroomComparison) { group in BarMark(x: .value("Classroom", group.label), y: .value("Attendance", group.value)) }.chartYScale(domain: 0...100).frame(height: 160) }
                ranking("Low attendance", data.lowAttendance)
                ranking("Low participation", data.lowParticipation)
                ranking("Top-performing students", data.topStudents)
                Section("Recent activities") { ForEach(data.recentActivities.content) { record in NavigationLink(record.displayTitle) { ActivityDetailView(kind: .participation, record: record) } } }
                Section("Recent feedback") { ForEach(data.recentFeedback.content) { record in NavigationLink(record.displayTitle) { ActivityDetailView(kind: .feedback, record: record) } } }
            }
            if vm.isLoading { ProgressView() }; if let error = vm.error { ErrorView(message: error) { Task { await vm.load(filter: filter) } } }
        }.navigationTitle(isDashboard ? "ClassTrack" : "Analytics")
            .toolbar { Button("Filters") { showFilters = true } }
            .sheet(isPresented: $showFilters) { NavigationStack { Form { DateRangePickerView(filter: $filter, preferences: preferences); AcademicScopePicker(filter: $filter); TextField("Department", text: $filter.department); TextField("Semester", text: $filter.semester) }.navigationTitle("Analytics filters").toolbar { Button("Done") { showFilters = false } } } }
            .task { filter.classroomId = classroomId; do { preferences = try await vm.service.get("preferences", query: []) } catch { vm.error = error.localizedDescription } }
            .task(id: filter) { await vm.load(filter: filter) }.refreshable { await vm.load(filter: filter) }
            .onReceive(NotificationCenter.default.publisher(for: .recordsChanged)) { _ in Task { await vm.load(filter: filter) } }
    }
    private func metric(_ title: String, _ value: Int) -> some View { VStack(alignment: .leading) { Text(value.formatted()).font(.title.bold()); Text(title).font(.caption).foregroundStyle(.secondary) } }
    private func ranking(_ title: String, _ students: [RankedStudent]) -> some View { Section(title) { if students.isEmpty { Text("No students to display").foregroundStyle(.secondary) }; ForEach(students) { student in NavigationLink { Student360View(studentId: student.id) } label: { LabeledContent(student.fullName, value: student.overallScore.map { String(format: "%.2f%%", $0) } ?? AcademicCategories.label(student.status)) } } } }
}

struct ParticipationRankingView: View {
    let filter: AcademicFilter
    @StateObject private var vm = AcademicViewModel()
    @State private var students: [RankedStudent] = []
    var body: some View {
        List {
            ForEach(Array(students.enumerated()), id: \.element.id) { index, student in
                NavigationLink { Student360View(studentId: student.id) } label: {
                    LabeledContent("\(index + 1). \(student.fullName)", value: student.participation.map { String(format: "%.2f%%", $0.participationPercentage) } ?? "—")
                }
            }
            if vm.isLoading { ProgressView() }
            if let error = vm.error { ErrorView(message: error) }
            if students.isEmpty && !vm.isLoading { Text("No scored activities in this date range.").foregroundStyle(.secondary) }
        }.navigationTitle("Participation ranking")
            .task { vm.isLoading = true; defer { vm.isLoading = false }; do { students = try await vm.service.get("analytics/participation-ranking", query: filter.query) } catch { vm.error = error.localizedDescription } }
    }
}
