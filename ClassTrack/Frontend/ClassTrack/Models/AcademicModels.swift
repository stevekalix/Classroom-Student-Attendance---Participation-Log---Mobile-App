import Foundation

struct Classroom: Codable, Identifiable, Hashable {
    let id: Int64
    var name: String
    var department, section, academicYear, semester, description: String?
    var active: Bool
}
struct Subject: Codable, Identifiable, Hashable {
    let id, classroomId: Int64
    var name, code: String
    var description: String?
    var active: Bool
}
struct AttendanceSession: Codable, Identifiable {
    let id, classroomId, subjectId: Int64
    let sessionDate, period: String
}
struct AcademicRecord: Codable, Identifiable {
    let id: Int64
    var studentId: Int64?
    var studentName: String?
    var classroomId, subjectId, sessionId: Int64?
    var title, category, description, activityDate, feedback: String?
    var marksObtained, maximumMarks: Double?
    var feedbackDate: String?
    var rating: Int?
    var startDate, endDate, leaveType, reason, status, remarks, requestedDate, decisionDate: String?
    var attendanceDate, rollId, updatedAt: String?
    var displayTitle: String { title ?? reason ?? attendanceDate ?? "Record" }
    var displayDate: String { activityDate ?? feedbackDate ?? startDate ?? attendanceDate ?? "" }
}
struct Attachment: Decodable, Identifiable {
    let id: Int64
    let originalName, mimeType: String
    let fileSize: Int64
    let uploadedDate: String
}
struct ScoreGroup: Decodable, Identifiable {
    let groupKey: String?
    let groupName: String?
    var label: String { groupName ?? id }
    let attendancePercentage, participationPercentage: Double?
    var id: String { groupKey ?? "Legacy / unassigned" }
    var value: Double { attendancePercentage ?? participationPercentage ?? 0 }
    enum CodingKeys: String, CodingKey { case groupKey, groupName, attendancePercentage, participationPercentage }
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        if let value = try? c.decode(String.self, forKey: .groupKey) { groupKey = value }
        else if let value = try? c.decode(Int64.self, forKey: .groupKey) { groupKey = String(value) }
        else { groupKey = nil }
        groupName = try c.decodeIfPresent(String.self, forKey: .groupName)
        attendancePercentage = try c.decodeIfPresent(Double.self, forKey: .attendancePercentage)
        participationPercentage = try c.decodeIfPresent(Double.self, forKey: .participationPercentage)
    }
}
struct AttendanceScore: Decodable {
    let totalEligibleSessions, totalMarkedSessions, present, absent, late, approvedLeave, unmarked: Int
    let attendancePercentage, attendanceScore, maximumScore: Double
    let status, leavePolicy: String
    let lowAttendance: Bool
    let subjectWise, trends, daily: [ScoreGroup]?
}
struct ParticipationScore: Decodable {
    let totalActivities, scoredActivities: Int
    let marksObtained, maximumMarks, participationPercentage: Double
    let status: String
    let categoryWise, subjectWise, trends: [ScoreGroup]?
}
struct StudentPerformance: Decodable {
    let student: Student?
    let attendance: AttendanceScore
    let participation: ParticipationScore
    let overallScore: Double?
    let status: String
    let attendanceWeight, participationWeight: Double
}
struct AcademicDashboard: Decodable {
    let attendance: AttendanceScore
    let participation: ParticipationScore
    let today: AttendanceScore
    let totalActiveStudents, totalClassrooms, totalSubjects, pendingLeaveRequests: Int
    let recentActivities, recentFeedback: PageResponse<AcademicRecord>
    let classroomComparison: [ScoreGroup]
    let topStudents, lowAttendance, lowParticipation: [RankedStudent]
}
struct RankedStudent: Decodable, Identifiable {
    let id: Int64
    let fullName, rollId, status: String
    let overallScore: Double?
    let participation: RankedParticipation?
}
struct RankedParticipation: Decodable { let participationPercentage: Double }
struct TeacherPreferences: Codable {
    var minimumAttendance = 75.0
    var attendanceWeight = 60.0
    var participationWeight = 40.0
    var maximumScore = 10.0
    var leavePolicy = "EXCLUDE"
    var semesterStart, semesterEnd: String?
}
struct AcademicFilter: Equatable {
    var startDate = Calendar.current.date(from: Calendar.current.dateComponents([.year, .month], from: Date())) ?? Date()
    var endDate = Date()
    var classroomId: Int64?
    var subjectId: Int64?
    var studentId: Int64?
    var category = "", status = "", department = "", semester = ""
    var isValid: Bool { Calendar.current.startOfDay(for: startDate) <= Calendar.current.startOfDay(for: endDate) }
    var query: [URLQueryItem] {
        var items = [URLQueryItem(name: "startDate", value: DateHelper.string(startDate)), URLQueryItem(name: "endDate", value: DateHelper.string(endDate))]
        for (key, value) in [("classroomId", classroomId), ("subjectId", subjectId), ("studentId", studentId)] {
            if let value { items.append(URLQueryItem(name: key, value: String(value))) }
        }
        for (key, value) in [("category", category), ("status", status), ("department", department), ("semester", semester)] where !value.isEmpty { items.append(URLQueryItem(name: key, value: value)) }
        return items
    }
}
enum AcademicCategories {
    static let participation = ["CLASSROOM_DISCUSSION", "ASSIGNMENT", "QUIZ", "PRESENTATION", "SEMINAR", "GROUP_DISCUSSION", "PRACTICAL_ACTIVITY", "PROJECT", "HOMEWORK", "ACHIEVEMENT", "BEHAVIOUR", "SPORTS", "OTHER"]
    static let feedback = ["ACADEMIC_PERFORMANCE", "CLASSROOM_PARTICIPATION", "BEHAVIOUR", "DISCIPLINE", "ATTENDANCE", "COMMUNICATION", "IMPROVEMENT_SUGGESTIONS", "ACHIEVEMENT", "GENERAL_FEEDBACK"]
    static let leave = ["MEDICAL", "PERSONAL", "EMERGENCY", "ON_DUTY", "OTHER"]
    static func label(_ value: String) -> String { value.replacingOccurrences(of: "_", with: " ").capitalized }
}
