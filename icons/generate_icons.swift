// Draws the alternate app icons (S23) and writes them for both platforms.
// Run from nonocraft_mobile/: `swift icons/generate_icons.swift`
// Classic is the existing icon; Night and Neon Cube recolour it; 8-Bit, Synthwave and Gold Crown are drawn here.
import AppKit
import CoreImage

let root = FileManager.default.currentDirectoryPath
let classicURL = URL(fileURLWithPath: root + "/iosApp/Resources/Assets.xcassets/AppIcon.appiconset/icon-1024.png")
let S: CGFloat = 1024

func rgb(_ hex: UInt32, _ a: CGFloat = 1) -> CGColor {
    CGColor(red: CGFloat((hex >> 16) & 0xFF) / 255, green: CGFloat((hex >> 8) & 0xFF) / 255, blue: CGFloat(hex & 0xFF) / 255, alpha: a)
}

func canvas(_ size: Int, _ draw: (CGContext) -> Void) -> CGImage {
    let ctx = CGContext(data: nil, width: size, height: size, bitsPerComponent: 8, bytesPerRow: 0,
                        space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
    // Draw in a 1024 space with the origin at the top left.
    ctx.translateBy(x: 0, y: CGFloat(size)); ctx.scaleBy(x: CGFloat(size) / S, y: -CGFloat(size) / S)
    draw(ctx)
    return ctx.makeImage()!
}

func gradient(_ colors: [UInt32]) -> CGGradient {
    CGGradient(colorsSpace: CGColorSpace(name: CGColorSpace.sRGB), colors: colors.map { rgb($0) } as CFArray, locations: nil)!
}

// MARK: Recoloured cubes
let ciContext = CIContext()
let classic = CIImage(contentsOf: classicURL)!

func recolor(_ image: CIImage, matrix: [CGFloat], bias: [CGFloat]) -> CGImage {
    let f = CIFilter(name: "CIColorMatrix")!
    f.setValue(image, forKey: kCIInputImageKey)
    f.setValue(CIVector(x: matrix[0], y: matrix[1], z: matrix[2], w: 0), forKey: "inputRVector")
    f.setValue(CIVector(x: matrix[3], y: matrix[4], z: matrix[5], w: 0), forKey: "inputGVector")
    f.setValue(CIVector(x: matrix[6], y: matrix[7], z: matrix[8], w: 0), forKey: "inputBVector")
    f.setValue(CIVector(x: bias[0], y: bias[1], z: bias[2], w: 0), forKey: "inputBiasVector")
    return ciContext.createCGImage(f.outputImage!, from: image.extent)!
}

// Night: the cube in a soft moonlight white-blue on near black.
let night = recolor(classic, matrix: [0.15, 0.45, 0.15, 0.2, 0.55, 0.2, 0.25, 0.7, 0.3], bias: [-0.02, -0.02, 0.0])
// Neon Cube: cyan → hot magenta, background pushed to deep violet.
let neon = recolor(classic, matrix: [0.6, 0.9, 0.2, 0.05, 0.05, 0.25, 0.5, 0.75, 0.45], bias: [0.02, 0.0, 0.04])

// MARK: 8-Bit
let eightBit = canvas(1024) { c in
    c.setFillColor(rgb(0x1A1000)); c.fill(CGRect(x: 0, y: 0, width: S, height: S))
    // Keep the motif inside round launcher masks.
    c.translateBy(x: 512, y: 512); c.scaleBy(x: 0.78, y: 0.78); c.translateBy(x: -512, y: -512)
    let amber = rgb(0xFFB000), dim = rgb(0x5A3D00)
    let heart = [
        "..##...##..",
        ".####.####.",
        "###########",
        "###########",
        "###########",
        ".#########.",
        "..#######..",
        "...#####...",
        "....###....",
        ".....#.....",
    ]
    let cell: CGFloat = 60, ox: CGFloat = 1024 / 2 - 11 * cell / 2 + 40, oy: CGFloat = 300
    // Clue bars on the left and the top, like a nonogram.
    for (r, line) in heart.enumerated() {
        let filled = line.filter { $0 == "#" }.count
        c.setFillColor(dim)
        c.fill(CGRect(x: ox - 40 - CGFloat(min(filled, 6)) * 22, y: oy + CGFloat(r) * cell + 18, width: CGFloat(min(filled, 6)) * 22 - 8, height: cell - 36))
        for (col, ch) in line.enumerated() {
            let rect = CGRect(x: ox + CGFloat(col) * cell, y: oy + CGFloat(r) * cell, width: cell - 6, height: cell - 6)
            c.setFillColor(ch == "#" ? amber : rgb(0x2A1C00)); c.fill(rect)
        }
    }
    for col in 0..<11 {
        let n = heart.filter { Array($0)[col] == "#" }.count
        c.setFillColor(dim)
        c.fill(CGRect(x: ox + CGFloat(col) * cell + 18, y: oy - 40 - CGFloat(min(n, 7)) * 22, width: cell - 36, height: CGFloat(min(n, 7)) * 22 - 8))
    }
    // Scanlines.
    c.setFillColor(rgb(0x000000, 0.18))
    var y: CGFloat = 0
    while y < S { c.fill(CGRect(x: 0, y: y, width: S, height: 4)); y += 12 }
}

// MARK: Synthwave
let synthwave = canvas(1024) { c in
    c.drawLinearGradient(gradient([0x12002B, 0x3A0A5E, 0x8A1F7A]), start: .zero, end: CGPoint(x: 0, y: 620), options: [.drawsAfterEndLocation])
    // Sun with cut stripes.
    c.saveGState()
    c.addEllipse(in: CGRect(x: 262, y: 170, width: 500, height: 500)); c.clip()
    c.drawLinearGradient(gradient([0xFFE36E, 0xFF8A3D, 0xFF2E88]), start: CGPoint(x: 0, y: 170), end: CGPoint(x: 0, y: 620), options: [])
    c.setFillColor(rgb(0x3A0A5E))
    var y: CGFloat = 430, h: CGFloat = 10
    while y < 620 { c.fill(CGRect(x: 0, y: y, width: S, height: h)); y += 40; h += 6 }
    c.restoreGState()
    // Floor and perspective grid.
    c.setFillColor(rgb(0x0B0018)); c.fill(CGRect(x: 0, y: 620, width: S, height: S - 620))
    c.setStrokeColor(rgb(0x01CDFE)); c.setLineWidth(6)
    c.move(to: CGPoint(x: 0, y: 620)); c.addLine(to: CGPoint(x: S, y: 620)); c.strokePath()
    c.setStrokeColor(rgb(0xFF71CE, 0.9)); c.setLineWidth(5)
    for i in -8...8 {
        c.move(to: CGPoint(x: 512 + CGFloat(i) * 30, y: 620)); c.addLine(to: CGPoint(x: 512 + CGFloat(i) * 190, y: S)); c.strokePath()
    }
    var gy: CGFloat = 640, step: CGFloat = 16
    while gy < S { c.move(to: CGPoint(x: 0, y: gy)); c.addLine(to: CGPoint(x: S, y: gy)); c.strokePath(); gy += step; step *= 1.45 }
}

// MARK: Gold Crown
let goldCrown = canvas(1024) { c in
    c.drawRadialGradient(gradient([0x2A2110, 0x0E0B05]), startCenter: CGPoint(x: 512, y: 470), startRadius: 0,
                         endCenter: CGPoint(x: 512, y: 512), endRadius: 720, options: [.drawsAfterEndLocation])
    c.translateBy(x: 512, y: 500); c.scaleBy(x: 0.8, y: 0.8); c.translateBy(x: -512, y: -500)
    let crown = CGMutablePath()
    crown.move(to: CGPoint(x: 232, y: 700))
    crown.addLine(to: CGPoint(x: 200, y: 340))
    crown.addLine(to: CGPoint(x: 370, y: 500))
    crown.addLine(to: CGPoint(x: 512, y: 270))
    crown.addLine(to: CGPoint(x: 654, y: 500))
    crown.addLine(to: CGPoint(x: 824, y: 340))
    crown.addLine(to: CGPoint(x: 792, y: 700))
    crown.closeSubpath()
    c.saveGState()
    c.setShadow(offset: .zero, blur: 60, color: rgb(0xFFC300, 0.55))
    c.addPath(crown); c.setFillColor(rgb(0xFFC300)); c.fillPath()
    c.restoreGState()
    c.saveGState(); c.addPath(crown); c.clip()
    c.drawLinearGradient(gradient([0xFFF1A8, 0xFFD23F, 0xC88A00]), start: CGPoint(x: 0, y: 270), end: CGPoint(x: 0, y: 700), options: [])
    c.restoreGState()
    // A band of nonogram cells across the crown.
    let pattern = [true, false, true, true, false, true]
    for (i, on) in pattern.enumerated() {
        let rect = CGRect(x: 262 + CGFloat(i) * 85, y: 590, width: 70, height: 70)
        c.setFillColor(on ? rgb(0x2A1C00) : rgb(0xFFF1A8, 0.0)); c.fill(rect)
        c.setStrokeColor(rgb(0x2A1C00)); c.setLineWidth(6); c.stroke(rect.insetBy(dx: 3, dy: 3))
    }
    for (x, y) in [(200.0, 340.0), (512.0, 270.0), (824.0, 340.0)] {
        c.setFillColor(rgb(0xFFF6D0)); c.fillEllipse(in: CGRect(x: x - 34, y: y - 34, width: 68, height: 68))
    }
    c.setFillColor(rgb(0xC88A00)); c.fill(CGRect(x: 232, y: 712, width: 560, height: 44))
}

// MARK: Output
func write(_ image: CGImage, size: Int, to path: String, roundCorners: Bool = false) {
    let scaled = canvas(size) { c in
        if roundCorners {
            c.addPath(CGPath(roundedRect: CGRect(x: 0, y: 0, width: S, height: S), cornerWidth: 180, cornerHeight: 180, transform: nil)); c.clip()
        }
        c.saveGState(); c.translateBy(x: 0, y: S); c.scaleBy(x: 1, y: -1)
        c.interpolationQuality = .high
        c.draw(image, in: CGRect(x: 0, y: 0, width: S, height: S))
        c.restoreGState()
    }
    let url = URL(fileURLWithPath: root + "/" + path)
    try? FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
    let dest = CGImageDestinationCreateWithURL(url as CFURL, "public.png" as CFString, 1, nil)!
    CGImageDestinationAddImage(dest, scaled, nil)
    CGImageDestinationFinalize(dest)
}

func iosIconSet(_ name: String) -> String {
    let dir = "iosApp/Resources/Assets.xcassets/\(name).appiconset"
    try? FileManager.default.createDirectory(atPath: root + "/" + dir, withIntermediateDirectories: true)
    try! #"{"images":[{"filename":"icon-1024.png","idiom":"universal","platform":"ios","size":"1024x1024"}],"info":{"author":"xcode","version":1}}"#
        .write(toFile: root + "/" + dir + "/Contents.json", atomically: true, encoding: .utf8)
    return dir + "/icon-1024.png"
}

func iosPreview(_ id: String, _ image: CGImage) {
    let dir = "iosApp/Resources/Assets.xcassets/IconPreview-\(id).imageset"
    try? FileManager.default.createDirectory(atPath: root + "/" + dir, withIntermediateDirectories: true)
    try! #"{"images":[{"filename":"preview.png","idiom":"universal"}],"info":{"author":"xcode","version":1}}"#
        .write(toFile: root + "/" + dir + "/Contents.json", atomically: true, encoding: .utf8)
    write(image, size: 240, to: dir + "/preview.png")
}

let classicImage = ciContext.createCGImage(classic, from: classic.extent)!
let res = "androidApp/src/main/res"
let icons: [(id: String, ios: String?, image: CGImage)] = [
    ("classic", nil, classicImage),
    ("night", "AppIcon-Night", night),
    ("neon_cube", "AppIcon-NeonCube", neon),
    ("eight_bit", "AppIcon-EightBit", eightBit),
    ("synthwave", "AppIcon-Synthwave", synthwave),
    ("gold_crown", "AppIcon-GoldCrown", goldCrown),
]
for icon in icons {
    if let set = icon.ios { write(icon.image, size: 1024, to: iosIconSet(set)) }
    iosPreview(icon.id, icon.image)
    write(icon.image, size: 240, to: "\(res)/drawable-nodpi/icon_preview_\(icon.id).png", roundCorners: true)
    guard icon.id != "classic" else { continue }
    // Adaptive icon: the full artwork as the background layer (launchers crop the outer sixth),
    // plus a 192 px rounded legacy icon for Android 7.
    write(icon.image, size: 432, to: "\(res)/drawable-nodpi/ic_launcher_\(icon.id)_art.png")
    write(icon.image, size: 192, to: "\(res)/mipmap-nodpi/ic_launcher_\(icon.id).png", roundCorners: true)
    let xml = """
    <?xml version="1.0" encoding="utf-8"?>
    <!-- Generated by icons/generate_icons.swift -->
    <adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
        <background android:drawable="@drawable/ic_launcher_\(icon.id)_art"/>
        <foreground android:drawable="@android:color/transparent"/>
    </adaptive-icon>

    """
    try? FileManager.default.createDirectory(atPath: root + "/\(res)/mipmap-anydpi-v26", withIntermediateDirectories: true)
    try! xml.write(toFile: root + "/\(res)/mipmap-anydpi-v26/ic_launcher_\(icon.id).xml", atomically: true, encoding: .utf8)
}
print("done")
