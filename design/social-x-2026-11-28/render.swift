// Renders the Hisn X (Twitter) profile images with AppKit, so Arabic is shaped by CoreText.
// Run from the repo root:  swift design/social-x-2026-11-28/render.swift
// Output (next to this file): avatar-night.png, avatar-ink.png (1000x1000),
// banner-night-ar.png, banner-night-en.png, banner-fortress.png (1500x500).
import AppKit

let here = URL(fileURLWithPath: #filePath).deletingLastPathComponent()
let repo = here.deletingLastPathComponent().deletingLastPathComponent()
func art(_ path: String) -> NSImage { NSImage(contentsOf: repo.appendingPathComponent(path))! }

let gold = NSColor(srgbRed: 0.914, green: 0.769, blue: 0.416, alpha: 1)      // #e9c46a
let goldLight = NSColor(srgbRed: 0.953, green: 0.851, blue: 0.561, alpha: 1)  // #f3d98f
let ink = NSColor(srgbRed: 0.937, green: 0.922, blue: 0.980, alpha: 1)        // #efebfa
let sub = NSColor(srgbRed: 0.80, green: 0.78, blue: 0.91, alpha: 1)

func render(_ name: String, _ w: Int, _ h: Int, _ draw: (CGRect) -> Void) {
  let rep = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: w, pixelsHigh: h, bitsPerSample: 8, samplesPerPixel: 4,
                             hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
  NSGraphicsContext.saveGraphicsState()
  NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: rep)
  NSGraphicsContext.current?.imageInterpolation = .high
  draw(CGRect(x: 0, y: 0, width: w, height: h))
  NSGraphicsContext.restoreGraphicsState()
  try! rep.representation(using: .png, properties: [:])!.write(to: here.appendingPathComponent(name))
  print("wrote", name)
}

/// Draws `image` to fill `rect`, cropping it; `focusY` (0 bottom ... 1 top, in image space) picks the band kept.
func cover(_ image: NSImage, _ rect: CGRect, focusY: CGFloat) {
  let iw = image.size.width, ih = image.size.height
  let scale = max(rect.width / iw, rect.height / ih)
  let sw = rect.width / scale, sh = rect.height / scale
  let sx = (iw - sw) / 2
  let sy = min(max(focusY * ih - sh / 2, 0), ih - sh)
  image.draw(in: rect, from: CGRect(x: sx, y: sy, width: sw, height: sh), operation: .copy, fraction: 1)
}

/// The Hisn gate mark (the site's #gate symbol, viewBox 0 0 64 64), placed in `box`.
func gate(in box: CGRect) -> NSBezierPath {
  let s = box.width / 64
  func p(_ x: CGFloat, _ y: CGFloat) -> NSPoint { NSPoint(x: box.minX + x * s, y: box.maxY - y * s) }
  let path = NSBezierPath()
  path.move(to: p(10, 7)); path.line(to: p(18, 7)); path.line(to: p(18, 12)); path.line(to: p(24, 12)); path.line(to: p(24, 7))
  path.line(to: p(40, 7)); path.line(to: p(40, 12)); path.line(to: p(46, 12)); path.line(to: p(46, 7)); path.line(to: p(54, 7))
  path.line(to: p(54, 34))
  path.curve(to: p(32, 61), controlPoint1: p(54, 47), controlPoint2: p(45, 55.5))
  path.curve(to: p(10, 34), controlPoint1: p(19, 55.5), controlPoint2: p(10, 47))
  path.close()
  // the door, cut out (quadratic curves written as cubics)
  path.move(to: p(24, 52)); path.line(to: p(24, 36.5))
  path.curve(to: p(32, 22.5), controlPoint1: p(24, 30.5), controlPoint2: p(26.67, 25.83))
  path.curve(to: p(40, 36.5), controlPoint1: p(37.33, 25.83), controlPoint2: p(40, 30.5))
  path.line(to: p(40, 52)); path.close()
  path.windingRule = .evenOdd
  return path
}

func stars(_ rect: CGRect, count: Int, seed: UInt64, maxY: CGFloat) {
  var g = seed
  func next() -> CGFloat { g = g &* 6364136223846793005 &+ 1442695040888963407; return CGFloat(g >> 33) / CGFloat(UInt32.max >> 1) }
  for _ in 0..<count {
    let x = rect.minX + next() * rect.width, y = rect.minY + (maxY + next() * (1 - maxY)) * rect.height
    let r = 0.8 + next() * 1.8
    NSColor(white: 1, alpha: 0.35 + next() * 0.5).setFill()
    NSBezierPath(ovalIn: CGRect(x: x, y: y, width: r, height: r)).fill()
  }
}

func glowGate(_ box: CGRect, color: NSColor, glow: CGFloat) {
  NSGraphicsContext.saveGraphicsState()
  let shadow = NSShadow(); shadow.shadowColor = color.withAlphaComponent(0.55); shadow.shadowBlurRadius = glow; shadow.shadowOffset = .zero
  shadow.set()
  let g = NSGradient(starting: goldLight, ending: gold)!
  let path = gate(in: box)
  color.setFill(); path.fill()
  NSGraphicsContext.restoreGraphicsState()
  g.draw(in: path, angle: -90)
}

func text(_ s: String, font: NSFont, color: NSColor, rect: CGRect, rtl: Bool, align: NSTextAlignment, kern: CGFloat = 0) {
  let style = NSMutableParagraphStyle()
  style.alignment = align
  style.baseWritingDirection = rtl ? .rightToLeft : .leftToRight
  let a = NSAttributedString(string: s, attributes: [.font: font, .foregroundColor: color, .paragraphStyle: style, .kern: kern])
  a.draw(with: rect, options: [.usesLineFragmentOrigin])
}

func rich(_ parts: [(String, NSColor)], font: NSFont, rect: CGRect, rtl: Bool, align: NSTextAlignment) {
  let style = NSMutableParagraphStyle()
  style.alignment = align
  style.baseWritingDirection = rtl ? .rightToLeft : .leftToRight
  let a = NSMutableAttributedString()
  for (s, c) in parts { a.append(NSAttributedString(string: s, attributes: [.font: font, .foregroundColor: c, .paragraphStyle: style])) }
  a.draw(with: rect, options: [.usesLineFragmentOrigin])
}

let naskh = NSFont(name: "DecoType Naskh", size: 10) != nil ? "DecoType Naskh" : "GeezaPro-Bold"
func arabicDisplay(_ size: CGFloat) -> NSFont { NSFont(name: naskh, size: size)! }
func arabicBody(_ size: CGFloat) -> NSFont { NSFont(name: "GeezaPro", size: size) ?? NSFont.systemFont(ofSize: size) }
func serif(_ size: CGFloat) -> NSFont { NSFont(name: "Georgia-Bold", size: size)! }
func sans(_ size: CGFloat, _ weight: NSFont.Weight = .regular) -> NSFont { NSFont.systemFont(ofSize: size, weight: weight) }

let layl = art("website/assets/hisn/bg-layl.jpg")
let fortress = art("design/hisn-lamp-2026-11-23/img/fortress.jpg")
let deepTop = NSColor(srgbRed: 0.16, green: 0.14, blue: 0.42, alpha: 1)
let deepBottom = NSColor(srgbRed: 0.06, green: 0.05, blue: 0.17, alpha: 1)

// ---------- Avatar 1: the gold gate on the night sky ----------
render("avatar-night.png", 1000, 1000) { r in
  NSGradient(colors: [NSColor(srgbRed: 0.25, green: 0.21, blue: 0.58, alpha: 1), deepTop, deepBottom], atLocations: [0, 0.45, 1], colorSpace: .sRGB)!
    .draw(in: NSBezierPath(rect: r), relativeCenterPosition: NSPoint(x: 0, y: 0.35))
  stars(r, count: 70, seed: 7, maxY: 0.05)
  let size: CGFloat = 520
  glowGate(CGRect(x: (r.width - size) / 2, y: (r.height - size) / 2 - 10, width: size, height: size), color: gold, glow: 60)
}

// ---------- Avatar 2: gold on ink, the plainest mark ----------
render("avatar-ink.png", 1000, 1000) { r in
  NSColor(srgbRed: 0.05, green: 0.047, blue: 0.14, alpha: 1).setFill(); r.fill()
  NSGradient(colors: [gold.withAlphaComponent(0.18), gold.withAlphaComponent(0)], atLocations: [0, 1], colorSpace: .sRGB)!
    .draw(in: NSBezierPath(rect: r), relativeCenterPosition: .zero)
  let size: CGFloat = 540
  glowGate(CGRect(x: (r.width - size) / 2, y: (r.height - size) / 2 - 10, width: size, height: size), color: gold, glow: 40)
}

// ---------- Banner: night hills, Arabic ----------
func nightBase(_ r: CGRect) {
  cover(layl, r, focusY: 0.36)   // the hills, the mosque and the last of the sky
  // darken the right side, where the words sit, and the bottom left, where X puts the profile picture
  NSGradient(colors: [deepBottom.withAlphaComponent(0), deepBottom.withAlphaComponent(0.72)], atLocations: [0.35, 1], colorSpace: .sRGB)!
    .draw(in: r, angle: 0)
  NSGradient(colors: [deepBottom.withAlphaComponent(0.55), deepBottom.withAlphaComponent(0)], atLocations: [0, 0.6], colorSpace: .sRGB)!
    .draw(in: r, angle: 90)
}
render("banner-night-ar.png", 1500, 500) { r in
  nightBase(r)
  stars(CGRect(x: 0, y: 300, width: 1500, height: 200), count: 60, seed: 3, maxY: 0)
  let right: CGFloat = 1500 - 96, width: CGFloat = 760
  glowGate(CGRect(x: right - 64, y: 330, width: 64, height: 64), color: gold, glow: 14)
  text("حصن", font: arabicDisplay(52), color: gold, rect: CGRect(x: right - 64 - 18 - 300, y: 330, width: 300, height: 74), rtl: true, align: .right)
  rich([("احفظ بصرك، ", ink), ("واحفظ قلبك.", gold)], font: arabicDisplay(84), rect: CGRect(x: right - width, y: 180, width: width, height: 140), rtl: true, align: .right)
  text("يصدر على أندرويد وآيفون في اليوم نفسه · مجاني بلا إعلانات", font: arabicBody(27), color: sub, rect: CGRect(x: right - width, y: 120, width: width, height: 50), rtl: true, align: .right)
  text("hisn.me", font: sans(27, .semibold), color: gold, rect: CGRect(x: right - 300, y: 62, width: 300, height: 40), rtl: false, align: .right, kern: 0.5)
}

// ---------- Banner: night hills, English ----------
render("banner-night-en.png", 1500, 500) { r in
  nightBase(r)
  stars(CGRect(x: 0, y: 300, width: 1500, height: 200), count: 60, seed: 5, maxY: 0)
  let right: CGFloat = 1500 - 96, width: CGFloat = 760
  glowGate(CGRect(x: right - 56, y: 368, width: 56, height: 56), color: gold, glow: 14)
  text("Hisn", font: serif(42), color: gold, rect: CGRect(x: right - 56 - 16 - 300, y: 370, width: 300, height: 56), rtl: false, align: .right)
  text("Guard your gaze.", font: serif(58), color: ink, rect: CGRect(x: right - width, y: 280, width: width, height: 76), rtl: false, align: .right)
  text("Keep your heart.", font: serif(58), color: gold, rect: CGRect(x: right - width, y: 208, width: width, height: 76), rtl: false, align: .right)
  text("Android and iPhone, on the same day · Free, no ads", font: sans(27), color: sub, rect: CGRect(x: right - width, y: 148, width: width, height: 44), rtl: false, align: .right)
  text("hisn.me", font: sans(27, .semibold), color: gold, rect: CGRect(x: right - 300, y: 92, width: 300, height: 40), rtl: false, align: .right, kern: 0.5)
}

// ---------- Banner: the painted fortress, no words but the address ----------
render("banner-fortress.png", 1500, 500) { r in
  cover(fortress, r, focusY: 0.52)
  NSGradient(colors: [NSColor.black.withAlphaComponent(0.45), NSColor.black.withAlphaComponent(0)], atLocations: [0, 0.4], colorSpace: .sRGB)!
    .draw(in: r, angle: 90)
  text("hisn.me", font: sans(26, .semibold), color: goldLight, rect: CGRect(x: 1500 - 96 - 300, y: 36, width: 300, height: 40), rtl: false, align: .right, kern: 0.5)
}
