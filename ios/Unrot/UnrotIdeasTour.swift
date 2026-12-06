import SwiftUI

/*
 * Idea 1: a three-stop tour of Today, once, right after setup (it replaces the older five-stop
 * tour that lived inside Today). The screen dims and one real control at a time shows through a
 * soft-edged hole: today's tree, Help now, and Protect in the tab bar. Shown once per install
 * (UnrotStore.tourSeen); You > Settings > the tour row plays it again.
 *
 * The lit things live in two places (Today's jar inside the tab's scroll view, Help now and the
 * tab bar in UnrotRootView), so each measures itself in global coordinates into `CPTourFrames`,
 * which the root passes down through the environment.
 */

/// Where each stop's real control is on screen, in global coordinates.
@MainActor
final class CPTourFrames: ObservableObject {
    @Published private(set) var frames: [Int: CGRect] = [:]

    func set(_ stop: Int, _ rect: CGRect) {
        if let old = frames[stop], abs(old.minX - rect.minX) < 0.5, abs(old.minY - rect.minY) < 0.5,
           abs(old.width - rect.width) < 0.5, abs(old.height - rect.height) < 0.5 { return }
        frames[stop] = rect
    }
}

private struct CPTourKey: EnvironmentKey { static let defaultValue: CPTourFrames? = nil }

extension EnvironmentValues {
    /// The tour's frame record; nil outside the main tabs.
    var cpTour: CPTourFrames? {
        get { self[CPTourKey.self] }
        set { self[CPTourKey.self] = newValue }
    }
}

private struct CPTourSpot: ViewModifier {
    let stop: Int?
    @Environment(\.cpTour) private var tour

    func body(content: Content) -> some View {
        if let stop, let tour {
            content.background {
                GeometryReader { geo in
                    let rect = geo.frame(in: .global)
                    Color.clear
                        .onAppear { tour.set(stop, rect) }
                        .onChange(of: rect) { tour.set(stop, $0) }
                }
            }
        } else {
            content
        }
    }
}

extension View {
    /// Marks this real control as one stop of the Today tour (0 the jar, 1 Help now, 2 Protect).
    func cpTourSpot(_ stop: Int?) -> some View { modifier(CPTourSpot(stop: stop)) }
}

/// The dimmed screen with one soft hole over the lit control, a one-line caption, "1 of 3",
/// Skip and Next. A tap anywhere goes on.
struct CPTourOverlay: View {
    let stop: Int
    let rect: CGRect?
    let onNext: () -> Void
    let onSkip: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var count: Int { CPT.tourStops.count }
    private var last: Bool { stop >= count - 1 }

    var body: some View {
        GeometryReader { geo in
            let origin = geo.frame(in: .global).origin
            let hole = holeRect(origin: origin)
            ZStack(alignment: .topLeading) {
                dim(hole: hole, size: geo.size)
                    .contentShape(Rectangle())
                    .onTapGesture(perform: onNext)
                    .accessibilityHidden(true)
                card
                    .frame(width: min(geo.size.width - 40, 380))
                    .position(x: geo.size.width / 2, y: cardY(hole: hole, height: geo.size.height))
            }
            .animation(reduceMotion ? nil : .easeInOut(duration: 0.4), value: stop)
        }
        .ignoresSafeArea()
        .transition(.opacity)
    }

    /// The hole, in this overlay's own space, a little larger than the control (the jar's painting
    /// has a dark margin, so its hole is drawn inside the picture instead).
    private func holeRect(origin: CGPoint) -> CGRect? {
        guard let rect else { return nil }
        let local = rect.offsetBy(dx: -origin.x, dy: -origin.y)
        return stop == 0 ? local.insetBy(dx: local.width * 0.12, dy: local.height * 0.08) : local.insetBy(dx: -8, dy: -8)
    }

    private func corner(_ hole: CGRect) -> CGFloat { stop == 0 ? min(hole.width, hole.height) * 0.42 : hole.height / 2 }

    private func dim(hole: CGRect?, size: CGSize) -> some View {
        ZStack {
            Color.black.opacity(0.8)
            if let hole {
                RoundedRectangle(cornerRadius: corner(hole), style: .continuous)
                    .frame(width: hole.width, height: hole.height)
                    .position(x: hole.midX, y: hole.midY)
                    .blur(radius: 9)
                    .blendMode(.destinationOut)
            }
        }
        .compositingGroup()
        .overlay {
            if let hole {
                // A soft gold rim round the hole, never a hard edge.
                RoundedRectangle(cornerRadius: corner(hole), style: .continuous)
                    .stroke(UPalette.gold.opacity(0.55), lineWidth: 2)
                    .frame(width: hole.width + 4, height: hole.height + 4)
                    .position(x: hole.midX, y: hole.midY)
                    .blur(radius: 4)
                    .allowsHitTesting(false)
            }
        }
    }

    private func cardY(hole: CGRect?, height: CGFloat) -> CGFloat {
        guard let hole else { return height / 2 }
        // Under the hole when there is room, above it otherwise (Help now and the tab bar are low).
        return hole.maxY + 150 < height - 30 ? hole.maxY + 86 : max(110, hole.minY - 86)
    }

    private var card: some View {
        let line = CPT.tourStops[min(stop, count - 1)]
        return VStack(alignment: .leading, spacing: 12) {
            S3Title(line.text, em: line.em, size: 21)
            HStack(spacing: 10) {
                Text(verbatim: CPT.tourCount(stop + 1, count))
                    .font(.footnote.weight(.semibold)).foregroundStyle(S3Color.ink3)
                Spacer(minLength: 6)
                if !last {
                    Button(action: onSkip) {
                        Text(verbatim: CPT.tourSkip).font(.subheadline.weight(.semibold)).foregroundStyle(S3Color.ink2)
                            .padding(.horizontal, 12).frame(minHeight: 44).contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
                Button(action: onNext) {
                    Text(verbatim: last ? CPT.tourDone : CPT.tourNext)
                        .font(.subheadline.weight(.bold)).foregroundStyle(UPalette.onGold)
                        .padding(.horizontal, 20).frame(minHeight: 44)
                        .background(UPalette.goldFill, in: Capsule())
                }
                .buttonStyle(UPressStyle())
            }
        }
        .padding(.horizontal, 18).padding(.vertical, 16)
        .s3Lit(radius: 22)
        .shadow(color: .black.opacity(0.6), radius: 24, y: 12)
        .accessibilityElement(children: .contain)
        .accessibilityAddTraits(.isModal)
    }
}
