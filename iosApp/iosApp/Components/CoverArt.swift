import Shared
import SwiftUI

/// A cover pattern (`coverPattern` in shared) filling its box edge to edge.
struct CoverArt: View {
    /// ARGB per cell; nil stays empty.
    let cells: [[Int64?]]
    var opacity: Double = 1
    var empty: Color = .surfaceVariantDark

    var body: some View {
        let used = Array(Set(cells.flatMap { $0.compactMap { $0 } }))
        let inks = Dictionary(uniqueKeysWithValues: zip(used, [Color].pictureInks(used.map { KotlinLong(value: $0) })))
        return Canvas { context, size in
            guard let cols = cells.first?.count, cols > 0 else { return }
            let w = size.width / CGFloat(cols), h = size.height / CGFloat(cells.count)
            let gap = min(w, h) * 0.08, radius = min(w, h) * 0.14
            for (r, row) in cells.enumerated() {
                for (c, argb) in row.enumerated() {
                    let rect = CGRect(x: CGFloat(c) * w + gap / 2, y: CGFloat(r) * h + gap / 2, width: w - gap, height: h - gap)
                    let color = argb.flatMap { inks[$0]?.opacity(opacity) } ?? empty
                    context.fill(Path(roundedRect: rect, cornerRadius: radius), with: .color(color))
                }
            }
        }
        .accessibilityHidden(true)
    }
}

extension PostItem {
    /// What a hidden puzzle shows instead of its picture.
    func coverCells(rows: Int32, cols: Int32) -> [[Int64?]] { Self.cells(cover(rows: rows, cols: cols)) }

    fileprivate static func cells(_ cover: [[Any]]) -> [[Int64?]] {
        cover.map { row in row.map { ($0 as? NSNumber)?.int64Value } }
    }
}

extension Playlist {
    func coverCells(rows: Int32, cols: Int32) -> [[Int64?]] { PostItem.cells(cover(rows: rows, cols: cols)) }
}
