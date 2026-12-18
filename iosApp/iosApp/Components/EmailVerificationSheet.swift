import Shared
import SwiftUI

/// The inline 6-digit code sheet (D§12), shown over Publish or Comment when the server answers
/// `EMAIL_NOT_VERIFIED`. It mails a code as it opens; the field takes one-time-code autofill from
/// Mail and checks the code on the sixth digit. `onVerified` lets the caller retry.
struct EmailVerificationSheet: View {
    let onVerified: () -> Void
    let onCancel: () -> Void

    @StateObject private var model = ObservedViewModel({ $0.emailVerificationViewModel() }, state: \.state)
    /// Local buffer: a Binding straight to shared state drops keys when typing fast (see SyncedTextField).
    @State private var code = ""
    @FocusState private var focused: Bool

    private var state: EmailVerificationUiState { model.state }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    Text(state.email.map { L10n.format("verify_email_body", $0) } ?? L10n.string("verify_email_body_generic"))
                        .font(.app(15))
                        .foregroundColor(.textSecondary)
                        .fixedSize(horizontal: false, vertical: true)

                    if state.codeSent {
                        TextField(L10n.string("verify_email_code_label"), text: $code)
                            .textContentType(.oneTimeCode)
                            .keyboardType(.numberPad)
                            .font(.system(size: 28, weight: .semibold, design: .monospaced))
                            .kerning(8)
                            .multilineTextAlignment(.center)
                            .padding(.vertical, 12)
                            .appGlass(in: RoundedRectangle(cornerRadius: 14))
                            .focused($focused)
                            .accessibilityLabel(L10n.string("verify_email_code_label"))
                            .onChange(of: code) { _, value in
                                model.viewModel.onCodeChange(value: value)
                            }
                            // Only follow the ViewModel when it clears the field (wrong code, new code);
                            // copying every lagging value back would drop keys typed in between.
                            .onChange(of: state.code) { _, value in
                                if value.isEmpty { code = "" }
                            }
                    } else if state.isSending {
                        ProgressView().frame(maxWidth: .infinity)
                    }

                    if let error = state.error {
                        Text(error == .invalidCode ? L10n.string("verify_email_wrong_code") : error.message())
                            .font(.app(13))
                            .foregroundColor(.dangerRed)
                            .fixedSize(horizontal: false, vertical: true)
                    }

                    if state.codeSent {
                        Button {
                            model.viewModel.resend()
                        } label: {
                            Text(state.resendInSeconds > 0
                                 ? L10n.format("verify_email_resend_in", Int(state.resendInSeconds))
                                 : L10n.string("verify_email_resend"))
                                .font(.app(14))
                        }
                        .disabled(!state.canResend)
                        .tint(.neonCyan)
                    }
                }
                .padding(24)
            }
            .navigationTitle(L10n.string("verify_email_title"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.string("common_cancel"), action: onCancel)
                }
                ToolbarItem(placement: .confirmationAction) {
                    if state.isVerifying {
                        ProgressView()
                    } else {
                        Button(L10n.string("verify_email_verify")) { model.viewModel.submit() }
                            .disabled(!state.canSubmit)
                    }
                }
            }
        }
        .presentationDetents([.medium, .large])
        .interactiveDismissDisabled(state.isVerifying)
        .tint(.neonCyan)
        .onAppear { model.viewModel.start() }
        .onChange(of: state.codeSent) { _, sent in if sent { focused = true } }
        .onChange(of: state.isVerified) { _, verified in if verified { onVerified() } }
    }
}
