import Shared
import SwiftUI

/// How a drawing was made. Work done entirely by hand stands out; the rest is stated quietly.
struct MadeWithLabel: View {
    let made: MadeWith

    var body: some View {
        Label(L10n.string(key), systemImage: icon)
            .font(.caption.weight(made == .hand ? .bold : .medium))
            .foregroundStyle(made == .hand ? Color.neonCyan : Color.textMuted)
    }

    private var key: String {
        switch made {
        case .hand: "made_hand"
        case .handAiColors: "made_hand_ai_colors"
        case .photo: "made_photo"
        case .photoAiColors: "made_photo_ai_colors"
        case .ai: "made_ai"
        }
    }

    private var icon: String {
        switch made {
        case .hand, .handAiColors: "paintbrush.pointed.fill"
        case .photo, .photoAiColors: "camera.fill"
        case .ai: "sparkles"
        }
    }
}
