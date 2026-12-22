import Shared
import SwiftUI
import XCTest
@testable import Nonocraft

/// The share card (D§13) renders at 1080×1350 with the image and the link as share items.
@MainActor
final class ShareCardTests: XCTestCase {
    func testCardRendersAtFullSizeWithLink() throws {
        let content = ShareContent(
            puzzleId: "ecb2a803", url: "https://nonocraft.emreaydin.dev/p/ecb2a803",
            shortUrl: "nonocraft.emreaydin.dev/p/ecb2a803", title: "Kedi", author: "neko",
            cells: [[1, 0, 2], [0, 1, 0], [2, 0, 1]].map { $0.map { KotlinInt(int: $0) } },
            colors: [0xFFFFFFFF, 0xFFE24B4A, 0xFF00FFDC].map { KotlinLong(longLong: $0) },
            officialTitle: nil, sharesImage: true
        )
        let renderer = ImageRenderer(content: ShareCardView(content: content))
        renderer.scale = 1
        let image = try XCTUnwrap(renderer.uiImage)
        XCTAssertEqual(image.size, CGSize(width: 1080, height: 1350))
        if let dir = ProcessInfo.processInfo.environment["SHARE_CARD_OUT"], let png = image.pngData() {
            try png.write(to: URL(fileURLWithPath: dir).appendingPathComponent("share-card-ios.png"))
        }

        let items = PuzzleShare.imageItems(content)
        XCTAssertTrue(items.first is UIImage)
        XCTAssertEqual(items.last as? URL, URL(string: content.url))
    }
}
