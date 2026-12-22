// vox <jobs.json> : [{out,w,h,cells:[[hex|null]],yaw,pitch,roll,depth,gap,fov,explode,glow}] → transparent PNGs of glossy blocks
import AppKit
import SceneKit
import Metal
struct Job: Decodable { let out: String; let w: Int; let h: Int; let cells: [[String?]]; let yaw: Double; let pitch: Double; let roll: Double; let depth: Double; let gap: Double; let fov: Double; let explode: Double?; let emit: Double?; let relief: Bool?; let fit: Double? }
struct RNG { var s: UInt64; mutating func n() -> Double { s = s &* 6364136223846793005 &+ 1442695040888963407; return Double((s >> 33) & 0xFFFFFF) / Double(0xFFFFFF) } }
func color(_ h: String) -> NSColor { let v = Int(h.dropFirst(), radix: 16)!; return NSColor(srgbRed: CGFloat(v >> 16) / 255, green: CGFloat((v >> 8) & 255) / 255, blue: CGFloat(v & 255) / 255, alpha: 1) }
let jobs = try! JSONDecoder().decode([Job].self, from: Data(contentsOf: URL(fileURLWithPath: CommandLine.arguments[1])))
let dev = MTLCreateSystemDefaultDevice()!
// Soft studio light: a gradient environment for reflections.
func studio() -> NSImage {
    let i = NSImage(size: NSSize(width: 512, height: 256)); i.lockFocus()
    NSGradient(colors: [NSColor(white: 0.10, alpha: 1), NSColor(white: 0.42, alpha: 1), NSColor(white: 1, alpha: 1)])!.draw(in: NSRect(x: 0, y: 0, width: 512, height: 256), angle: 90)
    NSColor.white.setFill(); NSBezierPath(roundedRect: NSRect(x: 60, y: 150, width: 110, height: 60), xRadius: 12, yRadius: 12).fill(); NSBezierPath(roundedRect: NSRect(x: 330, y: 160, width: 70, height: 60), xRadius: 12, yRadius: 12).fill()
    i.unlockFocus(); return i
}
let env = studio()
for j in jobs {
    let sc = SCNScene(); sc.background.contents = NSColor.clear; sc.lightingEnvironment.contents = env; sc.lightingEnvironment.intensity = 1.25
    let g = SCNNode(); sc.rootNode.addChildNode(g); let n = j.cells.count, m = j.cells[0].count; var rng = RNG(s: 42)
    var geo: [String: SCNGeometry] = [:]
    for (r, row) in j.cells.enumerated() { for (c, hex) in row.enumerated() { guard let hex else { continue }
        let b: SCNGeometry
        if let x = geo[hex] { b = x } else {
            let s = 1 - j.gap; let box = SCNBox(width: s, height: s, length: j.depth, chamferRadius: 0.13); box.chamferSegmentCount = 4
            let mt = SCNMaterial(); mt.lightingModel = .physicallyBased; mt.diffuse.contents = color(hex); mt.roughness.contents = 0.32; mt.metalness.contents = 0.0
            mt.clearCoat.contents = 0.22; mt.clearCoatRoughness.contents = 0.15
            if let e = j.emit { mt.emission.contents = color(hex); mt.emission.intensity = e }
            box.materials = [mt]; geo[hex] = box; b = box }
        let k = SCNNode(geometry: b); k.castsShadow = true
        var p = SCNVector3(Double(c) - Double(m - 1) / 2, Double(n - 1) / 2 - Double(r), 0)
        if j.relief == true { p.z = CGFloat((rng.n() - 0.5) * 0.25) }
        if let e = j.explode, e > 0 { // the lower rows fly in: strength grows downwards
            let t = max(0, (Double(r) / Double(n) - 0.52) / 0.48); let q = t * t * e
            if rng.n() < t * 1.25 { p.x += CGFloat((rng.n() - 0.5) * 9 * q); p.y -= CGFloat(rng.n() * 7 * q); p.z += CGFloat(rng.n() * 9 * q + q)
                k.eulerAngles = SCNVector3((rng.n() - 0.5) * 2.6 * q, (rng.n() - 0.5) * 2.6 * q, (rng.n() - 0.5) * 2.6 * q) } }
        k.position = p; g.addChildNode(k) } }
    g.eulerAngles = SCNVector3(j.pitch * .pi / 180, j.yaw * .pi / 180, j.roll * .pi / 180)
    func light(_ t: SCNLight.LightType, _ i: CGFloat, _ e: SCNVector3, _ c: NSColor, _ sh: Bool) { let l = SCNLight(); l.type = t; l.intensity = i; l.color = c; l.castsShadow = sh
        if sh { l.shadowMode = .forward; l.shadowMapSize = CGSize(width: 4096, height: 4096); l.shadowSampleCount = 32; l.shadowRadius = 9; l.shadowColor = NSColor(white: 0, alpha: 0.5); l.orthographicScale = CGFloat(n) * 1.3; l.zNear = 1; l.zFar = 200; l.shadowBias = 4 }
        let k = SCNNode(); k.light = l; k.eulerAngles = e; k.position = SCNVector3(0, 0, 60); if sh { k.position = SCNVector3(-35, 45, 60) }; sc.rootNode.addChildNode(k) }
    light(.directional, 900, SCNVector3(-0.62, -0.52, 0), .white, true); light(.directional, 260, SCNVector3(0.5, 0.9, 0), NSColor(srgbRed: 0.6, green: 0.75, blue: 1, alpha: 1), false)
    let cam = SCNCamera(); cam.fieldOfView = CGFloat(j.fov); cam.zNear = 1; cam.zFar = 500; cam.wantsHDR = false; let cn = SCNNode(); cn.camera = cam
    let half = Double(max(n, m)) / 2 * (j.fit ?? 1.3); cn.position = SCNVector3(0, 0, half / tan(j.fov * .pi / 360)); sc.rootNode.addChildNode(cn)
    let r = SCNRenderer(device: dev); r.scene = sc; r.pointOfView = cn
    let img = r.snapshot(atTime: 0, with: CGSize(width: j.w, height: j.h), antialiasingMode: .multisampling4X)
    let cg = img.cgImage(forProposedRect: nil, context: nil, hints: nil)!
    try! NSBitmapImageRep(cgImage: cg).representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: j.out)); print("ok", j.out.split(separator: "/").last!, cg.width, cg.height)
}
