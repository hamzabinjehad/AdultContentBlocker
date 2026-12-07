import SwiftUI
import WidgetKit

/// Today's tree on the Home Screen. Reads only the snapshot the app writes.
struct UnrotEntry: TimelineEntry {
    let date: Date
    let snapshot: WidgetSnapshot?
}

struct UnrotProvider: TimelineProvider {
    static let sample = WidgetSnapshot(givenBack: 710, day: 9, crackedAt: 0, sealedAt: 0, brokenAt: 0,
                                       sealedDay: nil, night: false, updated: Date(), kind: "olive", planted: 8, dayEnd: 0)

    func placeholder(in context: Context) -> UnrotEntry { UnrotEntry(date: Date(), snapshot: Self.sample) }

    func getSnapshot(in context: Context, completion: @escaping (UnrotEntry) -> Void) {
        completion(UnrotEntry(date: Date(), snapshot: context.isPreview ? Self.sample : load() ?? Self.sample))
    }

    /// Today's tree grows with the clock, so there is an entry at each stage hour and at the day's end,
    /// plus the glass's own changes (a crack's window closing). The app reloads on every open.
    func getTimeline(in context: Context, completion: @escaping (Timeline<UnrotEntry>) -> Void) {
        let now = Date()
        let snapshot = load()
        var dates = [now]
        if let snapshot {
            dates += snapshot.treeChanges(after: now)
            if let change = snapshot.nextChange(after: now) { dates.append(change) }
        }
        let midnight = Calendar.current.startOfDay(for: now.addingTimeInterval(86400))
        dates.append(midnight)
        let entries = Set(dates).sorted().map { UnrotEntry(date: $0, snapshot: snapshot) }
        completion(Timeline(entries: entries, policy: .after((entries.last?.date ?? midnight).addingTimeInterval(3600))))
    }

    private func load() -> WidgetSnapshot? {
        guard let data = UserDefaults(suiteName: Edition.appGroup)?.data(forKey: WidgetSnapshot.key) else { return nil }
        return try? JSONDecoder().decode(WidgetSnapshot.self, from: data)
    }
}

/// Today's tree (a tree a day) on the Home Screen: the jar with today's tree, its name and stage,
/// and how many trees the forest holds. Never anything about adult content, and never a dry tree.
struct UnrotWidgetView: View {
    let entry: UnrotEntry
    @Environment(\.widgetFamily) private var family

    private var kind: String { entry.snapshot?.kind ?? "oak" }
    private var planted: Int { entry.snapshot?.planted ?? 0 }
    private var stage: Int { entry.snapshot?.treeStage(at: entry.date) ?? 0 }
    private var glass: GlassState { entry.snapshot?.glass(at: entry.date) ?? GlassState(look: .clear, sealLeft: 0) }
    /// The painted jar only for a broken glass; otherwise today's own tree, with a crack or a gold
    /// seal drawn over it (never a fixed sprout painting).
    private var glassArt: String? { glass.look == .broken ? TreeRuns.glassArt(look: glass.look, night: false) : nil }
    private var night: Bool { entry.snapshot?.night ?? false }

    private var kindName: Text { Text(key("u.wood.kind.", kind)) }
    private var kindLow: Text { Text(key("u.tree.low.", kind)) }
    private var endName: Text { Text(key("u.tree.end.", entry.snapshot?.dayEnd ?? 0)) }

    /// "Oak seed", "Young oak tree", "Oak tree"; the glass's own word while it is cracked or sealed.
    private var stageName: Text {
        switch glass.look {
        case .cracked: return Text("u.glass.cracked")
        case .gold: return Text("u.glass.gold")
        case .broken, .clear:
            switch stage {
            case ..<1: return Text("u.tree.plaque.seed \(kindName)")
            case 1: return Text("u.tree.plaque.sprout \(kindName)")
            case 2: return Text("u.tree.plaque.sapling \(kindName)")
            case 3: return Text("u.tree.plaque.young \(kindLow)")
            default: return Text("u.tree.plaque.full \(kindName)")
            }
        }
    }

    /// "12 trees in your forest", or before the first one "Your forest".
    private var forestLine: Text {
        switch planted {
        case ..<1: return Text("u.forest.rowNone")
        case 1: return Text("u.forest.rowOne")
        default: return Text("u.forest.row \(planted)")
        }
    }

    var body: some View {
        switch family {
        case .accessoryCircular, .accessoryRectangular, .accessoryInline:
            lockScreen.widgetURL(UnrotLink.breathe.url).modifier(ClearBackground())
        default:
            homeScreen
        }
    }

    /// Lock Screen: the day from seed to full tree as a ring, and the forest. Tapping opens Breathe.
    @ViewBuilder private var lockScreen: some View {
        let part = Double(stage) / Double(max(1, TreeRuns.lastStage))
        switch family {
        case .accessoryCircular:
            Gauge(value: part) {
                Image(systemName: "leaf.fill")
            } currentValueLabel: {
                Text(verbatim: "\(planted)").minimumScaleFactor(0.5)
            }
            .gaugeStyle(.accessoryCircular)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(forestLine)
        case .accessoryInline:
            Label { forestLine } icon: { Image(systemName: "leaf.fill") }
        default:
            VStack(alignment: .leading, spacing: 1) {
                HStack(spacing: 4) {
                    Image(systemName: "leaf.fill")
                    stageName.font(.caption2.weight(.heavy)).textCase(.uppercase)
                }
                forestLine.font(.headline).minimumScaleFactor(0.7).lineLimit(1)
                Text("u.widget.tapBreathe").font(.caption2).foregroundStyle(.secondary)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private var homeScreen: some View {
        Group {
            if entry.snapshot == nil {
                VStack(spacing: 6) {
                    Image("glass_seed").resizable().scaledToFit()
                    Text("u.widget.open").font(.caption2).foregroundStyle(.white.opacity(0.8))
                        .multilineTextAlignment(.center)
                }
            } else if family == .systemMedium {
                HStack(spacing: 12) {
                    picture
                    VStack(alignment: .leading, spacing: 4) { words; next }
                    Spacer(minLength: 0)
                }
            } else {
                VStack(spacing: 2) {
                    picture.frame(maxHeight: 90)
                    words.multilineTextAlignment(.center)
                }
            }
        }
        .modifier(WidgetBackground())
    }

    /// The jar: the glass's own painting while it has something to say, else today's tree in the clear jar.
    private var picture: some View {
        Group {
            if let glassArt {
                Image(glassArt).resizable().scaledToFit()
            } else {
                GeometryReader { geo in
                    let side = min(geo.size.width, geo.size.height)
                    let scale: CGFloat = [0.30, 0.31, 0.34, 0.37, 0.40][max(0, min(TreeRuns.lastStage, stage))]
                    ZStack(alignment: .topLeading) {
                        Image("glass_empty").resizable().scaledToFill().frame(width: side, height: side)
                        Image(TreeRuns.treeArt(kind: kind, stage: stage)).resizable().scaledToFit()
                            .frame(width: side * scale, height: side * scale)
                            .offset(x: side * (0.5 - scale / 2), y: side * (0.735 - scale))
                        Image("glass_dome").resizable().scaledToFill().frame(width: side, height: side)
                            .blendMode(.screen).opacity(0.55)
                        if glass.look == .cracked || glass.look == .gold { crack(side: side, gold: glass.look == .gold) }
                    }
                    .frame(width: side, height: side)
                    .colorMultiply(night ? Color(red: 0.70, green: 0.77, blue: 1.0) : .white)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
                .aspectRatio(1, contentMode: .fit)
            }
        }
        // A soft round fade that scales with the widget, so the painting's square never shows.
        .mask(Circle().padding(6).blur(radius: 7))
        .accessibilityHidden(true)
    }

    /// The dome's crack over the tree: thin white lines, or gold once sealed (the app's GlassCracks, still).
    private func crack(side: CGFloat, gold: Bool) -> some View {
        var path = Path()
        for line in TreeRuns.crackLines {
            guard let first = line.first else { continue }
            path.move(to: CGPoint(x: first.0 * side, y: first.1 * side))
            for point in line.dropFirst() { path.addLine(to: CGPoint(x: point.0 * side, y: point.1 * side)) }
        }
        let tint = gold ? Color(red: 0.945, green: 0.812, blue: 0.525) : Color.white.opacity(0.7)
        return path.stroke(tint, style: StrokeStyle(lineWidth: max(1, side * (gold ? 0.012 : 0.007)), lineCap: .round, lineJoin: .round))
            .shadow(color: gold ? tint.opacity(0.9) : .clear, radius: side * 0.015)
            .frame(width: side, height: side)
    }

    private var words: some View {
        VStack(alignment: family == .systemMedium ? .leading : .center, spacing: 1) {
            stageName.font(.caption2.weight(.heavy)).textCase(.uppercase)
                .foregroundStyle(Color(red: 1, green: 0.875, blue: 0.541))
                .lineLimit(1).minimumScaleFactor(0.7)
            if planted > 0 {
                Text(verbatim: "\(planted)")
                    .font(.system(size: family == .systemMedium ? 30 : 20, weight: .semibold, design: .serif))
                    .foregroundStyle(Color(red: 0.965, green: 0.933, blue: 0.867))
                    .minimumScaleFactor(0.6).lineLimit(1)
                Text(planted == 1 ? "u.forest.stat.plantedOne" : "u.forest.stat.planted").font(.caption2)
                    .foregroundStyle(Color(red: 0.663, green: 0.616, blue: 0.525))
            } else {
                Text("u.pr.firstTree")
                    .font(.system(size: family == .systemMedium ? 22 : 16, weight: .semibold, design: .serif))
                    .foregroundStyle(Color(red: 0.965, green: 0.933, blue: 0.867))
                    .minimumScaleFactor(0.6).lineLimit(1)
            }
        }
    }

    /// When today's tree changes next: it sprouts, grows full, or is planted when the day ends.
    @ViewBuilder private var next: some View {
        let muted = Color(red: 0.663, green: 0.616, blue: 0.525)
        let sprouts = hourText(TreeRuns.stageHour(1)), full = hourText(TreeRuns.stageHour(TreeRuns.lastStage))
        if glass.look == .cracked {
            Text("u.glass.sealButton").font(.caption2.weight(.semibold))
                .foregroundStyle(Color(red: 1, green: 0.875, blue: 0.541))
        } else if stage <= 0 {
            Text("u.tree.line.seed \(sprouts) \(endName)").font(.caption2).foregroundStyle(muted)
        } else if stage < TreeRuns.lastStage {
            Text("u.tree.line.grow \(full) \(endName)").font(.caption2).foregroundStyle(muted)
        } else {
            Text("u.tree.sub.full \(kindName) \(endName)").font(.caption2).foregroundStyle(muted)
        }
    }

    /// A key built from a prefix and a value ("u.wood.kind." + "oak"); the app's own `uKey` is not in this target.
    private func key(_ prefix: String, _ value: CustomStringConvertible) -> LocalizedStringKey {
        LocalizedStringKey(prefix + value.description)
    }

    private func hourText(_ hour: Int) -> String {
        (Calendar.current.date(bySettingHour: hour, minute: 0, second: 0, of: entry.date) ?? entry.date).formatted(.dateTime.hour())
    }
}

/// The warm room behind the glass, on iOS 17's widget background when available.
private struct WidgetBackground: ViewModifier {
    private var room: some View {
        RadialGradient(colors: [Color(red: 0.227, green: 0.157, blue: 0.063), Color(red: 0.071, green: 0.047, blue: 0.024)],
                       center: UnitPoint(x: 0.5, y: 0.2), startRadius: 0, endRadius: 200)
    }
    func body(content: Content) -> some View {
        if #available(iOS 17.0, *) {
            content.containerBackground(for: .widget) { room }
        } else {
            content.padding().background(room)
        }
    }
}

/// Lock Screen widgets take the system's own backdrop.
private struct ClearBackground: ViewModifier {
    func body(content: Content) -> some View {
        if #available(iOS 17.0, *) {
            content.containerBackground(for: .widget) { Color.clear }
        } else {
            content
        }
    }
}

/// Part of UnrotWidgets (UnlureFireWidget.swift), beside the streak fire.
struct UnrotWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "UnrotSprout", provider: UnrotProvider()) { entry in
            UnrotWidgetView(entry: entry)
        }
        .configurationDisplayName(Text("u.widget.name"))
        .description(Text("u.widget.description"))
        .supportedFamilies([.systemSmall, .systemMedium, .accessoryCircular, .accessoryRectangular, .accessoryInline])
    }
}
