import SwiftUI

enum ActivityKind: String, CaseIterable {
    case participation = "participations", feedback = "feedback", leave = "leaves"
    var title: String { switch self { case .participation: "Participation logs"; case .feedback: "Teacher feedback"; case .leave: "Leave management" } }
    var categories: [String] { switch self { case .participation: AcademicCategories.participation; case .feedback: AcademicCategories.feedback; case .leave: AcademicCategories.leave } }
}
struct ParticipationListView: View {
    var studentId: Int64? = nil
    var filter = AcademicFilter()
    var body: some View { ActivityLogView(kind: .participation, studentId: studentId, initialFilter: filter) }
}
struct TeacherFeedbackView: View {
    var studentId: Int64? = nil
    var filter = AcademicFilter()
    var body: some View { ActivityLogView(kind: .feedback, studentId: studentId, initialFilter: filter) }
}
struct LeaveListView: View {
    var studentId: Int64? = nil
    var filter = AcademicFilter()
    var body: some View { ActivityLogView(kind: .leave, studentId: studentId, initialFilter: filter) }
}
struct ActivityLogView: View {
    let kind: ActivityKind
    let studentId: Int64?
    @StateObject private var vm = AcademicListViewModel<AcademicRecord>()
    @State private var filter: AcademicFilter
    @State private var search = ""
    @State private var adding = false
    @State private var showFilters = false
    init(kind: ActivityKind, studentId: Int64?, initialFilter: AcademicFilter) { self.kind = kind; self.studentId = studentId; var f = initialFilter; f.studentId = studentId; _filter = State(initialValue: f) }
    var body: some View {
        List {
            ForEach(vm.items) { record in
                NavigationLink { ActivityDetailView(kind: kind, record: record) } label: {
                    VStack(alignment: .leading, spacing: 5) {
                        Text(record.displayTitle).font(.headline)
                        Text([record.studentName, record.displayDate, record.status ?? record.category].compactMap { $0 }.joined(separator: " · ")).font(.caption).foregroundStyle(.secondary)
                        if let obtained = record.marksObtained, let max = record.maximumMarks { Text("\(obtained.formatted()) / \(max.formatted()) marks").font(.caption).foregroundStyle(.blue) }
                    }
                }
            }
            if vm.items.isEmpty && !vm.isLoading { ContentUnavailableView("No records in this range", systemImage: "doc.text", description: Text("Add a record or change the filters.")) }
            if let error = vm.error { ErrorView(message: error) { Task { await load() } } }
            if vm.isLoading { ProgressView() }
            if vm.hasMore { Button("Load more") { Task { await load(false) } } }
        }.navigationTitle(kind.title)
            .searchable(text: $search, prompt: "Activity title")
            .toolbar { ToolbarItem(placement: .topBarLeading) { Button("Filters") { showFilters = true } }; ToolbarItem(placement: .topBarTrailing) { Button { adding = true } label: { Label("Add", systemImage: "plus") } } }
            .sheet(isPresented: $adding) { NavigationStack { ActivityEditorView(kind: kind, studentId: studentId) } }
            .sheet(isPresented: $showFilters) { NavigationStack { Form { DateRangePickerView(filter: $filter); if kind == .participation { AcademicScopePicker(filter: $filter) }; if kind == .leave { Picker("Status", selection: $filter.status) { Text("All").tag(""); ForEach(["PENDING","APPROVED","REJECTED"], id: \.self) { Text(AcademicCategories.label($0)).tag($0) } } } else { Picker("Category", selection: $filter.category) { Text("All").tag(""); ForEach(kind.categories, id: \.self) { Text(AcademicCategories.label($0)).tag($0) } } } }.navigationTitle("Filters").toolbar { Button("Done") { showFilters = false } } } }
            .task(id: filter) { await load() }.task(id: search) { do { try await Task.sleep(for: .milliseconds(300)); await load() } catch {} }
            .refreshable { await load() }.onReceive(NotificationCenter.default.publisher(for: .recordsChanged)) { _ in Task { await load() } }
    }
    private func load(_ reset: Bool = true) async {
        guard filter.isValid else { vm.error = "Select a valid date range."; return }
        await vm.load(kind.rawValue, query: filter.query + (kind == .participation ? [URLQueryItem(name: "search", value: search)] : []), reset: reset)
    }
}
struct ActivityEditorView: View {
    let kind: ActivityKind
    var studentId: Int64? = nil
    var record: AcademicRecord? = nil
    @StateObject private var vm = AcademicViewModel()
    @Environment(\.dismiss) private var dismiss
    @State private var scope = AcademicFilter()
    @State private var selectedStudent: Int64?
    @State private var title = ""
    @State private var description = ""
    @State private var category = ""
    @State private var feedback = ""
    @State private var marks = ""
    @State private var maximum = ""
    @State private var rating = 0
    @State private var date = Date()
    @State private var endDate = Date()
    var body: some View {
        Form {
            Section("Student") {
                NavigationLink(selectedStudent.map { "Student #\($0)" } ?? "Choose student") { StudentChooser(selection: $selectedStudent) }.disabled(record != nil || studentId != nil)
            }
            if kind != .leave { AcademicScopePicker(filter: $scope) }
            Section("Record") {
                if kind != .leave { TextField("Title", text: $title) }
                Picker(kind == .leave ? "Leave type" : "Category", selection: $category) { ForEach(Array(Set(kind.categories + (record?.category.map { [$0] } ?? []))).sorted(), id: \.self) { Text(AcademicCategories.label($0)).tag($0) } }
                TextField(kind == .leave ? "Reason" : "Description", text: $description, axis: .vertical).lineLimit(3...8)
                DatePicker(kind == .leave ? "Start date" : "Activity date", selection: $date, displayedComponents: .date)
                if kind == .leave { DatePicker("End date", selection: $endDate, displayedComponents: .date) }
            }
            if kind == .participation {
                Section("Optional marks") { TextField("Marks obtained", text: $marks).keyboardType(.decimalPad); TextField("Maximum marks", text: $maximum).keyboardType(.decimalPad); TextField("Teacher feedback", text: $feedback, axis: .vertical); Text("Leave both marks empty for an unscored activity.").font(.caption).foregroundStyle(.secondary) }
            }
            if kind == .feedback { Picker("Rating", selection: $rating) { Text("No rating").tag(0); ForEach(1...5, id: \.self) { Text("\($0) / 5").tag($0) } } }
            if let error = vm.error { ErrorView(message: error) }
            Button("Save record") { Task { await save() } }.disabled(selectedStudent == nil || description.isEmpty || vm.isSaving || (kind != .leave && title.isEmpty))
            if vm.isSaving { ProgressView() }
        }.navigationTitle(record == nil ? "Add record" : "Edit record").toolbar { Button("Cancel") { dismiss() }.disabled(vm.isSaving) }
            .task {
                selectedStudent = record?.studentId ?? studentId; category = record?.category ?? record?.leaveType ?? kind.categories[0]
                if let record { title = record.title ?? ""; description = record.description ?? record.reason ?? ""; date = DateHelper.date(record.displayDate); endDate = DateHelper.date(record.endDate ?? record.displayDate); feedback = record.feedback ?? ""; marks = record.marksObtained.map { String($0) } ?? ""; maximum = record.maximumMarks.map { String($0) } ?? ""; rating = record.rating ?? 0; scope.classroomId = record.classroomId; scope.subjectId = record.subjectId }
            }
    }
    private func save() async {
        guard let selectedStudent else { return }
        if kind == .participation && (!marks.isEmpty || !maximum.isEmpty) {
            guard let obtained = Double(marks), let max = Double(maximum), obtained.isFinite, max.isFinite, obtained >= 0, max > 0, obtained <= max else { vm.error = "Enter valid marks: 0 ≤ obtained ≤ maximum, with maximum greater than zero."; return }
        }
        if kind == .leave && Calendar.current.startOfDay(for: date) > Calendar.current.startOfDay(for: endDate) { vm.error = "End date must be on or after start date."; return }
        await vm.perform {
            var body: [String: Any] = ["studentId": selectedStudent]
            if kind == .leave { body.merge(["startDate": DateHelper.string(date), "endDate": DateHelper.string(endDate), "leaveType": category, "reason": description]) { _, new in new } }
            else {
                body.merge(["title": title, "category": category, "description": description, kind == .feedback ? "feedbackDate" : "activityDate": DateHelper.string(date)]) { _, new in new }
                if let id = scope.classroomId { body["classroomId"] = id }; if let id = scope.subjectId { body["subjectId"] = id }
                if kind == .feedback && rating > 0 { body["rating"] = rating }
                if kind == .participation { body["feedback"] = feedback; if let number = Double(marks) { body["marksObtained"] = number }; if let number = Double(maximum) { body["maximumMarks"] = number } }
            }
            let _: AcademicRecord = try await vm.service.save(record.map { "\(kind.rawValue)/\($0.id)" } ?? kind.rawValue, method: record == nil ? .post : .put, body: body)
            dismiss()
        }
    }
}
struct ActivityDetailView: View {
    let kind: ActivityKind
    @State var record: AcademicRecord
    @StateObject private var vm = AcademicViewModel()
    @State private var editing = false
    @State private var deleting = false
    @State private var remarks = ""
    @Environment(\.dismiss) private var dismiss
    var body: some View {
        List {
            Section {
                Text(record.displayTitle).font(.title2.bold())
                Text(record.studentName ?? "")
                Text(record.description ?? record.reason ?? "")
                LabeledContent("Date", value: record.displayDate)
                if let end = record.endDate { LabeledContent("End date", value: end) }
                if let category = record.category ?? record.leaveType { LabeledContent("Category", value: AcademicCategories.label(category)) }
                if let marks = record.marksObtained, let maximum = record.maximumMarks { LabeledContent("Marks", value: "\(marks.formatted()) / \(maximum.formatted())") }
                if let feedback = record.feedback, !feedback.isEmpty { Text(feedback) }
                if let rating = record.rating { LabeledContent("Rating", value: "\(rating) / 5") }
            }
            if kind == .leave {
                Section("Decision") {
                    LabeledContent("Status", value: record.status ?? "")
                    if let decision = record.decisionDate { Text(decision).font(.caption) }
                    TextField("Teacher remarks", text: $remarks, axis: .vertical)
                    Button("Approve leave") { Task { await decide(true) } }.disabled(vm.isSaving || record.status == "APPROVED")
                    Button("Reject leave", role: .destructive) { Task { await decide(false) } }.disabled(vm.isSaving || record.status == "REJECTED")
                }
            }
            if kind != .feedback { Section("Supporting files") { AttachmentPickerView(parentId: record.id, isLeave: kind == .leave) } }
            if kind != .leave { Button(kind == .participation ? "Archive record" : "Delete feedback", role: .destructive) { deleting = true } }
            if let error = vm.error { ErrorView(message: error) }
            if vm.isSaving { ProgressView() }
        }.navigationTitle(kind.title).navigationBarTitleDisplayMode(.inline)
            .toolbar { if kind != .leave || record.status == "PENDING" { Button("Edit") { editing = true } } }
            .sheet(isPresented: $editing, onDismiss: { Task { await reload() } }) { NavigationStack { ActivityEditorView(kind: kind, studentId: record.studentId, record: record) } }
            .task { remarks = record.remarks ?? "" }
            .confirmationDialog("Remove this record?", isPresented: $deleting) { Button("Remove", role: .destructive) { Task { await vm.perform { try await vm.service.delete("\(kind.rawValue)/\(record.id)"); dismiss() } } } }
    }
    private func decide(_ approve: Bool) async { await vm.perform { record = try await vm.service.save("leaves/\(record.id)/\(approve ? "approve" : "reject")", method: .patch, body: ["remarks": remarks]) } }
    private func reload() async {
        do { record = try await vm.service.get("\(kind.rawValue)/\(record.id)", query: []) }
        catch { vm.error = error.localizedDescription }
    }
}
