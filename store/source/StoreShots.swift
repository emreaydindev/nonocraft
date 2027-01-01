import XCTest

final class StoreShots: XCTestCase {
    struct Art: Decodable { let pal: [String]; let grid: [[Int]]; let n: Int }
    let env = ProcessInfo.processInfo.environment
    var tr: Bool { env["L"] == "tr" }
    var dir: String { env["DIR"]! }
    var pre: String { env["PRE"]! }
    lazy var arts = try! JSONDecoder().decode([String: Art].self, from: Data(contentsOf: URL(fileURLWithPath: dir + "play.json")))
    let app = XCUIApplication()
    func t(_ e: String, _ k: String) -> String { tr ? k : e }
    override func setUp() {
        continueAfterFailure = false
        app.launchArguments = ["-AppleLanguages", tr ? "(tr)" : "(en)", "-AppleLocale", tr ? "tr_TR" : "en_US"]
        addUIInterruptionMonitor(withDescription: "alerts") { a in
            for l in ["Don’t Allow", "Ask App Not to Track", "İzin Verme", "Uygulamadan Takip Etmemesini İste", "Not Now", "Şimdi Değil"] where a.buttons[l].firstMatch.exists { a.buttons[l].firstMatch.tap(); return true }
            return false
        }
        app.launch()
    }
    func shot(_ n: String) {
        try! XCUIScreen.main.screenshot().pngRepresentation.write(to: URL(fileURLWithPath: dir + "\(pre)\(n)_\(tr ? "tr" : "en").png")); print("SHOT", n)
    }
    func b(_ s: String) -> XCUIElement { app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", s)).firstMatch }
    func tab(_ s: String) { let e = app.tabBars.buttons[s]; if e.waitForExistence(timeout: 6) { e.tap() } else { app.buttons[s].firstMatch.tap() }; sleep(2) }
    func noThanks(_ w: Double) {
        let n = app.buttons.matching(NSPredicate(format: "label IN %@", ["No thanks", "Hayır, teşekkürler", "Hayır"])).firstMatch
        if n.waitForExistence(timeout: w) { n.tap(); sleep(2) }
    }
    /// Google's sample ad message (test ad ids only) and the tracking question behind it.
    func clearAds(_ w: Double) {
        let web = app.webViews.buttons.firstMatch
        if web.waitForExistence(timeout: w) { web.tap(); sleep(3) }
        let spring = XCUIApplication(bundleIdentifier: "com.apple.springboard")
        for l in ["Ask App Not to Track", "Uygulamadan Takip Etmemesini İste"] where spring.buttons[l].firstMatch.exists { spring.buttons[l].firstMatch.tap(); sleep(2) }
    }
    func signIn() {
        clearAds(10)
        if app.tabBars.firstMatch.waitForExistence(timeout: 6) { return }
        let skip = app.buttons[t("Skip", "Atla")]
        if skip.waitForExistence(timeout: 8) { skip.tap() }
        let have = b(t("I already have an account", "Zaten"))
        noThanks(6)
        if have.waitForExistence(timeout: 5) { have.tap() }
        let f = app.textFields.firstMatch
        if f.waitForExistence(timeout: 5) {
            f.tap(); f.typeText("nova")
            let p = app.secureTextFields.firstMatch; p.tap(); sleep(1)
            for _ in 0..<4 where (p.value(forKey: "hasKeyboardFocus") as? Bool) != true { p.tap(); sleep(2) }
            p.typeText(env["PW"]! + "\n")
            sleep(5)
        }
        let spring = XCUIApplication(bundleIdentifier: "com.apple.springboard")
        for l in ["Not Now", "Şimdi Değil", "Don’t Allow", "İzin Verme", "Ask App Not to Track"] where spring.buttons[l].firstMatch.exists { spring.buttons[l].firstMatch.tap(); sleep(1) }
        if app.buttons[t("Not Now", "Şimdi Değil")].waitForExistence(timeout: 8) { app.buttons[t("Not Now", "Şimdi Değil")].tap(); sleep(1) }
        if skip.waitForExistence(timeout: 3) { skip.tap(); sleep(2) }
        noThanks(3)
        clearAds(2)
        for _ in 0..<6 where !(app.tabBars.firstMatch.exists || app.buttons[t("Settings", "Ayarlar")].exists) {
            if skip.waitForExistence(timeout: 5) { skip.tap(); sleep(3) }
            noThanks(1); clearAds(1)
        }
        XCTAssertTrue(app.tabBars.firstMatch.waitForExistence(timeout: 10) || app.buttons[t("Settings", "Ayarlar")].exists, app.debugDescription)
    }
    /// The board's frame in points, found by its bright border lines.
    func board() -> CGRect {
        let cg = XCUIScreen.main.screenshot().image.cgImage!, w = cg.width, h = cg.height
        var px = [UInt8](repeating: 0, count: w * h * 4)
        CGContext(data: &px, width: w, height: h, bitsPerComponent: 8, bytesPerRow: w * 4, space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!.draw(cg, in: CGRect(x: 0, y: 0, width: w, height: h))
        var top = 0, bottom = 0, x0 = 0, x1 = 0
        for y in h / 7 ..< h * 835 / 1000 {
            var run = 0, best = 0, end = 0, gap = 0
            for x in 0..<w { let k = (y * w + x) * 4; if min(px[k], px[k + 1], px[k + 2]) > 100 { run += gap + 1; gap = 0; if run > best { best = run; end = x } } else if run > 0, gap < 8 { gap += 1 } else { run = 0; gap = 0 } }
            if best > w / 3 { if top == 0 { top = y }; bottom = y; if best > x1 - x0 { x1 = end + 1; x0 = x1 - best } }
        }
        let k = app.frame.width / CGFloat(w)
        return CGRect(x: CGFloat(x0) * k, y: CGFloat(bottom - (x1 - x0)) * k, width: CGFloat(x1 - x0) * k, height: CGFloat(x1 - x0) * k)
    }
    func paint(_ k: String, rows: Int, part: Int, editor: Bool = false) {
        let a = arts[k]!, n = a.n
        var o = CGPoint.zero, s = CGSize.zero
        if editor {
            let g = app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", t("15 by 15 board", "15 x 15 tablo"))).firstMatch.frame
            s = CGSize(width: g.width / CGFloat(n), height: g.height / CGFloat(n)); o = CGPoint(x: g.minX + s.width / 2, y: g.minY + s.height / 2)
        } else {
            let f = board(); s = CGSize(width: f.width / CGFloat(n), height: f.height / CGFloat(n)); o = CGPoint(x: f.minX + s.width / 2, y: f.minY + s.height / 2)
            print("BOARD", f)
        }
        let base = app.coordinate(withNormalizedOffset: .zero)
        func at(_ r: Int, _ c: Int) -> XCUICoordinate { base.withOffset(CGVector(dx: o.x + CGFloat(c) * s.width, dy: o.y + CGFloat(r) * s.height)) }
        let ed = ["#111827", "#EF4444", "#F97316", "#FACC15", "#22C55E", "#06B6D4", "#3B82F6", "#A855F7"]
        func rgb(_ h: String) -> [Int] { let v = Int(h.dropFirst(), radix: 16)!; return [v >> 16, (v >> 8) & 255, v & 255] }
        for v in 1..<a.pal.count where a.grid.contains(where: { $0.contains(v) }) {
            let i = editor ? 1 + ed.indices.min { x, y in
                let d = { (k: Int) in zip(rgb(ed[k]), rgb(a.pal[v])).map { ($0 - $1) * ($0 - $1) }.reduce(0, +) }; return d(x) < d(y) }! : v
            app.buttons.matching(NSPredicate(format: "label BEGINSWITH[c] %@", t("colour \(i),", "renk \(i),"))).firstMatch.tap()
            for r in 0..<min(n, rows + (part > 0 ? 1 : 0)) {
                let lim = r == rows ? part : n; var c = 0
                while c < lim {
                    guard a.grid[r][c] == v else { c += 1; continue }
                    if part == 0, !editor, v == a.pal.count - 1, b(t("Play again", "Tekrar oyna")).exists { return }
                    var e = c; while e + 1 < lim, a.grid[r][e + 1] == v { e += 1 }
                    if e > c { at(r, c).press(forDuration: 0.12, thenDragTo: at(r, e), withVelocity: 900, thenHoldForDuration: 0.05) } else { at(r, c).press(forDuration: 0.12) }
                    c = e + 1
                }
            }
        }
    }
    func open(_ i: Int) {
        app.open(URL(string: "nonocraft://p/post-\(tr ? "tr" : "en")\(env["V"]!)-\(i)")!)
        let m = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", t("Colored", "Renkli"))).firstMatch
        XCTAssertTrue(m.waitForExistence(timeout: 12), app.debugDescription); m.tap()
        app.buttons["mode_play"].firstMatch.tap(); sleep(4)
        let ok = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", t("Got it", "Tamam"))).firstMatch
        if ok.waitForExistence(timeout: 5) { ok.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.88)).tap(); sleep(2) }
    }
    func testA() {
        signIn()
        shot("home")
        XCTAssertTrue(b(t("Chapter map", "Bölüm haritası")).waitForExistence(timeout: 25)); sleep(2); shot("home")
        b(t("Chapter map", "Bölüm haritası")).tap(); sleep(4); app.swipeDown(velocity: 300); sleep(2); shot("map"); app.navigationBars.buttons.firstMatch.tap(); sleep(2)
        b(t("DAILY PUZZLE", "GÜNÜN BULMACASI")).tap(); sleep(4)
        for _ in 0..<3 { b(t("Previous month", "Önceki ay")).tap(); sleep(3) }
        shot("cal"); app.navigationBars.buttons.firstMatch.tap(); sleep(2)
        b(t("Create a Random Level", "Rastgele Bölüm Oluştur")).tap(); sleep(3); shot("random")
        app.terminate(); app.launch(); sleep(5)
        tab(t("Explore", "Keşfet")); sleep(4); shot("feed")
        app.buttons[t("Create", "Oluştur")].firstMatch.tap(); sleep(3)
        app.buttons[t("Colour", "Renkli")].firstMatch.tap(); app.buttons["15×15"].firstMatch.tap(); sleep(2)
        paint("edit", rows: 15, part: 0, editor: true); sleep(1); shot("edit")
    }
    func testCal() {
        signIn()
        XCTAssertTrue(b(t("DAILY PUZZLE", "GÜNÜN BULMACASI")).waitForExistence(timeout: 25)); b(t("DAILY PUZZLE", "GÜNÜN BULMACASI")).tap(); sleep(4)
        for _ in 0..<3 { b(t("Previous month", "Önceki ay")).tap(); sleep(3) }
        shot("cal")
    }
    func testFeed() { signIn(); tab(t("Explore", "Keşfet")); sleep(5); shot("feed") }
    func testB() { signIn(); open(0); shot("game0"); paint("game", rows: 12, part: 9); sleep(1); shot("game") }
    func testC() { signIn(); open(1); shot("win0"); paint("win", rows: 15, part: 0); sleep(5); shot("win") }
}
