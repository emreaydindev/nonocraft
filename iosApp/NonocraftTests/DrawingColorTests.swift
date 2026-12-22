import Shared
import SwiftUI
import XCTest
@testable import Nonocraft

/// Drawings on the Light theme keep their colours (shared `ThemePalettes.pictureInks`).
@MainActor
final class DrawingColorTests: XCTestCase {
    func testPaleColoursStayPaleOnLight() throws {
        let store = ThemeStore.shared
        let before = store.theme
        store.apply(.light)
        defer { store.apply(before) }

        let hexes = ["#FFFFFF", "#FACC15", "#F97316", "#000000"].map(\.puzzleArgb)
        for inks in [[Color].pictureInks(hexes), [Color].gameInks(hexes)] {
            let shown = inks.map { UIColor($0).resolvedColor(with: UITraitCollection(userInterfaceStyle: .light)) }
            var white: CGFloat = 0, red: CGFloat = 0, green: CGFloat = 0, blue: CGFloat = 0
            XCTAssertTrue(shown[0].getWhite(&white, alpha: nil))
            XCTAssertGreaterThan(white, 0.55, "white must not turn dark")
            XCTAssertTrue(shown[1].getRed(&red, green: &green, blue: &blue, alpha: nil))
            XCTAssertGreaterThan(red, 0.6, "yellow must stay yellow")
            XCTAssertLessThan(blue, 0.3)
            XCTAssertTrue(shown[3].getWhite(&white, alpha: nil))
            XCTAssertEqual(white, 0, accuracy: 0.01)
        }

        // White alone turns into the text colour, or it would vanish on the light board.
        var lone: CGFloat = 1
        let ink = UIColor([Color].pictureInks(["#FFFFFF".puzzleArgb])[0]).resolvedColor(with: UITraitCollection(userInterfaceStyle: .light))
        ink.getRed(&lone, green: nil, blue: nil, alpha: nil)
        XCTAssertLessThan(lone, 0.2)
    }
}
