import SwiftUI
import Charts

struct DateRangePickerView: View {
    @Binding var filter: AcademicFilter
    var preferences: TeacherPreferences? = nil
    var body: some View {
        Section("Date range") {
            Menu("Quick dates") {
                ForEach(["Today", "This week", "This month", "Last month", "Current semester", "Custom"], id: \.self) { preset in
                    Button(preset) { apply(preset) }.disabled(preset == "Current semester" && preferences?.semesterStart == nil)
                }
            }
            DatePicker("Start", selection: $filter.startDate, displayedComponents: .date)
            DatePicker("End", selection: $filter.endDate, displayedComponents: .date)
            if !filter.isValid { Text("Start date must be on or before end date.").foregroundStyle(.red) }
        }
    }
    private func apply(_ preset: String) {
        let calendar = Calendar.current, now = Date()
        switch preset {
        case "Today": filter.startDate = now; filter.endDate = now
        case "This week": filter.startDate = calendar.dateInterval(of: .weekOfYear, for: now)?.start ?? now; filter.endDate = now
        case "This month": filter.startDate = calendar.dateInterval(of: .month, for: now)?.start ?? now; filter.endDate = now
        case "Last month":
            let previous = calendar.date(byAdding: .month, value: -1, to: now) ?? now
            if let interval = calendar.dateInterval(of: .month, for: previous) { filter.startDate = interval.start; filter.endDate = calendar.date(byAdding: .day, value: -1, to: interval.end) ?? previous }
        case "Current semester": if let start = preferences?.semesterStart, let end = preferences?.semesterEnd { filter.startDate = DateHelper.date(start); filter.endDate = DateHelper.date(end) }
        default: break
        }
    }
}
struct ScoreIndicatorView: View {
    let title: String
    let score: Double?
    let status: String
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title).font(.headline)
            HStack(alignment: .firstTextBaseline) {
                Text(score.map { String(format: "%.2f%%", $0) } ?? "—").font(.system(.largeTitle, design: .rounded).bold())
                Spacer()
                Text(AcademicCategories.label(status)).font(.caption).foregroundStyle(.secondary)
            }
            if let score { ProgressView(value: min(max(score / 100, 0), 1)).tint(score >= 75 ? .green : .orange) }
        }.padding(.vertical, 8).accessibilityElement(children: .combine)
    }
}
struct ScoreTrendChart: View {
    let title: String
    let groups: [ScoreGroup]
    var body: some View {
        if !groups.isEmpty {
            VStack(alignment: .leading) {
                Text(title).font(.headline)
                Chart(groups) { item in
                    LineMark(x: .value("Period", item.id), y: .value("Score", item.value))
                    PointMark(x: .value("Period", item.id), y: .value("Score", item.value))
                }.chartYScale(domain: 0...100).frame(height: 180)
            }.padding(.vertical, 8)
        }
    }
}
struct AcademicScopePicker: View {
    @Binding var filter: AcademicFilter
    @State private var classrooms: [Classroom] = []
    @State private var subjects: [Subject] = []
    @State private var error: String?
    var body: some View {
        Section("Classroom and subject") {
            Picker("Classroom", selection: $filter.classroomId) { Text("All classrooms").tag(Int64?.none); ForEach(classrooms) { Text($0.name).tag(Optional($0.id)) } }
            Picker("Subject", selection: $filter.subjectId) { Text("All subjects").tag(Int64?.none); ForEach(subjects) { Text($0.name).tag(Optional($0.id)) } }
            if let error { Text(error).foregroundStyle(.red) }
        }
        .task { do { classrooms = try await AcademicService().all("classrooms") } catch { self.error = error.localizedDescription } }
        .task(id: filter.classroomId) {
            do { subjects = try await AcademicService().all("subjects", query: filter.classroomId.map { [URLQueryItem(name: "classroomId", value: String($0))] } ?? []) }
            catch { self.error = error.localizedDescription }
        }
        .onChange(of: filter.classroomId) { _, _ in filter.subjectId = nil }
    }
}
