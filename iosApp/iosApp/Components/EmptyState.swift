import SwiftUI

/// An empty list: what belongs here, how it gets here and, when there is one, the button that starts it.
struct EmptyState: View {
    let icon: String
    let title: String
    var message: String?
    var tint: Color = .neonCyan
    var action: String?
    var onAction: () -> Void = {}

    var body: some View {
        VStack(spacing: 8) {
            Image(systemName: icon)
                .font(.system(size: 28, weight: .semibold))
                .foregroundStyle(tint)
                .frame(width: 64, height: 64)
                .background(tint.opacity(0.14), in: Circle())
                .accessibilityHidden(true)
            Text(title)
                .font(.app(17, .bold))
                .foregroundStyle(Color.textPrimary)
                .padding(.top, 4)
            if let message {
                Text(message).font(.subheadline).foregroundStyle(Color.textMuted)
            }
            if let action {
                Button(action: onAction) {
                    Text(action).font(.subheadline.weight(.bold)).foregroundStyle(Color.onNeon).padding(.horizontal, 8)
                }
                .buttonStyle(.appGlassProminent)
                .tint(.neonCyan)
                .padding(.top, 8)
            }
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
        .padding(24)
    }
}
