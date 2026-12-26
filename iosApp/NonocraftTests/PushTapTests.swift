import XCTest
@testable import Nonocraft

@MainActor
final class PushTapTests: XCTestCase {
    func testATapThatStartedTheAppWaitsForTheScreen() {
        let push = ApplePushMessaging()
        push.open(link: "nonocraft://daily")
        var opened: [String?] = []
        push.onOpened = { opened.append($0) }
        XCTAssertEqual(opened, ["nonocraft://daily"])
        // Setting it again must not open the old link twice.
        push.onOpened = { opened.append($0) }
        push.open(link: nil)
        XCTAssertEqual(opened, ["nonocraft://daily", nil])
    }
}
