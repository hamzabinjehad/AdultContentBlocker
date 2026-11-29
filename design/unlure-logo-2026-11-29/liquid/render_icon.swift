import AppKit
let a = CommandLine.arguments
let size = Int(a[3]) ?? 1024
let b = Bundle(path: a[1])!
guard let img = b.image(forResource: NSImage.Name(a[4])) else { print("no image"); exit(1) }
print("reps:", img.representations.map { "\($0.pixelsWide)x\($0.pixelsHigh) \(type(of: $0))" })
img.size = NSSize(width: size, height: size)
let rep = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: size, pixelsHigh: size, bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
let appearance = NSAppearance(named: (a.count > 5 && a[5] == "dark") ? .darkAqua : .aqua)!
appearance.performAsCurrentDrawingAppearance {
  NSGraphicsContext.saveGraphicsState()
  NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: rep)
  img.draw(in: NSRect(x: 0, y: 0, width: size, height: size))
  NSGraphicsContext.restoreGraphicsState()
}
try! rep.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: a[2]))
