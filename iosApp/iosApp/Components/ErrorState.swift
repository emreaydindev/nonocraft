import Shared
import SwiftUI

/// Something couldn't be loaded: a small nonogram picture, what happened, and the way on.
struct ErrorState: View {
    let code: ErrorCode
    var context: ErrorContext = .general
    /// Replaces the text for `code` when the screen can say it better.
    var message: String?
    /// Inside a card or a sheet: a smaller picture.
    var isCompact = false
    /// Left out by itself when trying again can't help.
    var onRetry: (() -> Void)?
    /// A better main action than trying again, e.g. Get Pro; Try again then moves below it.
    var action: (title: String, run: () -> Void)?

    @Environment(\.isOffline) private var isOffline

    private var picture: ErrorPicture { ErrorPicture.companion.of(code: code) }

    var body: some View {
        VStack(spacing: 0) {
            ErrorArt(picture: picture)
                .frame(width: isCompact ? 104 : 168, height: isCompact ? 104 : 168)
            Text(title)
                .font(.app(isCompact ? 18 : 22, .bold))
                .foregroundStyle(Color.textPrimary)
                .padding(.top, isCompact ? 14 : 24)
                .accessibilityAddTraits(.isHeader)
            Text(text)
                .font(.subheadline)
                .foregroundStyle(Color.textSecondary)
                .frame(maxWidth: 320)
                .padding(.top, 6)
            ForEach(Array(buttons.enumerated()), id: \.offset) { index, button in
                if index == 0 {
                    Button(action: button.run) {
                        Text(button.title).font(.app(16, .bold)).foregroundStyle(Color.onNeon).frame(minWidth: 140, minHeight: 32)
                    }
                    .buttonStyle(.appGlassProminent)
                    .tint(.neonCyan)
                    .padding(.top, isCompact ? 14 : 24)
                } else {
                    Button(action: button.run) {
                        Text(button.title).font(.app(15, .bold)).foregroundStyle(Color.textSecondary).frame(minHeight: 44)
                    }
                    .padding(.top, 4)
                }
            }
        }
        .multilineTextAlignment(.center)
        .fixedSize(horizontal: false, vertical: true)
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 24)
        .padding(.vertical, isCompact ? 12 : 24)
        // Back online: load again by itself instead of still saying "You're offline".
        .onChange(of: isOffline) { _, offline in
            if !offline, picture == .offline { onRetry?() }
        }
    }

    private var title: String {
        switch picture {
        case .offline: L10n.string("error_title_offline")
        case .missing: L10n.string("error_title_missing")
        case .locked: L10n.string("error_title_locked")
        default: L10n.string("error_title_server")
        }
    }

    private var text: String {
        message ?? (code == .server || code == .unknown ? L10n.string("error_body_server") : code.message(context))
    }

    private var buttons: [(title: String, run: () -> Void)] {
        var all: [(title: String, run: () -> Void)] = []
        if let action { all.append(action) }
        if let onRetry, picture.canRetry || action != nil { all.append((L10n.string("common_retry_short"), onRetry)) }
        return all
    }
}

private struct ErrorArt: View {
    let picture: ErrorPicture

    var body: some View {
        let art = picture.art.map(Array.init)
        let accent: Color = picture == .locked ? .gameGold : .dangerRed
        Canvas { context, size in
            let cell = size.width / CGFloat(max(art.count, 1))
            for (row, values) in art.enumerated() {
                for (col, value) in values.enumerated() {
                    let rect = CGRect(x: CGFloat(col) * cell, y: CGFloat(row) * cell, width: cell, height: cell).insetBy(dx: cell * 0.07, dy: cell * 0.07)
                    let color: Color = value == "1" ? .textPrimary : value == "2" ? accent : .surfaceVariantDark
                    context.fill(Path(roundedRect: rect, cornerRadius: cell * 0.14), with: .color(color))
                }
            }
        }
        .padding(12)
        .background(Color.surfaceDark, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).stroke(Color.borderDark, lineWidth: 1))
        .accessibilityHidden(true)
    }
}
