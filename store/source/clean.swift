// clean in.png out.png : removes the emulator's status icons (a stack of Wi-Fi signs and a VPN badge), keeps the clock, draws one battery and Wi-Fi
import AppKit
let a = CommandLine.arguments
for i in stride(from: 1, to: a.count, by: 2) {
    let rep = NSBitmapImageRep(data: try! Data(contentsOf: URL(fileURLWithPath: a[i])))!; let w = rep.pixelsWide, h = rep.pixelsHigh
    let bg = rep.colorAt(x: 560, y: 34)!.usingColorSpace(.sRGB)!; let light = bg.brightnessComponent > 0.5
    let c = CGContext(data: nil, width: w, height: h, bitsPerComponent: 8, bytesPerRow: 0, space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
    c.draw(rep.cgImage!, in: CGRect(x: 0, y: 0, width: w, height: h)); c.setFillColor(bg.cgColor); c.fill(CGRect(x: 0, y: h - 104, width: w, height: 104))
    NSGraphicsContext.current = NSGraphicsContext(cgContext: c, flipped: false)
    let dim = a[i].contains("win") || a[i].contains("random"); let fg = (light ? NSColor.black : NSColor.white).withAlphaComponent(dim ? 0.45 : 0.95)
    ("10:00" as NSString).draw(at: NSPoint(x: 72, y: h - 84), withAttributes: [.font: NSFont.systemFont(ofSize: 38, weight: .medium), .foregroundColor: fg])
    fg.setFill(); fg.setStroke(); NSBezierPath(roundedRect: NSRect(x: w - 140, y: h - 76, width: 58, height: 30), xRadius: 9, yRadius: 9).fill(); NSBezierPath(roundedRect: NSRect(x: w - 79, y: h - 67, width: 6, height: 12), xRadius: 3, yRadius: 3).fill()
    let wf = NSBezierPath(); wf.move(to: NSPoint(x: w - 178, y: h - 79)); wf.appendArc(withCenter: NSPoint(x: w - 178, y: h - 79), radius: 38, startAngle: 50, endAngle: 130); wf.close(); wf.fill()
    try! NSBitmapImageRep(cgImage: c.makeImage()!).representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: a[i + 1]))
}
