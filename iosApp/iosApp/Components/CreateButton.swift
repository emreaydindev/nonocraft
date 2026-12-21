import SwiftUI

/// "Create" in the navigation bar of Explore and Library: icon and word on the accent colour, so the
/// Design Studio is as easy to find as Android's floating button.
struct CreateButton: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Label(L10n.string("common_create"), systemImage: "paintbrush.pointed.fill")
                .labelStyle(.titleAndIcon)
                .font(.subheadline.weight(.bold))
                .foregroundStyle(Color.onAccent)
        }
        .buttonStyle(.appGlassProminent)
        .tint(.purpleAccent)
        .accessibilityHint(L10n.string("crafting_title"))
    }
}
