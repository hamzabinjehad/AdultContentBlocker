import AVFoundation
import SwiftUI
import UIKit
import UniformTypeIdentifiers
import UserNotifications
#if canImport(ActivityKit)
import ActivityKit
#endif

/*
 * The streak fire, part two (design/unlure-streak-2026-12-07/BUILD-v2.md): the chime, the quick
 * look on Today, the story card, the evening reminder and the fire at night (Live Activity).
 * Only the number, the fire and "days strong" ever leave the app: never what is blocked.
 *
 * Wording is plain English in Swift (`Text(verbatim:)`), as in UnrotStreakFire.swift.
 *
 * Screenshots (Debug builds only), with `-unrot-demo fire`:
 *   -unrot-fire quicklook | story | settings | live
 */

// MARK: - Settings

enum UnlureFireSettings {
    /// "Streak sounds": on unless turned off.
    static let soundsKey = "unrot.fire.sounds"
    /// "Evening reminder": off until turned on.
    static let eveningKey = "unrot.fire.evening"
    /// "Fire at night": off until turned on.
    static let nightKey = "unrot.fire.night"

    static var sounds: Bool { UserDefaults.standard.object(forKey: soundsKey) as? Bool ?? true }
    static var evening: Bool { UserDefaults.standard.bool(forKey: eveningKey) }
    static var night: Bool { UserDefaults.standard.bool(forKey: nightKey) }
}

// MARK: - Sound

/// The streak chime (sound/streak_chime.wav, our own): a soft whoosh, then two notes. Plays on the
/// ambient session, so the ringer switch silences it and music keeps playing.
@MainActor
final class UnlureFireSound {
    static let shared = UnlureFireSound()
    private var player: AVAudioPlayer?

    func play() {
        guard UnlureFireSettings.sounds else { return }
        if player == nil {
            guard let url = Bundle.main.url(forResource: "streak_chime", withExtension: "wav") else { return }
            player = try? AVAudioPlayer(contentsOf: url)
            player?.volume = 0.8
            player?.prepareToPlay()
        }
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.ambient, mode: .default, options: [.mixWithOthers])
        try? session.setActive(true)
        player?.currentTime = 0
        player?.play()
    }
}

// MARK: - Evening reminder

/// One line at 21:30, rewritten on every open: tonight's with the number, later nights' without.
/// Opening the app after 21:00 leaves tonight's out.
enum UnlureFireEvening {
    static func reschedule(on: Bool, run: Int, now: Date = Date(), center: UNUserNotificationCenter = .current()) async {
        let pending = await center.pendingNotificationRequests().map(\.identifier).filter { $0.hasPrefix(StreakFire.eveningPrefix) }
        center.removePendingNotificationRequests(withIdentifiers: pending)
        guard on else { return }
        for evening in StreakFire.eveningPlan(now: now, run: run) {
            let content = UNMutableNotificationContent()
            content.title = Edition.displayName
            content.body = evening.body
            content.threadIdentifier = "unlure.fire"
            let trigger = UNCalendarNotificationTrigger(dateMatching: evening.date, repeats: false)
            try? await center.add(UNNotificationRequest(identifier: evening.id, content: content, trigger: trigger))
        }
    }
}

// MARK: - Fire at night (Live Activity)

enum UnlureFireLive {
    /// Whether the system lets this app show Live Activities at all.
    static var allowed: Bool {
        #if canImport(ActivityKit)
        if #available(iOS 16.1, *) { return ActivityAuthorizationInfo().areActivitiesEnabled }
        #endif
        return false
    }

    /// Starts, updates or ends the fire at night: on, between 20:00 and the day's end. `force`
    /// starts it at any hour (screenshots).
    static func sync(on: Bool, fire: StreakFire.Read, dayEndHour: Int, now: Date = Date(), force: Bool = false) {
        #if canImport(ActivityKit)
        guard #available(iOS 16.1, *) else { return }
        let activities = Activity<UnlureFireAttributes>.activities
        guard on, allowed, force || StreakFire.isNight(now, dayEndHour: dayEndHour) else {
            for activity in activities { end(activity) }
            return
        }
        let ends = StreakFire.dayEnds(after: now, dayEndHour: dayEndHour)
        // The bar runs from 20:00 to the day's end.
        let from = min(now, ends.addingTimeInterval(-Double(24 - StreakFire.nightStartHour + max(0, dayEndHour)) * 3600))
        let state = UnlureFireAttributes.ContentState(run: fire.run, today: fire.todayWill.rawValue, ends: ends, from: from)
        var kept = false
        for activity in activities {
            if !kept && activity.attributes.day == fire.today && activity.activityState == .active {
                kept = true
                Task {
                    if #available(iOS 16.2, *) {
                        await activity.update(ActivityContent(state: state, staleDate: ends))
                    } else {
                        await activity.update(using: state)
                    }
                }
            } else {
                end(activity)
            }
        }
        guard !kept else { return }
        let attributes = UnlureFireAttributes(day: fire.today)
        if #available(iOS 16.2, *) {
            _ = try? Activity.request(attributes: attributes, content: ActivityContent(state: state, staleDate: ends), pushType: nil)
        } else {
            _ = try? Activity.request(attributes: attributes, contentState: state, pushType: nil)
        }
        #endif
    }

    #if canImport(ActivityKit)
    @available(iOS 16.1, *)
    private static func end(_ activity: Activity<UnlureFireAttributes>) {
        Task {
            if #available(iOS 16.2, *) {
                await activity.end(nil, dismissalPolicy: .immediate)
            } else {
                await activity.end(using: nil, dismissalPolicy: .immediate)
            }
        }
    }
    #endif
}

// MARK: - Quick look

/// Tapping the fire on Today: a small card with this week, when today counts and the rest days.
struct UnrotFireQuickLook: View {
    let fire: StreakFire.Read
    let now: Date
    let dayEndHour: Int
    let onSeeStreak: () -> Void

    var body: some View {
        let look = FireLook.of(fire)
        let ends = StreakFire.dayEnds(after: now, dayEndHour: dayEndHour)
        let dayLength = ends.timeIntervalSince(ends.addingTimeInterval(-86400))
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 12) {
                FireView(look: look, size: 46)
                VStack(alignment: .leading, spacing: 3) {
                    Text(verbatim: fire.run == 1 ? lang("1 day", de: "1 Tag") : lang("\(fire.run) days", de: "\(fire.run) Tage"))
                        .font(.system(size: 28, weight: .heavy, design: .rounded)).monospacedDigit()
                        .foregroundStyle(look.lit ? look.ink : FireLook.color(0x9A948D))
                    Text(verbatim: StreakFire.tierLine(run: fire.run))
                        .font(.subheadline.weight(.semibold)).foregroundStyle(.white.opacity(0.62))
                }
                Spacer(minLength: 0)
            }
            .accessibilityElement(children: .combine)
            FireWeekRow(fire: fire)
            VStack(alignment: .leading, spacing: 8) {
                (Text(verbatim: "\(StreakFire.countsAt(dayEndHour: dayEndHour)) · ").foregroundColor(.white.opacity(0.75))
                 + Text(verbatim: lang("\(StreakFire.timeLeft(from: now, to: ends)) left", de: "noch \(StreakFire.timeLeft(from: now, to: ends))")).bold())
                    .font(.subheadline)
                FireBar(value: 1 - ends.timeIntervalSince(now) / dayLength)
            }
            HStack {
                HStack(spacing: 6) {
                    FireView(look: .rest, size: 16, live: false)
                    Text(verbatim: fire.daysToRest == nil ? lang("One-slip grace ready", de: "Schonfrist bereit") : lang("Stay clean \(fire.daysToRest ?? 0) more days", de: "Bleib noch \(fire.daysToRest ?? 0) Tage sauber"))
                        .font(.subheadline.weight(.semibold)).foregroundStyle(.white.opacity(0.8))
                }
                .accessibilityElement(children: .combine)
                Spacer()
                Button(action: onSeeStreak) {
                    HStack(spacing: 3) {
                        Text(verbatim: lang("See streak", de: "Streak ansehen"))
                        Image(systemName: "chevron.right").font(.footnote.weight(.heavy))
                    }
                    .font(.subheadline.weight(.heavy)).foregroundStyle(FireLook.orange)
                    .frame(minHeight: 44).contentShape(Rectangle())
                }
                .buttonStyle(UPressStyle())
            }
        }
        .padding(.horizontal, 20).padding(.top, 26).padding(.bottom, 8)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .background(Color(red: 0.09, green: 0.082, blue: 0.08).ignoresSafeArea())
        .preferredColorScheme(.dark)
        .presentationDetents([.height(340)])
        .presentationDragIndicator(.visible)
    }
}

/// This week, Monday to Sunday: clean days ticked, a rest day blue, an out day grey, today ringed.
struct FireWeekRow: View {
    let fire: StreakFire.Read
    var body: some View {
        let weekday = Calendar.current.component(.weekday, from: TreeRuns.date(ofDay: fire.today))
        let monday = fire.today - (weekday + 5) % 7
        HStack(spacing: 0) {
            ForEach(0..<7, id: \.self) { i in
                let day = monday + i
                VStack(spacing: 5) {
                    Text(verbatim: String(TreeRuns.date(ofDay: day).formatted(.dateTime.weekday(.narrow))))
                        .font(.caption2.weight(.heavy)).foregroundStyle(.white.opacity(day == fire.today ? 1 : 0.55))
                    mark(day)
                }
                .frame(maxWidth: .infinity)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: lang("This week: \((0..<7).filter { fire.cleanDays.contains(monday + $0) }.count) clean days", de: "Diese Woche: \((0..<7).filter { fire.cleanDays.contains(monday + $0) }.count) saubere Tage")))
    }

    @ViewBuilder private func mark(_ day: Int) -> some View {
        let size: CGFloat = 30
        if fire.cleanDays.contains(day) {
            Circle().fill(FireLook.orange).frame(width: size, height: size)
                .overlay(Image(systemName: "checkmark").font(.caption.weight(.black)).foregroundStyle(.white))
        } else if fire.restDays.contains(day) {
            Circle().fill(FireLook.ice).frame(width: size, height: size)
                .overlay(Image(systemName: "snowflake").font(.caption.weight(.black)).foregroundStyle(.white))
        } else if fire.outDays.contains(day) {
            Circle().fill(FireLook.ash).frame(width: size, height: size)
        } else if day == fire.today {
            Circle().strokeBorder(FireLook.orange, lineWidth: 2.5).frame(width: size, height: size)
        } else {
            Circle().fill(Color.white.opacity(0.08)).frame(width: size, height: size)
        }
    }
}

// MARK: - Story card

/// The 9:16 share image (1080 x 1920 at 3x): night tinted by the fire's colour, the fire, the
/// number and "days strong". Nothing else.
struct FireStoryCard: View {
    let run: Int
    static let size = CGSize(width: 360, height: 640)

    var body: some View {
        let look = FireLook.tier(StreakFire.tier(run))
        let c = look.palette
        ZStack {
            Color(red: 0.03, green: 0.035, blue: 0.06)
            LinearGradient(colors: [c[0].opacity(0.34), c[0].opacity(0.08)], startPoint: .top, endPoint: .bottom)
            RadialGradient(colors: [c[1].opacity(0.5), c[1].opacity(0)], center: UnitPoint(x: 0.5, y: 0.4),
                           startRadius: 0, endRadius: 250)
            sparks(c[3])
            VStack(spacing: 0) {
                Spacer(minLength: 0)
                FireView(look: look, size: 160, live: false)
                Text(verbatim: "\(run)")
                    .font(.system(size: 116, weight: .heavy, design: .rounded)).monospacedDigit()
                    .foregroundStyle(c[2])
                    .minimumScaleFactor(0.5).lineLimit(1)
                    .padding(.top, 4)
                Text(verbatim: StreakFire.storyWords(run))
                    .font(.system(size: 30, weight: .heavy, design: .rounded))
                    .foregroundStyle(c[3])
                    .padding(.top, -6)
                Spacer(minLength: 0)
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 24)
            VStack {
                Spacer()
                Text(verbatim: "unlure.app")
                    .font(.system(size: 19, weight: .heavy, design: .rounded))
                    .foregroundStyle(c[3].opacity(0.85))
                    .padding(.bottom, 40)
            }
        }
        .frame(width: Self.size.width, height: Self.size.height)
        .environment(\.colorScheme, .dark)
    }

    /// A few still sparks above the fire.
    private func sparks(_ color: Color) -> some View {
        let spots: [(CGFloat, CGFloat, CGFloat)] = [(0.22, 0.2, 5), (0.78, 0.17, 4), (0.32, 0.32, 3), (0.7, 0.3, 6),
                                                    (0.15, 0.42, 3), (0.86, 0.44, 4), (0.42, 0.13, 3), (0.6, 0.1, 4)]
        return ZStack {
            ForEach(spots.indices, id: \.self) { i in
                Circle().fill(color.opacity(0.55)).frame(width: spots[i].2, height: spots[i].2)
                    .position(x: Self.size.width * spots[i].0, y: Self.size.height * spots[i].1)
            }
        }
        .frame(width: Self.size.width, height: Self.size.height)
    }

    /// The card as a PNG, 1080 x 1920.
    @MainActor static func png(run: Int) -> Data? {
        let renderer = ImageRenderer(content: FireStoryCard(run: run))
        renderer.scale = 3
        return renderer.uiImage?.pngData()
    }
}

/// The story card as something to share: a PNG, with the plain line as its words.
struct FireStoryImage: Transferable {
    let png: Data
    let run: Int
    static var transferRepresentation: some TransferRepresentation {
        DataRepresentation(exportedContentType: .png) { $0.png }
    }
}

/// Shares the story card; the card is drawn when the button first shows. Off while the run is 0.
struct FireShareButton<Label: View>: View {
    let run: Int
    @ViewBuilder let label: () -> Label
    @State private var image: FireStoryImage?
    @State private var preview: UIImage?

    var body: some View {
        Group {
            if let image, let preview, run > 0 {
                let text = StreakFire.shareText(run)
                ShareLink(item: image, subject: Text(verbatim: text), message: Text(verbatim: text),
                          preview: SharePreview(text, image: Image(uiImage: preview))) { label() }
            } else {
                Button(action: {}) { label() }.disabled(true)
            }
        }
        .onAppear(perform: draw)
        .onChange(of: run) { _ in draw() }
    }

    private func draw() {
        guard run > 0, let data = FireStoryCard.png(run: run) else { image = nil; preview = nil; return }
        image = FireStoryImage(png: data, run: run)
        preview = UIImage(data: data)
    }
}

// MARK: - Settings rows

/// The streak page's last rows: the chime, then the two reminders.
struct FireSettingsRows: View {
    let fire: StreakFire.Read
    let dayEndHour: Int
    @AppStorage(UnlureFireSettings.soundsKey) private var sounds = true
    @AppStorage(UnlureFireSettings.eveningKey) private var evening = false
    @AppStorage(UnlureFireSettings.nightKey) private var night = false
    @State private var notificationsOff = false
    @State private var liveOff = false

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            rows {
                row(lang("Streak sounds", de: "Streak-Töne"), nil, $sounds)
            }
            Text(verbatim: lang("Reminders", de: "Erinnerungen")).font(.system(.title3, design: .rounded).weight(.heavy)).padding(.top, 8)
            rows {
                row(lang("Evening reminder", de: "Abend-Erinnerung"), notificationsOff ? lang("Notifications are off in Settings", de: "Mitteilungen sind in den Einstellungen aus") : lang("Every night at 21:30", de: "Jeden Abend um 21:30"), $evening)
                Divider().overlay(Color.white.opacity(0.12))
                row(lang("Fire at night", de: "Feuer am Abend"), liveOff ? lang("Live Activities are off in Settings", de: "Live-Aktivitäten sind in den Einstellungen aus") : lang("Lock screen, 20:00 to midnight", de: "Sperrbildschirm, 20:00 bis Mitternacht"), $night)
            }
        }
        .onChange(of: evening) { on in
            Task {
                if on {
                    let granted = await ReminderScheduler.requestPermission()
                    notificationsOff = !granted
                    if !granted { evening = false; return }
                }
                await UnlureFireEvening.reschedule(on: on, run: fire.run)
            }
        }
        .onChange(of: night) { on in
            if on {
                liveOff = !UnlureFireLive.allowed
                if liveOff { night = false; return }
            }
            UnlureFireLive.sync(on: on, fire: fire, dayEndHour: dayEndHour)
        }
    }

    private func rows<C: View>(@ViewBuilder _ content: () -> C) -> some View {
        VStack(alignment: .leading, spacing: 0) { content() }
            .padding(.horizontal, 14).padding(.vertical, 4)
            .frame(maxWidth: .infinity, alignment: .leading)
            .overlay(RoundedRectangle(cornerRadius: 20).strokeBorder(Color.white.opacity(0.12), lineWidth: 2))
    }

    private func row(_ title: String, _ note: String?, _ value: Binding<Bool>) -> some View {
        Toggle(isOn: value) {
            VStack(alignment: .leading, spacing: 2) {
                Text(verbatim: title).font(.body.weight(.semibold))
                if let note { Text(verbatim: note).font(.caption).foregroundStyle(.white.opacity(0.55)) }
            }
        }
        .tint(FireLook.orange)
        .frame(minHeight: 52)
    }
}
