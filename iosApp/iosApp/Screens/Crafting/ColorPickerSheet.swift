import SwiftUI
import UIKit

/// The system colour picker with one button that adds the colour to the drawing's palette.
struct ColorPickerSheet: View {
    let onPick: (String) -> Void
    @State private var color: UIColor
    @Environment(\.dismiss) private var dismiss

    init(initial: Int64, onPick: @escaping (String) -> Void) {
        self.onPick = onPick
        _color = State(initialValue: UIColor(Color(argb: initial)))
    }

    var body: some View {
        SystemColorPicker(color: $color, onClose: { dismiss() })
            .ignoresSafeArea(edges: .bottom)
            .safeAreaInset(edge: .bottom) {
                Button { onPick(color.hexString) } label: {
                    HStack(spacing: 10) {
                        Circle().fill(Color(color)).frame(width: 22, height: 22).overlay(Circle().stroke(.white, lineWidth: 1.5))
                        Text(L10n.string("crafting_add_color_confirm")).font(.app(16, .bold)).foregroundStyle(Color.onNeon)
                    }
                    .frame(maxWidth: .infinity, minHeight: 32)
                }
                .buttonStyle(.appGlassProminent)
                .tint(.neonCyan)
                .padding(.horizontal, 20)
                .padding(.vertical, 10)
                .background(.bar)
            }
            .presentationDetents([.large])
    }
}

private struct SystemColorPicker: UIViewControllerRepresentable {
    @Binding var color: UIColor
    let onClose: () -> Void

    func makeUIViewController(context: Context) -> UIColorPickerViewController {
        let picker = UIColorPickerViewController()
        picker.supportsAlpha = false
        picker.selectedColor = color
        picker.title = L10n.string("crafting_add_color")
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ picker: UIColorPickerViewController, context: Context) { context.coordinator.parent = self }

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    final class Coordinator: NSObject, UIColorPickerViewControllerDelegate {
        var parent: SystemColorPicker
        init(_ parent: SystemColorPicker) { self.parent = parent }

        func colorPickerViewController(_ viewController: UIColorPickerViewController, didSelect color: UIColor, continuously: Bool) {
            parent.color = color
        }

        func colorPickerViewControllerDidFinish(_ viewController: UIColorPickerViewController) { parent.onClose() }
    }
}

private extension UIColor {
    /// `#RRGGBB`, clamped to sRGB (the picker can hand out wide-gamut colours).
    var hexString: String {
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        getRed(&r, green: &g, blue: &b, alpha: &a)
        func byte(_ v: CGFloat) -> Int { Int((min(max(v, 0), 1) * 255).rounded()) }
        return String(format: "#%02X%02X%02X", byte(r), byte(g), byte(b))
    }
}
