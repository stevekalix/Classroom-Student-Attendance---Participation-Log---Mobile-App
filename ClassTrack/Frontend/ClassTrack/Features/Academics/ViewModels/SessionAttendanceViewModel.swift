import Foundation
import Combine

@MainActor
final class SessionAttendanceViewModel: AcademicViewModel {
    @Published var session: AttendanceSession?
    @Published var students: [Student] = []
    @Published var marks: [Int64: AttendanceStatus] = [:]
    @Published var dirty: Set<Int64> = []
    @Published var saved = false
    func open(classroomId: Int64, subjectId: Int64, date: Date, period: String) async {
        isLoading = true; error = nil; defer { isLoading = false }
        do {
            let opened: AttendanceSession = try await service.save("attendance/sessions", method: .post, body: ["classroomId": classroomId, "subjectId": subjectId, "sessionDate": DateHelper.string(date), "period": period])
            var roster: [Student] = []; var page = 0
            while true {
                let response: PageResponse<Student> = try await service.get("attendance/sessions/\(opened.id)/students", query: [URLQueryItem(name: "page", value: String(page)), URLQueryItem(name: "size", value: "100")])
                roster += response.content; page += 1; if page >= response.totalPages { break }
            }
            session = opened; students = roster; dirty = []; saved = false
            marks = Dictionary(uniqueKeysWithValues: roster.filter { $0.attendanceStatus != .unmarked }.map { ($0.id, $0.attendanceStatus) })
        } catch { self.error = error.localizedDescription }
    }
    func set(_ status: AttendanceStatus, student: Int64) { marks[student] = status; dirty.insert(student); saved = false }
    func all(_ status: AttendanceStatus) { for student in students { set(status, student: student.id) } }
    func save() async {
        guard let session, !dirty.isEmpty else { return }
        guard dirty.count <= 500 else { error = "Save at most 500 changed marks at a time."; return }
        await perform {
            let records: [[String: Any]] = dirty.sorted().compactMap { id in marks[id].map { ["studentId": id, "status": $0.rawValue] } }
            let _: [AcademicRecord] = try await service.save("attendance/bulk", method: .post, body: ["sessionId": session.id, "records": records])
            dirty = []; saved = true
        }
    }
}
