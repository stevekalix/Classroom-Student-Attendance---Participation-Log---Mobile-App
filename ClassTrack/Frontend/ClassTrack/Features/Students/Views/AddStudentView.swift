import SwiftUI
struct AddStudentView: View {
 @StateObject private var vm = AddStudentViewModel()
 var body: some View { StudentFormView(vm: vm, title: "Add student") }
}
struct StudentFormView: View {
 @ObservedObject var vm: AddStudentViewModel
 let title: String
 @Environment(\.dismiss) private var dismiss
 @State private var saved = false
 @State private var classrooms: [Classroom] = []
 var body: some View { Form {
 Section("Student information") { TextField("Full name", text: $vm.form.fullName); TextField("Roll ID", text: $vm.form.rollId).textInputAutocapitalization(.characters); TextField("Class name", text: $vm.form.className)
 TextField("Subject group", text: $vm.form.subjectGroup)
 DatePicker("Enrollment date", selection: Binding(get: { DateHelper.date(vm.form.enrollmentDate) }, set: { vm.form.enrollmentDate = DateHelper.string($0) }), displayedComponents: .date)
 }
 Section("Contact and classroom") {
 TextField("Email (optional)", text: $vm.form.email).keyboardType(.emailAddress).textInputAutocapitalization(.never)
 TextField("Phone (optional)", text: $vm.form.phone).keyboardType(.phonePad)
 Picker("Classroom", selection: $vm.form.classroomId) { Text("Unassigned").tag(Int64?.none); ForEach(classrooms) { Text($0.name).tag(Optional($0.id)) } }
 TextField("Department", text: $vm.form.department); TextField("Section", text: $vm.form.section); TextField("Academic year", text: $vm.form.academicYear)
 }
 Section("Academic notes") { TextEditor(text: $vm.form.academicNotes).frame(minHeight: 100).accessibilityLabel("Academic notes") }
 if let error = vm.error { ErrorView(message: error) }
 PrimaryButton(title: "Save student", loading: vm.isLoading) { Task { if await vm.save() { saved = true } } }
 }.navigationTitle(title).toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() }.disabled(vm.isLoading) } }.interactiveDismissDisabled(vm.isLoading)
 .task { do { classrooms = try await AcademicService().all("classrooms") } catch { vm.error = error.localizedDescription } }
 .onChange(of: vm.form.classroomId) { _, id in if let classroom = classrooms.first(where: { $0.id == id }) { vm.form.className = classroom.name; vm.form.department = classroom.department ?? ""; vm.form.section = classroom.section ?? ""; vm.form.academicYear = classroom.academicYear ?? "" } }
 .alert("Student saved", isPresented: $saved) { Button("Done") { dismiss() } }
 }
}
