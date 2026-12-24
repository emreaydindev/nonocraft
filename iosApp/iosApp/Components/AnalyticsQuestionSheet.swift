import Shared
import SwiftUI

/// Asks once whether usage statistics may be sent (D§18). Both answers look the same on purpose: consent
/// only counts when saying no is as easy as saying yes. Without an answer nothing is sent.
struct AnalyticsQuestionSheet: View {
    let onAnswer: (Bool) -> Void
    @Environment(\.openURL) private var openURL
    @State private var height: CGFloat = 340

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text(L10n.string("analytics_question_title"))
                    .font(.app(20, .bold))
                    .foregroundStyle(Color.textPrimary)
                    .accessibilityAddTraits(.isHeader)
                Text(L10n.string("analytics_question_body"))
                    .font(.subheadline)
                    .foregroundStyle(Color.textSecondary)
                Button(L10n.string("common_privacy_policy")) {
                    if let url = URL(string: Constants.shared.PRIVACY_POLICY_URL) { openURL(url) }
                }
                .font(.subheadline)
                .foregroundStyle(Color.neonCyan)
                .frame(minHeight: 44)
                HStack(spacing: 12) {
                    answer("analytics_question_no", isAllowed: false)
                    answer("analytics_question_yes", isAllowed: true)
                }
            }
            .fixedSize(horizontal: false, vertical: true)
            .padding(24)
            .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { height = $0 }
        }
        .scrollBounceBehavior(.basedOnSize)
        .presentationDetents([.height(height), .large])
        .presentationDragIndicator(.hidden)
        .presentationBackground(Color.surfaceDark)
        .interactiveDismissDisabled()
    }

    private func answer(_ key: String, isAllowed: Bool) -> some View {
        Button { onAnswer(isAllowed) } label: {
            Text(L10n.string(key))
                .font(.app(15, .semibold))
                .foregroundStyle(Color.textPrimary)
                .frame(maxWidth: .infinity, minHeight: 48)
                .background(Color.surfaceVariantDark, in: RoundedRectangle(cornerRadius: 14))
        }
        .buttonStyle(.plain)
    }
}
