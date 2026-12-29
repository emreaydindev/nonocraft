import Shared
import SwiftUI
import UIKit

/// Share sheet for a puzzle (D§13): the link alone, or a branded card of the solved art (logo,
/// "@creator on Nonocraft", short link) with the link. Same card as Android's `PuzzleShare`.
enum PuzzleShare {
    @MainActor
    static func linkItems(_ content: ShareContent) -> [Any] {
        guard let url = URL(string: content.url) else { return [] }
        return [message(content), url]
    }

    @MainActor
    static func imageItems(_ content: ShareContent) -> [Any] {
        let renderer = ImageRenderer(content: ShareCardView(content: content))
        renderer.scale = 1
        guard let image = renderer.uiImage else { return linkItems(content) }
        return [image] + linkItems(content)
    }

    private static func message(_ content: ShareContent) -> String {
        L10n.format("share_message", content.officialTitle?.unnamedText ?? content.title, "").trimmingCharacters(in: .whitespaces)
    }
}

/// The system share sheet, shown from SwiftUI's own `.sheet`.
struct ActivityView: UIViewControllerRepresentable {
    let items: [Any]
    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }
    func updateUIViewController(_ controller: UIActivityViewController, context: Context) {}
}

struct ShareItems: Identifiable {
    let id = UUID()
    let items: [Any]
}

/// 1080×1350 card: logo and wordmark, the solved art on paper, title, creator and short link.
struct ShareCardView: View {
    let content: ShareContent

    var body: some View {
        let cells = content.cells.map { $0.map(\.intValue) }
        let cols = max(Int(content.width), 1)
        let rows = max(Int(content.height), 1)
        let cell = 824.0 / CGFloat(max(cols, rows))
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 24) {
                Image("Logo").resizable().interpolation(.high).frame(width: 96, height: 96)
                Text("NONOCRAFT")
                    .font(.custom("ChakraPetch-Bold", fixedSize: 56))
                    .kerning(4.5)
                    .foregroundStyle(Color(argb: 0xFF00FFDC))
            }
            .frame(height: 96)
            .padding(.top, 70)

            ZStack {
                RoundedRectangle(cornerRadius: 36).fill(Color(argb: content.background?.int64Value ?? 0xFFF4F1EA))
                Canvas { context, _ in
                    let left = (920 - cell * CGFloat(cols)) / 2
                    let top = (920 - cell * CGFloat(rows)) / 2
                    for (y, line) in cells.enumerated() {
                        for (x, value) in line.enumerated() where value != 0 {
                            // Whole pixels, so there is never a line between cells.
                            let x0 = (left + CGFloat(x) * cell).rounded(), y0 = (top + CGFloat(y) * cell).rounded()
                            let rect = CGRect(x: x0, y: y0, width: (left + CGFloat(x + 1) * cell).rounded() - x0, height: (top + CGFloat(y + 1) * cell).rounded() - y0)
                            context.fill(Path(rect), with: .color(Color(argb: content.colorAt(value: Int32(value)))))
                        }
                    }
                }
            }
            .frame(width: 920, height: 920)
            .padding(.top, 44)

            Text(content.officialTitle?.text ?? content.title)
                .font(.custom("ChakraPetch-Bold", fixedSize: 64))
                .foregroundStyle(.white)
                .lineLimit(1)
                .padding(.top, 32)
            if let author = content.author {
                Text(L10n.format("share_by_creator", author))
                    .font(.custom("ChakraPetch-Medium", fixedSize: 40))
                    .foregroundStyle(Color(argb: 0xFF00FFDC))
                    .lineLimit(1)
            }
            Text(content.shortUrl)
                .font(.custom("ChakraPetch-Medium", fixedSize: 30))
                .foregroundStyle(Color(argb: 0xFF9A9A9A))
                .lineLimit(1)
                .truncationMode(.middle)
                .padding(.top, 6)
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 80)
        .frame(width: 1080, height: 1350, alignment: .topLeading)
        .background(Color(argb: 0xFF121212))
        .environment(\.colorScheme, .dark)
    }
}

/// "Share image" or "Share link" for a post (D§13), then the system share sheet.
struct ShareChoiceModifier: ViewModifier {
    @Binding var isPresented: Bool
    /// Off while the player may not see the picture themselves.
    var sharesImage = true
    let content: () -> ShareContent
    @State private var sharing: ShareItems?

    func body(content view: Content) -> some View {
        view
            .confirmationDialog(L10n.string("share_title"), isPresented: $isPresented, titleVisibility: .visible) {
                if sharesImage { Button(L10n.string("share_image")) { sharing = ShareItems(items: PuzzleShare.imageItems(content())) } }
                Button(L10n.string("share_link")) { sharing = ShareItems(items: PuzzleShare.linkItems(content())) }
                Button(L10n.string("common_cancel"), role: .cancel) {}
            }
            .sheet(item: $sharing) { share in
                ActivityView(items: share.items)
                    .presentationDetents([.medium, .large])
                    .ignoresSafeArea()
            }
    }
}
