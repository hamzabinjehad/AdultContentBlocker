// Unlure X header, 3D pass: broken glass shards in a ring, a few green leaves and brass seeds,
// rendered with SceneKit (real reflections, depth of field, bloom). The word is added later in
// compose.py so it stays perfectly sharp.
//
// Build and run:  swiftc -O scene.swift -o scene && ./scene out.png 3000 1000 [seed]
import AppKit
import SceneKit

let args = CommandLine.arguments
let outPath = args.count > 1 ? args[1] : "scene.png"
let W = args.count > 2 ? Int(args[2])! : 3000
let H = args.count > 3 ? Int(args[3])! : 1000
var state: UInt64 = args.count > 4 ? UInt64(args[4])! : 7

func rnd() -> CGFloat {
    state = state &* 6364136223846793005 &+ 1442695040888963407
    return CGFloat(Double(state >> 11) / Double(UInt64(1) << 53))
}
func r(_ a: CGFloat, _ b: CGFloat) -> CGFloat { a + (b - a) * rnd() }

// ---------- geometry ----------
func shard(radius: CGFloat, thickness: CGFloat) -> SCNGeometry {
    let sides = Int(r(4, 8.99))
    let angles = (0..<sides).map { _ in r(0, 2 * .pi) }.sorted()
    let squash = r(0.45, 1.0)
    let pts = angles.map { a -> CGPoint in
        let rr = radius * r(0.5, 1.0)
        return CGPoint(x: cos(a) * rr, y: sin(a) * rr * squash)
    }
    var v: [SCNVector3] = [], n: [SCNVector3] = [], idx: [Int32] = [], eidx: [Int32] = []
    func add(_ p: SCNVector3, _ nn: SCNVector3) -> Int32 { v.append(p); n.append(nn); return Int32(v.count - 1) }
    let h = thickness / 2
    let top = pts.map { add(SCNVector3($0.x, $0.y, h), SCNVector3(0, 0, 1)) }
    for i in 1..<(pts.count - 1) { idx += [top[0], top[i], top[i + 1]] }
    let bot = pts.map { add(SCNVector3($0.x, $0.y, -h), SCNVector3(0, 0, -1)) }
    for i in 1..<(pts.count - 1) { idx += [bot[0], bot[i + 1], bot[i]] }
    for i in 0..<pts.count {
        let a = pts[i], b = pts[(i + 1) % pts.count]
        let dx = b.x - a.x, dy = b.y - a.y, len = max(sqrt(dx * dx + dy * dy), 0.0001)
        let nn = SCNVector3(dy / len, -dx / len, 0)
        let i0 = add(SCNVector3(a.x, a.y, h), nn), i1 = add(SCNVector3(b.x, b.y, h), nn)
        let i2 = add(SCNVector3(b.x, b.y, -h), nn), i3 = add(SCNVector3(a.x, a.y, -h), nn)
        eidx += [i0, i3, i2, i0, i2, i1]
    }
    let g = SCNGeometry(sources: [SCNGeometrySource(vertices: v), SCNGeometrySource(normals: n)],
                        elements: [SCNGeometryElement(indices: idx, primitiveType: .triangles),
                                   SCNGeometryElement(indices: eidx, primitiveType: .triangles)])
    return g
}

func leaf(size: CGFloat) -> SCNGeometry {
    let p = NSBezierPath()
    p.move(to: CGPoint(x: 0, y: -0.5))
    p.curve(to: CGPoint(x: 0, y: 0.5), controlPoint1: CGPoint(x: 0.46, y: -0.28), controlPoint2: CGPoint(x: 0.34, y: 0.3))
    p.curve(to: CGPoint(x: 0, y: -0.5), controlPoint1: CGPoint(x: -0.34, y: 0.3), controlPoint2: CGPoint(x: -0.46, y: -0.28))
    p.close()
    p.flatness = 0.002
    p.transform(using: AffineTransform(scaleByX: size, byY: size))
    let s = SCNShape(path: p, extrusionDepth: size * 0.035)
    s.chamferRadius = size * 0.012
    return s
}

// ---------- materials ----------
let STUDIO = studio()
func glass(frost: CGFloat, tint: NSColor = NSColor(white: 0.92, alpha: 1)) -> SCNMaterial {
    // Classic glass on black: the body is nearly clear and dark, what you see is the room reflected
    // in it, strongest at grazing angles (fresnel), plus a hard highlight.
    let m = SCNMaterial()
    m.lightingModel = .blinn
    m.diffuse.contents = NSColor(white: 0.10 + frost * 0.25, alpha: 1)
    m.reflective.contents = STUDIO
    m.reflective.intensity = 1.7 - frost * 0.7
    m.fresnelExponent = 0.9
    m.specular.contents = tint
    m.shininess = 60 - frost * 50
    m.transparency = r(0.45, 0.75)
    m.transparencyMode = .dualLayer
    m.isDoubleSided = true
    m.blendMode = .alpha
    return m
}
func edge(tint: NSColor) -> SCNMaterial {
    // the cut edge of glass gathers light and reads brighter than the faces
    let m = SCNMaterial()
    m.lightingModel = .constant
    m.diffuse.contents = tint.blended(withFraction: 0.55, of: NSColor.black)!
    m.transparency = r(0.25, 0.5)
    m.isDoubleSided = true
    m.blendMode = .add
    return m
}
func leafMat() -> SCNMaterial {
    let m = SCNMaterial()
    m.lightingModel = .physicallyBased
    let g = r(0.5, 0.64)
    m.diffuse.contents = NSColor(calibratedRed: 0.30 + r(0, 0.08), green: g, blue: 0.17, alpha: 1)
    m.roughness.contents = 0.42
    m.metalness.contents = 0.0
    m.isDoubleSided = true
    return m
}
func brass() -> SCNMaterial {
    let m = SCNMaterial()
    m.lightingModel = .physicallyBased
    m.diffuse.contents = NSColor(calibratedRed: 0.86, green: 0.68, blue: 0.36, alpha: 1)
    m.metalness.contents = 1.0
    m.roughness.contents = 0.26
    return m
}

// ---------- studio light for reflections: black room with soft boxes ----------
func studio() -> NSImage {
    let size = NSSize(width: 2048, height: 1024)
    let img = NSImage(size: size)
    img.lockFocus()
    NSColor.black.setFill(); NSRect(origin: .zero, size: size).fill()
    func soft(_ x: CGFloat, _ y: CGFloat, _ rad: CGFloat, _ c: NSColor) {
        let g = NSGradient(colors: [c, c.withAlphaComponent(0)])!
        g.draw(fromCenter: CGPoint(x: x, y: y), radius: 0, toCenter: CGPoint(x: x, y: y), radius: rad, options: [])
    }
    soft(1024, 900, 260, NSColor(white: 1, alpha: 1))            // big soft box overhead
    soft(560, 560, 150, NSColor(white: 0.9, alpha: 1))           // left strip
    soft(1500, 600, 170, NSColor(white: 0.85, alpha: 1))         // right strip
    soft(1240, 380, 200, NSColor(calibratedRed: 1, green: 0.78, blue: 0.45, alpha: 0.8))  // warm bounce
    soft(200, 500, 120, NSColor(calibratedRed: 0.6, green: 0.85, blue: 0.55, alpha: 0.35)) // faint green
    img.unlockFocus()
    return img
}

// ---------- scene ----------
let scene = SCNScene()
// Near-black, not pure black: a pure black background made SceneKit's snapshot come out empty.
scene.background.contents = NSColor(calibratedRed: 0.02, green: 0.018, blue: 0.015, alpha: 1)
scene.lightingEnvironment.contents = studio()
scene.lightingEnvironment.intensity = 2.2

func light(_ type: SCNLight.LightType, _ intensity: CGFloat, _ color: NSColor, _ pos: SCNVector3, look: Bool = true) {
    let l = SCNLight(); l.type = type; l.intensity = intensity; l.color = color
    let node = SCNNode(); node.light = l; node.position = pos
    if look { node.look(at: SCNVector3(0, 0, 0)) }
    scene.rootNode.addChildNode(node)
}
light(.directional, 900, NSColor(calibratedRed: 1, green: 0.93, blue: 0.82, alpha: 1), SCNVector3(-3, 4, 5))
light(.directional, 700, NSColor(white: 1, alpha: 1), SCNVector3(4, 1, -4))     // rim from behind
light(.ambient, 60, NSColor(white: 1, alpha: 1), SCNVector3(0, 0, 0), look: false)

func put(_ g: SCNGeometry, _ m: SCNMaterial, _ p: SCNVector3, _ more: [SCNMaterial] = []) {
    g.materials = [m] + more
    let node = SCNNode(geometry: g)
    node.position = p
    node.eulerAngles = SCNVector3(r(0, 2 * .pi), r(0, 2 * .pi), r(0, 2 * .pi))
    scene.rootNode.addChildNode(node)
}

// the text sits in a box around the centre; nothing goes in front of it
func clearOfWord(_ x: CGFloat, _ y: CGFloat, _ z: CGFloat) -> Bool {
    !(abs(x) < 2.25 && abs(y) < 0.55 && z > -1.6)
}

var placed = 0
while placed < 95 {                    // the ring of shards
    let t = r(0, 2 * .pi), rho = r(1.25, 2.75)
    let x = cos(t) * rho * 1.72, y = sin(t) * rho * 0.62, z = r(-2.6, 1.4)
    if !clearOfWord(x, y, z) { continue }
    let big = rnd() < 0.14
    let warm = rnd() < 0.12
    let tint = warm ? NSColor(calibratedRed: 1, green: 0.8, blue: 0.5, alpha: 1) : NSColor(white: 0.95, alpha: 1)
    put(shard(radius: big ? r(0.34, 0.55) : r(0.06, 0.3), thickness: r(0.02, 0.06)),
        glass(frost: rnd() < 0.3 ? r(0.25, 0.5) : r(0.02, 0.12), tint: tint),
        SCNVector3(x, y, z), [edge(tint: tint)])
    placed += 1
}
for _ in 0..<90 {                        // fine glass dust everywhere
    put(shard(radius: r(0.012, 0.04), thickness: 0.01), glass(frost: 0.1),
        SCNVector3(r(-6.5, 6.5), r(-2.4, 2.4), r(-6, 1.5)), [edge(tint: NSColor(white: 0.9, alpha: 1))])
}
for _ in 0..<26 {                        // a soft cluster far behind the word, out of focus
    let tint = NSColor(white: 0.9, alpha: 1)
    put(shard(radius: r(0.15, 0.45), thickness: 0.04), glass(frost: 0.15, tint: tint),
        SCNVector3(r(-2.6, 2.6), r(-0.9, 0.9), r(-5.5, -3.2)), [edge(tint: tint)])
}
var leaves = 0
while leaves < 9 {                       // green leaves drifting in the ring
    let t = r(0, 2 * .pi), rho = r(1.4, 2.4)
    let x = cos(t) * rho * 1.72, y = sin(t) * rho * 0.62, z = r(-1.5, 1.0)
    if !clearOfWord(x, y, z) { continue }
    put(leaf(size: r(0.28, 0.42)), leafMat(), SCNVector3(x, y, z))
    leaves += 1
}
var seeds = 0
while seeds < 7 {                        // small brass seeds
    let t = r(0, 2 * .pi), rho = r(1.3, 2.6)
    let x = cos(t) * rho * 1.72, y = sin(t) * rho * 0.62, z = r(-2, 1.2)
    if !clearOfWord(x, y, z) { continue }
    let s = SCNSphere(radius: r(0.05, 0.09)); s.segmentCount = 48
    put(s, brass(), SCNVector3(x, y, z))
    scene.rootNode.childNodes.last!.scale = SCNVector3(1, 1.3, 1)
    seeds += 1
}

// ---------- camera ----------
let cam = SCNCamera()
cam.fieldOfView = 26
cam.zNear = 0.1; cam.zFar = 100
cam.wantsHDR = true
cam.bloomIntensity = 0.3; cam.bloomThreshold = 0.9; cam.bloomBlurRadius = 10
cam.wantsDepthOfField = true
cam.focusDistance = 7.0
cam.fStop = 0.12
cam.focalLength = 50
cam.vignettingIntensity = 0.6
cam.wantsExposureAdaptation = false
let camNode = SCNNode(); camNode.camera = cam; camNode.position = SCNVector3(0, 0, 7)
scene.rootNode.addChildNode(camNode)

let renderer = SCNRenderer(device: MTLCreateSystemDefaultDevice(), options: nil)
renderer.scene = scene
renderer.pointOfView = camNode
let image = renderer.snapshot(atTime: 0, with: CGSize(width: W, height: H), antialiasingMode: .multisampling4X)
let tiff = image.tiffRepresentation!
let rep = NSBitmapImageRep(data: tiff)!
try! rep.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: outPath))
print("rendered", rep.pixelsWide, "x", rep.pixelsHigh)
