import Vision
import CoreImage
import AppKit
// lift.swift <sheet.png> <cols> <rows> <cell> <out.png>: crops one cell of a sprite sheet and lifts the object out.
let a = CommandLine.arguments
let src = NSImage(contentsOfFile: a[1])!.cgImage(forProposedRect: nil, context: nil, hints: nil)!
let cols = Int(a[2])!, rows = Int(a[3])!, cell = Int(a[4])!
let w = src.width / cols, h = src.height / rows
let crop = src.cropping(to: CGRect(x: (cell % cols) * w, y: (cell / cols) * h, width: w, height: h))!
let handler = VNImageRequestHandler(cgImage: crop)
let req = VNGenerateForegroundInstanceMaskRequest()
try handler.perform([req])
guard let r = req.results?.first else { print("no subject"); exit(1) }
let buf = try r.generateMaskedImage(ofInstances: r.allInstances, from: handler, croppedToInstancesExtent: true)
try CIContext().writePNGRepresentation(of: CIImage(cvPixelBuffer: buf), to: URL(fileURLWithPath: a[5]), format: .RGBA8, colorSpace: CGColorSpace(name: CGColorSpace.sRGB)!)
print("ok", a[5])
