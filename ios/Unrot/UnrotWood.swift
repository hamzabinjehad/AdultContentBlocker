import SwiftUI

/// Your wood: every day with Unrot is a tree on the hill, the day the glass
/// broke stays a dry tree, and today is the sapling still growing. The hill is
/// drawn (not a generated picture) and the trees are the painted family shared
/// with Android. It opens Progress, as in the prototype.
struct UnrotWoodCard: View {
    @ObservedObject var store: UnrotStore
    let now: Date
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private static let maxTrees = 24

    private struct Tree { let art: String; let size: Double }

    private var trees: [Tree] {
        let day = max(1, store.day(now))
        let calendar = Calendar.current
        let brokenDay = store.brokenAt > 0 ? UnrotFormat.dayKey(Date(timeIntervalSince1970: store.brokenAt)) : nil
        var list: [Tree] = []
        for number in stride(from: 1, to: day, by: 1) {
            guard let date = calendar.date(byAdding: .day, value: number - day, to: now) else { continue }
            let key = UnrotFormat.dayKey(date)
            if key == brokenDay { list.append(Tree(art: "tree_dry", size: 0.9)); continue }
            let kind = WoodLayout.kind(dayNumber: number)
            let month = calendar.component(.month, from: date)
            let winter = month == 12 || month <= 2
            list.append(Tree(art: kind == "pine" && winter ? "tree_winter" : "tree_" + kind, size: 0.82 + Double((number * 37) % 19) / 100))
        }
        list = Array(list.suffix(Self.maxTrees - 1))
        list.append(Tree(art: "tree_sapling", size: 0.8))
        return list
    }

    var body: some View {
        let trees = self.trees
        VStack(alignment: .leading, spacing: 4) {
            VStack(alignment: .leading, spacing: 2) {
                Text("u.wood.title").font(.uDisplay(22)).foregroundStyle(UPalette.ink)
                    .accessibilityAddTraits(.isHeader)
                Text("u.wood.sub \(trees.count)").font(.caption).foregroundStyle(UPalette.dim)
            }
            .padding(.horizontal, 18).padding(.top, 16)
            TimelineView(.animation(minimumInterval: 1.0 / 30, paused: reduceMotion)) { timeline in
            let phase = reduceMotion ? 0 : timeline.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 7) / 7 * 2 * Double.pi
            Canvas { context, size in
                Self.drawHill(&context, size, phase)
                let spots = WoodLayout.spots(count: trees.count)
                for index in spots.indices.sorted(by: { spots[$0].y < spots[$1].y }) {
                    let spot = spots[index], tree = trees[index]
                    let side = size.width * 0.105 * spot.scale * tree.size * 1.3
                    let root = CGPoint(x: spot.x * size.width, y: spot.y * size.height)
                    // each tree stands in a small pool of lamp light, with its own shadow
                    context.fill(Path(ellipseIn: CGRect(x: root.x - side * 0.48, y: root.y - side * 0.15, width: side * 0.96, height: side * 0.3)), with: .color(Self.rgb(0xFFE2A0, 0.10)))
                    context.fill(Path(ellipseIn: CGRect(x: root.x - side * 0.32, y: root.y - side * 0.06, width: side * 0.7, height: side * 0.18)), with: .color(.black.opacity(0.42)))
                    if index == trees.count - 1 {
                        let r = side * 0.8, c = CGPoint(x: root.x, y: root.y - side * 0.4)
                        context.fill(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: r * 2, height: r * 2)),
                                     with: .radialGradient(Gradient(colors: [Self.rgb(0xFFDF96, 0.30 + 0.25 * (0.5 + 0.5 * sin(phase * 2))), .clear]), center: c, startRadius: 0, endRadius: r))
                    }
                    var layer = context
                    if !reduceMotion {
                        layer.translateBy(x: root.x, y: root.y)
                        layer.rotate(by: .degrees(sin(phase + Double(index) * 0.8) * 1.3))
                        layer.translateBy(x: -root.x, y: -root.y)
                    }
                    layer.draw(context.resolve(Image(tree.art)),
                               in: CGRect(x: root.x - side / 2, y: root.y - side * 0.9, width: side, height: side))
                }
            }
            }
            .aspectRatio(360.0 / 300.0, contentMode: .fit)
            .clipped()
            .accessibilityLabel(Text("u.wood.sub \(trees.count)"))
            Text("u.wood.today").font(.subheadline.weight(.medium)).foregroundStyle(UPalette.ink)
                .padding(.horizontal, 18).padding(.bottom, 14)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color(red: 0.043, green: 0.043, blue: 0.047), in: RoundedRectangle(cornerRadius: 28, style: .continuous))
        .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
    }

    private static func rgb(_ hex: UInt32, _ alpha: Double = 1) -> Color {
        Color(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255).opacity(alpha)
    }

    /// A steady pseudo-random 0..1 for `i`, so the field is the same field every time it is drawn.
    private static func rnd(_ i: Int) -> Double { let v = sin(Double(i) * 127.1 + 311.7) * 43758.5453; return v - v.rounded(.down) }
    private static func crest(_ x: Double) -> Double { 124 + 15 * pow((x - 180) / 150, 2) }

    /// The wood's fields, in the picture's own 360 × 300 units, as the premium prototype draws
    /// them (design/unrot-premium-2026-11-25): a night sky with a moon and clouds, a far ridge
    /// with pines, a lit glasshouse and an owl, mown rows that follow the hill, a stone path with
    /// a gate and three lanterns, a pond, a fence, wildflowers, a rabbit. Same shapes as Android.
    private static func drawHill(_ context: inout GraphicsContext, _ size: CGSize, _ phase: Double) {
        let k = size.width / 360
        func p(_ x: Double, _ y: Double) -> CGPoint { CGPoint(x: x * k, y: y * k) }
        func wave(_ speed: Double, _ shift: Double = 0) -> Double { 0.5 + 0.5 * sin(phase * speed + shift) }
        func oval(_ c: Color, _ cx: Double, _ cy: Double, _ rx: Double, _ ry: Double) {
            context.fill(Path(ellipseIn: CGRect(x: (cx - rx) * k, y: (cy - ry) * k, width: rx * 2 * k, height: ry * 2 * k)), with: .color(c))
        }
        func glow(_ hex: UInt32, _ cx: Double, _ cy: Double, _ r: Double, _ alpha: Double) {
            context.fill(Path(ellipseIn: CGRect(x: (cx - r) * k, y: (cy - r) * k, width: r * 2 * k, height: r * 2 * k)),
                         with: .radialGradient(Gradient(colors: [rgb(hex, alpha), .clear]), center: p(cx, cy), startRadius: 0, endRadius: r * k))
        }
        func line(_ c: Color, _ a: CGPoint, _ b: CGPoint, _ w: Double) {
            var l = Path(); l.move(to: a); l.addLine(to: b)
            context.stroke(l, with: .color(c), style: StrokeStyle(lineWidth: w * k, lineCap: .round))
        }
        let turn = phase / (2 * Double.pi)

        // the night sky, warm at the horizon
        context.fill(Path(CGRect(x: 0, y: 0, width: size.width, height: 200 * k)),
                     with: .linearGradient(Gradient(colors: [rgb(0x05070D), rgb(0x0B1220), rgb(0x1A1710)]), startPoint: p(0, 0), endPoint: p(0, 200)))
        context.fill(Path(ellipseIn: CGRect(x: 30 * k, y: -26 * k, width: 300 * k, height: 300 * k)),
                     with: .radialGradient(Gradient(colors: [rgb(0xFFE2A0, 0.55), rgb(0xE7C684, 0.16), .clear]), center: p(180, 124), startRadius: 0, endRadius: 150 * k))
        for i in 0..<26 {
            let r = (i % 4 == 0 ? 1.4 : 0.8), x = rnd(i) * 360, y = 4 + rnd(i + 40) * 100
            oval(rgb(0xFFE9B0, 0.25 + 0.7 * wave(2, Double(i) * 1.7)), x, y, r, r)
        }
        // the moon
        oval(rgb(0xF6E6B8, 0.07), 300, 46, 30, 30); oval(rgb(0xF6E6B8, 0.09), 300, 46, 21, 21); oval(rgb(0xF7ECC9), 300, 46, 13, 13)
        oval(rgb(0xE3D4A6, 0.7), 295, 42, 3, 3); oval(rgb(0xE3D4A6, 0.6), 304, 51, 2, 2)
        // two clouds, drifting
        let drift = (wave(1) - 0.5) * 46
        for (cx, cy, hex) in [(258 + drift, 56.0, UInt32(0x141C2C)), (58 - drift * 0.6, 40.0, UInt32(0x111827))] {
            oval(rgb(hex, 0.9), cx, cy + 3, 22, 5); oval(rgb(hex, 0.9), cx - 8, cy, 9, 6); oval(rgb(hex, 0.9), cx + 5, cy - 2, 11, 7)
        }
        // the far ridge, its pines, a lit glasshouse and an owl
        var ridge = Path()
        ridge.move(to: p(-20, 138)); ridge.addQuadCurve(to: p(92, 134), control: p(26, 92)); ridge.addLine(to: p(262, 136))
        ridge.addQuadCurve(to: p(380, 120), control: p(326, 90)); ridge.addLine(to: p(380, 300)); ridge.addLine(to: p(-20, 300)); ridge.closeSubpath()
        context.fill(ridge, with: .color(rgb(0x0B1811)))
        for (x, y) in [(18.0, 112.0), (34, 104), (52, 112), (300, 104), (318, 98), (336, 106), (354, 114)] {
            for d in [0.0, 6.0] {
                var pine = Path(); pine.move(to: p(x, y + d)); pine.addLine(to: p(x - 5 - d * 0.16, y + d + 13)); pine.addLine(to: p(x + 5 + d * 0.16, y + d + 13)); pine.closeSubpath()
                context.fill(pine, with: .color(rgb(0x08130D)))
            }
        }
        glow(0xFFDF96, 64, 102, 16, 0.35 + 0.2 * wave(3))
        var house = Path()
        house.move(to: p(56, 110)); house.addLine(to: p(56, 102)); house.addLine(to: p(64, 96)); house.addLine(to: p(72, 102)); house.addLine(to: p(72, 110)); house.closeSubpath()
        context.fill(house, with: .color(rgb(0x0B1811)))
        context.fill(Path(CGRect(x: 59 * k, y: 103 * k, width: 10 * k, height: 6 * k)), with: .color(rgb(0xFFDF96, 0.85)))
        house.move(to: p(64, 103)); house.addLine(to: p(64, 109)); house.move(to: p(59, 106)); house.addLine(to: p(69, 106))
        context.stroke(house, with: .color(rgb(0xB98F45)), lineWidth: 0.8 * k)
        oval(rgb(0x1C2A22), 318, 93, 3.2, 4.2)
        if wave(1, 2) < 0.97 { oval(rgb(0xFFDF96), 316.8, 92, 0.9, 0.9); oval(rgb(0xFFDF96), 319.2, 92, 0.9, 0.9) }
        // mist over the valley
        oval(rgb(0xCFE3C4, 0.08), 120 + (wave(1) - 0.5) * 60, 150, 150, 13)
        oval(rgb(0xCFE3C4, 0.06), 260 - (wave(1, 1) - 0.5) * 50, 170, 130, 10)
        // the back hill and the slope
        var back = Path()
        back.move(to: p(-20, 178)); back.addQuadCurve(to: p(150, 150), control: p(70, 128)); back.addQuadCurve(to: p(380, 160), control: p(230, 172))
        back.addLine(to: p(380, 300)); back.addLine(to: p(-20, 300)); back.closeSubpath()
        context.fill(back, with: .color(rgb(0x10241A, 0.85)))
        var slope = Path()
        slope.move(to: p(-10, 150)); slope.addQuadCurve(to: p(370, 150), control: p(180, 98))
        slope.addLine(to: p(370, 300)); slope.addLine(to: p(-10, 300)); slope.closeSubpath()
        context.fill(slope, with: .linearGradient(Gradient(stops: [.init(color: rgb(0x6B9650), location: 0), .init(color: rgb(0x3A6B3A), location: 0.22), .init(color: rgb(0x1B4027), location: 0.6), .init(color: rgb(0x081710), location: 1)]),
                                                  startPoint: p(180, 120), endPoint: p(180, 300)))
        // the fields: mown rows that follow the hill, and a little grain so the grass is not flat
        var field = context
        field.clip(to: slope)
        for r in 0..<7 {
            var row = Path(); let d = Double(r)
            row.move(to: p(-10, 166 + d * 21)); row.addQuadCurve(to: p(370, 166 + d * 21), control: p(180, 112 + d * 25))
            field.stroke(row, with: .color(r % 2 == 1 ? rgb(0x0A1A10, 0.35) : rgb(0x9FC77C, 0.10)), lineWidth: (7 + d * 1.5) * k)
        }
        for i in 0..<180 {
            let x = rnd(i + 900) * 360, y = 108 + rnd(i + 1300) * 192
            field.fill(Path(ellipseIn: CGRect(x: (x - 0.8) * k, y: (y - 0.8) * k, width: 1.6 * k, height: 1.6 * k)), with: .color(i % 2 == 0 ? .white.opacity(0.04) : .black.opacity(0.08)))
        }
        var light = Path()
        light.move(to: p(30, 140)); light.addQuadCurve(to: p(330, 140), control: p(180, 104)); light.addQuadCurve(to: p(30, 140), control: p(180, 118)); light.closeSubpath()
        context.fill(light, with: .color(rgb(0xFFF0B0, 0.34)))
        // the path and its stepping stones
        var path = Path()
        path.move(to: p(184, 126))
        path.addCurve(to: p(186, 204), control1: p(172, 152), control2: p(206, 172))
        path.addCurve(to: p(140, 300), control1: p(170, 230), control2: p(136, 250))
        path.addLine(to: p(190, 300))
        path.addCurve(to: p(224, 208), control1: p(186, 258), control2: p(212, 238))
        path.addCurve(to: p(190, 126), control1: p(238, 172), control2: p(198, 152))
        path.closeSubpath()
        context.fill(path, with: .linearGradient(Gradient(colors: [rgb(0xBFA56F, 0.55), rgb(0x3C301F, 0.55)]), startPoint: p(180, 126), endPoint: p(180, 300)))
        for (x, y, r) in [(183.0, 148.0, 5.0), (192, 166, 6), (198, 186, 7), (190, 208, 8), (176, 228, 9), (164, 250, 10), (158, 274, 11)] {
            oval(rgb(0xD9C08A, 0.5), x, y, r, r * 0.42); oval(rgb(0xF3E2B4, 0.35), x, y - 0.8, r - 1.2, r * 0.3)
        }
        // the gate at the top of the path
        glow(0xFFDF96, 187, 116, 9, 0.4 + 0.15 * wave(3, 1))
        var gate = Path()
        gate.move(to: p(178, 133)); gate.addLine(to: p(178, 122))
        gate.addArc(center: p(187, 122), radius: 9 * k, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
        gate.addLine(to: p(196, 133))
        context.stroke(gate, with: .color(rgb(0xB98F45)), style: StrokeStyle(lineWidth: 1.7 * k, lineCap: .round))
        oval(rgb(0xFFE7A6), 187, 115.5, 1.5, 1.5)
        // the fence along the back of the hill
        for i in 0..<8 { let x = 26 + Double(i) * 13, y = crest(x) + 24; line(rgb(0x5B4A2E), p(x, y), p(x, y - 9), 1.7) }
        for d in [18.0, 21.5] {
            var rail = Path(); rail.move(to: p(26, crest(26) + d)); rail.addQuadCurve(to: p(117, crest(117) + d), control: p(72, crest(72) + d - 3))
            context.stroke(rail, with: .color(rgb(0x6B5836)), lineWidth: 1.1 * k)
        }
        // the pond: the moon on the water, lily pads, a ripple, reeds and a bench
        oval(rgb(0x06100C), 310, 222, 34, 9.5)
        context.fill(Path(ellipseIn: CGRect(x: 278 * k, y: 212.5 * k, width: 64 * k, height: 17 * k)),
                     with: .linearGradient(Gradient(colors: [rgb(0x2B4A63), rgb(0x0B1A26)]), startPoint: p(310, 212.5), endPoint: p(310, 229.5)))
        oval(rgb(0xF7ECC9, 0.35 + 0.45 * wave(1.7)), 318, 220, 7 * (0.55 + 0.45 * wave(1.7)), 1.4)
        oval(rgb(0xF7ECC9, 0.35), 304, 223, 11 * (0.6 + 0.4 * wave(1.7, 2)), 1)
        oval(rgb(0x2F5A38), 296, 219, 4, 1.5); oval(rgb(0x2F5A38), 325, 224, 3.4, 1.3); oval(rgb(0xF7D7DC), 297, 218.4, 1, 1)
        let grow = 0.3 + 2.3 * turn
        context.stroke(Path(ellipseIn: CGRect(x: (312 - 6 * grow) * k, y: (222 - 1.8 * grow) * k, width: 12 * grow * k, height: 3.6 * grow * k)),
                       with: .color(rgb(0xCFE3FF, (1 - turn) * 0.6)), lineWidth: 0.6 * k)
        for (x, h) in [(280.0, 12.0), (283, 9), (340, 11), (337, 7)] { line(rgb(0x86B565, 0.8), p(x, 222), p(x, 222 - h), 1.1) }
        for (a, b) in [(p(260, 210), p(276, 210)), (p(260, 206), p(276, 206)), (p(262, 210), p(262, 214)), (p(274, 210), p(274, 214)), (p(261, 210), p(261, 204)), (p(275, 210), p(275, 204))] {
            line(rgb(0x6B5836), a, b, 1.4)
        }
        // grass that sways, wildflowers, mushrooms and dew
        for i in 0..<34 {
            let x = 8 + rnd(i + 3) * 344; if x > 150 && x < 226 { continue }
            let y = crest(x) + 34 + rnd(i + 70) * 150, h = 6 + rnd(i + 9) * 5, lean = sin(phase + Double(i) * 0.7) * 1.6
            for dx in [-3.5, 0.0, 3.5] { line(rgb(0x8FBD6C, 0.7), p(x, y), p(x + dx + lean, y - h - (dx == 0 ? 2 : 0)), 1.2) }
        }
        let petals: [UInt32] = [0xFFF6D8, 0xF7E6BB, 0xE7C684, 0xCFE3FF]
        for i in 0..<30 {
            let x = 6 + rnd(i + 200) * 348; if x > 150 && x < 226 { continue }
            let y = crest(x) + 40 + rnd(i + 260) * 150, lean = sin(phase + Double(i) * 1.1) * 1.2, r = i % 3 == 0 ? 2.1 : 1.5
            line(rgb(0x86B565, 0.7), p(x, y), p(x + lean, y - 5), 0.9)
            oval(rgb(petals[i % 4]), x + lean, y - 6, r, r)
        }
        for (x, y, hex) in [(84.0, 268.0, UInt32(0xD9805C)), (90, 271, 0xE7C684), (262, 276, 0xD9805C)] {
            line(rgb(0xE9DFC8), p(x, y), p(x, y - 4), 1.3)
            var cap = Path(); cap.move(to: p(x - 3.2, y - 4)); cap.addArc(center: p(x, y - 4), radius: 3.2 * k, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false); cap.closeSubpath()
            context.fill(cap, with: .color(rgb(hex)))
        }
        for i in 0..<16 {
            let x = 10 + rnd(i + 700) * 340; if x > 150 && x < 226 { continue }
            let tw = wave(1.5, Double(i) * 0.9), r = 1 + 0.8 * tw
            oval(rgb(0xFFF6D8, 0.2 + 0.7 * tw), x, crest(x) + 46 + rnd(i + 740) * 130, r, r)
        }
        // three lanterns on the path, with moths
        for (i, lamp) in [(170.0, 156.0), (214, 200), (146, 250)].enumerated() {
            let (x, y) = lamp
            glow(0xFFDF96, x, y - 15, 20, 0.34 + 0.2 * wave(3, Double(i) * 1.1))
            line(rgb(0x3A2F1C), p(x, y), p(x, y - 13), 1.6)
            context.fill(Path(roundedRect: CGRect(x: (x - 3.2) * k, y: (y - 21) * k, width: 6.4 * k, height: 8 * k), cornerRadius: 1.6 * k), with: .color(rgb(0xFFE7A6)))
            var top = Path(); top.move(to: p(x - 4.2, y - 21)); top.addLine(to: p(x + 4.2, y - 21)); top.addLine(to: p(x + 2, y - 24.4)); top.addLine(to: p(x - 2, y - 24.4)); top.closeSubpath()
            context.fill(top, with: .color(rgb(0xB98F45)))
            context.fill(Path(CGRect(x: (x - 4) * k, y: (y - 13.5) * k, width: 8 * k, height: 1.6 * k)), with: .color(rgb(0xB98F45)))
            for j in 0..<2 { let a = phase * Double(2 + j) + Double(i) * 2 + Double(j) * 3; oval(rgb(0xFFF3CF), x + cos(a) * 6, y - 17 + sin(a) * 4.5, 0.9, 0.9) }
        }
        // a rabbit in the grass: two small hops at the start of each loop
        let hop = turn < 0.16 ? -abs(sin(turn / 0.16 * 2 * Double.pi)) * 5 : 0
        let ear = turn > 0.5 && turn < 0.58 ? -2.0 : 0
        let rx = 112.0, ry = 236 + hop
        oval(.black.opacity(0.4), rx, 238.5, 8, 2)
        oval(rgb(0xCFC6B4), rx, ry - 3, 6.5, 4.8); oval(rgb(0xF1EBDC), rx - 6.5, ry - 1.5, 2, 2); oval(rgb(0xD9D0BE), rx + 5.5, ry - 7, 3.4, 3.4)
        oval(rgb(0xD9D0BE), rx + 4.2 + ear, ry - 12.5, 1.2, 3.8); oval(rgb(0xC3B9A6), rx + 6.8 + ear, ry - 12.2, 1.2, 3.6); oval(rgb(0x1A1612), rx + 6.8, ry - 7.4, 0.7, 0.7)
        // rocks, and the dark grass at the front edge
        oval(rgb(0x1C2A20), 72, 282, 7, 3.5); oval(rgb(0x3A4C3E), 68, 280.5, 4, 1.6); oval(rgb(0x1C2A20), 250, 286, 9, 4)
        var fore = Path(); var fx = -10.0
        fore.move(to: CGPoint(x: fx * k, y: size.height + 4 * k))
        for i in 0..<48 { let h = 7 + rnd(i + 500) * 13; fore.addLine(to: CGPoint(x: (fx + 4) * k, y: size.height + (4 - h) * k)); fore.addLine(to: CGPoint(x: (fx + 7.9) * k, y: size.height + 4 * k)); fx += 7.9 }
        fore.addLine(to: CGPoint(x: fx * k, y: size.height + 10 * k)); fore.addLine(to: CGPoint(x: -10 * k, y: size.height + 10 * k)); fore.closeSubpath()
        context.fill(fore, with: .color(rgb(0x040A07)))
        // the slope sinks into the card
        context.fill(Path(CGRect(x: 0, y: size.height * 0.84, width: size.width, height: size.height * 0.16)),
                     with: .linearGradient(Gradient(colors: [.clear, rgb(0x0B0B0C)]), startPoint: CGPoint(x: 0, y: size.height * 0.84), endPoint: CGPoint(x: 0, y: size.height)))
    }
}

// MARK: - Progress pieces from the premium prototype (design/unrot-premium-2026-11-25)

/// The one number of the page: all the time given back, large, under the wood.
struct UnrotTotalLine: View {
    @ObservedObject var store: UnrotStore

    var body: some View {
        VStack(spacing: 2) {
            Text("u.tile.givenBack").font(.caption2.weight(.semibold)).tracking(1.6).textCase(.uppercase)
                .foregroundStyle(UPalette.gold)
            Text(verbatim: UnrotFormat.short(minutes: store.givenBackMinutes))
                .font(.uDisplay(48, weight: .medium)).foregroundStyle(UPalette.ink)
                .contentTransition(.numericText())
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isHeader)
    }
}

/// This week as one card: a bar per day for the time given back, that day's own
/// tree standing on it, today still growing, and a line of detail for the day
/// you tap. The numbers are the wood's own, so the two always agree.
struct UnrotWeekCard: View {
    @ObservedObject var store: UnrotStore
    let now: Date
    @State private var picked = 6
    @State private var grown = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private struct Day { let date: Date; let gain: Int?; let art: String; let today: Bool; let dry: Bool }

    /// The last seven days, today at the end; a day before Unrot was set up is nil.
    private var days: [Day?] {
        let total = max(1, store.day(now)), before = store.answers.beforeMinutes, calendar = Calendar.current
        let brokenDay = store.brokenAt > 0 ? UnrotFormat.dayKey(Date(timeIntervalSince1970: store.brokenAt)) : nil
        return UnrotFormat.lastDays(7, now: now).enumerated().map { index, date in
            let number = total - (6 - index)
            guard number >= 1 else { return nil }
            let key = UnrotFormat.dayKey(date), today = index == 6
            let gain = store.feed[key].map { max(0, before - $0) }
            if key == brokenDay { return Day(date: date, gain: gain, art: "tree_dry", today: today, dry: true) }
            if today { return Day(date: date, gain: nil, art: "tree_sapling", today: true, dry: false) }
            let kind = WoodLayout.kind(dayNumber: number), month = calendar.component(.month, from: date)
            return Day(date: date, gain: gain, art: kind == "pine" && (month == 12 || month <= 2) ? "tree_winter" : "tree_" + kind, today: false, dry: false)
        }
    }

    var body: some View {
        let days = self.days
        let top = max(20, days.compactMap { $0?.gain }.max() ?? 0)
        let total = days.compactMap { $0?.gain }.reduce(0, +)
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("u.week.title").font(.caption.weight(.semibold)).tracking(1.6).textCase(.uppercase).foregroundStyle(UPalette.gold)
                    .accessibilityAddTraits(.isHeader)
                Spacer()
                if total > 0 {
                    Text(verbatim: UnrotFormat.short(minutes: total)).font(.caption.weight(.semibold))
                        .foregroundStyle(Color(red: 0.725, green: 0.863, blue: 0.596))
                        .padding(.horizontal, 10).padding(.vertical, 5)
                        .background(Color(red: 0.624, green: 0.816, blue: 0.439).opacity(0.12), in: Capsule())
                }
            }
            .padding(.horizontal, 4)
            HStack(alignment: .bottom, spacing: 6) {
                ForEach(Array(days.enumerated()), id: \.offset) { index, day in
                    column(index: index, day: day, top: top)
                }
            }
            if let day = days.indices.contains(picked) ? days[picked] : nil {
                HStack(spacing: 12) {
                    Image(day.art).resizable().scaledToFit().frame(width: 40, height: 40)
                    detail(day).font(.subheadline).foregroundStyle(UPalette.ink)
                        .fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 0)
                }
                .padding(.horizontal, 12).padding(.vertical, 10)
                .background(Color.white.opacity(0.04), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                .padding(.top, 2)
            }
        }
        .padding(.horizontal, 12).padding(.top, 16).padding(.bottom, 12)
        .background(UTones.of(.rest).card, in: RoundedRectangle(cornerRadius: 26, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 26, style: .continuous).strokeBorder(Color.white.opacity(0.06), lineWidth: 1) }
        .onAppear {
            if reduceMotion { grown = true } else { withAnimation(.spring(response: 0.7, dampingFraction: 0.8).delay(0.15)) { grown = true } }
        }
    }

    private func detail(_ day: Day) -> Text {
        if day.today { return Text("u.wood.today") }
        let date = Text(day.date, format: .dateTime.weekday(.abbreviated).day().month(.abbreviated))
        guard let gain = day.gain else { return date }
        return date + Text(verbatim: " · " + UnrotFormat.short(minutes: gain))
    }

    @ViewBuilder
    private func column(index: Int, day: Day?, top: Int) -> some View {
        let isPicked = index == picked && day != nil
        let barArea: CGFloat = 118
        VStack(spacing: 4) {
            Text(verbatim: day.flatMap { $0.today ? nil : $0.gain }.map { $0 > 0 ? UnrotFormat.short(minutes: $0) : " " } ?? " ")
                .font(.caption2.weight(.semibold)).lineLimit(1).minimumScaleFactor(0.7)
                .foregroundStyle(isPicked ? UPalette.gold : UPalette.dim)
            ZStack(alignment: .bottom) {
                Color.clear.frame(height: barArea + 30)
                if let day {
                    let share = day.today ? 0.22 : min(1, max(0.04, Double(day.gain ?? 0) / Double(top)))
                    let height = barArea * (grown ? share : 0.02)
                    UnevenRoundedRectangle(topLeadingRadius: 10, bottomLeadingRadius: 5, bottomTrailingRadius: 5, topTrailingRadius: 10, style: .continuous)
                        .fill(isPicked || day.today
                              ? LinearGradient(colors: [UPalette.goldLight, UPalette.gold, UPalette.goldDeep], startPoint: .top, endPoint: .bottom)
                              : LinearGradient(colors: [Color(red: 0.29, green: 0.275, blue: 0.22), Color(red: 0.165, green: 0.16, blue: 0.145)], startPoint: .top, endPoint: .bottom))
                        .frame(width: 30, height: height)
                    Image(day.art).resizable().scaledToFit()
                        .frame(width: isPicked ? 38 : 32, height: isPicked ? 38 : 32)
                        .offset(y: -(height - 5))
                } else {
                    RoundedRectangle(cornerRadius: 10, style: .continuous).strokeBorder(Color.white.opacity(0.12), lineWidth: 1.5)
                        .frame(width: 26, height: 18)
                }
            }
            Text(UnrotFormat.lastDays(7, now: now)[index], format: .dateTime.weekday(.narrow))
                .font(.caption2.weight(.semibold)).foregroundStyle(isPicked ? UPalette.ink : UPalette.dim.opacity(0.7))
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 4)
        .background(isPicked ? Color.white.opacity(0.045) : .clear, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .contentShape(Rectangle())
        .onTapGesture {
            guard day != nil, picked != index else { return }
            picked = index
            UISelectionFeedbackGenerator().selectionChanged()
        }
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(isPicked ? [.isButton, .isSelected] : .isButton)
    }
}

/// The seed box: every kind of tree on the way, the earned ones in colour and the
/// next one waiting, with how far it is. Something close to look forward to.
struct UnrotSeedBoxCard: View {
    let day: Int
    @State private var beat = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let kinds = WoodLayout.kinds
        let next = kinds.first { $0.day > day }
        VStack(spacing: 12) {
            if let next {
                let before = kinds.last { $0.day <= max(1, day) }?.day ?? 1
                let part = min(1, max(0.02, Double(day - before) / Double(max(1, next.day - before))))
                HStack(spacing: 12) {
                    Image("tree_" + next.name).resizable().scaledToFit().saturation(0).opacity(0.55)
                        .frame(width: 44, height: 44).frame(width: 52, height: 52)
                        .background(Color.white.opacity(0.05), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                    VStack(alignment: .leading, spacing: 7) {
                        Text(verbatim: "\(day) / \(next.day)").font(.uDisplay(20, weight: .medium)).foregroundStyle(UPalette.ink)
                        GeometryReader { geo in
                            ZStack(alignment: .leading) {
                                Capsule().fill(UTones.of(.rest).track)
                                Capsule().fill(LinearGradient(colors: [UPalette.goldDeep, UPalette.goldLight], startPoint: .leading, endPoint: .trailing))
                                    .frame(width: geo.size.width * part)
                            }
                        }
                        .frame(height: 5)
                    }
                }
                .padding(.horizontal, 4)
            }
            HStack(spacing: 0) {
                ForEach(kinds, id: \.name) { kind in
                    let won = day >= kind.day, isNext = kind.name == next?.name
                    VStack(spacing: 3) {
                        ZStack {
                            if isNext && !reduceMotion {
                                Circle().strokeBorder(UPalette.gold, lineWidth: 1.5).frame(width: 44, height: 44)
                                    .scaleEffect(beat ? 1.45 : 1).opacity(beat ? 0 : 0.8)
                            }
                            Circle().fill(won ? UPalette.gold.opacity(0.22) : UTones.of(.rest).raised).frame(width: 44, height: 44)
                                .overlay { Circle().strokeBorder(won ? UPalette.gold : isNext ? UPalette.gold.opacity(0.7) : Color.white.opacity(0.08), lineWidth: 1.5) }
                            Image("tree_" + kind.name).resizable().scaledToFit().frame(width: 34, height: 34)
                                .saturation(won ? 1 : 0).opacity(won ? 1 : isNext ? 0.7 : 0.4)
                        }
                        Text(verbatim: "\(kind.day)").font(.uDisplay(15, weight: .medium))
                            .foregroundStyle(won ? UPalette.gold : isNext ? UPalette.ink : UPalette.dim)
                    }
                    .frame(maxWidth: .infinity)
                }
            }
        }
        .padding(.horizontal, 12).padding(.vertical, 14)
        .background(UTones.of(.rest).card, in: RoundedRectangle(cornerRadius: 24, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 24, style: .continuous).strokeBorder(Color.white.opacity(0.06), lineWidth: 1) }
        .accessibilityElement(children: .combine)
        .onAppear {
            guard !reduceMotion else { return }
            withAnimation(.easeOut(duration: 2).repeatForever(autoreverses: false)) { beat = true }
        }
    }
}

