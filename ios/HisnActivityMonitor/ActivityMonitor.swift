import DeviceActivity
import FamilyControls
import ManagedSettings
import UserNotifications
import Foundation
#if UNROT
import SafariServices
#endif

final class ActivityMonitor: DeviceActivityMonitor {
    private let budget = ManagedSettingsStore(named: .init(AppUsageConfiguration.budgetStoreName))
    private let selfControl = ManagedSettingsStore(named: .init("hisn.self-control"))
    private let always = ManagedSettingsStore(named: .init("hisn.apps.always"))
    private let window = ManagedSettingsStore(named: .init(AppUsageConfiguration.windowStoreName))
    private let guardStore = ManagedSettingsStore(named: .init(AppUsageConfiguration.guardStoreName))
    private let pause = ManagedSettingsStore(named: .init(AppUsageConfiguration.pauseStoreName))
    #if UNROT
    /// Must match UnrotRootView's Focus activity and UnrotStore.Key.feed.
    static let focusActivity = "unrot.focus"
    static let feedKey = "unrot.feed.days"
    static let focusUntilKey = "unrot.focus.until"
    /// Focus, unlimited's running session (UnrotStore.Key.focusRun).
    static let focusRunKey = "unrot.focus.run"
    #endif
    #if !UNROT
    /// Must match HisnPrayerCalm in the app.
    static let prayerCalmPrefix = "hisn.praycalm."
    static let prayerCalmStore = "hisn.praycalm"
    #endif
    /// Apple's time over HTTPS, only when the saved reading cannot settle a day.
    private let serverWait: TimeInterval = 5

    override func intervalDidStart(for activity: DeviceActivityName) {
        #if UNROT
        if activity.rawValue.hasPrefix(UnlureSafariGuard.activityPrefix) { checkSafariGuard(); return }
        #endif
        defer { checkLayers() }
        #if !UNROT
        // Prayer calm (Islamic edition): every app closes for the prayer; calls stay open, as iOS keeps them.
        if activity.rawValue.hasPrefix(Self.prayerCalmPrefix) {
            let store = ManagedSettingsStore(named: .init(Self.prayerCalmStore))
            store.shield.applicationCategories = .all()
            return
        }
        #endif
        if activity.rawValue == AppUsageConfiguration.pauseSessionActivity {
            // A new day: any session from yesterday is over, and the pause
            // shield goes back on before the monitors restart.
            endPauseSession()
            return
        }
        if isWindowActivity(activity) {
            guard let defaults = UserDefaults(suiteName: AppUsageConfiguration.group),
                  let config = AppUsageConfiguration.read(defaults),
                  config.mode == .quietHours else {
                // A stale window callback after the rule changed must not keep a shield.
                window.clearAllSettings()
                return
            }
            // The schedule fires every day; only the chosen weekdays shield. A
            // crossing window's morning leg belongs to the previous evening.
            guard AppUsageConfiguration.windowLegAllowed(activity.rawValue, days: config.days,
                                                          at: Date()) else {
                window.clearAllSettings()
                return
            }
            config.shield(window)
            return
        }
        guard activity.rawValue == AppUsageConfiguration.activity,
              let defaults = UserDefaults(suiteName: AppUsageConfiguration.group),
              let config = AppUsageConfiguration.read(defaults), config.mode == .dailyBudget else { return }
        // A registration callback in the same day must not clear an already reached budget.
        // Unreadable evidence must not clear a previously applied OS shield.
        let reached: AppUsageConfiguration.ReachedDay?
        do { reached = try AppUsageConfiguration.reachedRecord(defaults) } catch { return }
        let decision = budgetDay(reached, defaults: defaults)
        // A day confirmed over is settled there, so a later midnight never shields it again.
        if AppUsageConfiguration.intervalStarted(defaults, reached: reached, decision: decision) {
            config.shield(budget)
        } else {
            budget.clearAllSettings()
        }
    }

    override func intervalDidEnd(for activity: DeviceActivityName) {
        #if UNROT
        if activity.rawValue.hasPrefix(UnlureSafariGuard.activityPrefix) { checkSafariGuard(); return }
        #endif
        #if !UNROT
        if activity.rawValue.hasPrefix(Self.prayerCalmPrefix) {
            ManagedSettingsStore(named: .init(Self.prayerCalmStore)).clearAllSettings()
            return
        }
        #endif
        #if UNROT
        // Unrot's Focus ends on its own: lift only its own shield.
        if activity.rawValue == Self.focusActivity {
            // A re-scheduled Focus ("+5 m", "Still here?") ends later: keep its shield.
            let defaults = UserDefaults(suiteName: AppUsageConfiguration.group)
            if let data = defaults?.data(forKey: Self.focusRunKey),
               let run = try? JSONDecoder().decode(FocusRun.self, from: data),
               run.end > Date().timeIntervalSince1970 + 60 { return }
            ManagedSettingsStore(named: .init(Self.focusActivity)).clearAllSettings()
            UserDefaults(suiteName: AppUsageConfiguration.group)?.set(0, forKey: Self.focusUntilKey)
            return
        }
        #endif
        // A pause activity covers the whole day; its end is a second chance to
        // put the shield back if a threshold callback was missed.
        if activity.rawValue == AppUsageConfiguration.pauseSessionActivity {
            endPauseSession()
            return
        }
        // A crossing window has two legs. The evening leg ends at 23:59, but the
        // quiet hours are still running, so only the morning leg (or the single
        // same-day leg) can clear the shield.
        if activity.rawValue == AppUsageConfiguration.windowMorningActivity
            || activity.rawValue == AppUsageConfiguration.windowActivity {
            clearWindowOnlyWhenBothClocksAreOutside()
        }
        checkLayers()
    }

    /// The interval end is driven by the device clock. If Apple's saved reading
    /// still puts the device inside the window, the shield stays; the app clears
    /// it after it can confirm both clocks. An unreadable rule leaves the
    /// existing shield untouched rather than guessing.
    private func clearWindowOnlyWhenBothClocksAreOutside() {
        guard let defaults = UserDefaults(suiteName: AppUsageConfiguration.group),
              let config = AppUsageConfiguration.read(defaults) else { return }
        guard config.mode == .quietHours else {
            // The rule was replaced or removed; a late callback must not keep it.
            window.clearAllSettings()
            return
        }
        let trusted = TrustedTime.AnchorStore(storage: DefaultsRuleStorage(defaults: defaults)).load()?
            .lowerBound(uptime: TrustedTime.uptime, boot: TrustedTime.bootSession)
        if !config.windowActive(deviceNow: Date(), trustedNow: trusted) {
            window.clearAllSettings()
        }
    }

    /// Puts the pause rule's shield back and forgets the session. An unreadable
    /// rule still clears the session record and stops the activity: leaving a
    /// stale session live would be worse than a shield the app can rebuild.
    private func endPauseSession() {
        guard let defaults = UserDefaults(suiteName: AppUsageConfiguration.group) else { return }
        let store = PauseRuleStore(defaults: defaults)
        store.clearSession()
        DeviceActivityCenter().stopMonitoring([.init(AppUsageConfiguration.pauseSessionActivity)])
        guard let config = AppUsageConfiguration.read(defaults), config.mode == .pause else {
            pause.clearAllSettings()
            return
        }
        config.shield(pause)
    }

    private func isWindowActivity(_ activity: DeviceActivityName) -> Bool {
        activity.rawValue == AppUsageConfiguration.windowActivity
            || activity.rawValue == AppUsageConfiguration.windowEveningActivity
            || activity.rawValue == AppUsageConfiguration.windowMorningActivity
    }

    override func intervalWillStartWarning(for activity: DeviceActivityName) {
        checkLayers()
    }

    override func intervalWillEndWarning(for activity: DeviceActivityName) {
        checkLayers()
    }

    override func eventDidReachThreshold(_ event: DeviceActivityEvent.Name, activity: DeviceActivityName) {
        #if UNROT
        // Unrot's feed watch: keep the day's highest step. Only a number per day
        // is stored, never which app or when.
        if activity.rawValue == FeedWatch.activity, let minutes = FeedWatch.minutes(event: event.rawValue) {
            if let defaults = UserDefaults(suiteName: AppUsageConfiguration.group) {
                let record = defaults.dictionary(forKey: Self.feedKey) as? [String: Int] ?? [:]
                defaults.set(FeedWatch.recording(minutes, day: UnrotFormat.dayKey(Date()), into: record),
                             forKey: Self.feedKey)
            }
            return
        }
        #endif
        defer { checkLayers() }
        if event.rawValue == AppUsageConfiguration.pauseSessionEvent,
           activity.rawValue == AppUsageConfiguration.pauseSessionActivity {
            // The session's minutes of use are spent: re-shield and stop the
            // activity, in that order, so a stopped monitor never leaves the app
            // open.
            endPauseSession()
            return
        }
        guard event.rawValue == AppUsageConfiguration.event, activity.rawValue == AppUsageConfiguration.activity,
              let defaults = UserDefaults(suiteName: AppUsageConfiguration.group),
              let config = AppUsageConfiguration.read(defaults), config.mode == .dailyBudget else { return }
        // The threshold callback still applies its shield if persistence fails.
        // Refresh/registration will not clear it based on unreadable markers.
        try? AppUsageConfiguration.markBudgetReached(defaults)
        config.shield(budget)
    }

    /// The saved reading of Apple's time first (works offline); Apple's server only if
    /// that cannot confirm the new day. Any failure keeps the shield.
    private func budgetDay(_ reached: AppUsageConfiguration.ReachedDay?,
                           defaults: UserDefaults) -> AppUsageConfiguration.BudgetDay {
        let anchors = TrustedTime.AnchorStore(storage: DefaultsRuleStorage(defaults: defaults))
        let boot = TrustedTime.bootSession
        let uptime = TrustedTime.uptime
        let saved = anchors.load()
        let decision = AppUsageConfiguration.budgetDay(reached: reached, deviceNow: Date(),
                                                       trustedNow: saved?.lowerBound(uptime: uptime, boot: boot))
        // Restate the reading at this moment, so a check after a later reboot never starts
        // from an earlier time than this one did.
        if let rebased = saved?.rebased(uptime: uptime, boot: boot) {
            try? anchors.advance(to: rebased, uptime: uptime, boot: boot)
        }
        guard decision == .unverified,
              let server = AppleServerTime(timeout: serverWait).currentTime(waitingAtMost: serverWait)
        else { return decision }
        let now = TrustedTime.uptime
        // In a boot that already has a reading, a new one may only lower it (see reconcile).
        let reading = TrustedTime.reconcile(reading: server, uptime: now, boot: boot, with: anchors.load())
        try? anchors.save(reading)
        return AppUsageConfiguration.budgetDay(reached: reached, deviceNow: Date(),
                                               trustedNow: reading.lowerBound(uptime: now, boot: boot))
    }

    /// Re-checks Hisn's own Screen Time settings during a commitment and tells the
    /// person, in their language, which layer stopped. Read-only: it restores nothing
    /// and never asks for notification permission (the app asks, with an explanation).
    #if UNROT
    /// Keep Unlure on in Safari: asks iOS whether the extension is on and closes Safari's
    /// websites while it is off (opens them when it is back). Tells the person once when it closes.
    private func checkSafariGuard() {
        guard let defaults = UserDefaults(suiteName: AppUsageConfiguration.group),
              defaults.bool(forKey: UnlureSafariGuard.wantedKey),
              let id = defaults.string(forKey: UnlureSafariGuard.extensionIdKey) else { return }
        var extensionOn: Bool?
        if #available(iOS 26.2, *) {
            let done = DispatchSemaphore(value: 0)
            SFSafariExtensionManager.getStateOfExtension(withIdentifier: id) { state, error in
                if error == nil, let state { extensionOn = state.isEnabled }
                done.signal()
            }
            _ = done.wait(timeout: .now() + serverWait)
        }
        let approved = AuthorizationCenter.shared.authorizationStatus == .approved
        let store = ManagedSettingsStore(named: .init(UnlureSafariGuard.store))
        let wasClosed = defaults.bool(forKey: UnlureSafariGuard.closedKey)
        switch UnlureSafariGuard.decide(wanted: true, screenTimeApproved: approved, extensionOn: extensionOn) {
        case .close:
            store.shield.webDomainCategories = .all()
            defaults.set(true, forKey: UnlureSafariGuard.closedKey)
            if !wasClosed, let title = defaults.string(forKey: UnlureSafariGuard.titleKey),
               let body = defaults.string(forKey: UnlureSafariGuard.bodyKey) {
                let content = UNMutableNotificationContent()
                content.title = title
                content.body = body
                UNUserNotificationCenter.current().add(UNNotificationRequest(
                    identifier: "unlure.safariGuard", content: content, trigger: nil))
            }
        case .open:
            store.clearAllSettings()
            defaults.set(false, forKey: UnlureSafariGuard.closedKey)
        case .keep:
            break
        }
    }
    #endif

    private func checkLayers() {
        guard let defaults = UserDefaults(suiteName: AppUsageConfiguration.group) else { return }
        let storage = DefaultsRuleStorage(defaults: defaults)
        guard let watch = LayerAlertPolicy.loadWatch(storage), watch.alertsOn else { return }
        let config = AppUsageConfiguration.read(defaults)
        var webFilterSet = false
        if case .auto = selfControl.webContent.blockedByFilter { webFilterSet = true }
        let trusted = TrustedTime.AnchorStore(storage: storage).load()?
            .lowerBound(uptime: TrustedTime.uptime, boot: TrustedTime.bootSession)
        let quietHoursActive = config?.mode == .quietHours
            && config?.windowActive(deviceNow: Date(), trustedNow: trusted) == true
        // A pause rule has no shield while its session runs; that is the rule
        // working, not a layer that stopped.
        let pauseSession = PauseRuleStore(defaults: defaults).loadSession().map {
            PauseRule.sessionIsToday($0) && !PauseRule.sessionExpired($0)
        } ?? false
        // The guard is a saved layer like the main rule: expected when saved,
        // observed through its own store, so a lost guard is told, not silent.
        let shields = AppUsageConfiguration.appShieldWatch(config: config,
            guardConfig: AppUsageConfiguration.readGuard(defaults),
            quietHoursActive: quietHoursActive, alwaysShieldSet: hasShield(always),
            windowShieldSet: hasShield(window), guardShieldSet: hasShield(guardStore),
            pauseSessionActive: pauseSession, pauseShieldSet: hasShield(pause))
        let observed = LayerAlertPolicy.Observation(
            authorized: AuthorizationCenter.shared.authorizationStatus == .approved,
            webFilterSet: webFilterSet,
            appShieldsExpected: shields.expected,
            appShieldsSet: shields.set)
        let posted = LayerAlertPolicy.posted(LayerAlertPolicy.loadMemory(storage), for: watch)
        let decision = LayerAlertPolicy.decide(watch: watch, deviceNow: Date(), trustedNow: trusted,
                                               observed: observed, alreadyPosted: posted)
        for layer in decision.post {
            guard let text = watch.texts[layer.rawValue] else { continue }
            let content = UNMutableNotificationContent()
            content.title = text.title
            content.body = text.body
            UNUserNotificationCenter.current().add(UNNotificationRequest(
                identifier: "hisn.layer.\(layer.rawValue)", content: content, trigger: nil))
        }
        try? LayerAlertPolicy.saveMemory(.init(startedAt: watch.startedAt, layers: decision.remember), to: storage)
    }

    private func hasShield(_ store: ManagedSettingsStore) -> Bool {
        let shield = store.shield
        return shield.applications != nil || shield.applicationCategories != nil
            || shield.webDomains != nil || shield.webDomainCategories != nil
    }
}
