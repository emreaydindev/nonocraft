import Shared
import SwiftUI

/// Keeps this page's puzzles for offline play (D§6); `doneText` once they are all here.
struct OfflineSaveButton: View {
    let state: OfflineSaveState
    let text: String
    let doneText: String
    let onSave: () -> Void
    @Environment(\.openPremium) private var openPremium

    var body: some View {
        if state.isVisible, Shop.isOpen || !state.isLocked {
            Button { if state.isLocked { openPremium() } else { onSave() } } label: {
                HStack(spacing: 8) {
                    if state.isSaving {
                        ProgressView().controlSize(.small).tint(.neonCyan)
                    } else {
                        Image(systemName: state.isDone ? "checkmark.circle" : "arrow.down.circle").foregroundStyle(Color.neonCyan)
                    }
                    Text(state.isSaving ? L10n.string("offline_saving") : state.isDone ? doneText : text)
                        .font(.app(14, .semibold))
                        .foregroundStyle(state.isDone ? Color.textSecondary : Color.textPrimary)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 8)
                .frame(minHeight: 44)
                .background(Color.surfaceDark, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(state.isDone ? Color.borderDark : Color.neonCyan.opacity(0.5), lineWidth: 1))
            }
            .buttonStyle(.plain)
            .allowsHitTesting(!state.isDone && !state.isSaving)
        }
    }
}
