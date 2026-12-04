import Foundation
enum Validators {
 static func email(_ value: String) -> Bool { value.range(of: #"^[^\s@]+@[^\s@]+\.[^\s@]+$"#, options: .regularExpression) != nil && value.count <= 254 }
 static let passwordHint = "Use at least 8 characters with uppercase, lowercase, a number and punctuation (up to 72 UTF-8 bytes)."
 static func passwordChecks(_ value: String) -> [(label: String, met: Bool)] {
     let bytes = value.utf8
     return [
         ("At least 8 characters", value.unicodeScalars.count >= 8),
         ("Uppercase letter", bytes.contains { (65...90).contains($0) }),
         ("Lowercase letter", bytes.contains { (97...122).contains($0) }),
         ("Number", bytes.contains { (48...57).contains($0) }),
         ("Special character", bytes.contains { (33...47).contains($0) || (58...64).contains($0) || (91...96).contains($0) || (123...126).contains($0) }),
         ("Within 72 UTF-8 bytes", !value.isEmpty && bytes.count <= 72)
     ]
 }
 static func password(_ value: String) -> Bool { passwordChecks(value).allSatisfy(\.met) }
}
