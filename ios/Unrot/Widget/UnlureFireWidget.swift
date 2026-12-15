import SwiftUI
import WidgetKit
#if canImport(ActivityKit)
import ActivityKit
#endif

/*
 * The streak fire outside the app (design/unlure-streak-2026-12-07/BUILD-v2.md, 4 and 5):
 * the "UnlureFire" widget (Home Screen small, Lock Screen circle and line) and the fire at night
 * Live Activity. Only the number, the fire and "days strong": never what is blocked, never emoji.
 */

struct UnlureFireEntry: TimelineEntry {
    let date: Date
    let run: Int
    let today: StreakFire.Today
    /// False until the app has written its first fire.
    let known: Bool
}

struct UnlureFireProvider: TimelineProvider {
    static let sample = UnlureFireEntry(date: Date(), run: 23, today: .clean, known: true)

    func placeholder(in context: Context) -> UnlureFireEntry { Self.sample }

    func getSnapshot(in context: Context, completion: @escaping (UnlureFireEntry) -> Void) {
        completion(context.isPreview ? Self.sample : entry(at: Date(), load()) ?? Self.sample)
    }

    /// Now, then each day's end for two days: the run grows at midnight on its own.
    func getTimeline(in context: Context, completion: @escaping (Timeline<UnlureFireEntry>) -> Void) {
        let now = Date()
        let snapshot = load()
        let first = StreakFire.dayEnds(after: now, dayEndHour: snapshot?.dayEnd ?? 0)
        let second = StreakFire.dayEnds(after: first.addingTimeInterval(60), dayEndHour: snapshot?.dayEnd ?? 0)
        let dates = [now, first.addingTimeInterval(1), second.addingTimeInterval(1)]
        let entries = dates.map { entry(at: $0, snapshot) ?? UnlureFireEntry(date: $0, run: 0, today: .clean, known: false) }
        completion(Timeline(entries: entries, policy: .after(second.addingTimeInterval(60))))
    }

    private func entry(at date: Date, _ snapshot: WidgetSnapshot?) -> UnlureFireEntry? {
        guard let fire = snapshot?.fire(at: date) else { return nil }
        return UnlureFireEntry(date: date, run: fire.run, today: fire.today, known: true)
    }

    private func load() -> WidgetSnapshot? {
        guard let data = UserDefaults(suiteName: Edition.appGroup)?.data(forKey: WidgetSnapshot.key) else { return nil }
        return try? JSONDecoder().decode(WidgetSnapshot.self, from: data)
    }
}

struct UnlureFireWidgetView: View {
    let entry: UnlureFireEntry
    @Environment(\.widgetFamily) private var family

    private var look: FireLook { FireLook.of(run: entry.run, today: entry.today) }
    private var ink: Color { look.lit ? look.ink : FireLook.color(0x9A948D) }

    var body: some View {
        switch family {
        case .accessoryCircular:
            VStack(spacing: 0) {
                FireView(look: look, size: 20, live: false)
                Text(verbatim: "\(entry.run)")
                    .font(.system(size: 17, weight: .heavy, design: .rounded)).monospacedDigit()
                    .minimumScaleFactor(0.5).lineLimit(1)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(verbatim: StreakFire.daysStrong(entry.run)))
            .widgetURL(UnrotLink.home.url)
            .modifier(FireWidgetBackground(clear: true))
        case .accessoryInline:
            Text(verbatim: entry.run > 0 ? StreakFire.daysStrong(entry.run) : lang("Light your fire", de: "Entfache dein Feuer"))
                .widgetURL(UnrotLink.home.url)
                .modifier(FireWidgetBackground(clear: true))
        default:
            VStack(spacing: 2) {
                FireView(look: look, size: 62, live: false)
                Text(verbatim: "\(entry.run)")
                    .font(.system(size: 34, weight: .heavy, design: .rounded)).monospacedDigit()
                    .foregroundStyle(ink)
                    .minimumScaleFactor(0.5).lineLimit(1)
                Text(verbatim: entry.known ? tierName : lang("Open Unlure", de: "Unlure öffnen"))
                    .font(.caption2.weight(.heavy)).textCase(.uppercase)
                    .foregroundStyle(.white.opacity(0.6))
                    .lineLimit(1).minimumScaleFactor(0.7)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(verbatim: StreakFire.daysStrong(entry.run)))
            .widgetURL(UnrotLink.home.url)
            .modifier(FireWidgetBackground(clear: false))
        }
    }

    private var tierName: String {
        switch look {
        case .rest: return lang("Rest day", de: "Ruhetag")
        case .out: return lang("Goes out tonight", de: "Erlischt heute Nacht")
        case .tier(let t): return t.name
        }
    }
}

/// The night room behind the fire; Lock Screen widgets take the system's own backdrop.
private struct FireWidgetBackground: ViewModifier {
    let clear: Bool
    private var room: some View {
        RadialGradient(colors: [Color(red: 0.2, green: 0.1, blue: 0.04), Color(red: 0.06, green: 0.04, blue: 0.03)],
                       center: UnitPoint(x: 0.5, y: 0.45), startRadius: 0, endRadius: 110)
    }
    func body(content: Content) -> some View {
        if #available(iOS 17.0, *) {
            content.containerBackground(for: .widget) { if clear { Color.clear } else { room } }
        } else if clear {
            content
        } else {
            content.padding().background(room)
        }
    }
}

struct UnlureFireWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "UnlureFire", provider: UnlureFireProvider()) { entry in
            UnlureFireWidgetView(entry: entry)
        }
        .configurationDisplayName(Text(verbatim: lang("Streak fire", de: "Streak-Feuer")))
        .description(Text(verbatim: lang("Your fire and your days.", de: "Dein Feuer und deine Tage.")))
        .supportedFamilies([.systemSmall, .accessoryCircular, .accessoryInline])
    }
}

// MARK: - Fire at night

#if canImport(ActivityKit)
@available(iOS 16.1, *)
struct UnlureFireLiveWidget: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: UnlureFireAttributes.self) { context in
            FireLiveLockView(state: context.state)
                .activityBackgroundTint(Color(red: 0.08, green: 0.06, blue: 0.05).opacity(0.85))
                .activitySystemActionForegroundColor(.white)
        } dynamicIsland: { context in
            let s = context.state
            let look = FireLiveLockView.look(s)
            return DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    FireView(look: look, size: 40, live: false).padding(.leading, 4)
                }
                DynamicIslandExpandedRegion(.center) {
                    Text(verbatim: s.run == 1 ? lang("1 day", de: "1 Tag") : lang("\(s.run) days", de: "\(s.run) Tage"))
                        .font(.system(size: 24, weight: .heavy, design: .rounded)).monospacedDigit()
                        .foregroundStyle(FireLiveLockView.ink(look))
                }
                DynamicIslandExpandedRegion(.trailing) {
                    Text(timerInterval: s.from...s.ends, countsDown: true)
                        .font(.system(.title3, design: .rounded).weight(.heavy)).monospacedDigit()
                        .multilineTextAlignment(.trailing).frame(maxWidth: 80)
                }
                DynamicIslandExpandedRegion(.bottom) {
                    Text(verbatim: StreakFire.countsInLine(run: s.run, today: StreakFire.Today(rawValue: s.today) ?? .clean))
                        .font(.caption.weight(.semibold)).foregroundStyle(.white.opacity(0.7))
                }
            } compactLeading: {
                FireView(look: look, size: 16, live: false)
            } compactTrailing: {
                Text(verbatim: "\(s.run)").font(.system(.subheadline, design: .rounded).weight(.heavy)).monospacedDigit()
                    .foregroundStyle(FireLiveLockView.ink(look))
            } minimal: {
                FireView(look: look, size: 16, live: false)
            }
            .widgetURL(UnrotLink.home.url)
        }
    }
}

/// The lock screen: the fire, "23 days", "Day 24 counts in" and the countdown, with a bar.
@available(iOS 16.1, *)
struct FireLiveLockView: View {
    let state: UnlureFireAttributes.ContentState

    static func look(_ s: UnlureFireAttributes.ContentState) -> FireLook {
        FireLook.of(run: s.run, today: StreakFire.Today(rawValue: s.today) ?? .clean)
    }
    static func ink(_ look: FireLook) -> Color { look.lit ? look.ink : FireLook.color(0xC9C3BC) }

    var body: some View {
        let look = Self.look(state)
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 12) {
                FireView(look: look, size: 40, live: false)
                VStack(alignment: .leading, spacing: 2) {
                    Text(verbatim: state.run == 1 ? lang("1 day", de: "1 Tag") : lang("\(state.run) days", de: "\(state.run) Tage"))
                        .font(.system(size: 24, weight: .heavy, design: .rounded)).monospacedDigit()
                        .foregroundStyle(Self.ink(look))
                    Text(verbatim: StreakFire.countsInLine(run: state.run, today: StreakFire.Today(rawValue: state.today) ?? .clean))
                        .font(.subheadline.weight(.semibold)).foregroundStyle(.white.opacity(0.72))
                }
                Spacer(minLength: 0)
                Text(timerInterval: state.from...state.ends, countsDown: true)
                    .font(.system(size: 26, weight: .heavy, design: .rounded)).monospacedDigit()
                    .foregroundStyle(.white)
                    .multilineTextAlignment(.trailing)
                    .frame(maxWidth: 110, alignment: .trailing)
            }
            ProgressView(timerInterval: state.from...state.ends, countsDown: false) { EmptyView() } currentValueLabel: { EmptyView() }
                .tint(FireLook.orange)
        }
        .padding(16)
    }
}
#endif

@main
struct UnrotWidgets: WidgetBundle {
    var body: some Widget {
        UnrotWidget()
        UnlureFireWidget()
        UnlureLinesWidget()
        #if canImport(ActivityKit)
        if #available(iOS 16.1, *) {
            UnlureFireLiveWidget()
        }
        #endif
    }
}
