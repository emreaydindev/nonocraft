// clean_tablet in.png out.png ... : like clean.swift, for the tablet screens (1200x1920 and 2560x1600 at 320 dpi, about 80 px status bar)
import AppKit
let a = CommandLine.arguments
for i in stride(from: 1, to: a.count, by: 2) {
    let rep = NSBitmapImageRep(data: try! Data(contentsOf: URL(fileURLWithPath: a[i])))!; let w = rep.pixelsWide, h = rep.pixelsHigh
    let bg = rep.colorAt(x: w / 2 + 30, y: 100)!.usingColorSpace(.sRGB)!; let light = bg.brightnessComponent > 0.5
    let c = CGContext(data: nil, width: w, height: h, bitsPerComponent: 8, bytesPerRow: 0, space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
    c.draw(rep.cgImage!, in: CGRect(x: 0, y: 0, width: w, height: h)); c.setFillColor(bg.cgColor); c.fill(CGRect(x: 0, y: h - 110, width: w, height: 110))
    NSGraphicsContext.current = NSGraphicsContext(cgContext: c, flipped: false)
    let dim = a[i].contains("win") || a[i].contains("random"); let fg = (light ? NSColor.black : NSColor.white).withAlphaComponent(dim ? 0.45 : 0.95)
    ("10:00" as NSString).draw(at: NSPoint(x: 34, y: h - 68), withAttributes: [.font: NSFont.systemFont(ofSize: 25, weight: .medium), .foregroundColor: fg])
    fg.setFill(); NSBezierPath(roundedRect: NSRect(x: w - 78, y: h - 63, width: 38, height: 20), xRadius: 6, yRadius: 6).fill(); NSBezierPath(roundedRect: NSRect(x: w - 38, y: h - 57, width: 4, height: 8), xRadius: 2, yRadius: 2).fill()
    let wf = NSBezierPath(); wf.move(to: NSPoint(x: w - 104, y: h - 65)); wf.appendArc(withCenter: NSPoint(x: w - 104, y: h - 65), radius: 25, startAngle: 50, endAngle: 130); wf.close(); wf.fill()
    try! NSBitmapImageRep(cgImage: c.makeImage()!).representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: a[i + 1]))
}
