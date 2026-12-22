// render <root dir> then triples: file.html out.png WxH
import AppKit
import WebKit
final class R: NSObject, WKNavigationDelegate {
    let root: URL; var jobs: [(URL, URL, Int, Int)]; var web: WKWebView!; var win: NSWindow!
    init(root: URL, jobs: [(URL, URL, Int, Int)]) { self.root = root; self.jobs = jobs }
    func next() {
        guard let j = jobs.first else { exit(0) }
        let f = NSRect(x: 0, y: 0, width: j.2, height: j.3)
        web = WKWebView(frame: f); web.navigationDelegate = self
        win = NSWindow(contentRect: f, styleMask: .borderless, backing: .buffered, defer: false)
        win.contentView = web
        web.loadFileURL(j.0, allowingReadAccessTo: root)
    }
    func webView(_ w: WKWebView, didFinish n: WKNavigation!) {
        w.callAsyncJavaScript("await document.fonts.ready; await Promise.all([...document.images].map(i=>i.decode().catch(()=>{throw new Error('image '+i.src)}))); return 1", arguments: [:], in: nil, in: .page) { r in
            if case .failure(let e) = r { print("ERR", self.jobs[0].0.lastPathComponent, e) }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { self.snap() }
        }
    }
    func snap() {
        let j = jobs.removeFirst()
        let c = WKSnapshotConfiguration(); c.rect = NSRect(x: 0, y: 0, width: j.2, height: j.3); c.afterScreenUpdates = true
        web.takeSnapshot(with: c) { img, err in
            guard let img, let cg = img.cgImage(forProposedRect: nil, context: nil, hints: nil) else { print("ERR", err as Any); exit(1) }
            let k = Double(ProcessInfo.processInfo.environment["SCALE"] ?? "1")!; let W = Int((Double(j.2) * k).rounded()), H = Int((Double(j.3) * k).rounded())
            let ctx = CGContext(data: nil, width: W, height: H, bitsPerComponent: 8, bytesPerRow: 0, space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
            ctx.interpolationQuality = .high
            ctx.draw(cg, in: CGRect(x: 0, y: 0, width: W, height: H))
            let rep = NSBitmapImageRep(cgImage: ctx.makeImage()!)
            try! rep.representation(using: .png, properties: [:])!.write(to: j.1)
            print("ok", j.1.lastPathComponent, cg.width, cg.height); self.next()
        }
    }
}
let a = CommandLine.arguments; var js: [(URL, URL, Int, Int)] = []
for i in stride(from: 2, to: a.count, by: 3) { let s = a[i + 2].split(separator: "x").map { Int($0)! }; js.append((URL(fileURLWithPath: a[i]), URL(fileURLWithPath: a[i + 1]), s[0], s[1])) }
let app = NSApplication.shared; app.setActivationPolicy(.prohibited)
let r = R(root: URL(fileURLWithPath: a[1]), jobs: js); DispatchQueue.main.async { r.next() }
DispatchQueue.main.asyncAfter(deadline: .now() + 100) { print("TIMEOUT"); exit(2) }
app.run()
