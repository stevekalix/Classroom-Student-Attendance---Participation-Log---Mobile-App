import SwiftUI

struct MoreView: View {
    var body: some View {
        List {
            NavigationLink { ParticipationListView() } label: { Label("Participation logs", systemImage: "list.clipboard") }
            NavigationLink { TeacherFeedbackView() } label: { Label("Teacher feedback", systemImage: "text.bubble") }
            NavigationLink { LeaveListView() } label: { Label("Leave management", systemImage: "calendar.badge.clock") }
            NavigationLink { ReportListView() } label: { Label("Reports", systemImage: "doc.richtext") }
            NavigationLink { AnalyticsView() } label: { Label("Analytics", systemImage: "chart.xyaxis.line") }
            NavigationLink { TeacherProfileView() } label: { Label("Profile", systemImage: "person.crop.circle") }
            NavigationLink { AcademicSettingsView() } label: { Label("Scoring preferences", systemImage: "slider.horizontal.3") }
            NavigationLink { SettingsView() } label: { Label("Settings", systemImage: "gearshape") }
        }.navigationTitle("More")
    }
}
struct AcademicSettingsView: View {
    @StateObject private var vm = AcademicViewModel()
    @State private var preferences = TeacherPreferences()
    @State private var loaded = false
    @State private var saved = false
    @State private var semester = false
    @State private var start = Date()
    @State private var end = Date()
    var body: some View {
        Form {
            Section("Attendance") {
                TextField("Minimum attendance %", value: $preferences.minimumAttendance, format: .number).keyboardType(.decimalPad)
                TextField("Maximum attendance marks", value: $preferences.maximumScore, format: .number).keyboardType(.decimalPad)
                Picker("Approved leave", selection: $preferences.leavePolicy) { Text("Exclude").tag("EXCLUDE"); Text("Count as absence").tag("ABSENCE"); Text("Attendance credit").tag("CREDIT") }
                Text("Policies affect calculations. Original attendance marks stay intact.").font(.caption).foregroundStyle(.secondary)
            }
            Section("Combined performance") {
                TextField("Attendance weight %", value: $preferences.attendanceWeight, format: .number).keyboardType(.decimalPad)
                TextField("Participation weight %", value: $preferences.participationWeight, format: .number).keyboardType(.decimalPad)
                Text("Weights must total 100%.").font(.caption)
            }
            Section("Current semester") { Toggle("Set semester dates", isOn: $semester); if semester { DatePicker("Start", selection: $start, displayedComponents: .date); DatePicker("End", selection: $end, displayedComponents: .date) } }
            if let error = vm.error { ErrorView(message: error) }
            Button("Save preferences") { Task { await vm.perform {
                preferences.semesterStart = semester ? DateHelper.string(start) : nil; preferences.semesterEnd = semester ? DateHelper.string(end) : nil
                let data = try JSONEncoder().encode(preferences)
                guard let body = try JSONSerialization.jsonObject(with: data) as? [String: Any] else { throw APIError.invalidResponse }
                preferences = try await vm.service.save("preferences", method: .put, body: body); saved = true
            } } }.disabled(!loaded || vm.isSaving)
            if vm.isLoading || vm.isSaving { ProgressView() }
        }.navigationTitle("Scoring preferences")
            .task { vm.isLoading = true; defer { vm.isLoading = false }; do { preferences = try await vm.service.get("preferences", query: []); loaded = true; if let s = preferences.semesterStart, let e = preferences.semesterEnd { semester = true; start = DateHelper.date(s); end = DateHelper.date(e) } } catch { vm.error = error.localizedDescription } }
            .alert("Preferences saved", isPresented: $saved) { Button("Done", role: .cancel) {} }
    }
}
struct TeacherProfileView: View {
    @EnvironmentObject private var auth: AuthViewModel
    @StateObject private var vm = AcademicViewModel()
    @State private var name = ""
    @State private var currentPassword = ""
    @State private var newPassword = ""
    @State private var confirmation = ""
    @State private var saved = false
    var body: some View {
        Form {
            Section("Teacher profile") {
                TextField("Full name", text: $name)
                LabeledContent("Sign-in email", value: auth.teacher?.email ?? "")
                Button("Save profile") { Task { await vm.perform { let teacher: Teacher = try await vm.service.save("auth/profile", method: .put, body: ["fullName": name, "email": auth.teacher?.email ?? ""]); auth.teacher = teacher; saved = true } } }.disabled(vm.isSaving || name.isEmpty)
            }
            Section("Change password") {
                SecureField("Current password", text: $currentPassword).textContentType(.password)
                SecureField("New password", text: $newPassword).textContentType(.newPassword)
                SecureField("Confirm new password", text: $confirmation).textContentType(.newPassword)
                Text(Validators.passwordHint).font(.caption)
                Button("Change password and sign out") { Task { guard newPassword == confirmation, Validators.password(newPassword) else { vm.error = "Enter matching passwords. \(Validators.passwordHint)"; return }; await vm.perform { let _: EmptyResponse = try await vm.service.save("auth/change-password", method: .post, body: ["currentPassword": currentPassword, "newPassword": newPassword]); currentPassword = ""; newPassword = ""; confirmation = ""; auth.logout() } } }.disabled(vm.isSaving || currentPassword.isEmpty)
            }
            if vm.isSaving { ProgressView() }; if let error = vm.error { ErrorView(message: error) }
        }.navigationTitle("Teacher profile").task { name = auth.teacher?.fullName ?? "" }.alert("Profile saved", isPresented: $saved) { Button("Done", role: .cancel) {} }
    }
}
