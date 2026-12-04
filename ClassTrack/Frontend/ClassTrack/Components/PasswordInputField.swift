import SwiftUI

struct PasswordInputField: View {
    let title: String
    @Binding var text: String
    var contentType: UITextContentType = .newPassword
    var validation: String?
    var identifier: String = "password"
    @State private var visible = false
    @FocusState private var focused: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Group {
                    if visible {
                        TextField(title, text: $text)
                    } else {
                        SecureField(title, text: $text)
                    }
                }
                .textContentType(contentType)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .privacySensitive()
                .focused($focused)
                .submitLabel(.done)
                .onSubmit { focused = false }
                .textFieldStyle(.roundedBorder)
                .accessibilityLabel(title)
                .accessibilityIdentifier(identifier)

                Button {
                    let wasEditing = focused
                    visible.toggle()
                    if wasEditing { Task { @MainActor in focused = true } }
                } label: {
                    Image(systemName: visible ? "eye.slash" : "eye")
                        .frame(minWidth: 44, minHeight: 44)
                }
                .buttonStyle(.borderless)
                .accessibilityLabel("\(visible ? "Hide" : "Show") \(title.lowercased())")
                .accessibilityIdentifier(identifier + ".visibility")
            }
            if let validation {
                Text(validation).font(.footnote).foregroundStyle(.red)
            }
        }
    }
}
