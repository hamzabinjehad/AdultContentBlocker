// Renders the Hisn YouTube images in the same look as the X profile (design/social-x-2026-11-28):
// the painted night hills, the glowing gold gate, "احفظ بصرك، واحفظ قلبك." in Naskh.
// AppKit draws them, so CoreText shapes the Arabic.
// Run from the repo root:  swift design/social-youtube-2026-11-28/render.swift
// Output (next to this file):
//   yt-avatar.png      800x800    channel picture (YouTube shows it as a circle)
//   yt-banner.png      2560x1440  channel banner; words stay inside the 1546x423 safe area
//   yt-watermark.png   300x300    video watermark, transparent corners
//   thumb-template.png 1280x720   video thumbnail layout (sheikh photo goes on the left)
//   preview-*.png      what phones, desktops and TVs show of the banner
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
let deepTop = NSColor(srgbRed: 0.16, green: 0.14, blue: 0.42, alpha: 1)
let deepBottom = NSColor(srgbRed: 0.06, green: 0.05, blue: 0.17, alpha: 1)


/// One line, centred on `center`; `parts` lets one line carry two colours.
func centered(_ parts: [(String, NSColor)], font: NSFont, center: NSPoint, rtl: Bool = true, kern: CGFloat = 0) {
  let style = NSMutableParagraphStyle(); style.alignment = .center
  style.baseWritingDirection = rtl ? .rightToLeft : .leftToRight
  let a = NSMutableAttributedString()
  for (s, c) in parts { a.append(NSAttributedString(string: s, attributes: [.font: font, .foregroundColor: c, .paragraphStyle: style, .kern: kern])) }
  let size = a.size()
  a.draw(in: CGRect(x: center.x - size.width / 2 - 6, y: center.y - size.height / 2, width: size.width + 12, height: size.height))
}
func widthOf(_ s: String, _ font: NSFont) -> CGFloat { NSAttributedString(string: s, attributes: [.font: font]).size().width }

/// A soft dark pool behind the words, so they read on the painting.
func pool(_ center: NSPoint, rx: CGFloat, ry: CGFloat, alpha: CGFloat) {
  NSGraphicsContext.saveGraphicsState()
  let t = NSAffineTransform(); t.translateX(by: center.x, yBy: center.y); t.scaleX(by: rx, yBy: ry); t.concat()
  NSGradient(colors: [deepBottom.withAlphaComponent(alpha), deepBottom.withAlphaComponent(0)], atLocations: [0, 1], colorSpace: .sRGB)!
    .draw(fromCenter: .zero, radius: 0, toCenter: .zero, radius: 1, options: [])
  NSGraphicsContext.restoreGraphicsState()
}

// ---------- Channel picture: the same as the X picture ----------
render("yt-avatar.png", 800, 800) { r in
  NSGradient(colors: [NSColor(srgbRed: 0.25, green: 0.21, blue: 0.58, alpha: 1), deepTop, deepBottom], atLocations: [0, 0.45, 1], colorSpace: .sRGB)!
    .draw(in: NSBezierPath(rect: r), relativeCenterPosition: NSPoint(x: 0, y: 0.35))
  stars(r, count: 56, seed: 7, maxY: 0.05)
  let size: CGFloat = 416
  glowGate(CGRect(x: (r.width - size) / 2, y: (r.height - size) / 2 - 8, width: size, height: size), color: gold, glow: 48)
}

// ---------- Banner ----------
// Phones show only the safe area (1546 x 423, the middle); desktops show that strip edge to edge;
// TVs show everything. So the words sit in the middle and the painting fills the rest.
render("yt-banner.png", 2560, 1440) { r in
  cover(layl, r, focusY: 0.40)
  NSGradient(colors: [deepBottom.withAlphaComponent(0.55), deepBottom.withAlphaComponent(0)], atLocations: [0, 0.45], colorSpace: .sRGB)!
    .draw(in: r, angle: 90)
  stars(CGRect(x: 0, y: 1000, width: 2560, height: 440), count: 120, seed: 3, maxY: 0)
  let safe = CGRect(x: (2560 - 1546) / 2, y: (1440 - 423) / 2, width: 1546, height: 423)
  pool(NSPoint(x: safe.midX, y: safe.midY), rx: 1050, ry: 330, alpha: 0.62)

  // the gate and the name, one row
  let name = "حصن", nameFont = arabicDisplay(86), mark: CGFloat = 92, gap: CGFloat = 24
  let rowW = mark + gap + widthOf(name, nameFont), rowY = safe.maxY - 62
  glowGate(CGRect(x: safe.midX + rowW / 2 - mark, y: rowY - mark / 2, width: mark, height: mark), color: gold, glow: 18)
  centered([(name, gold)], font: nameFont, center: NSPoint(x: safe.midX - rowW / 2 + widthOf(name, nameFont) / 2, y: rowY + 4))

  centered([("احفظ بصرك، ", ink), ("واحفظ قلبك.", gold)], font: arabicDisplay(136), center: NSPoint(x: safe.midX, y: safe.midY + 10))
  centered([("مقاطع عن غضّ البصر وترك الزنا · التطبيق على أندرويد وآيفون قريبًا", sub)], font: arabicBody(42), center: NSPoint(x: safe.midX, y: safe.minY + 104))
  centered([("hisn.me", gold)], font: sans(42, .semibold), center: NSPoint(x: safe.midX, y: safe.minY + 40), rtl: false, kern: 0.8)
}

// ---------- Watermark: the glowing gate on a night disc ----------
render("yt-watermark.png", 300, 300) { r in
  NSColor.clear.setFill(); r.fill()
  let disc = NSBezierPath(ovalIn: r.insetBy(dx: 4, dy: 4))
  NSGradient(colors: [NSColor(srgbRed: 0.25, green: 0.21, blue: 0.58, alpha: 1), deepTop, deepBottom], atLocations: [0, 0.5, 1], colorSpace: .sRGB)!
    .draw(in: disc, relativeCenterPosition: NSPoint(x: 0, y: 0.35))
  glowGate(r.insetBy(dx: 58, dy: 60).offsetBy(dx: 0, dy: -4), color: gold, glow: 14)
}

// ---------- Thumbnail layout ----------
// Arabic reads right to left: the title takes the right, the sheikh's photo goes on the left.
render("thumb-template.png", 1280, 720) { r in
  cover(layl, r, focusY: 0.40)
  NSGradient(colors: [deepBottom.withAlphaComponent(0.15), deepBottom.withAlphaComponent(0.85)], atLocations: [0.25, 0.75], colorSpace: .sRGB)!
    .draw(in: r, angle: 0)
  stars(CGRect(x: 0, y: 420, width: 1280, height: 300), count: 50, seed: 9, maxY: 0)
  centered([("صورة الشيخ هنا", sub.withAlphaComponent(0.7))], font: arabicBody(30), center: NSPoint(x: 260, y: 360))
  centered([("غض البصر", gold)], font: arabicDisplay(146), center: NSPoint(x: 900, y: 450))
  centered([("يبدأ من هنا", ink)], font: arabicDisplay(112), center: NSPoint(x: 900, y: 290))
  let pillFont = NSFont(name: "GeezaPro-Bold", size: 32) ?? arabicBody(32), label = "الشيخ أحمد السيد"
  let w = widthOf(label, pillFont) + 64
  gold.setFill(); NSBezierPath(roundedRect: CGRect(x: 900 - w / 2, y: 118, width: w, height: 62), xRadius: 31, yRadius: 31).fill()
  centered([(label, deepBottom)], font: pillFont, center: NSPoint(x: 900, y: 147))
  glowGate(CGRect(x: 1180, y: 616, width: 70, height: 70), color: gold, glow: 10)
}

// ---------- Previews of what each screen shows ----------
let banner = NSImage(contentsOf: here.appendingPathComponent("yt-banner.png"))!
func crop(_ name: String, _ src: CGRect) {
  render(name, Int(src.width / 2), Int(src.height / 2)) { r in
    banner.draw(in: r, from: src, operation: .copy, fraction: 1)
  }
}
crop("preview-phone.png", CGRect(x: (2560 - 1546) / 2, y: (1440 - 423) / 2, width: 1546, height: 423))
crop("preview-desktop.png", CGRect(x: 0, y: (1440 - 423) / 2, width: 2560, height: 423))
crop("preview-tv.png", CGRect(x: 0, y: 0, width: 2560, height: 1440))

// ---------- Watermark, plain: the gold gate alone, transparent (YouTube's own advice: one colour) ----------
render("yt-watermark-plain.png", 150, 150) { r in
  NSColor.clear.setFill(); r.fill()
  gold.setFill(); gate(in: r.insetBy(dx: 6, dy: 6)).fill()
}
