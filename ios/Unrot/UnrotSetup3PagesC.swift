import FamilyControls
import ManagedSettings
import SwiftUI
import UIKit

/*
 * Setup v3, pages C: the three doors to adult content, the apps and their one rule, quiet hours, the
 * note, notifications, the plan, the promise, the first tree, the ending, and the short way's test.
 * Each page only draws: the flow (UnrotOnboarding.swift) owns every value and passes it in.
 * Every page's body is an `S3Page { ... }` so `S3AirAbove()` / `S3AirBelow()` can place it.
 * Words: `S3T` (the missing ones are in the extension below). Kit: UnrotSetup3Kit.swift.
 * Helpers in this file are private (prefixed `C`) so they never meet pages A and B.
 */

// MARK: - Words only these pages use (iPhone-true)

extension S3T {
    // Doors
    static let doorBlockersHeader = lang("Allow these content blockers", de: "Diese Inhaltsblocker erlauben")
    static func doorBlocker(_ n: Int) -> String { "Unlure \(n)" }
    static let doorSafariSpoken = lang("A drawing of Safari’s extensions in Settings, with the Unlure blockers switching on.", de: "Eine Zeichnung der Safari-Erweiterungen in den Einstellungen, in der sich die Unlure-Blocker einschalten.")
    static let doorSettingsBack = "‹ Safari"
    static let doorExtensions = lang("Extensions", de: "Erweiterungen")
    static let doorStAsk = lang("“Unlure” Would Like to Access Screen Time", de: "„Unlure“ möchte auf Bildschirmzeit zugreifen")
    static let doorStContinue = lang("Continue", de: "Fortfahren")
    static let doorStDeny = lang("Don’t Allow", de: "Nicht erlauben")
    static let doorScreenTimeSpoken = lang("A drawing of Apple’s Screen Time request, with Continue lit.", de: "Eine Zeichnung von Apples Bildschirmzeit-Anfrage, „Fortfahren“ ist hervorgehoben.")
    static let swRowOpen = lang("Opens its screen", de: "Öffnet die Seite dazu")

    // Apps
    static let appsLine = lang("Apple’s own list opens. Unlure never sees the names.", de: "Apples eigene Liste öffnet sich. Unlure sieht die Namen nie.")
    static let appsChangeShort = lang("Change", de: "Ändern")
    static let appsCardLabel = lang("Your apps", de: "Deine Apps")

    // How firm (one rule for the group)
    static let firmLabel = lang("How firm", de: "Wie streng")
    static let firmRuleLabel = lang("The rule for your apps", de: "Die Regel für deine Apps")
    static let ruleLinePause = lang("A breath before they open", de: "Ein Atemzug, bevor sie sich öffnen")
    static func ruleLineLimit(_ minutes: Int) -> String { lang("\(minutes) minutes a day, then closed", de: "\(minutes) Minuten am Tag, dann gesperrt") }
    static let ruleLineClosed = lang("Closed", de: "Gesperrt")
    static func firmMore(_ n: Int) -> String { "+\(n)" }
    static let limitLess = lang("15 minutes less", de: "15 Minuten weniger")
    static let limitMore = lang("15 minutes more", de: "15 Minuten mehr")
    static func limitValue(_ minutes: Int) -> String { lang("\(minutes) min a day", de: "\(minutes) Min. am Tag") }

    // Try it once (the real shield and pause, ios/Shared/ShieldTextPolicy.swift, PauseRuleGrantView)
    static let tryCaptionIOS = lang("iPhone · the real screens, drawn", de: "iPhone · die echten Bildschirme, gezeichnet")
    static let tryAgain = lang("Again", de: "Nochmal")
    static let tryOpensLeft = lang(" · 2 of 3 opens left today", de: " · heute noch 2 von 3 Öffnungen")
    static let tryLimitTitle = lang("Today’s time is used", de: "Die Zeit für heute ist um")
    static let tryLimitSub = lang("This app stays shielded until the next daily interval begins.", de: "Diese App bleibt gesperrt, bis der nächste Tageszeitraum beginnt.")
    static let tryClosedTitle = lang("Unlure is protecting this app", de: "Unlure schützt diese App")
    static let tryClosedSub = lang("This app is blocked by your saved rule. Open Unlure to review it when you are ready.", de: "Diese App ist durch deine gespeicherte Regel gesperrt. Öffne Unlure, um sie anzusehen, wenn du bereit bist.")
    static let tryOK = "OK"
    static let tryWhenPause = lang("Each time you open it", de: "Jedes Mal, wenn du sie öffnest")
    static func tryWhenLimit(_ minutes: Int) -> String { lang("After \(minutes) minutes in a day", de: "Nach \(minutes) Minuten am Tag") }
    static let tryWhenQuiet = lang("In your quiet hours", de: "In deinen Ruhezeiten")
    static let tryWhenClosed = lang("Every time you open it", de: "Immer, wenn du sie öffnest")
    static let tryBreathe = lang("Breathe", de: "Atmen")
    static let tryChoose = lang("Choose now", de: "Jetzt entscheiden")
    static let tryStayed = lang("It stayed closed.", de: "Sie ist zu geblieben.")
    static func tryOpened(_ minutes: Int) -> String { lang("Open for \(minutes) minutes. Then the shield returns.", de: "\(minutes) Minuten offen. Dann kommt die Sperre zurück.") }
    static let tryPhoneSpoken = lang("A drawing of the screen iPhone shows when you open one of your apps.", de: "Eine Zeichnung des Bildschirms, den das iPhone zeigt, wenn du eine deiner Apps öffnest.")

    // Quiet hours
    static func quietLength(_ minutes: Int) -> String {
        if AppLanguage.german {
            return minutes % 60 == 0 ? (minutes / 60 == 1 ? "1 Ruhestunde" : "\(minutes / 60) Ruhestunden") : "\(minutes / 60) Std. \(minutes % 60) Min. Ruhe"
        }
        return minutes % 60 == 0 ? "\(minutes / 60) quiet hours" : "\(minutes / 60) h \(minutes % 60) m quiet"
    }
    static func quietDialSpoken(_ start: String, _ end: String) -> String { lang("Quiet hours, \(start) to \(end)", de: "Ruhezeiten, \(start) bis \(end)") }
    static let quietStartEarlier = lang("Start earlier", de: "Früher beginnen")
    static let quietStartLater = lang("Start later", de: "Später beginnen")
    static let quietEndEarlier = lang("End earlier", de: "Früher enden")
    static let quietEndLater = lang("End later", de: "Später enden")

    // Note (iPhone: Apple's shield cannot show it; Unlure shows it on its closed page and in help)
    static let noteWhereIOS = lang("Shown when a page closes.", de: "Erscheint, wenn eine Seite gesperrt wird.")
    static let notePreviewTitle = lang("This page is closed", de: "Diese Seite ist gesperrt")
    static let notePreviewLabel = lang("Your reason", de: "Dein Grund")

    // Notify (the three kinds iPhone really sends: ReminderPlan, the pause hand-off, layer alerts in a lock)
    static let notifyKindsIOS: [(art: String, title: String)] = [
        ("obj_moon", lang("Before your hard hour", de: "Vor deiner schweren Stunde")),
        ("obj_pause", lang("When you pause an app", de: "Wenn du eine App pausierst")),
        ("obj_shield", lang("If protection stops while locked", de: "Wenn der Schutz während einer Sperre stoppt")),
    ]

    // Plan
    static let planApps = lang("Your apps", de: "Deine Apps")

    // Test (short way)
    static let testTitleIOS = lang("Go on. Open it.", de: "Los. Öffne sie.")
    static let testLineIOS = lang("Open one of the apps you picked, then come back.", de: "Öffne eine der Apps, die du gewählt hast, und komm dann zurück.")
    static let testAsked = lang("It asked me first", de: "Sie hat zuerst gefragt")
    static let testNothing = lang("Nothing happened", de: "Nichts ist passiert")
    static let testHelp = lang("Check it is one of the apps you picked, then look at its rule in Protect.", de: "Prüfe, ob es eine der gewählten Apps ist, und sieh dir dann ihre Regel unter „Schutz“ an.")
}

// MARK: - Small shared pieces of this file

/// The apps and categories picked in Apple's picker, as their own icons (names are never read).
private struct CPickedIcons: View {
    let selection: FamilyActivitySelection
    var size: CGFloat = 30
    var limit = 6

    var body: some View {
        let apps = Array(selection.applicationTokens)
        let cats = Array(selection.categoryTokens)
        let shownApps = Array(apps.prefix(limit))
        let shownCats = Array(cats.prefix(max(0, limit - shownApps.count)))
        let rest = apps.count + cats.count - shownApps.count - shownCats.count
        HStack(spacing: 8) {
            ForEach(shownApps, id: \.self) { token in
                Label(token).labelStyle(.iconOnly).font(.system(size: size * 0.8))
                    .frame(width: size, height: size)
            }
            ForEach(shownCats, id: \.self) { token in
                Label(token).labelStyle(.iconOnly).font(.system(size: size * 0.8))
                    .frame(width: size, height: size)
            }
            if rest > 0 {
                Text(verbatim: S3T.firmMore(rest)).font(.system(size: 13, weight: .semibold)).foregroundStyle(S3Color.gold2)
                    .frame(minWidth: size, minHeight: size)
                    .background(Circle().fill(S3Color.gold.opacity(0.14)))
            }
        }
    }
}

/// A hook drawn in one stroke (Android `s3Hook`), `w` wide in 60 units.
private func cHook(_ w: CGFloat) -> (eye: Path, shank: Path, barb: Path) {
    let k = w / 60
    let eye = Path(ellipseIn: CGRect(x: (30 - 5) * k, y: (14 - 5) * k, width: 10 * k, height: 10 * k))
    var shank = Path()
    shank.move(to: CGPoint(x: 30 * k, y: 19 * k))
    shank.addLine(to: CGPoint(x: 30 * k, y: 88 * k))
    shank.addCurve(to: CGPoint(x: 4 * k, y: 90 * k), control1: CGPoint(x: 30 * k, y: 112 * k), control2: CGPoint(x: 4 * k, y: 112 * k))
    shank.addLine(to: CGPoint(x: 4 * k, y: 80 * k))
    var barb = Path()
    barb.move(to: CGPoint(x: 4 * k, y: 78 * k))
    barb.addLine(to: CGPoint(x: -4 * k, y: 92 * k))
    barb.addLine(to: CGPoint(x: 8 * k, y: 88 * k))
    barb.closeSubpath()
    return (eye, shank, barb)
}

/// The gold line of the rule ("A breath before they open").
private func cRuleLine(_ rule: S3Rule, limit: Int, quietStart: Int, quietEnd: Int) -> String {
    switch rule {
    case .pause: return S3T.ruleLinePause
    case .limit: return S3T.ruleLineLimit(limit)
    case .quiet: return S3T.ruleQuiet(S3Date.clock(quietStart), S3Date.clock(quietEnd))
    case .closed: return S3T.ruleLineClosed
    }
}

/// Minutes from `start` to `end` going forward round the clock.
private func cQuietLength(_ start: Int, _ end: Int) -> Int { ((end - start) % 1440 + 1440) % 1440 }

private func cNowMinute() -> Int {
    let c = Calendar.current.dateComponents([.hour, .minute], from: Date())
    return (c.hour ?? 0) * 60 + (c.minute ?? 0)
}

private let cNightBlue = Color(red: 0.169, green: 0.227, blue: 0.420)    // #2B3A6B
private let cNightViolet = Color(red: 0.353, green: 0.306, blue: 0.525)  // #5A4E86

// MARK: - Close the door to adult content

/// The three doors to adult content on iPhone, in the order the Switches page shows them.
enum S3Door: Int, Identifiable, CaseIterable {
    /// Safari's content blockers: no API turns them on; Settings opens and `protection.safariConfigured` reads it back.
    case safari
    /// Screen Time: `protection.enablePersonalScreenTime()` (Apple's adult filter and the right to shield apps).
    case screenTime
    /// Unlure in Safari, the web extension (`UnrotSafariExtension.shared`).
    case web
    var id: Int { rawValue }
}

/// "First, close the door to adult content.": the three doors around one ring; each that is on closes
/// a third of it, and when all three are on the ring seals and the page says so with the list's real size
/// (`protection.listCount`). Each door opens its own sheet first (`S3DoorSheet`; the web extension uses the
/// existing UnrotSafariExtensionSheet).
/// Ports Android `S3Switches` (UnrotSetup3Plan.kt) with the iPhone doors.
/// - protection: the doors' real state, and the Screen Time request.
/// - onReact: say a reply line ("On. One less door.") through the flow.
struct S3Switches: View {
    @ObservedObject var protection: ProtectionController
    let onReact: (String) -> Void
    @ObservedObject private var safari = UnrotSafariExtension.shared
    @State private var door: S3Door?
    @State private var webSheet = false
    /// The door whose screen was opened; when it comes back on, the page says so once.
    @State private var pending: S3Door?
    @State private var before: Int?
    @State private var coin: CGFloat = 1
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.scenePhase) private var scenePhase

    private func isOn(_ door: S3Door) -> Bool {
        switch door {
        case .safari: return protection.safariConfigured
        case .screenTime: return protection.screenTimeConfigured
        case .web: return safari.isOn
        }
    }

    private var count: Int { S3Door.allCases.filter { isOn($0) }.count }

    private var listSize: String? {
        guard protection.listCount > 0 else { return nil }
        let f = NumberFormatter()
        f.numberStyle = .decimal
        f.locale = Locale(identifier: AppLanguage.german ? "de_DE" : "en_GB")
        return f.string(from: NSNumber(value: protection.listCount))
    }

    var body: some View {
        let n = count
        S3Page(spacing: 0) {
            S3Title(S3T.swTitle, em: S3T.swTitleEm)
            S3AirAbove()
            ring(n).padding(.top, 10)
            status(n).padding(.top, 6)
            VStack(spacing: 9) {
                ForEach(S3Door.allCases) { d in row(d) }
            }
            .padding(.top, 14)
            Text(verbatim: fine(n)).font(.system(size: 12.5)).foregroundStyle(S3Color.ink3)
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity).padding(.top, 12)
            S3AirBelow()
        }
        .sheet(item: $door) { d in
            S3DoorSheet(door: d, protection: protection) { door = nil }
                .presentationDetents([.fraction(0.64)])
                .presentationDragIndicator(.visible)
        }
        .sheet(isPresented: $webSheet) {
            UnrotSafariExtensionSheet(locked: protection.commitmentActive) {
                Task { await protection.enablePersonalScreenTime() }
            }
        }
        .onAppear {
            safari.refresh()
            if before == nil { before = n }
        }
        .onChange(of: n) { value in changed(value) }
        .onChange(of: scenePhase) { phase in
            guard phase == .active else { return }
            safari.refresh()
            Task { await protection.refresh() }
        }
        .onChange(of: webSheet) { open in if !open { safari.refresh() } }
    }

    private func changed(_ value: Int) {
        let old = before ?? value
        before = value
        guard value != old else { return }
        if value > old { S3Haptic.confirm() } else { S3Haptic.tick() }
        if !reduceMotion {
            coin = 1.12
            withAnimation(.spring(response: 0.35, dampingFraction: 0.45)) { coin = 1 }
        }
        if let p = pending, isOn(p) {
            pending = nil
            onReact(S3T.swOnReact)
        }
    }

    private func ring(_ n: Int) -> some View {
        let all = n == 3
        let on = S3Door.allCases.map { isOn($0) }
        return ZStack {
            Circle().fill(RadialGradient(colors: [S3Color.gold.opacity(all ? 0.26 : 0.10), .clear],
                                         center: .center, startRadius: 0, endRadius: 75))
                .animation(reduceMotion ? nil : .easeInOut(duration: 0.7), value: all)
            ForEach(0..<3, id: \.self) { i in
                CArc(start: -90 + Double(i) * 120 + 5, sweep: 110, fill: 1)
                    .stroke(Color.white.opacity(0.14), style: StrokeStyle(lineWidth: 5, lineCap: .round))
                CArc(start: -90 + Double(i) * 120 + 5, sweep: 110, fill: on[i] ? 1 : 0)
                    .stroke(AngularGradient(colors: [S3Color.gold, S3Color.gold2, S3Color.gold], center: .center),
                            style: StrokeStyle(lineWidth: 5, lineCap: .round))
                    .animation(reduceMotion ? nil : .easeInOut(duration: 0.6), value: on[i])
            }
            .padding(11)
            S3AdultEye(size: 80).scaleEffect(coin)
        }
        .frame(width: 150, height: 150)
        .frame(maxWidth: .infinity)
        .accessibilityElement()
        .accessibilityLabel(Text(verbatim: S3T.swCount(n)))
    }

    private func status(_ n: Int) -> some View {
        VStack(spacing: 4) {
            Text(verbatim: n == 3 ? S3T.swClosed : S3T.swCount(n))
                .font(.s3Display(22, weight: .regular)).foregroundStyle(n == 3 ? S3Color.gold2 : S3Color.ink)
                .multilineTextAlignment(.center)
            Text(verbatim: (n == 3 ? S3T.swProtected : S3T.swSoFar).uppercased())
                .font(.system(size: 12, weight: .semibold)).tracking(1.4).foregroundStyle(S3Color.gold2)
                .opacity(n > 0 ? 1 : 0)
                .accessibilityHidden(n == 0)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
        .animation(reduceMotion ? nil : .easeOut(duration: 0.5), value: n)
    }

    private func fine(_ n: Int) -> String {
        // Before the list is read (or if it cannot be), no number is shown at all.
        guard let size = listSize else { return n > 0 && n < 3 ? S3T.swFineSome : S3T.swFoot }
        switch n {
        case 3: return S3T.swFineAll(size)
        case 0: return S3T.swFineNone(size)
        default: return S3T.swFineSome
        }
    }

    private func row(_ d: S3Door) -> some View {
        let info = S3T.doors[d.rawValue]
        let on = isOn(d)
        return Button {
            S3Haptic.tick()
            pending = d
            if d == .web { webSheet = true } else { door = d }
        } label: {
            HStack(spacing: 12) {
                S3Well(info.art, size: 56)
                VStack(alignment: .leading, spacing: 1) {
                    Text(verbatim: info.title).font(.system(size: 16, weight: .medium)).foregroundStyle(on ? S3Color.gold2 : S3Color.ink)
                    Text(verbatim: info.line).font(.system(size: 12.5)).foregroundStyle(S3Color.ink2)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                S3Toggle(on: on)
            }
            .padding(.leading, 10).padding(.trailing, 14).padding(.vertical, 10)
            .s3Lit(selected: on)
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        // An open door has nothing to turn on here; the web extension's sheet still holds "Keep it on".
        .disabled(on && d != .web)
        .accessibilityElement(children: .combine)
        .accessibilityValue(Text(verbatim: on ? S3T.on : S3T.off))
        .accessibilityHint(Text(verbatim: on ? "" : S3T.swRowOpen))
    }
}

/// A part of a circle from `start` degrees (0 = right, clockwise), `sweep` long, drawn up to `fill`.
private struct CArc: Shape {
    var start: Double
    var sweep: Double
    var fill: Double
    var animatableData: Double {
        get { fill }
        set { fill = newValue }
    }

    func path(in rect: CGRect) -> Path {
        var p = Path()
        guard fill > 0.001 else { return p }
        p.addArc(center: CGPoint(x: rect.midX, y: rect.midY), radius: min(rect.width, rect.height) / 2,
                 startAngle: .degrees(start), endAngle: .degrees(start + sweep * fill), clockwise: false)
        return p
    }
}

/// The picture before one door: what iPhone will show, then "Open it" / "Not now".
/// Ports Android's permission sheet (UnrotSetup3Round4C.kt) for the Safari and Screen Time doors.
/// - door: `.safari` or `.screenTime` (the web extension has its own sheet).
/// - protection: opens the door (Settings for Safari, the Screen Time request).
/// - onClose: closes the sheet.
struct S3DoorSheet: View {
    let door: S3Door
    @ObservedObject var protection: ProtectionController
    let onClose: () -> Void
    @State private var lit = false
    @State private var flipped = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 0) {
                S3Label(S3T.doorEyebrow)
                Group {
                    if door == .safari { CSafariPicture(lit: lit, on: flipped) } else { CScreenTimePicture(lit: lit, pressed: flipped) }
                }
                .padding(.top, 10)
                .accessibilityElement()
                .accessibilityLabel(Text(verbatim: door == .safari ? S3T.doorSafariSpoken : S3T.doorScreenTimeSpoken))
                Text(verbatim: door == .safari ? S3T.doorSafariLine : S3T.doorScreenTimeLine)
                    .font(.system(size: 14)).foregroundStyle(S3Color.ink2)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 12)
                // iOS 26.2 opens Safari's Extensions list on the Unlure blockers; older iOS opens Unlure's page, so the line still says where to go.
                S3Cta(door == .safari ? lang("Open Settings", de: "Einstellungen öffnen") : S3T.doorOpen) {
                    if door == .safari {
                        UnrotSafariExtension.openSafariExtensions(MobileProtectionPolicy.blockerIdentifiers)
                    } else {
                        Task { await protection.enablePersonalScreenTime() }
                    }
                    onClose()
                }
                .padding(.top, 18)
                S3TextButton(S3T.doorNotNow, action: onClose)
            }
            .padding(.horizontal, 20).padding(.top, 24).padding(.bottom, 12)
        }
        .background(Color(red: 0.086, green: 0.082, blue: 0.075).ignoresSafeArea())
        .presentationDetents([.large])
        .presentationDragIndicator(.visible)
        .preferredColorScheme(.dark)
        .task {
            if reduceMotion { lit = true; flipped = true; return }
            try? await Task.sleep(nanoseconds: 450_000_000)
            withAnimation(.easeOut(duration: 0.5)) { lit = true }
            try? await Task.sleep(nanoseconds: 650_000_000)
            withAnimation(.spring(response: 0.35, dampingFraction: 0.7)) { flipped = true }
        }
    }
}

/// An iOS switch, drawn as Settings draws it (green when on).
private struct CSettingsSwitch: View {
    let on: Bool
    var body: some View {
        ZStack(alignment: on ? .trailing : .leading) {
            Capsule().fill(on ? Color(red: 0.204, green: 0.780, blue: 0.349) : Color(red: 0.224, green: 0.224, blue: 0.239))
            Circle().fill(Color.white).frame(width: 23, height: 23).padding(.horizontal, 2)
                .shadow(color: .black.opacity(0.25), radius: 2, y: 1)
        }
        .frame(width: 47, height: 27)
    }
}

/// Settings › Apps › Safari › Extensions, drawn: the content blockers' switches, the Unlure ones lit
/// and turning on.
struct CSafariPicture: View {
    let lit: Bool
    let on: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(verbatim: S3T.doorSafariTitle).font(.system(size: 11)).foregroundStyle(Color.white.opacity(0.45))
                .lineLimit(1).minimumScaleFactor(0.8)
            Text(verbatim: S3T.doorSettingsBack).font(.system(size: 13)).foregroundStyle(Color(red: 0.039, green: 0.518, blue: 1))
                .padding(.top, 8)
            Text(verbatim: S3T.doorExtensions).font(.system(size: 22, weight: .bold)).foregroundStyle(.white)
                .padding(.top, 2)
            Text(verbatim: S3T.doorBlockersHeader.uppercased()).font(.system(size: 11)).foregroundStyle(Color.white.opacity(0.45))
                .padding(.top, 14).padding(.leading, 12)
            VStack(spacing: 0) {
                ForEach(1...3, id: \.self) { i in
                    HStack(spacing: 10) {
                        RoundedRectangle(cornerRadius: 6, style: .continuous)
                            .fill(RadialGradient(colors: [S3Color.gold2, Color(red: 0.722, green: 0.569, blue: 0.290)],
                                                 center: UnitPoint(x: 0.4, y: 0.35), startRadius: 0, endRadius: 18))
                            .frame(width: 26, height: 26)
                            .overlay(Text(verbatim: "U").font(.system(size: 12, weight: .bold)).foregroundStyle(S3Color.goldInk))
                        Text(verbatim: S3T.doorBlocker(i)).font(.system(size: 15)).foregroundStyle(.white)
                        Spacer(minLength: 0)
                        CSettingsSwitch(on: on)
                            .animation(.spring(response: 0.35, dampingFraction: 0.7).delay(Double(i - 1) * 0.12), value: on)
                    }
                    .padding(.horizontal, 12).frame(height: 46)
                    .overlay(alignment: .bottom) {
                        if i < 3 { Rectangle().fill(Color.white.opacity(0.08)).frame(height: 0.5).padding(.leading, 48) }
                    }
                }
                HStack {
                    Capsule().fill(Color.white.opacity(0.12)).frame(width: 90, height: 8)
                    Spacer()
                }
                .padding(.horizontal, 12).frame(height: 30)
                .opacity(0.6)
            }
            .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(Color(red: 0.110, green: 0.110, blue: 0.118)))
            .overlay {
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .strokeBorder(S3Color.gold.opacity(lit ? 0.9 : 0), lineWidth: 2)
            }
            .background {
                RoundedRectangle(cornerRadius: 16, style: .continuous).fill(S3Color.gold.opacity(lit ? 0.18 : 0)).padding(-5)
            }
            .padding(.top, 6)
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(Color.black))
    }
}

/// Apple's Screen Time request, drawn: its title, lines standing for its words, Continue lit gold.
struct CScreenTimePicture: View {
    let lit: Bool
    let pressed: Bool

    var body: some View {
        VStack(spacing: 0) {
            Text(verbatim: S3T.doorStAsk).font(.system(size: 16, weight: .semibold)).foregroundStyle(.white)
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, 16).padding(.top, 18)
            VStack(spacing: 6) {
                ForEach([0.92, 0.84, 0.55], id: \.self) { w in
                    Capsule().fill(Color.white.opacity(0.14)).frame(height: 7)
                        .frame(maxWidth: .infinity).scaleEffect(x: w, y: 1)
                }
            }
            .padding(.horizontal, 20).padding(.top, 12).padding(.bottom, 16)
            Rectangle().fill(Color.white.opacity(0.12)).frame(height: 0.5)
            Text(verbatim: S3T.doorStContinue).font(.system(size: 16, weight: .semibold))
                .foregroundStyle(pressed ? S3Color.goldInk : Color(red: 0.039, green: 0.518, blue: 1))
                .frame(maxWidth: .infinity, minHeight: 44)
                .background {
                    RoundedRectangle(cornerRadius: 10, style: .continuous).fill(S3Color.gold.opacity(pressed ? 1 : 0)).padding(4)
                }
                .overlay {
                    RoundedRectangle(cornerRadius: 10, style: .continuous).strokeBorder(S3Color.gold.opacity(lit ? 0.9 : 0), lineWidth: 2).padding(4)
                }
            Rectangle().fill(Color.white.opacity(0.12)).frame(height: 0.5)
            Text(verbatim: S3T.doorStDeny).font(.system(size: 16)).foregroundStyle(Color(red: 0.039, green: 0.518, blue: 1))
                .frame(maxWidth: .infinity, minHeight: 44)
        }
        .frame(maxWidth: 270)
        .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(Color(red: 0.165, green: 0.165, blue: 0.176)))
        .padding(.vertical, 20)
        .frame(maxWidth: .infinity)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(Color(red: 0.055, green: 0.055, blue: 0.063)))
    }
}

// MARK: - Which apps

/// "Which apps take more than they give?": Apple's own picker only (names are never readable by
/// Unlure; tokens may be drawn with `Label(token)`), no suggested apps. Without Screen Time the flow's
/// gold button asks for it, and the page cannot be passed until it is allowed (12 Dec).
/// Ports Android `AppsStep` (UnrotSetup3Round4B.kt) the iPhone way.
/// - name: for the title; may be empty.
/// - selection: the picked apps, categories and sites.
/// - authorized: Screen Time is allowed (always false in the simulator).
struct S3Apps: View {
    let name: String
    @Binding var selection: FamilyActivitySelection
    let authorized: Bool
    @State private var picking = false

    var body: some View {
        let count = selection.applicationTokens.count + selection.categoryTokens.count + selection.webDomainTokens.count
        S3Page(spacing: 12) {
            S3Title(name.isEmpty ? S3T.appsTitle : S3T.appsTitleNamed(name), em: S3T.appsEm)
            // The card sits right under the title (the 2 Dec "Who gets what"), no gap above it.
            if count > 0 {
                pickedCard(count)
            } else {
                emptyCard
            }
            // Without Screen Time the flow's own gold button is "Allow Screen Time" (12 Dec): no Next past it.
            if authorized && count == 0 {
                COutlinePill(S3T.appsPick) { picking = true }
            }
            S3AirBelow()
        }
        .familyActivityPicker(isPresented: $picking, selection: $selection)
    }

    private var emptyCard: some View {
        HStack(spacing: 14) {
            S3Well("obj_phone", size: 64)
            Text(verbatim: S3T.appsLine).font(.s3Display(17, weight: .regular)).foregroundStyle(S3Color.ink)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(14)
        .s3Lit()
        .accessibilityElement(children: .combine)
    }

    private func pickedCard(_ count: Int) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                S3Label(S3T.appsCardLabel)
                Spacer()
                Text(verbatim: S3T.appsPicked(count)).font(.s3Display(16, weight: .regular)).foregroundStyle(S3Color.gold2)
            }
            LazyVGrid(columns: [GridItem(.adaptive(minimum: 44, maximum: 52), spacing: 10)], alignment: .leading, spacing: 10) {
                ForEach(Array(selection.applicationTokens), id: \.self) { token in
                    Label(token).labelStyle(.iconOnly).font(.system(size: 30)).frame(width: 44, height: 44)
                }
                ForEach(Array(selection.categoryTokens), id: \.self) { token in
                    Label(token).labelStyle(.iconOnly).font(.system(size: 30)).frame(width: 44, height: 44)
                }
                ForEach(Array(selection.webDomainTokens), id: \.self) { token in
                    Label(token).labelStyle(.iconOnly).font(.system(size: 30)).frame(width: 44, height: 44)
                }
            }
            S3Private(S3T.appsLine)
            if authorized {
                Button { S3Haptic.tick(); picking = true } label: {
                    Text(verbatim: S3T.appsChangeShort).font(.subheadline.weight(.semibold)).foregroundStyle(S3Color.gold2)
                        .padding(.horizontal, 18).frame(minHeight: 44)
                        .overlay(Capsule().strokeBorder(S3Color.gold.opacity(0.45), lineWidth: 1.5))
                }
                .buttonStyle(UPressStyle())
                .accessibilityLabel(Text(verbatim: S3T.appsChange))
            }
        }
        .padding(16)
        .s3Lit(selected: true)
    }
}

/// A quieter in-page button: the "+ My own" chip's gold outline, full width and 52 points tall, so the
/// flow's own gold button stays the only filled one on the page.
private struct COutlinePill: View {
    let title: String
    let action: () -> Void
    init(_ title: String, action: @escaping () -> Void) { self.title = title; self.action = action }

    var body: some View {
        Button { S3Haptic.tick(); action() } label: {
            Text(verbatim: title).font(.system(size: 16, weight: .semibold)).foregroundStyle(S3Color.gold2)
                .lineLimit(1).minimumScaleFactor(0.8)
                .padding(.horizontal, 18)
                .frame(maxWidth: .infinity, minHeight: 52)
                .overlay(Capsule().strokeBorder(S3Color.gold.opacity(0.45), lineWidth: 1.5))
                .contentShape(Capsule())
        }
        .buttonStyle(UPressStyle())
    }
}

// MARK: - How firm

/// "How firm?": one rule for every app picked, four choices (a breath first, a daily limit, closed in
/// quiet hours, closed), the suggestion marked, the rule in one gold line.
/// Ports Android `S3Firm` (UnrotSetup3Plan.kt) as one page for the group.
/// - rule: the rule in use (the person's pick, else the suggestion).
/// - suggested: the suggestion from the answers.
/// - limitMinutes: the daily limit when the rule is `.limit` (15 to 240).
/// - quietStart / quietEnd: the quiet hours, for the gold line when the rule is `.quiet`.
/// - selection: the picked apps, drawn as their icons.
/// - onPick: the person picked a rule (the flow says "Set.").
struct S3Firm: View {
    let rule: S3Rule
    let suggested: S3Rule
    @Binding var limitMinutes: Int
    let quietStart: Int
    let quietEnd: Int
    var selection = FamilyActivitySelection()
    let onPick: (S3Rule) -> Void
    @State private var open = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let using = rule == suggested
        let advice = S3T.firm.first { $0.key == suggested.rawValue }
        S3Page(spacing: 12) {
            S3AirAbove()
            S3Title(S3T.firmTitle, em: S3T.firmTitleEm)
            VStack(alignment: .leading, spacing: 8) {
                CPickedIcons(selection: selection, size: 34, limit: 6)
                S3Sub(S3T.firmPick)
            }
            .padding(.top, 6)
            // The suggestion: one true reason, and "Use this".
            HStack(spacing: 10) {
                VStack(alignment: .leading, spacing: 3) {
                    S3Label(S3T.firmSuggested)
                    Text(verbatim: advice?.why ?? "").font(.system(size: 13.5)).foregroundStyle(S3Color.ink)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                S3Chip(text: using ? S3T.firmUsing : S3T.firmUse, on: using, outline: !using) {
                    if !using { S3Haptic.confirm(); onPick(suggested) }
                }
            }
            .padding(.leading, 14).padding(.trailing, 10).padding(.vertical, 11)
            .s3Lit()
            ruleCard
            S3AirBelow()
        }
    }

    private var ruleCard: some View {
        VStack(spacing: 0) {
            S3Label(S3T.firmRuleLabel)
            Text(verbatim: cRuleLine(rule, limit: limitMinutes, quietStart: quietStart, quietEnd: quietEnd))
                .font(.s3Display(22, weight: .regular)).foregroundStyle(S3Color.gold2)
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity)
                .id(rule.rawValue + "\(limitMinutes)")
                .transition(.opacity)
                .padding(.top, 8)
                .accessibilityAddTraits(.updatesFrequently)
            if rule == .limit {
                HStack(spacing: 14) {
                    S3Step(sign: "−", spoken: S3T.limitLess) { limitMinutes = max(15, limitMinutes - 15) }
                        .disabled(limitMinutes <= 15).opacity(limitMinutes <= 15 ? 0.4 : 1)
                    Text(verbatim: S3T.limitValue(limitMinutes)).font(.system(size: 14, weight: .medium)).foregroundStyle(S3Color.ink2)
                        .frame(minWidth: 100)
                    S3Step(sign: "+", spoken: S3T.limitMore) { limitMinutes = min(240, limitMinutes + 15) }
                        .disabled(limitMinutes >= 240).opacity(limitMinutes >= 240 ? 0.4 : 1)
                }
                .padding(.top, 12)
            }
            if !open {
                S3Chip(text: S3T.firmChange, on: false, outline: true) {
                    withAnimation(reduceMotion ? nil : .easeOut(duration: 0.3)) { open = true }
                }
                .padding(.top, 14)
            } else {
                VStack(spacing: 8) {
                    ForEach(S3T.firm.indices, id: \.self) { i in
                        let item = S3T.firm[i]
                        S3Row(text: item.title, on: rule.rawValue == item.key, art: item.art, minHeight: 50, burst: true) {
                            if let r = S3Rule(rawValue: item.key) { onPick(r) }
                        }
                    }
                }
                .padding(.top, 14)
                .transition(.opacity)
            }
        }
        .animation(reduceMotion ? nil : .easeOut(duration: 0.25), value: rule)
        .padding(.horizontal, 14).padding(.vertical, 16)
        .s3Lit()
    }
}

// MARK: - Try it once

/// "Try it once, safely.": the drawn Screen Time shield for the rule picked, then (for a breath) the
/// 10-second ring in the app. Nothing is blocked yet.
/// Ports Android `TryStep` (UnrotSetup3Round4B.kt) with the iPhone shield.
/// - rule: the rule in use.
/// - limitMinutes: the daily limit, for the limit's wording.
/// - selection: the picked apps; the first one's real name and icon are drawn (Apple draws them, Unlure never reads them).
struct S3Try: View {
    let rule: S3Rule
    let limitMinutes: Int
    var selection = FamilyActivitySelection()
    /// 0 the shield, 1 the pause ring, 2 the end.
    @State private var stage = 0
    @State private var opened = false
    @State private var ringStart = Date()
    @State private var nonce = 0

    private var when: String {
        switch rule {
        case .pause: return S3T.tryWhenPause
        case .limit: return S3T.tryWhenLimit(limitMinutes)
        case .quiet: return S3T.tryWhenQuiet
        case .closed: return S3T.tryWhenClosed
        }
    }

    var body: some View {
        S3Page(spacing: 10) {
            S3Title(S3T.tryTitle, em: S3T.tryEm)
            S3Sub(S3T.trySub)
            S3AirAbove()
            S3Label(when).frame(maxWidth: .infinity)
            CPhoneFrame {
                ZStack {
                    if stage == 0 {
                        CShieldScreen(rule: rule, app: selection.applicationTokens.first) { pause in
                            if pause { ringStart = Date(); go(1) } else { opened = false; go(2) }
                        }
                        .transition(.opacity)
                    } else if stage == 1 {
                        CPauseRing(start: ringStart) { open in opened = open; go(2) }
                            .id(nonce)
                            .transition(.opacity)
                    } else {
                        CTryEnd(opened: opened).transition(.opacity)
                    }
                }
            }
            .frame(maxWidth: .infinity)
            HStack(spacing: 10) {
                Text(verbatim: S3T.tryCaptionIOS).font(.system(size: 11.5)).foregroundStyle(S3Color.ink3)
                Button {
                    S3Haptic.tick(); opened = false; nonce += 1; go(0)
                } label: {
                    Text(verbatim: S3T.tryAgain).font(.system(size: 14, weight: .semibold)).foregroundStyle(S3Color.gold)
                        .padding(.horizontal, 12).frame(minHeight: 44)
                }
                .buttonStyle(UPressStyle())
                .opacity(stage == 0 ? 0.5 : 1)
                .disabled(stage == 0)
            }
            .frame(maxWidth: .infinity)
            S3AirBelow()
        }
    }

    private func go(_ next: Int) {
        withAnimation(.easeInOut(duration: 0.35)) { stage = next }
    }
}

/// A phone, drawn: near-black glass with a thin edge and the island.
private struct CPhoneFrame<Content: View>: View {
    @ViewBuilder var content: Content

    var body: some View {
        content
            .frame(width: 196, height: 404)
            .clipShape(RoundedRectangle(cornerRadius: 34, style: .continuous))
            .overlay(alignment: .top) {
                Capsule().fill(Color.black).frame(width: 64, height: 18).padding(.top, 9).accessibilityHidden(true)
            }
            .overlay {
                RoundedRectangle(cornerRadius: 34, style: .continuous).strokeBorder(Color(red: 0.2, green: 0.2, blue: 0.21), lineWidth: 3)
            }
            .padding(4)
            .background(RoundedRectangle(cornerRadius: 38, style: .continuous).fill(Color(red: 0.07, green: 0.07, blue: 0.075)))
            .shadow(color: .black.opacity(0.6), radius: 18, y: 10)
    }
}

/// The Screen Time shield as Unlure configures it (ios/HisnShieldConfig): gold mark, the rule's own
/// title and line, a gold button, and for a breath "Pause first".
private struct CShieldScreen: View {
    let rule: S3Rule
    let app: ApplicationToken?
    /// true: "Pause first"; false: "Close" / "OK".
    let onTap: (Bool) -> Void

    private var title: String {
        switch rule {
        case .pause: return S3T.shieldTitle
        case .limit: return S3T.tryLimitTitle
        case .quiet: return S3T.quietShieldTitle
        case .closed: return S3T.tryClosedTitle
        }
    }

    private var sub: String {
        switch rule {
        case .pause: return ""
        case .limit: return S3T.tryLimitSub
        case .quiet: return S3T.quietShieldSub
        case .closed: return S3T.tryClosedSub
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 0)
            mark
            Text(verbatim: title).font(.system(size: 17, weight: .bold)).foregroundStyle(Color(red: 0.953, green: 0.918, blue: 0.847))
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                .padding(.top, 12)
            Group {
                if rule == .pause {
                    pauseLine
                } else {
                    Text(verbatim: sub)
                }
            }
            .font(.system(size: 11.5)).foregroundStyle(Color(red: 0.953, green: 0.918, blue: 0.847).opacity(0.62))
            .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
            .padding(.top, 6)
            Spacer(minLength: 0)
            Button { S3Haptic.tick(); onTap(false) } label: {
                Text(verbatim: rule == .pause ? S3T.shieldClose : S3T.tryOK).font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(S3Color.goldInk)
                    .frame(maxWidth: .infinity, minHeight: 40)
                    .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(S3Color.gold))
            }
            .buttonStyle(UPressStyle())
            if rule == .pause {
                Button { S3Haptic.firm(); onTap(true) } label: {
                    Text(verbatim: S3T.shieldPause).font(.system(size: 12.5, weight: .medium))
                        .foregroundStyle(Color(red: 0.953, green: 0.918, blue: 0.847))
                        .frame(maxWidth: .infinity, minHeight: 40)
                }
                .buttonStyle(UPressStyle())
            }
        }
        .padding(.horizontal, 16).padding(.top, 40).padding(.bottom, rule == .pause ? 10 : 24)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color(red: 0.035, green: 0.035, blue: 0.039))
    }

    @ViewBuilder private var mark: some View {
        if rule == .pause {
            ZStack {
                Circle().fill(S3Color.gold)
                HStack(spacing: 5) {
                    RoundedRectangle(cornerRadius: 2).fill(Color(red: 0.035, green: 0.035, blue: 0.039)).frame(width: 5, height: 20)
                    RoundedRectangle(cornerRadius: 2).fill(Color(red: 0.035, green: 0.035, blue: 0.039)).frame(width: 5, height: 20)
                }
            }
            .frame(width: 46, height: 46)
            .accessibilityHidden(true)
        } else {
            // The real shield shows Apple's hourglass here.
            Image(systemName: "hourglass").font(.system(size: 38)).foregroundStyle(S3Color.gold)
                .frame(width: 46, height: 46)
                .accessibilityHidden(true)
        }
    }

    /// "{App} · 2 of 3 opens left today": the app's name is drawn by Apple from its token.
    @ViewBuilder private var pauseLine: some View {
        if let app {
            HStack(spacing: 0) {
                Label(app).labelStyle(.titleOnly).lineLimit(1)
                Text(verbatim: S3T.tryOpensLeft).lineLimit(1)
            }
            .minimumScaleFactor(0.8)
        } else {
            Text(verbatim: S3T.shieldSub(S3T.sampleApp, 2, 3))
        }
    }
}

/// Unlure's pause (PauseRuleGrantView): "Pause before opening", a 10-second ring with a gold flower
/// breathing (in 4 s, out 4 s), the count, then "Open for 5 minutes" / "Keep it closed".
private struct CPauseRing: View {
    let start: Date
    let onChoice: (Bool) -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var lastBeat = -1

    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 30)) { context in
            let t = max(0, context.date.timeIntervalSince(start))
            let done = t >= PauseRule.pauseSeconds
            let left = Int((PauseRule.pauseSeconds - min(t, PauseRule.pauseSeconds)).rounded(.up))
            VStack(spacing: 0) {
                Text(verbatim: S3T.pauseRingTitle).font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(S3Color.ink).multilineTextAlignment(.center)
                    .padding(.top, 46)
                Spacer(minLength: 0)
                ZStack {
                    Circle().stroke(Color.white.opacity(0.10), lineWidth: 5)
                    Circle().trim(from: 0, to: min(1, t / PauseRule.pauseSeconds))
                        .stroke(S3Color.gold, style: StrokeStyle(lineWidth: 5, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                    CFlower().frame(width: 62, height: 62)
                        .scaleEffect(reduceMotion || done ? 1 : flowerScale(t))
                        .shadow(color: S3Color.gold.opacity(0.45), radius: 14)
                    Text(verbatim: "\(left)").font(.s3Display(15, weight: .medium)).foregroundStyle(S3Color.goldInk)
                        .frame(width: 26, height: 26).background(Circle().fill(S3Color.gold2))
                        .opacity(done ? 0 : 1)
                }
                .frame(width: 132, height: 132)
                .accessibilityElement()
                .accessibilityLabel(Text(verbatim: S3T.tryBreathe))
                .accessibilityValue(Text(verbatim: "\(left)"))
                Text(verbatim: done ? S3T.tryChoose : S3T.tryBreathe).font(.system(size: 12, weight: .medium))
                    .foregroundStyle(S3Color.ink2).padding(.top, 12)
                Spacer(minLength: 0)
                Button { S3Haptic.tick(); onChoice(true) } label: {
                    Text(verbatim: S3T.pauseOpenFor(PauseRule.defaultSessionMinutes)).font(.system(size: 12.5, weight: .semibold))
                        .foregroundStyle(done ? S3Color.goldInk : S3Color.ink3)
                        .frame(maxWidth: .infinity, minHeight: 40)
                        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(done ? S3Color.gold : Color.white.opacity(0.06)))
                }
                .buttonStyle(UPressStyle())
                .disabled(!done)
                Button { S3Haptic.firm(); onChoice(false) } label: {
                    Text(verbatim: S3T.pauseKeepClosed).font(.system(size: 12.5, weight: .medium)).foregroundStyle(S3Color.ink)
                        .frame(maxWidth: .infinity, minHeight: 40)
                }
                .buttonStyle(UPressStyle())
            }
            .padding(.horizontal, 16).padding(.bottom, 10)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Color(red: 0.035, green: 0.035, blue: 0.039))
            .onChange(of: Int(t / 4)) { beat in
                guard beat != lastBeat, !done else { return }
                lastBeat = beat
                UIImpactFeedbackGenerator(style: .soft).impactOccurred()
            }
        }
    }

    /// Grows to 1.3 breathing in (4 s), shrinks to 0.8 breathing out (4 s).
    private func flowerScale(_ t: Double) -> CGFloat {
        let phase = t.truncatingRemainder(dividingBy: 8)
        let inhale = phase < 4
        let p = (inhale ? phase : phase - 4) / 4
        let e = 0.5 - 0.5 * cos(p * .pi)
        return CGFloat(inhale ? 0.8 + 0.5 * e : 1.3 - 0.5 * e)
    }
}

/// A small gold flower: six petals round a light middle.
private struct CFlower: View {
    var body: some View {
        Canvas { g, size in
            let c = CGPoint(x: size.width / 2, y: size.height / 2)
            let r = min(size.width, size.height) / 2
            for i in 0..<6 {
                var petal = Path(ellipseIn: CGRect(x: -r * 0.26, y: -r * 0.98, width: r * 0.52, height: r * 0.98))
                petal = petal.applying(CGAffineTransform(rotationAngle: CGFloat(i) * .pi / 3))
                    .applying(CGAffineTransform(translationX: c.x, y: c.y))
                g.fill(petal, with: .linearGradient(Gradient(colors: [S3Color.gold2, Color(red: 0.788, green: 0.604, blue: 0.271)]),
                                                    startPoint: CGPoint(x: c.x, y: c.y - r), endPoint: c))
            }
            g.fill(Path(ellipseIn: CGRect(x: c.x - r * 0.26, y: c.y - r * 0.26, width: r * 0.52, height: r * 0.52)),
                   with: .color(Color(red: 1, green: 0.953, blue: 0.812)))
        }
        .accessibilityHidden(true)
    }
}

/// The end of the try: closed, or open for a few minutes.
private struct CTryEnd: View {
    let opened: Bool

    var body: some View {
        VStack(spacing: 12) {
            Image(opened ? "obj_hourglass" : "obj_lock").resizable().scaledToFit().frame(width: 64, height: 64)
                .accessibilityHidden(true)
            Text(verbatim: opened ? S3T.tryOpened(PauseRule.defaultSessionMinutes) : S3T.tryStayed)
                .font(.s3Display(16, weight: .regular)).foregroundStyle(S3Color.gold2)
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
        }
        .padding(18)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color(red: 0.035, green: 0.035, blue: 0.039))
    }
}

// MARK: - Quiet hours

/// "When should it be quiet?": the quiet dial, three presets, "Calls and alarms always work."
/// Shown only when the rule is quiet hours. Ports Android `QuietStep` (UnrotSetup3Round4B.kt).
/// - start / end: minutes after midnight (setting either marks the hours as the person's own).
/// - hint: where the suggestion came from ("Set from your bedtime, 23:00"), or nil.
struct S3Quiet: View {
    @Binding var start: Int
    @Binding var end: Int
    let hint: String?

    var body: some View {
        S3Page(spacing: 14) {
            S3Title(S3T.quietTitle, em: S3T.quietEm)
            S3AirAbove()
            CQuietDial(start: $start, end: $end).frame(maxWidth: .infinity)
            if let hint {
                HStack(spacing: 8) {
                    Image("obj_moon").resizable().scaledToFit().frame(width: 28, height: 28).accessibilityHidden(true)
                    Text(verbatim: hint).font(.system(size: 12.5, weight: .medium)).foregroundStyle(S3Color.gold2)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .padding(.leading, 8).padding(.trailing, 14).padding(.vertical, 4)
                .background(Capsule().fill(S3Color.gold.opacity(0.10)))
                .frame(maxWidth: .infinity)
                .accessibilityElement(children: .combine)
            }
            // On a narrow phone the three never truncate: they go to a second row instead.
            ViewThatFits(in: .horizontal) {
                HStack(spacing: 8) { ForEach(S3T.quietPresets.indices, id: \.self) { preset($0) } }
                VStack(spacing: 8) {
                    HStack(spacing: 8) { preset(0); preset(1) }
                    preset(2)
                }
            }
            .frame(maxWidth: .infinity)
            Text(verbatim: S3T.quietCalls).font(.footnote).foregroundStyle(S3Color.ink2)
                .multilineTextAlignment(.center).frame(maxWidth: .infinity)
            S3AirBelow()
        }
    }

    /// A preset chip, lit when the hours are exactly its hours (none is lit for hours of one's own).
    private func preset(_ i: Int) -> some View {
        let p = S3T.quietPresets[i]
        let lit = ((start % 1440) + 1440) % 1440 == p.start && ((end % 1440) + 1440) % 1440 == p.end
        return S3Chip(text: p.title, on: lit, burst: true) {
            start = p.start; end = p.end
        }
        .fixedSize()
    }
}

/// Quiet hours on a 24-hour ring (Android `QuietDial`, rich): midnight at the top, the quiet stretch as
/// a band of night from deep blue to gold, a moon where it starts and a sun where it ends, stars in the
/// band, hour marks, a dot for now. Dragging moves the nearer end in half-hour steps with a tick each;
/// VoiceOver gets the times and four actions.
private struct CQuietDial: View {
    @Binding var start: Int
    @Binding var end: Int
    @State private var dragging: Int?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    /// 272 points on a standard phone; smaller on short ones (an SE gets about 240) and never wider than the page.
    private var side: CGFloat {
        let screen = UIScreen.main.bounds
        let byHeight = screen.height < 740 ? max(200, screen.height * 0.36) : 272
        return min(272, byHeight, screen.width - 44)
    }
    private var stroke: CGFloat { side < 250 ? 22 : 26 }
    private var radius: CGFloat { side / 2 - stroke / 2 - 24 }

    var body: some View {
        let len = cQuietLength(start, end)
        let now = cNowMinute()
        ZStack {
            TimelineView(.animation(minimumInterval: 1 / 20, paused: reduceMotion)) { context in
                let twinkle = reduceMotion ? -1 : context.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 8.4) / 8.4
                dial(len: len, now: now, twinkle: twinkle)
            }
            VStack(spacing: 2) {
                Text(verbatim: "\(S3Date.clock(start))–\(S3Date.clock(end))").font(.s3Display(24, weight: .regular)).foregroundStyle(S3Color.ink)
                Text(verbatim: S3T.quietLength(len)).font(.system(size: 12.5)).foregroundStyle(S3Color.gold2)
                Text(verbatim: waitLine(now: now, len: len)).font(.system(size: 11)).foregroundStyle(S3Color.ink3)
            }
            .accessibilityHidden(true)
        }
        .frame(width: side, height: side)
        .contentShape(Circle())
        .gesture(drag)
        .accessibilityElement()
        .accessibilityLabel(Text(verbatim: S3T.quietDialSpoken(S3Date.clock(start), S3Date.clock(end))))
        .accessibilityValue(Text(verbatim: S3T.quietLength(len)))
        .accessibilityAction(named: Text(verbatim: S3T.quietStartEarlier)) { move(0, start - 30) }
        .accessibilityAction(named: Text(verbatim: S3T.quietStartLater)) { move(0, start + 30) }
        .accessibilityAction(named: Text(verbatim: S3T.quietEndEarlier)) { move(1, end - 30) }
        .accessibilityAction(named: Text(verbatim: S3T.quietEndLater)) { move(1, end + 30) }
    }

    private func waitLine(now: Int, len: Int) -> String {
        if cQuietLength(start, now) < len { return S3T.quietNow }
        return S3T.quietStartsIn(cQuietLength(now, start))
    }

    private func point(_ minute: Double, _ r: CGFloat, _ c: CGPoint) -> CGPoint {
        let a = (minute / 1440 * 360 - 90) * .pi / 180
        return CGPoint(x: c.x + r * CGFloat(cos(a)), y: c.y + r * CGFloat(sin(a)))
    }

    private func dial(len: Int, now: Int, twinkle: Double) -> some View {
        Canvas { g, size in
            let c = CGPoint(x: size.width / 2, y: size.height / 2)
            let r = radius
            // the track
            g.stroke(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: r * 2, height: r * 2)),
                     with: .color(Color.white.opacity(0.10)), lineWidth: stroke)
            // 24 hour marks inside the ring, longer every three hours
            for h in 0..<24 {
                let r1 = r - stroke / 2 - 6
                let r2 = r1 - (h % 3 == 0 ? 6 : 3)
                var tick = Path()
                tick.move(to: point(Double(h * 60), r1, c)); tick.addLine(to: point(Double(h * 60), r2, c))
                g.stroke(tick, with: .color(Color.white.opacity(h % 3 == 0 ? 0.4 : 0.14)), style: StrokeStyle(lineWidth: 1.5, lineCap: .round))
            }
            let from = -90 + Double(start) / 1440 * 360
            let sweep = Double(len) / 1440 * 360
            var band = Path()
            band.addArc(center: c, radius: r, startAngle: .degrees(from), endAngle: .degrees(from + sweep), clockwise: false)
            // a soft glow under the night band
            for (w, a) in [(2.0, 0.07), (1.5, 0.11)] {
                var soft = g
                soft.opacity = a
                soft.stroke(band, with: .conicGradient(Gradient(colors: [cNightViolet, S3Color.gold, cNightViolet]), center: c, angle: .degrees(from)),
                            style: StrokeStyle(lineWidth: stroke * CGFloat(w), lineCap: .round))
            }
            let part = min(0.98, max(0.02, sweep / 360))
            let night = Gradient(stops: [.init(color: cNightBlue, location: 0), .init(color: cNightViolet, location: part * 0.55),
                                         .init(color: S3Color.gold, location: part), .init(color: S3Color.gold, location: (part + 1) / 2),
                                         .init(color: cNightBlue, location: 1)])
            g.stroke(band, with: .conicGradient(night, center: c, angle: .degrees(from)), style: StrokeStyle(lineWidth: stroke, lineCap: .round))
            // about one star for every quiet hour, twinkling inside the band
            let n = max(3, Int((Double(len) / 60).rounded()))
            for i in 0..<n {
                let m = Double(start) + Double(len) * (Double(i) + 0.5) / Double(n)
                let rr = r + CGFloat((i % 3) - 1) * 6
                let alpha = twinkle < 0 ? 0.7 : 0.2 + 0.8 * (0.5 + 0.5 * sin(2 * .pi * (twinkle * Double(2 + i % 4) + Double(i) * 0.3)))
                let p = point(m, rr, c)
                let d = 1 + CGFloat(i % 2) * 0.6
                g.fill(Path(ellipseIn: CGRect(x: p.x - d, y: p.y - d, width: d * 2, height: d * 2)), with: .color(Color.white.opacity(alpha * 0.9)))
            }
            // the time now: a small white dot just outside the ring
            let pn = point(Double(now), r + stroke / 2 + 6, c)
            g.fill(Path(ellipseIn: CGRect(x: pn.x - 6, y: pn.y - 6, width: 12, height: 12)), with: .color(Color.white.opacity(0.35)))
            g.fill(Path(ellipseIn: CGRect(x: pn.x - 3.5, y: pn.y - 3.5, width: 7, height: 7)), with: .color(.white))
            // a moon where the quiet begins, a sun where it ends
            for (i, m) in [start, end].enumerated() {
                let p = point(Double(m), r, c)
                let hr: CGFloat = dragging == i ? 20 : 17
                if dragging == i {
                    g.fill(Path(ellipseIn: CGRect(x: p.x - hr * 1.9, y: p.y - hr * 1.9, width: hr * 3.8, height: hr * 3.8)),
                           with: .radialGradient(Gradient(colors: [S3Color.gold.opacity(0.55), .clear]), center: p, startRadius: 0, endRadius: hr * 1.9))
                }
                let disc = Path(ellipseIn: CGRect(x: p.x - hr, y: p.y - hr, width: hr * 2, height: hr * 2))
                g.fill(disc, with: .color(Color(red: 0.082, green: 0.082, blue: 0.102)))
                g.stroke(disc, with: .color((i == 0 ? cNightBlue : S3Color.gold).opacity(0.9)), lineWidth: 1.5)
                let art = g.resolve(Image(i == 0 ? "obj_moon" : "obj_sun"))
                let s = hr * 1.5
                g.draw(art, in: CGRect(x: p.x - s / 2, y: p.y - s / 2, width: s, height: s))
            }
            // hour numbers for 0, 6, 12 and 18, just outside the ring
            for h in [0, 6, 12, 18] {
                let p = point(Double(h * 60), r + stroke / 2 + 12, c)
                g.draw(Text(verbatim: "\(h)").font(.system(size: 11, weight: .medium)).foregroundColor(S3Color.ink3), at: p)
            }
        }
        .frame(width: side, height: side)
    }

    private var drag: some Gesture {
        DragGesture(minimumDistance: 2)
            .onChanged { v in
                if dragging == nil {
                    let m = minuteAt(v.startLocation)
                    let ds = min(cQuietLength(start, m), cQuietLength(m, start))
                    let de = min(cQuietLength(end, m), cQuietLength(m, end))
                    dragging = ds <= de ? 0 : 1
                }
                if let which = dragging { move(which, minuteAt(v.location) + 15) }
            }
            .onEnded { _ in dragging = nil }
    }

    private func minuteAt(_ p: CGPoint) -> Int {
        let angle = atan2(Double(p.x - side / 2), -Double(p.y - side / 2)) * 180 / .pi
        return Int((angle + 360).truncatingRemainder(dividingBy: 360) / 360 * 1440)
    }

    private func move(_ which: Int, _ minute: Int) {
        let m = ((minute % 1440 + 1440) % 1440 / 30) * 30
        if which == 0 {
            if m != start && cQuietLength(m, end) >= 30 { start = m; S3Haptic.tick() }
        } else {
            if m != end && cQuietLength(start, m) >= 30 { end = m; S3Haptic.tick() }
        }
    }
}

// MARK: - A note to future you

/// "A note to future you.": the note with a live preview and ready lines from the answers.
/// iPhone: the shield cannot show it; it shows in Unlure (the closed page, Breathe, help now).
/// Ports Android `S3Note` (UnrotSetup3Round3.kt).
/// - note: the note (it becomes the reason the app shows).
/// - quietStart: the quiet hours' start when the rule is quiet hours, else nil.
/// - ideas: ready lines to tap.
struct S3Note: View {
    @Binding var note: String
    let quietStart: Int?
    let ideas: [String]
    /// "Save my note" was pressed: the note shows as its notebook (UnrotIdeasNote.swift).
    var saved = false
    var name = ""
    var onEdit: () -> Void = {}
    @State private var rise: CGFloat = 1
    @FocusState private var focused: Bool
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        S3Page(spacing: 12) {
            S3Title(S3T.noteTitle, em: S3T.noteTitleEm)
            S3Sub(S3T.noteWhereIOS)
            S3AirAbove()
            if saved { notebook } else { writing }
            S3AirBelow()
        }
    }

    /// Saved: the note in its brass notebook, engraved with the name and today, opening by itself.
    private var notebook: some View {
        VStack(spacing: 14) {
            CPNotebook(name: name, date: Date(), text: note.trimmingCharacters(in: .whitespacesAndNewlines), autoOpen: true, width: 270)
            Button(action: onEdit) {
                Text(verbatim: CPT.noteEdit).font(.subheadline.weight(.semibold)).foregroundStyle(S3Color.ink2)
                    .frame(minHeight: 44).padding(.horizontal, 16).contentShape(Rectangle())
            }
            .buttonStyle(.plain)
        }
        .frame(maxWidth: .infinity)
        .transition(.opacity)
    }

    @ViewBuilder private var writing: some View {
            field
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(ideas, id: \.self) { idea in
                        S3Chip(text: idea, on: note == idea) {
                            note = idea
                            focused = false
                            if !reduceMotion {
                                rise = 0
                                withAnimation(.easeOut(duration: 0.35)) { rise = 1 }
                            }
                        }
                    }
                }
                .padding(.horizontal, 22)
            }
            // A 24-point fade at the trailing edge: the cue that more ideas are to the side.
            .mask {
                HStack(spacing: 0) {
                    Rectangle().fill(Color.black)
                    LinearGradient(colors: [.black, .clear], startPoint: .leading, endPoint: .trailing).frame(width: 24)
                }
            }
            .padding(.horizontal, -22)
            preview.padding(.top, 6)
    }

    private var field: some View {
        VStack(alignment: .leading, spacing: 3) {
            S3Label(S3T.noteWords, color: S3Color.ink3).accessibilityHidden(true)
            TextField(text: $note, prompt: Text(verbatim: S3T.noteIdeaOne).foregroundColor(S3Color.ink3), axis: .vertical) {
                Text(verbatim: S3T.noteWords)
            }
            .lineLimit(2...3)
            .font(.s3Display(22, weight: .regular))
            .foregroundStyle(S3Color.ink)
            .tint(S3Color.gold)
            .textInputAutocapitalization(.sentences)
            .submitLabel(.done)
            .focused($focused)
            .onChange(of: note) { value in
                // One line, 80 characters; Return closes the keyboard.
                if value.contains("\n") { note = value.replacingOccurrences(of: "\n", with: ""); focused = false; return }
                if value.count > 80 { note = String(value.prefix(80)) }
            }
        }
        .padding(.leading, 18).padding(.trailing, 14).padding(.top, 12).padding(.bottom, 14)
        // Gold-edged, as the 2 Dec prototype's note box.
        .s3Lit(selected: true)
    }

    /// Unlure's closed page in small (UnrotClosedView): the shield, "This page is closed", the note.
    private var preview: some View {
        let empty = note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        return TimelineView(.animation(minimumInterval: 1 / 20, paused: reduceMotion)) { context in
            let t = context.date.timeIntervalSinceReferenceDate
            let glow = reduceMotion ? 0.5 : 0.5 + 0.5 * sin(t * .pi / 2)
            VStack(spacing: 0) {
                Text(verbatim: S3T.brand.uppercased()).font(.system(size: 10, weight: .semibold)).tracking(1.4).foregroundStyle(S3Color.ink3)
                ZStack {
                    Circle().fill(RadialGradient(colors: [S3Color.gold.opacity(0.14 + 0.22 * glow), .clear], center: .center, startRadius: 0, endRadius: 50))
                        .frame(width: 100, height: 100)
                    Circle().strokeBorder(S3Color.gold.opacity(0.6), lineWidth: 2).frame(width: 62, height: 62)
                    Image("obj_shield").resizable().scaledToFit().frame(width: 40, height: 40)
                }
                .frame(height: 78)
                .accessibilityHidden(true)
                Text(verbatim: S3T.notePreviewTitle).font(.s3Display(15, weight: .regular)).foregroundStyle(S3Color.ink)
                VStack(alignment: .leading, spacing: 3) {
                    Text(verbatim: S3T.notePreviewLabel.uppercased()).font(.system(size: 9, weight: .semibold)).tracking(1.2).foregroundStyle(S3Color.gold)
                    Text(verbatim: empty ? S3T.noteEmpty : S3T.quote(note.trimmingCharacters(in: .whitespacesAndNewlines)))
                        .font(.s3Display(15, weight: .regular)).italic()
                        .foregroundStyle(S3Color.gold2.opacity(empty ? 0.45 : 1))
                        .fixedSize(horizontal: false, vertical: true)
                        .opacity(0.2 + 0.8 * rise).offset(y: (1 - rise) * 4)
                    Text(verbatim: S3T.noteFrom).font(.system(size: 10)).foregroundStyle(S3Color.ink3)
                }
                .padding(10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(Color.white.opacity(0.05)))
                .overlay(alignment: .leading) { Capsule().fill(S3Color.gold).frame(width: 2.5).padding(.vertical, 9) }
                .padding(.top, 8)
            }
            .padding(.horizontal, 14).padding(.top, 14).padding(.bottom, 14)
            .frame(width: 240)
            .background(RoundedRectangle(cornerRadius: 26, style: .continuous).fill(Color(red: 0.043, green: 0.043, blue: 0.047)))
            .overlay(RoundedRectangle(cornerRadius: 26, style: .continuous).strokeBorder(Color(red: 0.165, green: 0.165, blue: 0.176), lineWidth: 1.5))
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
    }
}

// MARK: - Can we nudge you

/// "Can we nudge you?": the three kinds iPhone really sends, and what we never send.
/// Ports Android `S3Notify` (UnrotSetup3Story.kt).
/// - going: the answer was given and the flow is about to go on (the flow says the reply line).
struct S3Notify: View {
    let going: Bool
    @State private var ringAt: Date?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        S3Page(spacing: 0) {
            S3AirAbove()
            ZStack {
                Circle().fill(RadialGradient(colors: [S3Color.gold.opacity(0.24), .clear], center: .center, startRadius: 0, endRadius: 95))
                    .frame(width: 190, height: 190)
                TimelineView(.animation(minimumInterval: 1 / 30, paused: reduceMotion)) { context in
                    Image("obj_bell").resizable().scaledToFit().frame(width: 118, height: 118)
                        .rotationEffect(.degrees(swing(context.date)), anchor: UnitPoint(x: 0.5, y: 0.1))
                }
            }
            .frame(maxWidth: .infinity)
            .accessibilityHidden(true)
            S3Title(S3T.notifyTitle, em: S3T.notifyTitleEm, center: true, size: 33).padding(.top, 14)
            HStack(alignment: .top, spacing: 8) {
                ForEach(S3T.notifyKindsIOS.indices, id: \.self) { i in
                    let k = S3T.notifyKindsIOS[i]
                    VStack(spacing: 8) {
                        UStoneWell(art: k.art, size: 60)
                        Text(verbatim: k.title).font(.system(size: 13)).foregroundStyle(S3Color.ink)
                            .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    }
                    .frame(maxWidth: .infinity)
                    .accessibilityElement(children: .combine)
                }
            }
            .padding(.top, 22)
            HStack(spacing: 10) {
                S3Label(S3T.notifyNever)
                Text(verbatim: S3T.notifyNeverLine).font(.system(size: 13.5)).foregroundStyle(S3Color.ink2)
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(.horizontal, 14).padding(.vertical, 12)
            .s3Lit(radius: 16)
            .accessibilityElement(children: .combine)
            .padding(.top, 22)
            .opacity(going ? 0.6 : 1)
            S3AirBelow()
        }
        .onChange(of: going) { value in if value { ringAt = Date() } }
    }

    /// Two soft swings every 3.6 s, then a rest; one more ring when the answer is given.
    private func swing(_ date: Date) -> Double {
        if let ringAt {
            let t = date.timeIntervalSince(ringAt)
            if t < 1 { return 12 * sin(t * 6 * .pi) * (1 - t) }
        }
        let ring = date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 3.6) / 3.6
        guard ring < 0.28 else { return 0 }
        return 9 * sin(ring / 0.28 * 4 * .pi) * (1 - ring / 0.28)
    }
}

// MARK: - Here's your plan

/// "Here's your plan.": the answers that set something, then the plan's rows (adult content, the apps'
/// rule, instead, the note), each lighting gold as "Make it live" turns it on.
/// Ports Android `S3Plan` (UnrotSetup3Plan.kt).
/// - name: may be empty.
/// - rule: the apps' rule, or nil when no app was picked.
/// - quietStart / quietEnd / limitMinutes: for the rule's wording.
/// - switchesOn: how many of the three doors are closed (0 to 3).
/// - instead: up to two "instead" titles joined with " · ", or empty.
/// - note: the note, or empty.
/// - answers: the answers that set something, each with its rule.
/// - live: 0 waiting, 1 turning on, 2 live. lit: how many rows are lit.
/// - asleepBy: "23:00" when the night page was answered.
/// - selection: the picked apps, drawn as their icons on the apps' row.
/// - insteadArt: the object for the "Instead" row (the same objects "What will you do instead?" shows).
/// - onEdit: a tapped row leads back to its page.
struct S3Plan: View {
    let name: String
    let rule: S3Rule?
    let quietStart: Int
    let quietEnd: Int
    let limitMinutes: Int
    let switchesOn: Int
    let instead: String
    /// The brass object of the first thing picked to do instead (an own entry's chosen object); nil shows the star.
    var insteadArt: String? = nil
    let note: String
    /// What "Putting it together" shows, one line at a time, each ticked: only what the app really does
    /// or readies (the flow's `planSteps`).
    let steps: [String]
    let live: Int
    let lit: Int
    let asleepBy: String?
    var selection = FamilyActivitySelection()
    let onEdit: (S3PlanEdit) -> Void
    @State private var built: Bool?
    @State private var shown = 0
    @State private var active = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Group {
            if built ?? steps.isEmpty {
                plan
            } else {
                building
            }
        }
        .task {
            guard built == nil else { return }
            if reduceMotion || steps.isEmpty || live > 0 { built = true; shown = steps.count; return }
            built = false
            // About ten seconds in all, whatever the number of lines (owner, 12 Dec: it was too short).
            let each = UInt64(max(1.5, min(2.6, 10.0 / Double(steps.count))) * 1_000_000_000)
            try? await Task.sleep(nanoseconds: 500_000_000)
            while shown < steps.count, built == false {
                withAnimation(.easeOut(duration: 0.4)) { active = shown }
                try? await Task.sleep(nanoseconds: each)
                guard built == false else { return }
                withAnimation(.spring(response: 0.35, dampingFraction: 0.6)) { shown += 1 }
                S3Haptic.tick()
            }
            try? await Task.sleep(nanoseconds: 900_000_000)
            if built == false { withAnimation(.easeInOut(duration: 0.4)) { built = true } }
        }
        .onChange(of: live) { value in if value > 0 { built = true } }
    }

    // The plan's real steps arrive one at a time, each ticked when done; a tap skips it.
    private var building: some View {
        S3Page(spacing: 0) {
            S3AirAbove()
            S3Title(name.isEmpty ? S3T.planBuilding : S3T.planBuildingName(name), center: true, size: 28).padding(.top, 6)
            VStack(alignment: .leading, spacing: 16) {
                ForEach(Array(steps.enumerated()), id: \.offset) { i, line in
                    let done = shown > i
                    let now = !done && active == i
                    HStack(spacing: 14) {
                        ZStack {
                            Circle().strokeBorder(done ? S3Color.gold : Color.white.opacity(0.18), lineWidth: 1.5)
                                .background(Circle().fill(done ? S3Color.gold.opacity(0.18) : .clear))
                            if done {
                                Image(systemName: "checkmark").font(.system(size: 12, weight: .bold)).foregroundStyle(S3Color.gold2)
                                    .transition(.scale.combined(with: .opacity))
                            } else if now {
                                ProgressView().controlSize(.small).tint(S3Color.gold2)
                            }
                        }
                        .frame(width: 26, height: 26)
                        Text(verbatim: line).font(.system(size: 16, weight: done || now ? .medium : .regular))
                            .foregroundStyle(done ? S3Color.ink : (now ? S3Color.gold2 : S3Color.ink3))
                            .fixedSize(horizontal: false, vertical: true)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    .opacity(done || now ? 1 : 0.45)
                    .accessibilityElement(children: .combine)
                    .accessibilityValue(Text(verbatim: done ? S3T.on : ""))
                }
            }
            .padding(.top, 28).padding(.horizontal, 6)
            Text(verbatim: S3T.planSkip).font(.system(size: 12.5)).foregroundStyle(S3Color.ink3)
                .frame(maxWidth: .infinity).padding(.top, 28)
                .accessibilityHidden(true)
            S3AirBelow()
        }
        .contentShape(Rectangle())
        .onTapGesture { withAnimation(.easeInOut(duration: 0.3)) { built = true } }
        .accessibilityAction(named: Text(verbatim: S3T.planSkip)) { built = true }
    }

    private var greatDay: String {
        S3Date.long(Calendar.current.date(byAdding: .day, value: 29, to: Date()) ?? Date())
    }

    private var plan: some View {
        S3Page(spacing: 0) {
            S3Title(name.isEmpty ? S3T.planTitle : S3T.planTitleName(name), em: S3T.planTitleEm).padding(.top, 10)
            // The first great tree's day as the hero (onboarding detail pass, 12 Dec).
            VStack(spacing: 4) {
                Image("tree_pine").resizable().scaledToFit().frame(width: 84, height: 84).accessibilityHidden(true)
                S3Title(S3T.planGreat(greatDay), em: greatDay, center: true, size: 21)
            }
            .frame(maxWidth: .infinity)
            .padding(.top, 8)
            .accessibilityElement(children: .combine)
            S3AirAbove()
            VStack(spacing: 0) {
                if rule == .quiet { nightStrip }
                rows
            }
            .s3Lit(radius: 20)
            .padding(.top, 10)
            Text(verbatim: S3T.planTap).font(.system(size: 12.5)).foregroundStyle(S3Color.ink3)
                .frame(maxWidth: .infinity).padding(.vertical, 10)
                .opacity(live == 0 ? 1 : 0)
            S3AirBelow()
        }
    }

    private var nightStrip: some View {
        Button { S3Haptic.tick(); onEdit(.quiet) } label: {
            VStack(alignment: .leading, spacing: 0) {
                HStack {
                    ForEach(["12", "18", "00", "06", "12"].indices, id: \.self) { i in
                        Text(verbatim: ["12", "18", "00", "06", "12"][i]).font(.system(size: 11)).foregroundStyle(S3Color.ink3)
                        if i < 4 { Spacer(minLength: 0) }
                    }
                }
                .padding(.horizontal, 2)
                .accessibilityHidden(true)
                CNightStrip(start: quietStart, end: quietEnd).frame(height: 18).padding(.horizontal, 9).padding(.top, 7)
                    .accessibilityHidden(true)
                Text(verbatim: S3T.planQuiet(S3Date.clock(quietStart), S3Date.clock(quietEnd)) + (asleepBy.map { " · " + S3T.planAsleep($0) } ?? ""))
                    .font(.s3Display(15, weight: .regular)).foregroundStyle(S3Color.gold2).padding(.top, 8)
            }
            .padding(.horizontal, 14).padding(.top, 14).padding(.bottom, 12)
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .disabled(live != 0)
        .accessibilityHint(Text(verbatim: S3T.planChange))
    }

    @ViewBuilder private var rows: some View {
        let hasApps = rule != nil
        let hasInstead = !instead.trimmingCharacters(in: .whitespaces).isEmpty
        let hasNote = !note.isEmpty
        CPlanRow(index: 0, lit: lit, live: live, title: S3T.anAdult, sub: adultLine, warn: switchesOn == 0, line: rule == .quiet,
                 action: { onEdit(.switches) }) { S3AdultEye(size: 38) }
        if let rule, hasApps {
            CPlanRow(index: 1, lit: lit, live: live, title: S3T.planApps,
                     sub: cRuleLine(rule, limit: limitMinutes, quietStart: quietStart, quietEnd: quietEnd), warn: false, line: true,
                     action: { onEdit(.firm) }) { appsIcon }
        }
        if hasInstead {
            CPlanRow(index: 1 + (hasApps ? 1 : 0), lit: lit, live: live, title: S3T.planInstead, sub: instead, warn: false, line: true,
                     action: { onEdit(.instead) }) { Image(insteadArt ?? "obj_star").resizable().scaledToFit().frame(width: 40, height: 40) }
        }
        if hasNote {
            CPlanRow(index: 1 + (hasApps ? 1 : 0) + (hasInstead ? 1 : 0), lit: lit, live: live, title: S3T.planNote, sub: S3T.quote(note),
                     warn: false, line: true, action: { onEdit(.note) }) { Image("obj_notebook").resizable().scaledToFit().frame(width: 40, height: 40) }
        }
    }

    private var adultLine: String {
        switch switchesOn {
        case 3: return S3T.planAdultAll
        case 0: return S3T.planAdultNone
        default: return S3T.planAdultSome(switchesOn)
        }
    }

    @ViewBuilder private var appsIcon: some View {
        if let token = selection.applicationTokens.first {
            Label(token).labelStyle(.iconOnly).font(.system(size: 30)).frame(width: 40, height: 40)
        } else if let token = selection.categoryTokens.first {
            Label(token).labelStyle(.iconOnly).font(.system(size: 30)).frame(width: 40, height: 40)
        } else {
            Image("obj_phone").resizable().scaledToFit().frame(width: 40, height: 40)
        }
    }
}

/// One row of the plan: an icon, what it is, its rule, and a circle that lights gold when it goes live.
private struct CPlanRow<Icon: View>: View {
    let index: Int
    let lit: Int
    let live: Int
    let title: String
    let sub: String
    let warn: Bool
    /// A hairline above the row.
    let line: Bool
    let action: () -> Void
    @ViewBuilder var icon: Icon
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let on = index < lit
        Button { S3Haptic.tick(); action() } label: {
            HStack(spacing: 12) {
                icon.frame(width: 44, height: 44).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 1) {
                    Text(verbatim: title).font(.system(size: 15, weight: .medium)).foregroundStyle(S3Color.ink).lineLimit(1)
                    Text(verbatim: sub).font(.system(size: 12.5)).foregroundStyle(warn ? S3Color.ember : S3Color.ink2).lineLimit(2)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                ZStack {
                    Circle().fill(RadialGradient(colors: [S3Color.gold.opacity(0.55), .clear], center: .center, startRadius: 0, endRadius: 21))
                        .frame(width: 42, height: 42).opacity(on ? 1 : 0)
                    Circle().strokeBorder(Color.white.opacity(0.14), lineWidth: 1.5).frame(width: 22, height: 22).opacity(on ? 0 : 1)
                    Circle().fill(S3Color.gold).frame(width: 22, height: 22).scaleEffect(on ? 1 : 0.01)
                    S3Tick(color: S3Color.goldInk).frame(width: 12, height: 12).opacity(on ? 1 : 0)
                }
                .frame(width: 22, height: 22)
                .animation(reduceMotion ? nil : .easeOut(duration: 0.3), value: on)
                .accessibilityHidden(true)
            }
            .padding(.horizontal, 12).padding(.vertical, 9)
            .background(S3Color.gold.opacity(on ? 0.07 : 0))
            .overlay(alignment: .top) { if line { Rectangle().fill(S3Color.edge).frame(height: 1) } }
            .contentShape(Rectangle())
        }
        .buttonStyle(UPressStyle())
        .disabled(live != 0)
        .accessibilityElement(children: .combine)
        .accessibilityValue(Text(verbatim: on ? S3T.planRowOn : ""))
        .accessibilityHint(Text(verbatim: live == 0 ? S3T.planChange : ""))
    }
}

/// The night as a band across one day from noon to noon: deep blue to gold, a moon where it starts,
/// a sun where it ends, and a white tick at the time now.
private struct CNightStrip: View {
    let start: Int
    let end: Int
    @State private var wiped: CGFloat = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        GeometryReader { geo in
            let w = geo.size.width
            let h: CGFloat = 12
            let mid = geo.size.height / 2
            let len = CGFloat(cQuietLength(start, end))
            let l = w * CGFloat(((start - 720) % 1440 + 1440) % 1440) / 1440
            let full = min(w * len / 1440, w - l)
            let nx = w * CGFloat(((cNowMinute() - 720) % 1440 + 1440) % 1440) / 1440
            ZStack(alignment: .topLeading) {
                Capsule().fill(Color(red: 0.122, green: 0.122, blue: 0.141)).frame(width: w, height: h).offset(y: mid - h / 2)
                Capsule().fill(LinearGradient(colors: [cNightBlue, Color(red: 0.294, green: 0.290, blue: 0.502), Color(red: 0.427, green: 0.353, blue: 0.541), S3Color.gold],
                                              startPoint: .leading, endPoint: .trailing))
                    .frame(width: max(h, full), height: h)
                    .mask(alignment: .leading) { Rectangle().frame(width: max(h, full) * wiped) }
                    .offset(x: l, y: mid - h / 2)
                cKnob(Color(red: 0.078, green: 0.102, blue: 0.2), Color(red: 0.624, green: 0.698, blue: 1), Color(red: 0.875, green: 0.902, blue: 1))
                    .offset(x: l - 9, y: mid - 9)
                cKnob(Color(red: 0.165, green: 0.125, blue: 0.063), Color(red: 0.941, green: 0.831, blue: 0.596), Color(red: 0.965, green: 0.843, blue: 0.498))
                    .offset(x: l + full - 9, y: mid - 9)
                    .opacity(wiped > 0.97 ? 1 : 0)
                Capsule().fill(Color.white).frame(width: 2, height: h + 6).offset(x: nx - 1, y: mid - h / 2 - 3)
            }
        }
        .onAppear {
            if reduceMotion { wiped = 1; return }
            withAnimation(.timingCurve(0.4, 0, 0.2, 1, duration: 1.4).delay(0.3)) { wiped = 1 }
        }
    }

    private func cKnob(_ fill: Color, _ ring: Color, _ dot: Color) -> some View {
        ZStack {
            Circle().fill(fill)
            Circle().strokeBorder(ring, lineWidth: 1.5)
            Circle().fill(dot).frame(width: 6.5, height: 6.5)
        }
        .frame(width: 18, height: 18)
    }
}

// MARK: - Your promise

/// "Your promise to yourself.": up to three lines from the answers, signed by holding a ring for two
/// seconds (a slipped finger drains it at half the speed), then the name as a signature.
/// Ports Android `S3Pledge` (UnrotSetup3Round3.kt).
/// - name: may be empty.
/// - lines: the promises.
/// - planted: signed (the flow then shows "Next").
/// - onSigned: the hold finished; the flow goes on.
struct S3Pledge: View {
    let name: String
    let lines: [String]
    @Binding var planted: Bool
    let onSigned: () -> Void
    @State private var progress: Double = 0
    @State private var holding = false
    @State private var driving = false
    @State private var signedNow = false
    @State private var sparks = 0
    @State private var pop: CGFloat = 1

    var body: some View {
        S3Page(spacing: 12) {
            S3Title(name.isEmpty ? S3T.pledgeTitle : S3T.pledgeTitleName(name), em: S3T.pledgeTitleEm)
            S3Sub(S3T.pledgeSub)
            S3AirAbove()
            VStack(alignment: .leading, spacing: 4) {
                ForEach(Array(lines.prefix(3).enumerated()), id: \.offset) { _, line in
                    HStack(alignment: .top, spacing: 12) {
                        Circle().fill(S3Color.gold).frame(width: 6, height: 6).padding(.top, 10).accessibilityHidden(true)
                        Text(verbatim: line).font(.s3Display(19, weight: .regular)).foregroundStyle(S3Color.ink)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(.vertical, 5)
                }
            }
            ring.frame(maxWidth: .infinity)
            signature.frame(maxWidth: .infinity, minHeight: 64)
            S3AirBelow()
        }
        .onAppear { if planted { progress = 1 } }
    }

    private var ring: some View {
        let p = planted ? 1 : progress
        return ZStack {
            Circle().stroke(Color.white.opacity(0.07), lineWidth: 4).padding(5)
            if p > 0 {
                Circle().trim(from: 0, to: p).stroke(S3Color.gold.opacity(0.22), style: StrokeStyle(lineWidth: 13, lineCap: .round))
                    .rotationEffect(.degrees(-90)).padding(5)
                Circle().trim(from: 0, to: p).stroke(S3Color.gold, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                    .rotationEffect(.degrees(-90)).padding(5)
            }
            S3Jar("jar3_seed", size: 186).opacity(1 - p)
            S3Jar("jar3_sapling", size: 186).opacity(p).scaleEffect(0.96 + 0.04 * p)
            S3Sparks(fire: sparks).frame(width: 212, height: 212)
        }
        .frame(width: 212, height: 212)
        .contentShape(Circle())
        .gesture(DragGesture(minimumDistance: 0)
            .onChanged { _ in
                guard !planted, !holding else { return }
                holding = true
                drive()
            }
            .onEnded { _ in holding = false })
        .accessibilityElement()
        .accessibilityLabel(Text(verbatim: planted ? S3T.pledgeSigned : S3T.pledgeHold))
        .accessibilityAddTraits(.isButton)
        .accessibilityAction { if !planted { progress = 1; finish() } }
    }

    @ViewBuilder private var signature: some View {
        if planted {
            VStack(spacing: 8) {
                if !name.isEmpty {
                    Text(verbatim: name).font(.s3Display(30, weight: .regular)).italic().foregroundStyle(S3Color.gold2).lineLimit(1)
                        .padding(.horizontal, 14).padding(.bottom, 4)
                        .overlay(alignment: .bottom) { Rectangle().fill(S3Color.gold.opacity(0.5)).frame(height: 1) }
                        .scaleEffect(pop).opacity(Double(min(1, max(0, pop))))
                }
                Text(verbatim: S3T.pledgeSigned).font(.system(size: 12.5)).foregroundStyle(S3Color.ink2)
            }
            .accessibilityElement(children: .combine)
        } else {
            Text(verbatim: holding ? S3T.pledgeKeep : S3T.pledgeHold).font(.system(size: 15, weight: .medium))
                .foregroundStyle(holding ? S3Color.gold2 : S3Color.ink)
                .accessibilityHidden(true)
        }
    }

    /// One loop for filling and draining, on real time (two seconds to fill, four to drain).
    private func drive() {
        guard !driving else { return }
        driving = true
        Task { @MainActor in
            var last = Date()
            var beat = -1
            while !planted {
                try? await Task.sleep(nanoseconds: 16_000_000)
                let now = Date()
                let dt = now.timeIntervalSince(last)
                last = now
                if holding {
                    progress = min(1, progress + dt / 2)
                    let step = Int(progress * progress * 24)
                    if step > beat {
                        beat = step
                        UIImpactFeedbackGenerator(style: .light).impactOccurred(intensity: CGFloat(0.3 + 0.7 * progress))
                    }
                    if progress >= 1 { finish(); break }
                } else {
                    progress = max(0, progress - dt / 4)
                    beat = Int(progress * progress * 24)
                    if progress <= 0 { break }
                }
            }
            driving = false
        }
    }

    private func finish() {
        guard !planted else { return }
        holding = false
        S3Haptic.confirm()
        sparks += 1
        pop = 0.6
        planted = true
        withAnimation(.spring(response: 0.45, dampingFraction: 0.45)) { pop = 1 }
        signedNow = true
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.6) { if signedNow { onSigned() } }
    }
}

// MARK: - Plant your first tree

/// "Plant your first tree": its kind, when the day ends, the evening question.
/// Ports Android `PlantFirstTreeStep`, with UnrotFirstTreePicker (UnrotSetupParts.swift) for the choices.
/// - seedKind: "oak", "pine" or "olive".
/// - dayEnd: the hour the day ends (0 to TreeRuns.maxDayEndHour).
/// - evening: the evening question, 0 off, 1 every day, 2 Sundays.
/// - notSaved: the apps' rule could not be written (say so, plainly).
struct S3Done: View {
    @Binding var seedKind: String
    @Binding var dayEnd: Int
    @Binding var evening: Int
    let notSaved: Bool
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        S3Page(spacing: 14) {
            S3AirAbove()
            ZStack {
                Circle().fill(RadialGradient(colors: [S3Color.gold.opacity(0.30), S3Color.gold.opacity(0.08), .clear],
                                             center: .center, startRadius: 0, endRadius: 110))
                    .frame(width: 220, height: 220)
                Image("tree_" + seedKind).resizable().scaledToFit().frame(width: 176, height: 176)
                    .id(seedKind)
                    .transition(.opacity.combined(with: .scale(scale: 0.92)))
            }
            .frame(height: 200)
            .frame(maxWidth: .infinity)
            .animation(reduceMotion ? nil : .spring(response: 0.4, dampingFraction: 0.7), value: seedKind)
            .accessibilityHidden(true)
            S3Title(S3T.doneTitle, center: true)
            S3Sub(S3T.doneBody, center: true)
            UnrotFirstTreePicker(seedKind: $seedKind, dayEnd: $dayEnd, evening: $evening)
            if notSaved {
                Text(verbatim: S3T.notSaved).font(.footnote).foregroundStyle(UPalette.warn)
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity)
            }
            S3AirBelow()
        }
    }
}

// MARK: - You're unlured

/// "You're unlured, Sam.": a warm light, a gold hook that falls away, the name; it goes on by itself.
/// Ports Android `S3Unlured` (UnrotSetup3Round3.kt).
/// - name: may be empty.
/// - onNext: go on (by itself after a moment, or at a tap).
struct S3Unlured: View {
    let name: String
    let onNext: () -> Void
    @State private var arrived = false
    @State private var fallAt: Date?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.accessibilityVoiceOverEnabled) private var voiceOver

    var body: some View {
        S3Page(spacing: 0) {
            S3AirAbove()
            hook.frame(width: 70, height: 120).frame(maxWidth: .infinity)
            Text(verbatim: S3T.brand.uppercased()).font(.system(size: 12, weight: .medium)).tracking(5).foregroundStyle(S3Color.gold)
                .frame(maxWidth: .infinity).padding(.top, 18)
                .accessibilityHidden(true)
            title.padding(.top, 10)
            Text(verbatim: S3T.unluredSub).font(.system(size: 15.5)).foregroundStyle(S3Color.ink2)
                .multilineTextAlignment(.center).frame(maxWidth: .infinity).padding(.top, 10)
            Text(verbatim: S3T.unluredNext).font(.system(size: 12.5)).foregroundStyle(S3Color.ink3)
                .multilineTextAlignment(.center).frame(maxWidth: .infinity).padding(.top, 28)
            S3AirBelow()
        }
        .background {
            GeometryReader { geo in
                // a warm light in the middle of the dark page; no rays, no edges
                RadialGradient(colors: [S3Color.gold.opacity(0.20), S3Color.gold.opacity(0.06), .clear],
                               center: UnitPoint(x: 0.5, y: 0.42), startRadius: 0, endRadius: geo.size.width * 0.85)
            }
            .ignoresSafeArea()
            .accessibilityHidden(true)
        }
        .opacity(arrived ? 1 : 0)
        .task {
            withAnimation(reduceMotion ? nil : .easeOut(duration: 0.8)) { arrived = true }
            try? await Task.sleep(nanoseconds: 900_000_000)
            S3Haptic.confirm()
            fallAt = reduceMotion ? Date.distantPast : Date()
            try? await Task.sleep(nanoseconds: 2_700_000_000)
            // A VoiceOver user goes on with the button, in their own time.
            if !Task.isCancelled && !voiceOver { onNext() }
        }
    }

    private var title: some View {
        let post = name.isEmpty ? S3T.unluredPost : S3T.unluredPostName(name)
        return (Text(verbatim: S3T.unluredPre).foregroundColor(S3Color.ink)
            + Text(verbatim: S3T.unluredEm).italic().foregroundColor(S3Color.gold2)
            + Text(verbatim: post).foregroundColor(S3Color.ink))
            .font(.s3Display(40, weight: .regular))
            .multilineTextAlignment(.center)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity)
            .accessibilityElement()
            .accessibilityLabel(Text(verbatim: name.isEmpty ? S3T.unluredSpoken : S3T.unluredSpokenName(name)))
            .accessibilityAddTraits(.isHeader)
    }

    private var hook: some View {
        TimelineView(.animation(minimumInterval: 1 / 60, paused: fallAt == nil || reduceMotion)) { context in
            Canvas { g, size in
                var p: Double = 0
                if let fallAt { p = min(1, max(0, context.date.timeIntervalSince(fallAt) / 1.1)) }
                guard p < 1 else { return }
                let e = p * p
                let deg = e < 0.25 ? -18 * (e / 0.25) : -18 + 58 * ((e - 0.25) / 0.75)
                let drop = e < 0.25 ? 0 : 160 * ((e - 0.25) / 0.75)
                let w: CGFloat = 46
                var gg = g
                gg.opacity = 1 - e
                gg.translateBy(x: (size.width - w) / 2 + 4, y: CGFloat(drop))
                gg.translateBy(x: w * 15 / 60, y: w)
                gg.rotate(by: .degrees(deg))
                gg.translateBy(x: -w * 15 / 60, y: -w)
                let parts = cHook(w)
                gg.stroke(parts.eye, with: .color(S3Color.gold), lineWidth: 3 * w / 60)
                gg.stroke(parts.shank, with: .color(S3Color.gold), style: StrokeStyle(lineWidth: 5 * w / 60, lineCap: .round))
                gg.fill(parts.barb, with: .color(S3Color.gold))
            }
        }
        .accessibilityHidden(true)
    }
}

// MARK: - Day 1

/// "Four small things today.": the first day's checklist, with what is already done.
/// Ports Android `S3FirstDay` (UnrotSetup3Plan.kt).
/// - switchesOn: doors closed, 0 to 3.
/// - appsPicked: apps have a rule.
/// - rulePauses: the rule is a breath first ("Your apps wait for a breath.").
/// - eveningOn: the evening question is on.
struct S3FirstDay: View {
    let switchesOn: Int
    let appsPicked: Bool
    let rulePauses: Bool
    let eveningOn: Bool
    @State private var go = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var items: [(art: String?, title: String, sub: String, done: Bool)] {
        [("obj_sprout", S3T.fdSeed, S3T.fdDone, true),
         (nil, S3T.fdAdult, switchesOn >= 3 ? S3T.fdAdultAll : S3T.fdAdultLeft(3 - switchesOn), switchesOn >= 3),
         ("obj_hourglass", S3T.fdApp, appsPicked ? (rulePauses ? S3T.fdAppWaits : S3T.fdAppRule) : S3T.fdAppNone, appsPicked),
         ("obj_moon", S3T.fdEvening, eveningOn ? S3T.fdEveningOn : S3T.fdEveningOff, false)]
    }

    var body: some View {
        let list = items
        let done = list.filter { $0.done }.count
        S3Page(spacing: 0) {
            S3AirAbove()
            Text(verbatim: S3T.fdEyebrow.uppercased()).font(.system(size: 12, weight: .medium)).tracking(3.8).foregroundStyle(S3Color.ink3)
                .frame(maxWidth: .infinity)
            S3Title(S3T.fdTitle, em: S3T.fdTitleEm, center: true).padding(.top, 10)
            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    Capsule().fill(Color.white.opacity(0.10))
                    Capsule().fill(S3Color.gold).frame(width: geo.size.width * (go ? CGFloat(done) / 4 : 0))
                }
            }
            .frame(height: 3)
            .padding(.top, 22)
            .accessibilityHidden(true)
            Text(verbatim: S3T.fdCount(done)).font(.system(size: 12.5)).foregroundStyle(S3Color.ink2)
                .frame(maxWidth: .infinity).padding(.top, 8)
            VStack(spacing: 0) {
                ForEach(list.indices, id: \.self) { i in
                    let item = list[i]
                    HStack(spacing: 13) {
                        S3Well(item.art, size: 56)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(verbatim: item.title).font(.system(size: 15.5, weight: .medium)).foregroundStyle(item.done ? S3Color.gold2 : S3Color.ink)
                            Text(verbatim: item.sub).font(.system(size: 12.5)).foregroundStyle(S3Color.ink2)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        S3Seal(on: item.done)
                    }
                    .padding(.horizontal, 12).padding(.vertical, 11)
                    .overlay(alignment: .top) { if i > 0 { Rectangle().fill(S3Color.edge).frame(height: 1) } }
                    .accessibilityElement(children: .combine)
                    .accessibilityValue(Text(verbatim: item.done ? S3T.fdDone : ""))
                }
            }
            .s3Lit(radius: 20)
            .padding(.top, 14)
            S3AirBelow()
        }
        .task {
            try? await Task.sleep(nanoseconds: 120_000_000)
            withAnimation(reduceMotion ? nil : .easeOut(duration: 1).delay(0.3)) { go = true }
        }
    }
}

// MARK: - The short way's test

/// The short way's test: open one of the picked apps and see it ask first, then come back. iPhone
/// cannot see the shield appear, so this stays a manual step.
/// Ports Android `TestStep`.
/// - started: the person said it asked them first (the flow's button then says "I'm back").
/// - onOpen: "It asked me first" was tapped.
struct S3Test: View {
    let started: Bool
    let onOpen: () -> Void
    @State private var nothing = false

    var body: some View {
        S3Page(spacing: 14) {
            S3AirAbove()
            ZStack {
                Circle().fill(RadialGradient(colors: [S3Color.gold.opacity(0.22), .clear], center: .center, startRadius: 0, endRadius: 80))
                    .frame(width: 160, height: 160)
                UStoneWell(art: "obj_pause", size: 88)
            }
            .frame(maxWidth: .infinity)
            .accessibilityHidden(true)
            S3Title(S3T.testTitleIOS, center: true)
            S3Sub(S3T.testLineIOS, center: true)
            VStack(spacing: 9) {
                S3Row(text: S3T.testAsked, on: started, art: "obj_tick", burst: true) {
                    nothing = false
                    if !started { S3Haptic.confirm(); onOpen() }
                }
                S3Row(text: S3T.testNothing, on: nothing && !started) { nothing = true }
            }
            .padding(.top, 6)
            if started {
                Text(verbatim: S3T.doneWorked).font(.s3Display(17, weight: .regular)).foregroundStyle(S3Color.gold2)
                    .frame(maxWidth: .infinity)
            } else if nothing {
                Text(verbatim: S3T.testHelp).font(.system(size: 14)).foregroundStyle(S3Color.ink2)
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity)
            }
            S3AirBelow()
        }
    }
}
