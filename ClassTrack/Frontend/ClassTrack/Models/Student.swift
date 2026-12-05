import Foundation
struct Student: Codable, Identifiable, Equatable {
 let id: Int64
 let fullName, rollId, className, subjectGroup, enrollmentDate: String
 let academicNotes: String?
 let isActive: Bool
 let attendanceStatus: AttendanceStatus
 var classroomId: Int64? = nil
 var email: String? = nil
 var phone: String? = nil
 var department: String? = nil
 var section: String? = nil
 var academicYear: String? = nil
 var createdAt: String? = nil
 var updatedAt: String? = nil
 var initials: String { fullName.split(separator: " ").prefix(2).compactMap(\.first).map(String.init).joined().uppercased() }
}
struct PageResponse<T: Decodable>: Decodable { let content: [T]; let number, totalPages: Int; let totalElements: Int64 }
