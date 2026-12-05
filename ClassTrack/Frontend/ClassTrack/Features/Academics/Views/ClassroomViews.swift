import SwiftUI

struct ClassroomListView: View {
    @StateObject private var vm = AcademicListViewModel<Classroom>()
    @State private var adding = false
    @State private var archived = false
    var body: some View {
        List {
            Toggle("Archived classrooms", isOn: $archived)
            ForEach(vm.items) { classroom in
                NavigationLink { ClassroomDetailView(classroom: classroom) } label: {
                    VStack(alignment: .leading) { Text(classroom.name).font(.headline); Text([classroom.department, classroom.section, classroom.academicYear].compactMap { $0 }.joined(separator: " · ")).font(.caption).foregroundStyle(.secondary) }
                }
            }
            if vm.items.isEmpty && !vm.isLoading { ContentUnavailableView("No classrooms", systemImage: "building.2", description: Text("Create a classroom to organize students and subjects.")) }
            if vm.isLoading { ProgressView() }
            if let error = vm.error { ErrorView(message: error) { Task { await load() } } }
            if vm.hasMore { Button("Load more") { Task { await load(false) } } }
        }.navigationTitle("Classrooms")
            .toolbar { Button { adding = true } label: { Label("Add classroom", systemImage: "plus") } }
            .sheet(isPresented: $adding) { NavigationStack { AddClassroomView() } }
            .task(id: archived) { await load() }.refreshable { await load() }
            .onReceive(NotificationCenter.default.publisher(for: .recordsChanged)) { _ in Task { await load() } }
    }
    private func load(_ reset: Bool = true) async { await vm.load("classrooms", query: [URLQueryItem(name: "active", value: String(!archived))], reset: reset) }
}
struct AddClassroomView: View {
    var classroom: Classroom? = nil
    @StateObject private var vm = AcademicViewModel()
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var department = ""
    @State private var section = ""
    @State private var year = ""
    @State private var semester = ""
    @State private var description = ""
    var body: some View {
        Form {
            TextField("Classroom name", text: $name)
            TextField("Department", text: $department)
            TextField("Section", text: $section)
            TextField("Academic year", text: $year)
            TextField("Semester", text: $semester)
            TextField("Description", text: $description, axis: .vertical)
            if let error = vm.error { ErrorView(message: error) }
            Button("Save classroom") { Task { await vm.perform {
                let _: Classroom = try await vm.service.save(classroom.map { "classrooms/\($0.id)" } ?? "classrooms", method: classroom == nil ? .post : .put, body: ["name": name, "department": department, "section": section, "academicYear": year, "semester": semester, "description": description]); dismiss()
            } } }.disabled(name.trimmingCharacters(in: .whitespaces).isEmpty || vm.isSaving)
            if vm.isSaving { ProgressView() }
        }.navigationTitle(classroom == nil ? "Add classroom" : "Edit classroom")
            .toolbar { Button("Cancel") { dismiss() }.disabled(vm.isSaving) }
            .task { if let classroom { name = classroom.name; department = classroom.department ?? ""; section = classroom.section ?? ""; year = classroom.academicYear ?? ""; semester = classroom.semester ?? ""; description = classroom.description ?? "" } }
    }
}
struct ClassroomDetailView: View {
    let classroom: Classroom
    @StateObject private var vm = AcademicListViewModel<Student>()
    @State private var editing = false
    @State private var assigning = false
    @State private var archive = false
    @State private var removing: Student?
    @Environment(\.dismiss) private var dismiss
    var body: some View {
        List {
            Section("Classroom") {
                Text(classroom.description ?? "")
                NavigationLink("Subjects") { SubjectListView(classroom: classroom) }
                NavigationLink("Classroom performance") { AnalyticsView(classroomId: classroom.id) }
                Button("Add or transfer student") { assigning = true }.disabled(!classroom.active)
            }
            Section("Students") { ForEach(vm.items) { student in NavigationLink { Student360View(studentId: student.id) } label: { StudentRowView(student: student) }.swipeActions { Button("Remove from class", role: .destructive) { removing = student } } }
                if vm.items.isEmpty && !vm.isLoading { Text("No students currently enrolled").foregroundStyle(.secondary) }
                if vm.hasMore { Button("Load more") { Task { await vm.load("classrooms/\(classroom.id)/students", reset: false) } } }
            }
            if let error = vm.error { ErrorView(message: error) }
            if vm.isLoading { ProgressView() }
            if classroom.active { Button("Archive classroom", role: .destructive) { archive = true } } else { Button("Restore classroom") { Task { await vm.perform { let _: Classroom = try await vm.service.save("classrooms/\(classroom.id)/restore", method: .patch, body: [:]); dismiss() } } } }
        }.navigationTitle(classroom.name)
            .toolbar { Button("Edit") { editing = true } }
            .sheet(isPresented: $editing) { NavigationStack { AddClassroomView(classroom: classroom) } }
            .sheet(isPresented: $assigning) { NavigationStack { MembershipView(classroom: classroom) } }
            .task { await vm.load("classrooms/\(classroom.id)/students") }
            .onReceive(NotificationCenter.default.publisher(for: .recordsChanged)) { _ in Task { await vm.load("classrooms/\(classroom.id)/students") } }
            .confirmationDialog("Archive this classroom? Historical records remain available.", isPresented: $archive) { Button("Archive", role: .destructive) { Task { await vm.perform { try await vm.service.delete("classrooms/\(classroom.id)"); dismiss() } } } }
            .confirmationDialog("End this student's classroom membership today? Historical records remain available.", isPresented: Binding(get: { removing != nil }, set: { if !$0 { removing = nil } })) {
                Button("Remove from classroom", role: .destructive) { if let student = removing { Task { await vm.perform { let _: EmptyResponse = try await APIClient.shared.request("classrooms/\(classroom.id)/students/\(student.id)", method: .delete, query: [URLQueryItem(name: "effectiveDate", value: DateHelper.string(Date()))]); removing = nil } } } }
            }
    }
}
struct SubjectListView: View {
    let classroom: Classroom
    @StateObject private var vm = AcademicListViewModel<Subject>()
    @State private var editing: Subject?
    @State private var adding = false
    @State private var deleting: Subject?
    var body: some View {
        List {
            ForEach(vm.items) { subject in
                Button { editing = subject } label: { LabeledContent(subject.name, value: subject.code) }
                    .swipeActions { Button("Archive", role: .destructive) { deleting = subject } }
            }
            if vm.isLoading { ProgressView() }
            if let error = vm.error { ErrorView(message: error) }
            if vm.hasMore { Button("Load more") { Task { await load(false) } } }
        }.navigationTitle("Subjects").toolbar { Button("Add") { adding = true } }
            .sheet(isPresented: $adding) { NavigationStack { AddSubjectView(classroom: classroom) } }
            .sheet(item: $editing) { subject in NavigationStack { AddSubjectView(classroom: classroom, subject: subject) } }
            .task { await load() }.onReceive(NotificationCenter.default.publisher(for: .recordsChanged)) { _ in Task { await load() } }
            .confirmationDialog("Archive subject?", isPresented: Binding(get: { deleting != nil }, set: { if !$0 { deleting = nil } })) { Button("Archive", role: .destructive) { if let subject = deleting { Task { await vm.perform { try await vm.service.delete("subjects/\(subject.id)") } } } } }
    }
    private func load(_ reset: Bool = true) async { await vm.load("subjects", query: [URLQueryItem(name: "classroomId", value: String(classroom.id))], reset: reset) }
}
struct AddSubjectView: View {
    let classroom: Classroom
    var subject: Subject? = nil
    @StateObject private var vm = AcademicViewModel()
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var code = ""
    @State private var description = ""
    var body: some View {
        Form {
            TextField("Subject name", text: $name); TextField("Subject code", text: $code); TextField("Description", text: $description, axis: .vertical)
            if let error = vm.error { ErrorView(message: error) }
            Button("Save subject") { Task { await vm.perform { let _: Subject = try await vm.service.save(subject.map { "subjects/\($0.id)" } ?? "subjects", method: subject == nil ? .post : .put, body: ["classroomId": classroom.id, "name": name, "code": code, "description": description]); dismiss() } } }.disabled(name.isEmpty || code.isEmpty || vm.isSaving)
            if vm.isSaving { ProgressView() }
        }.navigationTitle(subject == nil ? "Add subject" : "Edit subject").toolbar { Button("Cancel") { dismiss() } }
            .task { if let subject { name = subject.name; code = subject.code; description = subject.description ?? "" } }
    }
}
struct StudentChooser: View {
    @Binding var selection: Int64?
    @StateObject private var vm = AcademicListViewModel<Student>()
    @State private var search = ""
    var body: some View {
        List {
            ForEach(vm.items) { student in Button { selection = student.id } label: { HStack { StudentRowView(student: student); Spacer(); if selection == student.id { Image(systemName: "checkmark") } } } }
            if vm.hasMore { Button("Load more") { Task { await vm.load("students", query: [URLQueryItem(name: "search", value: search)], reset: false) } } }
            if vm.isLoading { ProgressView() }
            if let error = vm.error { ErrorView(message: error) }
        }.searchable(text: $search, prompt: "Name or roll number").navigationTitle("Choose student")
            .task(id: search) { do { try await Task.sleep(for: .milliseconds(250)); await vm.load("students", query: [URLQueryItem(name: "search", value: search)]) } catch {} }
    }
}
struct MembershipView: View {
    let classroom: Classroom
    @State private var studentId: Int64?
    @State private var effectiveDate = Date()
    @StateObject private var vm = AcademicViewModel()
    @Environment(\.dismiss) private var dismiss
    var body: some View {
        Form {
            NavigationLink(studentId.map { "Selected student #\($0)" } ?? "Select student") { StudentChooser(selection: $studentId) }
            DatePicker("Effective date", selection: $effectiveDate, in: ...Date(), displayedComponents: .date)
            Text("The previous membership ends on this date. Earlier attendance and participation remain in their original classroom.").font(.footnote)
            if let error = vm.error { ErrorView(message: error) }
            Button("Assign to \(classroom.name)") { Task { await vm.perform { guard let studentId else { return }; let _: EmptyResponse = try await vm.service.save("classrooms/\(classroom.id)/students", method: .post, body: ["studentId": studentId, "effectiveDate": DateHelper.string(effectiveDate)]); dismiss() } } }.disabled(studentId == nil || vm.isSaving)
        }.navigationTitle("Classroom membership")
    }
}
