// Writes the alternate app icons for both platforms.
// Run from nonocraft_mobile/: `swift icons/generate_icons.swift`
// From the design (`icons/source/`, copied from the backup `nonogram_old_design/theme`):
//   Classic (the neon cube icon), Clue Grid and Paper (prototype 1), Prototype (the first purple cube, prototype 2).
// The logo inside the app is always the neon cube, coloured by the theme (`ThemePalettes.logoMatrix`), not by the icon.
// Asked for by the user: Synthwave (sunset + grid, drawn here) and Gold Neon (the cube recoloured gold with a bloom).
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

// Gold Neon: cyan → gold, darks stay dark, then a bloom for the neon glow.
let goldBase = recolor(classic, matrix: [0.3, 0.55, 0.5, 0.12, 0.36, 0.36, 0.2, 0.05, 0.04], bias: [0.0, -0.01, -0.02])
let gold: CGImage = {
    let bloom = CIFilter(name: "CIBloom")!
    bloom.setValue(CIImage(cgImage: goldBase), forKey: kCIInputImageKey)
    bloom.setValue(14, forKey: kCIInputRadiusKey)
    bloom.setValue(0.35, forKey: kCIInputIntensityKey)
    return ciContext.createCGImage(bloom.outputImage!, from: classic.extent)!
}()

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

// MARK: Clue-grid logo
func load(_ name: String) -> CGImage {
    let src = CGImageSourceCreateWithURL(URL(fileURLWithPath: root + "/icons/source/" + name) as CFURL, nil)!
    return CGImageSourceCreateImageAtIndex(src, 0, nil)!
}
let clueGrid = load("clue-grid-dark.png")
let paper = load("clue-grid-light.png")
/// Drawn from its SVG (the neon cube's size and crosses).
func drawPrototype(_ source: String) -> CGImage {
    let svg = NSImage(data: Data(source.utf8))!
    return canvas(1024) { c in
        c.saveGState(); c.translateBy(x: 0, y: S); c.scaleBy(x: 1, y: -1)
        NSGraphicsContext.current = NSGraphicsContext(cgContext: c, flipped: false)
        svg.draw(in: CGRect(x: 0, y: 0, width: S, height: S))
        c.restoreGState()
    }
}
let prototypeSource = try! String(contentsOfFile: root + "/icons/source/prototype.svg", encoding: .utf8)
let prototype = drawPrototype(prototypeSource)
/// The logo inside the app on light themes: the same cube with no background, as large as the neon logo in its image.
let lightLogo = drawPrototype(prototypeSource
    .replacingOccurrences(of: ##"<rect width="100" height="100" fill="#FFFFFF" />"##, with: "")
    .replacingOccurrences(of: "scale(1.26)", with: "scale(1.426)"))

/// The logo shrunk onto its own background colour (sampled near the top-left corner), so the brackets
/// stay inside Android's adaptive-icon safe zone.
func padded(_ image: CGImage, scale: CGFloat) -> CGImage {
    // The corner patch stretched over the canvas: the same colour pipeline as the logo itself.
    let corner = image.cropping(to: CGRect(x: image.width / 50, y: image.width / 50, width: image.width / 50, height: image.width / 50))!
    return canvas(1024) { c in
        c.draw(corner, in: CGRect(x: 0, y: 0, width: S, height: S))
        let side = S * scale, o = (S - side) / 2
        c.saveGState(); c.translateBy(x: 0, y: S); c.scaleBy(x: 1, y: -1)
        c.interpolationQuality = .high
        c.draw(image, in: CGRect(x: o, y: o, width: side, height: side))
        c.restoreGState()
    }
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
let icons: [(id: String, ios: String?, image: CGImage, android: CGImage)] = [
    ("classic", nil, classicImage, classicImage),
    ("clue_grid", "AppIcon-ClueGrid", clueGrid, padded(clueGrid, scale: 0.8)),
    ("paper", "AppIcon-Paper", paper, padded(paper, scale: 0.8)),
    ("prototype", "AppIcon-Prototype", prototype, padded(prototype, scale: 0.63)),
    ("synthwave", "AppIcon-Synthwave", synthwave, synthwave),
    // Same cube size as the classic adaptive icon (0.5 of the layer), so launchers don't crop it.
    ("gold_neon", "AppIcon-GoldNeon", gold, padded(gold, scale: 0.65)),
]
for icon in icons {
    if let set = icon.ios { write(icon.image, size: 1024, to: iosIconSet(set)) }
    iosPreview(icon.id, icon.image)
    write(icon.image, size: 240, to: "\(res)/drawable-nodpi/icon_preview_\(icon.id).png", roundCorners: true)
    guard icon.id != "classic" else { continue }
    // Adaptive icon: the full artwork as the background layer (launchers crop the outer sixth),
    // plus a 192 px rounded legacy icon for Android 7.
    write(icon.android, size: 432, to: "\(res)/drawable-nodpi/ic_launcher_\(icon.id)_art.png")
    write(icon.android, size: 192, to: "\(res)/mipmap-nodpi/ic_launcher_\(icon.id).png", roundCorners: true)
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
write(lightLogo, size: 512, to: "\(res)/drawable-nodpi/ic_light_cube_logo.png")
write(lightLogo, size: 512, to: "iosApp/Resources/Assets.xcassets/LogoLight.imageset/logo.png")
print("done")
