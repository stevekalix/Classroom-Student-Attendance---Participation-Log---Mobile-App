import SwiftUI

struct OTPVerificationView: View {
    @ObservedObject var model: PasswordResetViewModel
    @ScaledMetric private var digitHeight: CGFloat = 44

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                Text(PasswordResetViewModel.sentMessage)
                Text(model.maskedEmail).font(.headline)
                Text("Enter the six-digit code within 5 minutes.").foregroundStyle(.secondary)
                CodeFields(model: model)
                    .frame(height: digitHeight)
                    .disabled(model.loading)
                PrimaryButton(title: "Verify Code", loading: model.loading) {
                    Task { await model.verify() }
                }.disabled(!model.validCode)
                TimelineView(.periodic(from: .now, by: 1)) { context in
                    let seconds = max(0, Int(ceil(model.resendAfter.timeIntervalSince(context.date))))
                    Button(seconds == 0 ? "Resend Code" : "Resend Code in \(seconds)s") {
                        Task { await model.send(resend: true) }
                    }.disabled(seconds > 0 || model.loading)
                }
            }.padding(28)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(AppColors.background)
        .navigationTitle("Verify email")
    }
}

// UIKit delivers keyboard edits and full-code AutoFill in one delegate call. Move focus
// after accepting the edit so a fast keyboard cannot write into a stale SwiftUI binding.
private struct CodeFields: UIViewRepresentable {
    let model: PasswordResetViewModel

    func makeCoordinator() -> Coordinator { Coordinator(model: model) }

    func makeUIView(context: Context) -> UIStackView {
        let stack = UIStackView()
        stack.distribution = .fillEqually
        stack.spacing = 5
        for index in model.digits.indices {
            let field = CodeDigit()
            field.tag = index
            field.delegate = context.coordinator
            field.keyboardType = .numberPad
            field.textContentType = .oneTimeCode
            field.borderStyle = .roundedRect
            field.textAlignment = .center
            field.font = .preferredFont(forTextStyle: .title3)
            field.adjustsFontForContentSizeCategory = true
            field.accessibilityLabel = "Code digit \(index + 1) of 6"
            field.onEmptyDelete = { [weak coordinator = context.coordinator] in coordinator?.deletePrevious(index) }
            stack.addArrangedSubview(field)
            context.coordinator.fields.append(field)
        }
        return stack
    }

    func updateUIView(_ stack: UIStackView, context: Context) {
        context.coordinator.refresh()
    }

    final class CodeDigit: UITextField {
        var onEmptyDelete: (() -> Void)?
        override func deleteBackward() {
            if text?.isEmpty == true { onEmptyDelete?() } else { super.deleteBackward() }
        }
    }

    @MainActor final class Coordinator: NSObject, UITextFieldDelegate {
        let model: PasswordResetViewModel
        var fields: [UITextField] = []
        init(model: PasswordResetViewModel) { self.model = model }

        func refresh() {
            for (index, field) in fields.enumerated() where field.text != model.digits[index] {
                field.text = model.digits[index]
            }
        }

        func deletePrevious(_ index: Int) {
            guard index > 0 else { return }
            _ = model.enter("", at: index - 1)
            refresh()
            fields[index - 1].becomeFirstResponder()
        }

        func textField(_ textField: UITextField, shouldChangeCharactersIn range: NSRange, replacementString text: String) -> Bool {
            let next = model.enter(text, at: textField.tag)
            refresh()
            if model.validCode { textField.resignFirstResponder() }
            else { fields[next].becomeFirstResponder() }
            return false
        }
    }
}
