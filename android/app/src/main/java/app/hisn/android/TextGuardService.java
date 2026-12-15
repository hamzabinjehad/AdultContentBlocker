package app.hisn.android;

import android.accessibilityservice.AccessibilityService;
import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.TextView;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Predicate;
import app.hisn.core.AddressBarQuery;
import app.hisn.core.PageSearchBox;
import app.hisn.core.DailyAppSchedule;
import app.hisn.core.GuardWindows;
import app.hisn.core.InspectionHealth;
import app.hisn.core.PolicyReceipt;
import app.hisn.core.InterventionRepeat;
import app.hisn.core.LabelScan;
import app.hisn.core.ProtectionLock;
import app.hisn.core.SelfProtectionScreens;
import app.hisn.core.SelfProtectionScreens.Guard;
import app.hisn.core.PrivateBrowsing;
import app.hisn.core.AddressBarHost;
import app.hisn.core.AdultTextPolicy;
import app.hisn.core.ShortVideoSurfaces;
import app.hisn.core.VisibleTextSample;

/** Explicitly selected apps only, in every application window on screen (split screen, pop-up and
 * picture-in-picture included). Event text is inspected transiently for an immediate word match;
 * screen content is never retained. */
public final class TextGuardService extends AccessibilityService {
    public static volatile boolean connected;
    private static TextGuardService current;

    /** Android 6 has no way for the service to switch itself off; there it stays on until the
     * person turns it off in the system's accessibility settings. */
    static void disableFromNotification() {
        if (current != null && Build.VERSION.SDK_INT >= 24) current.disableSelf();
    }
    /** The shell asks a live service instance to re-run its idempotent setup after an update. */
    static final String ACTION_REARM = "app.hisn.android.action.REARM_GUARD";
    /** Increments for every guard instance; a receipt from an earlier one is stale. */
    public static volatile int serviceSession;
    /** Setup ran in this service instance; reset when Android unbinds it. */
    private boolean started;
    /** The rearm receiver is registered in onCreate and must be removed in onDestroy. */
    private boolean rearmRegistered;
    /** Setup finished and events are handled; the boot shield waits for this. */
    static volatile boolean ready;
    /** Set by an incomplete or failed inspection; cleared by a later complete one. */
    public static final InspectionHealth inspection = new InspectionHealth();
    // Ephemeral outcome only: never screen text, matched rules or app identities.
    static volatile String inspectionOutcome = "not-run";
    static volatile long inspectedScreens;
    static volatile long wordInterventions;
    static volatile long cooldownEnforcements;
    static volatile long periodicInspections;
    static volatile long scheduleInterventions;
    static volatile long timeLimitInterventions;
    static volatile long shortVideoInterventions;
    static volatile long addressInterventions;
    static volatile long holdEnforcements;
    static volatile long homeFailures;
    static volatile long inspectionFailures;
    static volatile long selfProtectionInterventions;
    static volatile long repeatHoldOffs;
    /** Debug-only timing of the last full tree scan, in milliseconds. */
    static volatile long lastInspectionMillis;
    /** Word/adult matches made from a current event source before a tree walk. */
    static volatile long fastTextInterventions;
    /** Feedback interrupts do not stop protection; used by the harmless live regression. */
    static volatile long feedbackInterrupts;
    /** A full tree scan is forced at least this often while a selected window stays on screen. */
    private static final long FORCED_TEXT_SCAN_MILLIS = 3000;
    /** A scan that has not reported in this long is a stuck Binder walk, not a slow screen. */
    private static final long SCAN_TIMEOUT_MILLIS = 20000;
    /** While the signed adult vocabulary is still loading, retry the text pass quickly. */
    private static final long ADULT_LOAD_RETRY_MILLIS = 250;
    private static final int EVENT_TEXT_LIMIT = 8192;
    private static final long EVENT_TEXT_MAX_AGE_MILLIS = 500;
    /** After a word or image block, reopening the same app within this period returns Home again. */
    static final long BLOCK_HOLD_MILLIS = 60000;

    /** One receipt path: every scan result carries the monotonic time it happened. */
    private void recordInspection(InspectionHealth.Outcome outcome) {
        inspection.record(outcome, -1);
    }

    /**
     * Record a current app/text decision with the policy, session and scan generation it
     * belongs to. The text-list component is part of the layer identity, so a vocabulary
     * change cannot inherit the previous pass's receipt.
     */
    private void recordInspection(InspectionHealth.Outcome outcome, PolicyReceipt.Kind kind) {
        PolicyReceipt receipt = null;
        if (outcome == InspectionHealth.Outcome.COMPLETE && kind != null) {
            try {
                receipt = new PolicyReceipt(PolicyEvidence.text(PolicyStore.get(this)), serviceSession,
                        scanGeneration, kind, PolicyReceipt.Result.PASSED,
                        SystemClock.elapsedRealtime());
            } catch (RuntimeException unreadable) {
                // No receipt is better than one for unknown inputs; the outcome still records.
            }
        }
        inspection.record(outcome, receipt);
    }
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String pendingPackage;
    private long lastIntervention;
    private boolean inspectPending, discoverPending;
    private String heldPackage;
    private long heldUntil;
    private boolean heldWord, heldVisual;
    private int rootRetries;
    private Set<String> excluded;
    private VisualGuard visual;
    private View guardOverlay;
    private WindowManager guardOverlayManager;
    /** A window Home left on screen (pop-up, refused PiP dismiss) is not acted on again at once. */
    private final InterventionRepeat repeat = new InterventionRepeat();
    /** The selected windows of the last inspection; a windows-changed event with the same set
     * leaves them to the heartbeat and app events instead of inspecting again. */
    private String inspectedKey;
    private final Runnable inspect = this::inspectWindow;
    private final Runnable discover = this::inspectCurrentSelectedWindow;
    private final Runnable guardRulesChanged = this::inspectAfterRuleChange;
    private PolicyStore watchedRules;
    private final Runnable checkpoint = this::checkpointCommitment;
    private android.database.ContentObserver grayWatch;
    private final Runnable selfCheck = this::checkSelfProtection;
    private final Runnable heartbeat = () -> {
        rootRetries = 5;
        periodicInspections++;
        inspectWindow();
    };
    private boolean pendingWordReason;
    private boolean pendingScheduleReason;
    /** The block screen should name the person's own focus session, not a rule. */
    private boolean pendingFocusReason;
    /** Prayer calm closed the app: the block page shows the prayer instead of a rule. */
    private boolean pendingPrayerReason;
    private boolean pendingLimitReason;
    private boolean pendingVisualReason;
    private boolean pendingShortVideoReason;
    /** The package the block screen names ("Reels are closed"); null when not known. */
    private String pendingBlockedApp;
    /** Set by a selected app's event; cleared only after a tree scan actually ran. */
    private boolean textDirty = true;
    private long lastTextScanAt;
    /** The tree walk runs here, not on the accessibility service's main thread. Android resolves
     * every getChild() across a Binder, so a large screen can otherwise stall the UI for a second. */
    private ExecutorService scanner = newScanner();
    /** Main-thread watchdog for the scan in flight; replaced for a new executor after a timeout. */
    private Runnable scanTimeout;
    private volatile boolean destroyed;
    /** The scan in flight (0 for none) and the next id; a stale worker result is ignored. */
    private int activeScan, nextScanId;
    /** A window-state change makes a scan result for the old screen unusable. */
    private int scanGeneration;
    /** Android usage totals are system-maintained and change slowly; one read per app per 15 s
     *  bounds the query cost while a limited app is on screen. */
    private static final long LIMIT_CACHE_MILLIS = 15000;
    private final java.util.HashMap<String, Long> limitUsed = new java.util.HashMap<>();
    private long limitCacheAt;
    private int selfRetries;
    private boolean selfCheckQueued;
    private java.util.List<String> selfNames;
    /** What the last self-protection check found, until the shield page is launched. */
    private Guard pendingGuard = Guard.NONE;
    /** The last wait-before-opening screen launched, so a burst of window events shows it once. */
    private String waitShownFor;
    private long waitShownAt;
    /** How often the wait activity did not appear and the overlay stood in (maker pop-up block). */
    private int waitOverlayFallbacks;
    private final Runnable showRestriction = () -> {
        try {
            startActivity(new Intent(this, BlockActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
                    .putExtra("word", pendingWordReason).putExtra("schedule", pendingScheduleReason)
                    .putExtra("focus", pendingFocusReason)
                    .putExtra("prayer", pendingPrayerReason)
                    .putExtra("limit", pendingLimitReason)
                    .putExtra("visual", pendingVisualReason).putExtra("shortvideo", pendingShortVideoReason)
                    .putExtra("app", pendingBlockedApp));
        } catch (RuntimeException unavailable) {
            recordInspection(InspectionHealth.Outcome.INCOMPLETE);
            inspectionOutcome = "restriction-screen-unavailable";
        }
    };
    /** Direct build: the full-screen page that replaces the closed settings screen. */
    private final Runnable showShield = () -> {
        Guard guard = pendingGuard;
        pendingGuard = Guard.NONE;
        removeGuardOverlay();
        if (guard == Guard.NONE) return;
        Intent shield = new Intent(this, ShieldActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
                .putExtra(ShieldActivity.EXTRA_GUARD, guard.name());
        try {
            startActivity(shield);
        } catch (RuntimeException unavailable) {
            // Never leave a closed screen with no explanation.
            try {
                startActivity(new Intent(this, RestrictionActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                                | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
                        .putExtra("selfprotect", true));
            } catch (RuntimeException alsoUnavailable) {
                recordInspection(InspectionHealth.Outcome.INCOMPLETE);
                inspectionOutcome = "shield-screen-unavailable";
            }
        }
    };

    private final BroadcastReceiver rearm = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            connected = true;
            startGuard();
            if (visual == null) visual = newVisualGuard();
        }
    };

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    @Override public void onCreate() {
        super.onCreate();
        current = this;
        IntentFilter filter = new IntentFilter(ACTION_REARM);
        // The flagged overload exists only on API 33+; the package-scoped intent is not exported.
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(rearm, filter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(rearm, filter);
        rearmRegistered = true;
        // The system created this service because it is bound. Android does not
        // always repeat onServiceConnected after an update or rebind, and waiting
        // for a callback that never comes left `connected` false while the service
        // was in fact running. Prove the live instance here.
        connected = true;
        startGuard();
    }

    @Override protected void onServiceConnected() {
        connected = true;
        startGuard();
    }

    /**
     * Sets the guard up once. Android normally calls {@link #onServiceConnected}, but a service that
     * the system rebound after an accessibility toggle has been seen alive and bound without a fresh
     * callback, which left {@code connected} false and the guard unarmed while the service was in
     * fact receiving events. The first event therefore retries the setup instead of trusting the
     * callback alone; every step here is idempotent.
     */
    private void startGuard() {
        if (started) return;
        started = true;
        serviceSession++;
        handler.removeCallbacks(checkpoint);
        handler.post(checkpoint);
        try {
            // The uninstall guard needs nothing else, so it is armed before image setup.
            excluded = ChosenApps.excluded(this);
            scanSkipped = scanSkipped(this, excluded);
            packages = getPackageManager();
            DnsVpnService.loadRevoked(this);
            AdultNamedApps.init(this);
            browserApps.clear();
            browserOnlyOn = BrowserOnlyStore.on(this);
            privateTabsOn = PrivateTabsStore.on(this);
            // Gray is applied now and restored the moment Settings or another app switches it off.
            ScreenGray.reassert(this);
            if (grayWatch == null) grayWatch = ScreenGray.watch(this, () -> ScreenGray.reassert(this));
            watchedRules = PolicyStore.get(this);
            watchedRules.watchGuardRules(handler, guardRulesChanged);
            if (watchedRules.snapshot().adultWordsEnabled) AdultPolicyAssets.ensureLoaded(this);
            textDirty = true;
            ready = true;
            ProtectionNotificationReceiver.syncGuardStatus(this);
            // Keeps the boot shield's pre-unlock copy current. A running
            // protection lock arms the removal guard even when the switch is off.
            try {
                PolicyStore store = PolicyStore.get(this);
                BootShieldService.mirror(this, ProtectionLock.bootShieldArmed(
                        BuildConfig.SELF_PROTECTION, store.uninstallLock(), store.remainingMillis()));
            } catch (RuntimeException unreadable) {
                // Leave the previous pre-unlock copy alone: unreadable settings are
                // not evidence that protection was turned off.
            }
            // A removal screen opened before Android bound this service is left now.
            if (BuildConfig.SELF_PROTECTION) { selfRetries = 3; handler.post(selfCheck); }
            if (visual != null) visual.close();
            visual = newVisualGuard();
            inspectCurrentSelectedWindow();
        } catch (RuntimeException unavailable) {
            recordInspection(InspectionHealth.Outcome.INCOMPLETE);
            inspectionOutcome = "setup-unavailable";
        }
    }

    private VisualGuard newVisualGuard() {
        return new VisualGuard(this, window -> intervene(window.app, window.id, window.active, false, false, true, false, false));
    }

    private void inspectAfterRuleChange() {
        if (!ready || !connected || destroyed) return;
        // Old observations cannot certify new rules, even when the same window stays on screen.
        scanGeneration++;
        inspectedKey = null;
        textDirty = true;
        limitUsed.clear();
        pendingPackage = null;
        inspectPending = false;
        handler.removeCallbacks(inspect);
        handler.removeCallbacks(heartbeat);
        handler.removeCallbacks(discover);
        if (visual != null) visual.windowChanged();
        inspectCurrentSelectedWindow();
    }

    /** Saves commitment progress once a minute so a restart loses little counted time. */
    private void checkpointCommitment() {
        try { PolicyStore.get(this).checkpoint(); } catch (RuntimeException unsaved) { /* Retry next minute. */ }
        ScreenGray.reassert(this);
        enforceTimedRules();
        handler.postDelayed(checkpoint, 60000);
    }

    /** A scheduled window or a daily time limit can begin or be reached while a
     *  static app is on screen and produce no event. One metadata-only sweep a
     *  minute closes that gap. */
    private void enforceTimedRules() {
        if (excluded == null || inspectPending) return;
        try {
            PolicyStore.Snapshot rules = PolicyStore.get(this).snapshot();
            if (!rules.schedule.isConfigured() && !rules.timeLimits.configured() && !FocusSession.active(this)
                    && PrayerCalm.currentPrayer(this) < 0) return;
            List<GuardWindows.Window> windows = selectedWindows(this, excluded, selection(rules));
            if (windows == null || windows.isEmpty()) return;
            pendingPackage = windows.get(0).app;
            rootRetries = 5;
            inspectPending = true;
            handler.removeCallbacks(heartbeat);
            handler.post(inspect);
        } catch (RuntimeException unavailable) {
            recordInspection(InspectionHealth.Outcome.INCOMPLETE);
        }
    }

    /** Rebinding, or a window opening (picture-in-picture, split screen), should not require an event
     * from the app itself. Metadata only until a selected app's window is found. */
    private void inspectCurrentSelectedWindow() {
        discoverPending = false;
        if (excluded == null || inspectPending || GuardPause.paused(this)) return;
        try {
            PolicyStore.Snapshot rules = PolicyStore.get(this).snapshot();
            List<GuardWindows.Window> windows = selectedWindows(this, excluded, selection(rules));
            if (windows == null || windows.isEmpty() || GuardWindows.key(windows).equals(inspectedKey)) return;
            pendingPackage = windows.get(0).app;
            textDirty = true;
            rootRetries = 5;
            inspectPending = true;
            handler.removeCallbacks(heartbeat);
            handler.post(inspect);
        } catch (RuntimeException unavailable) {
            recordInspection(InspectionHealth.Outcome.INCOMPLETE);
            inspectionOutcome = "windows-unavailable";
        }
    }

    /** Application windows of selected apps, active first (rule and tests in core {@link GuardWindows}),
     * or null when no window could be read at all. Reads only each window root's package name. */
    /** Window id to app, for the windows on screen now. */
    private static final java.util.Map<Integer, String> WINDOW_APPS = new java.util.HashMap<>();

    static List<GuardWindows.Window> selectedWindows(AccessibilityService service, Set<String> excluded,
            Predicate<String> selected) {
        List<GuardWindows.Window> all = new ArrayList<>();
        java.util.Set<Integer> listed = new java.util.HashSet<>();
        for (AccessibilityWindowInfo window : service.getWindows()) {
            boolean application = window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION;
            listed.add(window.getId());
            // A window never changes app. Asking its app waits on that app's UI thread, which is
            // slow while it scrolls, so each window's app is asked once.
            String app;
            synchronized (WINDOW_APPS) { app = application ? WINDOW_APPS.get(window.getId()) : null; }
            if (application && app == null) {
                AccessibilityNodeInfo root = metadataRoot(window);
                try { app = packageOf(root); }
                finally { if (root != null) root.recycle(); }
                if (app != null) synchronized (WINDOW_APPS) { WINDOW_APPS.put(window.getId(), app); }
            }
            all.add(new GuardWindows.Window(window.getId(), app, application, window.isActive(),
                    window.isFocused(), Compat.inPictureInPicture(window)));
        }
        if (!listed.isEmpty()) synchronized (WINDOW_APPS) { WINDOW_APPS.keySet().retainAll(listed); }
        if (all.isEmpty()) {
            // No window list from Android: only the active window, as before 0.5.5.
            AccessibilityNodeInfo root = metadataRoot(service);
            if (root == null) return null;
            try {
                all.add(new GuardWindows.Window(root.getWindowId(), packageOf(root), true, true, true, false));
            } finally { root.recycle(); }
        }
        return GuardWindows.select(all, selected, excluded);
    }

    /** A package and window ID check needs no batched descendants. */
    private static AccessibilityNodeInfo metadataRoot(AccessibilityWindowInfo window) {
        return Build.VERSION.SDK_INT >= 33 ? window.getRoot(0) : window.getRoot();
    }

    private static AccessibilityNodeInfo metadataRoot(AccessibilityService service) {
        return Build.VERSION.SDK_INT >= 33 ? service.getRootInActiveWindow(0) : service.getRootInActiveWindow();
    }

    /** That window's root, only while it still belongs to the same app; the caller releases it. */
    static AccessibilityNodeInfo windowRoot(AccessibilityService service, GuardWindows.Window target) {
        AccessibilityNodeInfo root = null;
        for (AccessibilityWindowInfo window : service.getWindows()) {
            if (window.getId() == target.id) { root = window.getRoot(); break; }
        }
        if (root == null) {
            root = service.getRootInActiveWindow();
            if (root != null && root.getWindowId() != target.id) { root.recycle(); root = null; }
        }
        if (root != null && !target.app.equals(packageOf(root))) { root.recycle(); root = null; }
        return root;
    }

    private static String packageOf(AccessibilityNodeInfo root) {
        return root == null || root.getPackageName() == null ? null : root.getPackageName().toString();
    }

    private static boolean hasApp(List<GuardWindows.Window> windows, String app) {
        for (GuardWindows.Window window : windows) if (window.app.equals(app)) return true;
        return false;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        // An event proves this instance is alive even when the bind callback was not repeated.
        // Restore a flag cleared by a temporary unbind as well: a live event is stronger
        // evidence than the last lifecycle callback.
        if (!connected) connected = true;
        if (!started) startGuard();
        if (connected && visual == null) visual = newVisualGuard();
        // Only a window change discards an in-flight image sample. Scrolls and content changes
        // in feeds and videos are constant; the frame gate still requires the same app and
        // window and a fresh sample before acting.
        if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            // A cover can emit a window-state event from our own package. It does not
            // change the sampled application or break its two-capture confirmation.
            if (visual != null && !android.text.TextUtils.equals(getPackageName(), event.getPackageName())) {
                visual.windowChanged();
            }
            // A scan of the previous screen must not decide for the new one.
            scanGeneration++;
        }
        if (event.getEventType() == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            // A window opened, closed or moved: look for selected apps' windows once things settle.
            // A queued inspection, and the heartbeat, cover every window anyway.
            if (connected && !discoverPending && !inspectPending) {
                discoverPending = true;
                handler.postDelayed(discover, 250);
            }
            return;
        }
        CharSequence pkg = event.getPackageName();
        if (pkg == null) return;
        String name = pkg.toString();
        boolean newWindow = event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        // Read before the selection filter below, which needs it to let a browser's events in.
        privateTabsOn = PrivateTabsStore.on(this);
        browserOnlyOn = BrowserOnlyStore.on(this);
        // "Make it stay": for ten minutes after the person asks for it, read the pairing code off
        // Android's own box so it need not be typed. A no-op at every other time and in Play builds.
        if (Stay.wantsCode()) StayCodeReader.onEvent(this, name);
        if (BuildConfig.SELF_PROTECTION && SelfProtectionScreens.watches(name)) {
            // A new window is checked at once, first from the event's own text (no tree walk),
            // then from the window with a few short retries while Android swaps the active root.
            // Content changes are throttled, never postponed: an animating screen still gets checked.
            if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                if (leaveIfTamperEvent(name, event)) return;
                handler.removeCallbacks(selfCheck);
                selfRetries = 3;
                handler.post(selfCheck);
            } else if (!selfCheckQueued && !SelfProtectionScreens.newWindowsOnly(name)) {
                // Settings draws App info before its window-state event arrives, so content
                // changes are often the first signal; retry while the root is still the old window.
                selfCheckQueued = true;
                selfRetries = 5;
                handler.postDelayed(selfCheck, 20);
            }
        }
        // The person left the app the overlay waits for (Home, Recents, another app): take it away.
        if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && OpenWaitOverlay.leftBy(name, getPackageName())) {
            OpenWaitOverlay.hide(this);
        }
        // App protection turned off inside Hisn: the service stays enabled but enforces nothing.
        // Self-protection above has its own switch and keeps running.
        if (GuardPause.paused(this)) return;
        if (excluded == null) return;
        if (excluded.contains(name)) {
            // Background/stale events from Settings, the launcher or our own
            // window must not cancel a selected window's queued check.
            // inspectWindow still checks window ownership before reading any text.
            return;
        }
        // Wait before opening: a chosen app coming to the front gets the breath screen first.
        // A blocked app still meets its block after "Open"; the wait never lets anything through.
        try {
            if (name.equals(OpenWaitOverlay.getApp())) return;
            if (OpenWaitStore.onAppEvent(this, name, newWindow)) {
                long now = SystemClock.elapsedRealtime();
                if (!name.equals(waitShownFor) || now - waitShownAt > 2000) {
                    waitShownFor = name;
                    waitShownAt = now;
                    showOpenWait(name, now);
                }
                return;
            }
        } catch (RuntimeException unavailable) {
            // The wait is a courtesy; a failure here must never stop the checks below.
        }
        if (newWindow && name.equals(heldPackage) && SystemClock.elapsedRealtime() < heldUntil
                && activeWindowForPackage(name, event.getWindowId()) != null) {
            enforceHeldWindow(name, event.getWindowId());
            return;
        }
        try {
            PolicyStore.Snapshot rules = PolicyStore.get(this).snapshot();
            if (!isSelected(rules, name, null)) return;
            if (newWindow && blocksWholeApp(rules, name)) {
                GuardWindows.Window target = activeWindow(name, event.getWindowId());
                if (target != null) {
                    recordInspection(InspectionHealth.Outcome.COMPLETE, PolicyReceipt.Kind.APP_DECISION);
                    if (intervene(name, target.id, true, false, false, false, false, false)) return;
                }
            }
            boolean labelChanged = eventCarriesText(event)
                    || (event.getContentChangeTypes() & (AccessibilityEvent.CONTENT_CHANGE_TYPE_TEXT
                        | AccessibilityEvent.CONTENT_CHANGE_TYPE_CONTENT_DESCRIPTION)) != 0;
            // A label update can act before the walk when its source is still visible.
            if (labelChanged && event.getEventType() == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                    && quickTextMatch(rules, name, event)) {
                // A queued event from a window the person already left is not evidence. Only the
                // selected window in use may act before the walk; anything else waits for it.
                GuardWindows.Window target = activeWindow(name, event.getWindowId());
                if (target != null) {
                    pendingPackage = name;
                    recordInspection(InspectionHealth.Outcome.COMPLETE, PolicyReceipt.Kind.TEXT_SCAN);
                    if (intervene(target.app, target.id, true, true, false, false, false, false))
                        fastTextInterventions++;
                    else {
                        // The same window was acted on moments ago; keep the periodic check alive.
                        textDirty = true;
                        scheduleHeartbeat();
                    }
                    return;
                }
                textDirty = true;
                scheduleHeartbeat(50);
            }
            // A video frame or animation carries no text. Re-reading the whole tree for every one
            // of those would make the guard compete with the app; the forced pass every few seconds
            // still covers text that appears without a text-bearing event.
            textDirty |= labelChanged || newWindow || event.getEventType() == AccessibilityEvent.TYPE_VIEW_SCROLLED;
            // Scrolling or changing content in a selected window brings the next image sample forward.
            if (visual != null && rules.visualEnabled && scansPictures(rules, name)) {
                // A scroll says how far the content moved, so blurred faces can follow it at once.
                if (event.getEventType() == AccessibilityEvent.TYPE_VIEW_SCROLLED && Build.VERSION.SDK_INT >= 28) {
                    visual.scrolled(event.getWindowId(), event.getScrollDeltaX(), event.getScrollDeltaY());
                }
                visual.activity();
            }
            pendingPackage = name;
            inspectionOutcome = "scheduled";
            handler.removeCallbacks(heartbeat);
            // Continuous feeds must not keep postponing the same pending inspection.
            if (newWindow) {
                handler.removeCallbacks(inspect);
                rootRetries = 5;
                inspectPending = true;
                handler.post(inspect);
            } else if (!inspectPending) {
                rootRetries = 5;
                inspectPending = true;
                // Content changes are checked quickly; a window-state change is immediate.
                handler.postDelayed(inspect, 50);
            }
        } catch (RuntimeException unavailable) {
            recordInspection(InspectionHealth.Outcome.INCOMPLETE);
            inspectionOutcome = "settings-unavailable";
        }
    }

    private void inspectWindow() {
        inspectPending = false;
        // Paused in Hisn: no inspection, so the heartbeat that this reschedules stops too.
        if (GuardPause.paused(this)) return;
        String name = pendingPackage;
        if (name == null || excluded.contains(name)) return;
        FocusSession.load(this);
        PrayerCalm.load(this);
        try {
            PolicyStore.Snapshot rules = PolicyStore.get(this).snapshot();
            LocalDateTime local = rules.schedule.isConfigured() ? LocalDateTime.now() : null;
            List<GuardWindows.Window> windows = selectedWindows(this, excluded, app -> isSelected(rules, app, local));
            inspectedKey = windows == null ? null : GuardWindows.key(windows);
            if (windows == null) {
                inspectionOutcome = "no-root";
                if (!retryRoot(name)) recordInspection(InspectionHealth.Outcome.INCOMPLETE);
                return;
            }
            if (windows.isEmpty()) {
                inspectionOutcome = "root-changed-other";
                retryRoot(name);
                return;
            }
            if (!hasApp(windows, name)) {
                // A stale event from selected app A must not cancel the checks of selected app B
                // still on screen. Retarget by metadata only.
                pendingPackage = name = windows.get(0).app;
                rootRetries = 5;
            }
            // A window acted on moments ago and still on screen though not in use is left for now,
            // so other selected windows are still checked and Home is not pressed in a loop.
            long now = SystemClock.elapsedRealtime();
            if (heldPackage != null && now < heldUntil) {
                for (GuardWindows.Window window : windows) {
                    if (window.active && heldPackage.equals(window.app)) {
                        // Window events may arrive before Android publishes the new root.
                        enforceHeldWindow(window.app, window.id);
                        return;
                    }
                }
            }
            List<GuardWindows.Window> held = new ArrayList<>();
            for (GuardWindows.Window window : windows) {
                if (repeat.wait(window.app, window.id, window.active, now) > 0) held.add(window);
            }
            windows.removeAll(held);
            if (windows.isEmpty()) {
                repeatHoldOffs++;
                inspectionOutcome = "repeat-held";
                scheduleHeartbeat();
                return;
            }
            // Blocked, scheduled and nothing-to-read decisions are complete inspections too.
            for (GuardWindows.Window window : windows) {
                if (blocksWholeApp(rules, window.app)) {
                    recordInspection(InspectionHealth.Outcome.COMPLETE, PolicyReceipt.Kind.APP_DECISION);
                    intervene(window.app, window.id, window.active, false, false, false, false, false);
                    return;
                }
            }
            for (GuardWindows.Window window : windows) {
                if (limitReached(rules, window.app)) {
                    recordInspection(InspectionHealth.Outcome.COMPLETE, PolicyReceipt.Kind.APP_DECISION);
                    intervene(window.app, window.id, window.active, false, false, false, true, false);
                    return;
                }
            }
            List<GuardWindows.Window> scanned = new ArrayList<>();
            boolean scheduledOnScreen = false;
            for (GuardWindows.Window window : windows) {
                if (FocusSession.blocks(window.app)) {
                    recordInspection(InspectionHealth.Outcome.COMPLETE, PolicyReceipt.Kind.APP_DECISION);
                    if (intervene(window.app, window.id, window.active, false, false, false, false, false)) {
                        pendingFocusReason = true;
                    }
                    return;
                }
            }
            for (GuardWindows.Window window : windows) {
                if (PrayerCalm.blocks(this, window.app)) {
                    recordInspection(InspectionHealth.Outcome.COMPLETE, PolicyReceipt.Kind.APP_DECISION);
                    if (intervene(window.app, window.id, window.active, false, false, false, false, false)) {
                        pendingPrayerReason = true;
                    }
                    return;
                }
            }
            for (GuardWindows.Window window : windows) {
                if (local != null && rules.schedule.blocks(window.app, minuteOfDay(local), local.getDayOfWeek())) {
                    recordInspection(InspectionHealth.Outcome.COMPLETE, PolicyReceipt.Kind.APP_DECISION);
                    intervene(window.app, window.id, window.active, false, true, false, false, false);
                    return;
                }
                if (scans(rules, window.app) && rules.hasWordProtection()) scanned.add(window);
                scheduledOnScreen |= local != null && selectsSchedule(rules.schedule, window.app, local);
            }
            boolean shortVideoOnScreen = false;
            if (rules.shortVideoEnabled) {
                for (GuardWindows.Window window : windows) {
                    if (!ShortVideoSurfaces.watches(window.app)) continue;
                    shortVideoOnScreen = true;
                    if (ShortVideoSurfaces.wholeApp(window.app)) {
                        interveneShortVideo(true, window.app);
                        return;
                    }
                    AccessibilityNodeInfo surface = windowRoot(this, window);
                    if (surface == null) continue;
                    try {
                        if (showsShortVideo(surface, window.app)) {
                            interveneShortVideo(false, window.app);
                            return;
                        }
                    } finally { surface.recycle(); }
                }
            }
            if (rules.adultWordsEnabled) {
                // The site in a browser's address bar meets the same rules as DNS, for pages DNS
                // never saw: the browser's own encrypted DNS, a cached answer or paused filtering.
                for (GuardWindows.Window window : windows) {
                    if (ShortVideoSurfaces.urlBarViewId(window.app) == null) continue;
                    shortVideoOnScreen = true;
                    AccessibilityNodeInfo surface = windowRoot(this, window);
                    if (surface == null) continue;
                    String host;
                    try { host = blockedAddress(surface, window.app, rules); }
                    finally { surface.recycle(); }
                    if (host != null) {
                        recordInspection(InspectionHealth.Outcome.COMPLETE, PolicyReceipt.Kind.APP_DECISION);
                        addressInterventions++;
                        if (intervene(window.app, window.id, window.active, true, false, false, false, false)) {
                            inspectionOutcome = "address-bar-intervention";
                            if (BuildConfig.DEBUG) android.util.Log.i("HisnGuard", "address-bar " + window.app);
                        }
                        return;
                    }
                }
            }
            if (rules.adultWordsEnabled) {
                // An adult search typed into any app's search box or a browser's address bar.
                for (GuardWindows.Window window : windows) {
                    if (!window.active || !scans(rules, window.app)) continue;
                    AccessibilityNodeInfo surface = windowRoot(this, window);
                    if (surface == null) continue;
                    int typed;
                    try { typed = typedSearch(surface, window.app, rules); }
                    finally { surface.recycle(); }
                    if (typed == TYPED_PENDING) shortVideoOnScreen = true; // Look again once it settles.
                    if (typed != TYPED_BLOCK) continue;
                    recordInspection(InspectionHealth.Outcome.COMPLETE, PolicyReceipt.Kind.TEXT_SCAN);
                    typedSearchInterventions++;
                    if (intervene(window.app, window.id, window.active, true, false, false, false, false)) {
                        inspectionOutcome = "typed-search-intervention";
                        if (BuildConfig.DEBUG) android.util.Log.i("HisnGuard", "typed-search " + window.app);
                    }
                    return;
                }
            }
            privateTabsOn = PrivateTabsStore.on(this);
            if (privateTabsOn) {
                for (GuardWindows.Window window : windows) {
                    if (!PrivateBrowsing.watches(window.app)) continue;
                    // Keep checking while the browser is on screen: a private tab can open at any time.
                    shortVideoOnScreen = true;
                    AccessibilityNodeInfo surface = windowRoot(this, window);
                    if (surface == null) continue;
                    try {
                        if (showsPrivateTab(surface, window.app)) {
                            closePrivateTab();
                            return;
                        }
                    } finally { surface.recycle(); }
                }
            }
            if (rules.adultWordsEnabled) {
                for (GuardWindows.Window window : windows) {
                    if (!app.hisn.core.TelegramSearch.watches(true, window.app)) continue;
                    // Keep checking while Telegram is on screen: a search or a channel can open at any time.
                    shortVideoOnScreen = true;
                    if (!window.active) continue;
                    long checkAt = SystemClock.uptimeMillis();
                    if (checkAt - lastTelegramCheckAt < TELEGRAM_CHECK_MILLIS) continue;
                    lastTelegramCheckAt = checkAt;
                    AdultPolicyAssets.ensureLoaded(this);
                    AccessibilityNodeInfo surface = windowRoot(this, window);
                    if (surface == null) continue;
                    try {
                        if (leaveAdultTelegramSearch(surface, rules, AdultPolicyAssets.policy())) return;
                    } finally { surface.recycle(); }
                }
            }
            // A search being typed is judged by typedSearch above, not by its suggestions' echo.
            if (scanned.removeIf(window -> typingSearch(window.app))) shortVideoOnScreen = true;
            if (scanned.isEmpty()) {
                recordInspection(InspectionHealth.Outcome.COMPLETE, PolicyReceipt.Kind.APP_DECISION);
                // A static allowed screen must still be blocked when its daily window begins,
                // and a feed must be rechecked while it can move into Shorts or Reels.
                if (scheduledOnScreen || !held.isEmpty() || shortVideoOnScreen) scheduleHeartbeat();
                return;
            }
            long scanNow = SystemClock.uptimeMillis();
            if (!textDirty && scanNow - lastTextScanAt < FORCED_TEXT_SCAN_MILLIS) {
                // Nothing in this window changed since the last tree pass. The event fast path and
                // every selected event already ask for another scan when text appears; a static
                // screen is still re-read every few seconds as a safety net.
                scheduleHeartbeat();
                return;
            }
            if (activeScan != 0) { textDirty = true; return; }
            if (rules.adultWordsEnabled) AdultPolicyAssets.ensureLoaded(this);
            app.hisn.core.AdultTextPolicy adult = AdultPolicyAssets.policy();
            boolean adultLoading = rules.adultWordsEnabled && adult == null
                    && AdultPolicyAssets.state == AdultPolicyAssets.State.LOADING;
            textDirty = false;
            lastTextScanAt = scanNow;
            // One 1,024-node budget shared by every window, so split screen costs no more than one app.
            // Small windows (PiP, then other inactive ones) are read first and hand what they leave
            // to the window in use (rule and tests in core GuardWindows.scanOrder).
            scanned = GuardWindows.scanOrder(scanned);
            // Android resolves window roots through the service connection; fetch them here, on
            // the main thread, and let the scanner walk those snapshots off the UI thread.
            List<WindowScan> roots = new ArrayList<>();
            boolean partial = rules.adultWordsEnabled && adult == null;
            try {
                for (GuardWindows.Window window : scanned) {
                    AccessibilityNodeInfo root = windowRoot(this, window);
                    if (root == null) { partial = true; continue; }
                    roots.add(new WindowScan(window, root));
                }
            } catch (RuntimeException unavailable) {
                // A root read can fail after earlier windows were obtained; the outer catch
                // records the failure, so release what this attempt already holds first.
                for (WindowScan root : roots) root.root.recycle();
                throw unavailable;
            }
            if (roots.isEmpty()) {
                recordInspection(InspectionHealth.Outcome.INCOMPLETE);
                inspectionOutcome = "no-readable-roots";
                textDirty = true;
                scheduleHeartbeat();
                return;
            }
            final int scanId = ++nextScanId;
            final int generation = scanGeneration;
            final String scanName = name;
            final PolicyStore.Snapshot scanRules = rules;
            // Capture the policy and service session at submission; the worker may finish after
            // a rule edit, a vocabulary change or a rebind, and must then discard its result.
            final long scanIdentity = PolicyEvidence.text(scanRules.revision);
            final int scanSession = serviceSession;
            final app.hisn.core.AdultTextPolicy scanAdult = adult;
            final List<WindowScan> scanRoots = roots;
            final boolean scanPartial = partial;
            activeScan = scanId;
            Runnable timeout = () -> scanTimedOut(scanId);
            scanTimeout = timeout;
            handler.postDelayed(timeout, SCAN_TIMEOUT_MILLIS);
            try {
                scanner.execute(() -> scanText(scanId, generation, scanName, scanRules, scanAdult, scanRoots,
                        scanPartial, adultLoading, scanIdentity, scanSession));
            } catch (RuntimeException unavailable) {
                clearScanTimeout();
                activeScan = 0;
                for (WindowScan root : scanRoots) root.root.recycle();
                throw unavailable; // The outer catch records the failure and retries.
            }
        } catch (RuntimeException unavailable) {
            // No unverified decision when a node changes or settings are unavailable.
            // Keep rechecking this app, more slowly, instead of going silent.
            recordInspection(InspectionHealth.Outcome.INCOMPLETE);
            inspectionOutcome = "inspection-failed";
            inspectedKey = null;
            textDirty = true;
            inspectionFailures++;
            if (name.equals(pendingPackage)) {
                handler.removeCallbacks(heartbeat);
                handler.postDelayed(heartbeat, 5000);
            }
        }
    }

    private static ExecutorService newScanner() {
        return Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "hisn-text-scan");
            thread.setDaemon(true);
            return thread;
        });
    }

    /** Removes the watchdog for a finished, replaced or abandoned scan. Main thread only. */
    private void clearScanTimeout() {
        if (scanTimeout != null) {
            handler.removeCallbacks(scanTimeout);
            scanTimeout = null;
        }
    }

    /** A stuck tree walk must not leave the text layer silent: replace its executor and retry. */
    private void scanTimedOut(int scanId) {
        if (scanId != activeScan) return;
        scanTimeout = null;
        activeScan = 0;
        scanGeneration++;
        textDirty = true;
        recordInspection(InspectionHealth.Outcome.INCOMPLETE);
        inspectionOutcome = "inspection-timeout";
        inspectionFailures++;
        scanner.shutdownNow();
        scanner = newScanner();
        handler.removeCallbacks(heartbeat);
        handler.postDelayed(heartbeat, 500);
    }

    /**
     * The tree walk itself. Runs on the single scanner thread: every child fetch crosses a Binder,
     * so a large screen would otherwise stall the service's main thread (and the app being read).
     * The verdict and frames are posted back to the main thread; nothing is acted on here.
     */
    private void scanText(int scanId, int generation, String name, PolicyStore.Snapshot rules,
            app.hisn.core.AdultTextPolicy adult, List<WindowScan> roots, boolean partial,
            boolean adultLoading, long scanIdentity, int scanSession) {
        boolean read = false, matched = false, failed = false;
        GuardWindows.Window matchedWindow = null;
        int screens = 0, unread = 0;
        long started = SystemClock.uptimeMillis();
        try {
            int left = LabelScan.NODE_BUDGET;
            for (int index = 0; index < roots.size(); index++) {
                WindowScan window = roots.get(index);
                Nodes nodes = new Nodes();
                String owner = window.window == null ? null : window.window.app;
                ScreenCheck check = new ScreenCheck(rules, adult, owner != null && isBrowser(owner),
                        app.hisn.core.SocialApps.publicFeed(owner));
                // LabelScan.sample takes ownership of this root and recycles it whether it returns
                // or throws. Record that before the call so the cleanup below cannot double-recycle.
                unread = index + 1;
                VisibleTextSample sample = LabelScan.sample(nodes, window.root,
                        GuardWindows.share(left, roots.size() - index), check);
                left -= nodes.obtained;
                screens++;
                partial |= sample.isPartial();
                read |= !sample.isEmpty();
                if (check.matches(sample)) { matched = true; matchedWindow = window.window; break; }
            }
        } catch (RuntimeException unavailable) {
            // The outer catch below cannot see this thread; report the failure on the main thread.
            failed = true;
        } catch (Error unavailable) {
            // Never leave the guard waiting on a worker that died: post the failure, then let the
            // executor replace the thread.
            failed = true;
            throw unavailable;
        } finally {
            lastInspectionMillis = SystemClock.uptimeMillis() - started;
            // Roots past the one LabelScan took are still ours to release.
            for (int i = unread; i < roots.size(); i++) roots.get(i).root.recycle();
            if (failed) handler.post(() -> scanFailed(scanId));
        }
        if (failed) return;
        final boolean scanPartial = partial, scanRead = read, scanMatched = matched;
        final GuardWindows.Window scanWindow = matchedWindow;
        final int scanScreens = screens;
        handler.post(() -> scanFinished(scanId, generation, scanPartial, scanRead, scanMatched, scanWindow,
                scanScreens, adultLoading, scanIdentity, scanSession));
    }

    /** A window root fetched on the main thread and handed to the scanner thread. */
    private static final class WindowScan {
        final GuardWindows.Window window;
        final AccessibilityNodeInfo root;
        WindowScan(GuardWindows.Window window, AccessibilityNodeInfo root) {
            this.window = window;
            this.root = root;
        }
    }

    /** Applies a completed worker scan on the main thread, where the guard may act. */
    private void scanFinished(int scanId, int generation, boolean partial, boolean read, boolean matched,
            GuardWindows.Window window, int screens, boolean adultLoading, long scanIdentity,
            int scanSession) {
        if (scanId != activeScan) return; // A newer scan, or an interrupt, replaced this one.
        clearScanTimeout();
        activeScan = 0;
        if (destroyed || GuardPause.paused(this)) return;
        inspectedScreens += screens;
        if (generation != scanGeneration) {
            // The screen changed while it was being read; its decision cannot be applied.
            textDirty = true;
            scheduleHeartbeat(50);
            return;
        }
        // The policy or the service instance may have changed while the worker was reading.
        // A result from that older context must not certify or act on the new one.
        boolean policyCurrent;
        try {
            policyCurrent = scanSession == serviceSession
                    && PolicyEvidence.text(PolicyStore.get(this)) == scanIdentity;
        } catch (RuntimeException unreadable) {
            policyCurrent = false;
        }
        if (!policyCurrent) {
            textDirty = true;
            scheduleHeartbeat(50);
            return;
        }
        if (matched && window != null) {
            // A positive match is a complete decision even when a checkpoint stopped the walk.
            try {
                PolicyStore.Snapshot rules = PolicyStore.get(this).snapshot();
                List<GuardWindows.Window> current = selectedWindows(this, excluded, selection(rules));
                if (current == null || GuardWindows.find(current, window.id, window.app) == null) {
                    textDirty = true;
                    scheduleHeartbeat(250);
                    return;
                }
            } catch (RuntimeException unavailable) {
                textDirty = true;
                scheduleHeartbeat(250);
                return;
            }
            recordScan(false, true, scanIdentity, scanSession, generation);
            if (!intervene(window.app, window.id, window.active, true, false, false, false, false)) {
                // Repeat hold-off: the screen stayed and was already acted on, so keep reading it.
                textDirty = true;
                scheduleHeartbeat();
            }
            return;
        }
        recordScan(partial, read, scanIdentity, scanSession, generation);
        inspectionOutcome = read ? "no-word-match" : "no-readable-leaves";
        if (adultLoading) {
            // The signed adult vocabulary was still being verified: keep the screen dirty and
            // try again in a quarter second rather than waiting for the full heartbeat.
            textDirty = true;
            scheduleHeartbeat(ADULT_LOAD_RETRY_MILLIS);
            return;
        }
        // Bounded recheck only while a selected app has a window on screen. Once none is
        // left, the heartbeat stops after bounded retries. A change seen during the scan runs
        // another pass instead of waiting for the heartbeat.
        scheduleHeartbeat(textDirty ? 50 : 1000);
    }

    /**
     * A captured scan's own receipt. A pass with no readable text is an app-rule decision,
     * not a text inspection; a partial pass records the failure without evidence.
     */
    private void recordScan(boolean partial, boolean read, long identity, int session, int generation) {
        if (partial) {
            inspection.record(InspectionHealth.Outcome.INCOMPLETE, (PolicyReceipt) null);
            return;
        }
        inspection.record(InspectionHealth.Outcome.COMPLETE, new PolicyReceipt(identity, session, generation,
                read ? PolicyReceipt.Kind.TEXT_SCAN : PolicyReceipt.Kind.APP_DECISION,
                PolicyReceipt.Result.PASSED, SystemClock.elapsedRealtime()));
    }

    private void scanFailed(int scanId) {
        if (scanId != activeScan) return;
        clearScanTimeout();
        activeScan = 0;
        if (destroyed) return;
        recordInspection(InspectionHealth.Outcome.INCOMPLETE);
        inspectionOutcome = "inspection-failed";
        inspectedKey = null;
        textDirty = true;
        inspectionFailures++;
        handler.removeCallbacks(heartbeat);
        handler.postDelayed(heartbeat, 5000);
    }

    private void enforceHeldWindow(String app, int window) {
        holdEnforcements++;
        intervene(app, window, true, heldWord, false, heldVisual, false, true);
    }

    /** The selected, active window with this id and app, or null when the event is stale. */
    private GuardWindows.Window activeWindow(String app, int id) {
        try {
            PolicyStore.Snapshot rules = PolicyStore.get(this).snapshot();
            if (excluded.contains(app) || !isSelected(rules, app, null)) return null;
            return activeWindowForPackage(app, id);
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    /** A held app's delayed event must not send the new foreground window Home. */
    private GuardWindows.Window activeWindowForPackage(String app, int id) {
        try {
            List<AccessibilityWindowInfo> windows = getWindows();
            for (AccessibilityWindowInfo window : windows) {
                if (window.getId() != id) continue;
                if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || !window.isActive()) return null;
                AccessibilityNodeInfo root = metadataRoot(window);
                try {
                    if (!app.equals(packageOf(root))) return null;
                    return new GuardWindows.Window(id, app, true, true, window.isFocused(), Compat.inPictureInPicture(window));
                } finally {
                    if (root != null) root.recycle();
                }
            }
            if (!windows.isEmpty()) return null;
            AccessibilityNodeInfo root = metadataRoot(this);
            try {
                if (root == null || root.getWindowId() != id || !app.equals(packageOf(root))) return null;
                return new GuardWindows.Window(id, app, true, true, true, false);
            } finally {
                if (root != null) root.recycle();
            }
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    /** Whether an event names any text, so a tree pass could find something new. */
    private static boolean eventCarriesText(AccessibilityEvent event) {
        if (event.getContentDescription() != null) return true;
        java.util.List<CharSequence> text = event.getText();
        if (text == null) return false;
        for (CharSequence line : text) if (line != null && line.length() > 0) return true;
        return false;
    }

    /**
     * Checks the updated label on a visible leaf before the tree walk. The event payload can
     * outlive the label that triggered it. A container can also repeat a private descendant's
     * text, so containers wait until the worker has inspected their children.
     */
    private boolean quickTextMatch(PolicyStore.Snapshot rules, String name, AccessibilityEvent event) {
        if (!scans(rules, name) || !rules.hasWordProtection() || event.isPassword() || typingSearch(name)
                || SystemClock.uptimeMillis() - event.getEventTime() > EVENT_TEXT_MAX_AGE_MILLIS) return false;
        String label;
        AccessibilityNodeInfo source = null;
        try {
            source = Build.VERSION.SDK_INT >= 33 ? event.getSource(0) : event.getSource();
            if (source == null || source.getWindowId() != event.getWindowId()
                    || !name.equals(packageOf(source)) || !source.isVisibleToUser()
                    || isPrivateNode(source) || source.getChildCount() != 0) return false;
            CharSequence text = source.getText();
            if (text == null || text.length() == 0) text = source.getContentDescription();
            if (text == null || text.length() == 0 || text.length() >= EVENT_TEXT_LIMIT) return false;
            label = text.toString();
        } catch (RuntimeException unavailable) {
            return false;
        } finally { if (source != null) source.recycle(); }
        if (!rules.words.isEmpty() && rules.words.hasMatch(label)) return true;
        if (!rules.adultWordsEnabled) return false;
        AdultPolicyAssets.ensureLoaded(this);
        app.hisn.core.AdultTextPolicy adult = AdultPolicyAssets.policy();
        if (adult == null) return false;
        VisibleTextSample sample = new VisibleTextSample(true);
        sample.append(label);
        if (!adult.screen().blocksDecisiveLine(sample)) return false;
        // The words say block. One label is all that is known here, so act on it only when the
        // meaning judge also reads it as an invitation; otherwise the tree walk reads the whole
        // screen and decides ("watch porn" inside a recovery book's sentence is not one).
        app.hisn.core.IntentModel intent = AdultPolicyAssets.intent();
        return intent == null || intent.judge(label).lure >= 0.5;
    }

    /**
     * The checkpoints and final verdict of one window's tree walk. The sample grows a line at a
     * time. The adult policy evaluates each label once, and the literal checkpoint
     * searches the new lines plus the previous last line. The final literal check can
     * also find phrases that span several checkpoint boundaries.
     */
    private static final class ScreenCheck implements LabelScan.Check {
        private final PolicyStore.Snapshot rules;
        private final app.hisn.core.AdultTextPolicy.ScreenScan screen;
        /** The meaning judge, or null: the word policy then decides alone. */
        private final app.hisn.core.IntentModel intent;
        private final boolean page;
        /** Lure text alone blocks: a browser page, or a public feed (X, Reddit, Instagram). */
        private final boolean lure;
        private int wordsFrom;
        private boolean literalMatch;

        /** page: the window belongs to a web browser, whose screen is also judged as a whole page.
         * feed: a social platform's public posts, where lure text blocks as on a page. */
        ScreenCheck(PolicyStore.Snapshot rules, app.hisn.core.AdultTextPolicy adult, boolean page, boolean feed) {
            this.rules = rules;
            this.screen = !rules.adultWordsEnabled || adult == null ? null : page ? adult.page() : adult.screen();
            this.intent = screen == null ? null : AdultPolicyAssets.intent();
            this.page = page;
            this.lure = page || feed;
        }

        /** Stop only for a verdict that will hold when the full sample is checked. */
        @Override public boolean stop(VisibleTextSample sample, int visited) {
            if (!rules.words.isEmpty()) {
                literalMatch = rules.words.hasMatch(sample.textFrom(wordsFrom));
                wordsFrom = sample.lastLineStart();
                if (literalMatch) return true;
            }
            if (screen == null) return false;
            // With the meaning judge the whole screen is read first: one line that looks like a
            // promotion may sit inside a page that only discusses the subject.
            boolean decisive = screen.blocksDecisiveLine(sample);
            return decisive && intent == null;
        }

        boolean matches(VisibleTextSample sample) {
            if (sample.isEmpty()) return false;
            if (literalMatch || (!rules.words.isEmpty() && rules.words.hasMatch(sample.text()))) return true;
            // Each label is judged alone, so a medical/news label elsewhere in the UI never
            // exempts an unrelated adult-promotion label; it only stops a bare term such as a
            // "Porn" tag chip from blocking by itself. Custom rules remain independent.
            if (screen == null) return false;
            // Words and meaning together (IntentScreen): lure text blocks, talk about the subject
            // does not, and a browser page of lure text blocks with no listed word on it.
            return app.hisn.core.IntentScreen.blocks(intent, sample.text(), screen.blocksAnyLine(sample), lure);
        }
    }

    /** Apps the "every app" scope never reads: Hisn, system screens, launchers, dialers, keyboards. */
    private static volatile Set<String> scanSkipped = java.util.Collections.emptySet();

    /** Refreshed when the service connects, so a newly installed keyboard is skipped after a rebind. */
    private static Set<String> scanSkipped(android.content.Context context, Set<String> excluded) {
        Set<String> skipped = new java.util.HashSet<>(excluded);
        try {
            android.view.inputmethod.InputMethodManager keyboards =
                    context.getSystemService(android.view.inputmethod.InputMethodManager.class);
            if (keyboards != null) {
                for (android.view.inputmethod.InputMethodInfo keyboard : keyboards.getEnabledInputMethodList()) {
                    skipped.add(keyboard.getPackageName());
                }
            }
        } catch (RuntimeException unavailable) { /* The fixed exclusions still apply. */ }
        return skipped;
    }

    /** True when the saved rule reads this app's text and images: chosen by name, or every app. */
    static boolean scans(PolicyStore.Snapshot rules, String name) {
        // While adult blocking is on, every app is read, as with "every app" (the same exclusions:
        // this app, system screens, launchers, dialers, keyboards). A chosen list left out apps
        // installed later and apps that show adult pictures inside them (X, Reddit, Telegram).
        if (rules.adultWordsEnabled && name != null && !scanSkipped.contains(name)) return true;
        if (!app.hisn.core.ScanScope.covers(rules.scannedApps, name)) return false;
        return rules.scannedApps.contains(name) || !scanSkipped.contains(name);
    }

    /** True when picture checks read this app's screen: a selected app, or Telegram while the
     *  built-in adult layer is on. Telegram's photos and videos carry no words, and its text in a
     *  person's chat is still never read: this covers pictures only. */
    static boolean scansPictures(PolicyStore.Snapshot rules, String name) {
        return scans(rules, name) || app.hisn.core.TelegramSearch.watches(rules.adultWordsEnabled, name);
    }

    /** "Only browsers Hisn controls", refreshed on each check; static so isSelected can read it. */
    private static volatile boolean browserOnlyOn;
    /** Whether each package seen is a browser; a newly installed one is asked the first time. */
    private static final java.util.Map<String, Boolean> browserApps = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile android.content.pm.PackageManager packages;

    /** An app that opens ordinary web links or calls itself a browser (CATEGORY_APP_BROWSER). An
     * app that only opens its own site (a video app opening its own links) is not one. */
    private static boolean isBrowser(String name) {
        android.content.pm.PackageManager manager = packages;
        if (name == null || manager == null) return false;
        Boolean known = browserApps.get(name);
        if (known != null) return known;
        boolean browser;
        try {
            android.content.Intent web = new android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://example.com/"))
                    .addCategory(android.content.Intent.CATEGORY_BROWSABLE).setPackage(name);
            android.content.Intent main = new android.content.Intent(android.content.Intent.ACTION_MAIN)
                    .addCategory(android.content.Intent.CATEGORY_APP_BROWSER).setPackage(name);
            browser = !manager.queryIntentActivities(web, 0).isEmpty()
                    || !manager.queryIntentActivities(main, 0).isEmpty();
        } catch (RuntimeException unknown) {
            return false;
        }
        browserApps.put(name, browser);
        return browser;
    }

    private static boolean blocksBrowser(android.content.Context context, String name) {
        browserOnlyOn = BrowserOnlyStore.on(context);
        return app.hisn.core.ControlledBrowsers.blocks(browserOnlyOn, name, browserOnlyOn && isBrowser(name));
    }

    private boolean blocksWholeApp(PolicyStore.Snapshot rules, String name) {
        return rules.blockedApps.contains(name)
                || app.hisn.core.AdultApps.blocks(rules.adultWordsEnabled, name)
                || (rules.adultWordsEnabled && AdultNamedApps.flagged(name))
                // A browser with its own VPN, while Android has taken the slot from the website filter.
                || app.hisn.core.TunnelBrowsers.blocks(rules.adultWordsEnabled, DnsVpnService.revoked, name)
                || blocksBrowser(this, name);
    }

    private static Predicate<String> selection(PolicyStore.Snapshot rules) {
        LocalDateTime now = rules.schedule.isConfigured() ? LocalDateTime.now() : null;
        return app -> isSelected(rules, app, now);
    }

    private static boolean isSelected(PolicyStore.Snapshot rules, String name, LocalDateTime now) {
        return rules.blockedApps.contains(name) || scans(rules, name)
                || app.hisn.core.AdultApps.blocks(rules.adultWordsEnabled, name)
                || (rules.adultWordsEnabled && AdultNamedApps.flagged(name))
                || app.hisn.core.TunnelBrowsers.blocks(rules.adultWordsEnabled, DnsVpnService.revoked, name)
                || browserOnlyOn && isBrowser(name)
                || rules.timeLimits.monitored(name)
                || selectsSchedule(rules.schedule, name, now)
                || FocusSession.blocks(name)
                || PrayerCalm.blocksCached(name)
                || (rules.shortVideoEnabled && ShortVideoSurfaces.watches(name))
                || (privateTabsOn && PrivateBrowsing.watches(name))
                || app.hisn.core.TelegramSearch.watches(rules.adultWordsEnabled, name);
    }

    /** "Block private tabs", refreshed on each check; static so isSelected can read it. */
    private static volatile boolean privateTabsOn;

    /** Whether Android's on-device foreground record has reached this app's saved daily limit.
     *  Without the Usage access special permission the answer is no, so the status page can show
     *  the missing step instead of a limit that is not being enforced. */
    private boolean limitReached(PolicyStore.Snapshot rules, String app) {
        if (app == null || excluded == null || excluded.contains(app) || !rules.timeLimits.monitored(app)) return false;
        if (!AppUsage.hasAccess(this)) return false;
        long now = SystemClock.elapsedRealtime();
        if (now - limitCacheAt > LIMIT_CACHE_MILLIS) {
            limitUsed.clear();
            limitCacheAt = now;
        }
        Long used = limitUsed.get(app);
        if (used == null) {
            used = AppUsage.usedToday(this, app);
            limitUsed.put(app, used);
        }
        return rules.timeLimits.exceeded(app, used);
    }

    private static boolean selectsSchedule(DailyAppSchedule schedule, String app, LocalDateTime now) {
        if (!schedule.targets(app)) return false;
        LocalDateTime local = now == null ? LocalDateTime.now() : now;
        return schedule.selects(app, minuteOfDay(local), local.getDayOfWeek());
    }

    private static int minuteOfDay(LocalDateTime now) {
        return now.getHour() * 60 + now.getMinute();
    }

    /** A visible private-tab marker, found by its view ID; no page text or address is read. */
    private static boolean showsPrivateTab(AccessibilityNodeInfo root, String app) {
        for (String id : PrivateBrowsing.markerViewIds(app)) {
            java.util.List<AccessibilityNodeInfo> found = root.findAccessibilityNodeInfosByViewId(id);
            if (found == null) continue;
            boolean visible = false;
            for (AccessibilityNodeInfo node : found) {
                if (node.isVisibleToUser()) visible = true;
                node.recycle();
            }
            if (visible) return true;
        }
        return false;
    }

    /**
     * Back walks the private tab's history and then closes the tab, so the browser stays usable.
     * The heartbeat presses again while the marker is still there; one short note per closing.
     */
    private void closePrivateTab() {
        long now = SystemClock.elapsedRealtime();
        privateTabClosings++;
        inspectionOutcome = "private-tab-closed";
        handler.removeCallbacks(inspect);
        inspectPending = false;
        if (!performGlobalAction(GLOBAL_ACTION_BACK)) homeFailures++;
        if (now - lastPrivateTabNote > 10_000) {
            lastPrivateTabNote = now;
            try {
                android.widget.Toast.makeText(this, R.string.private_tabs_closed, android.widget.Toast.LENGTH_SHORT).show();
            } catch (RuntimeException unavailable) { /* The tab is still closed. */ }
        }
        scheduleHeartbeat(600);
    }

    static volatile long privateTabClosings;

    /** Telegram fires an event per typed letter; one look per this interval, the heartbeat between. */
    private static final long TELEGRAM_CHECK_MILLIS = 300;
    private long lastTelegramCheckAt;
    static volatile long telegramSearchClosings;
    private long lastTelegramNote;

    /**
     * Reads Telegram's search field, the header (chat or channel title) and, while the search
     * field or an inline "@bot" query is open or the chat is with a bot or a channel, the visible
     * results (a channel's posts). An
     * ordinary message being typed and a person's messages under the header are never used
     * (rule and tests in core TelegramSearch). Nothing read is kept after this call. On an adult
     * search or channel the query is emptied and BACK leaves it, so the rest of Telegram stays usable.
     */
    private boolean leaveAdultTelegramSearch(AccessibilityNodeInfo root, PolicyStore.Snapshot rules,
            app.hisn.core.AdultTextPolicy adult) {
        android.graphics.Rect bounds = new android.graphics.Rect();
        root.getBoundsInScreen(bounds);
        final int top = bounds.top, bottom = bounds.bottom;
        final float density = getResources().getDisplayMetrics().density;
        StringBuilder query = new StringBuilder(), header = new StringBuilder(), results = new StringBuilder();
        AccessibilityNodeInfo searchField = null, composer = null;
        String inline = null;
        java.util.ArrayDeque<AccessibilityNodeInfo> queue = new java.util.ArrayDeque<>();
        int visited = 0;
        queue.add(AccessibilityNodeInfo.obtain(root));
        try {
            while (!queue.isEmpty()) {
                AccessibilityNodeInfo node = queue.poll();
                boolean keep = false;
                try {
                    if (++visited > app.hisn.core.TelegramSearch.MAX_NODES || !node.isVisibleToUser()) continue;
                    node.getBoundsInScreen(bounds);
                    boolean band = app.hisn.core.TelegramSearch.inTopBand(bounds.top, bounds.bottom, top, bottom, density);
                    CharSequence type = node.getClassName();
                    boolean field = node.isEditable() || (type != null && type.toString().contains("EditText"));
                    if (node.isPassword()) continue;
                    if (field) {
                        boolean hint = Build.VERSION.SDK_INT >= 26 && node.isShowingHintText();
                        CharSequence text = hint ? null : node.getText();
                        if (band) {
                            if (text != null) append(query, text);
                            if (searchField == null) { searchField = node; keep = true; }
                        } else if (composer == null) {
                            // The message box: only an inline bot query ("@bot …") is used.
                            inline = app.hisn.core.TelegramSearch.inlineQuery(text);
                            if (inline != null) { composer = node; keep = true; }
                        }
                        continue;
                    }
                    CharSequence text = node.getText();
                    CharSequence description = node.getContentDescription();
                    if (band) { append(header, text); append(header, description); }
                    append(results, text);
                    append(results, description);
                    for (int at = 0; at < node.getChildCount(); at++) {
                        AccessibilityNodeInfo child = node.getChild(at);
                        if (child != null) queue.add(child);
                    }
                } finally { if (!keep) node.recycle(); }
            }
            String headerText = header.toString().trim();
            // A bot or a channel is a service or a broadcast, not a person: its whole screen is read.
            boolean searching = searchField != null || inline != null
                    || app.hisn.core.TelegramSearch.botChat(headerText)
                    || app.hisn.core.TelegramSearch.channelChat(headerText);
            // A large group is a public room: its messages are read, but only as screen text.
            boolean room = !searching && app.hisn.core.TelegramSearch.largeGroup(headerText);
            String typed = query.toString().trim();
            if (inline != null) typed = typed.isEmpty() ? inline : typed + " " + inline;
            app.hisn.core.TelegramSearch.Sample sample = new app.hisn.core.TelegramSearch.Sample(
                    typed, headerText, searching ? results.toString().trim() : "",
                    room ? results.toString().trim() : "");
            if (!app.hisn.core.TelegramSearch.blocks(adult, rules.words, sample)) {
                if (adult == null && rules.adultWordsEnabled) recordInspection(InspectionHealth.Outcome.INCOMPLETE);
                return false;
            }
            android.os.Bundle empty = new android.os.Bundle();
            empty.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "");
            if (searchField != null && query.length() > 0) searchField.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, empty);
            if (composer != null) composer.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, empty);
        } finally {
            for (AccessibilityNodeInfo left : queue) left.recycle();
            if (searchField != null) searchField.recycle();
            if (composer != null) composer.recycle();
        }
        recordInspection(InspectionHealth.Outcome.COMPLETE, PolicyReceipt.Kind.TEXT_SCAN);
        leaveTelegram();
        return true;
    }

    /** One visible label per line, bounded; the core check skips a sample that is too long. */
    private static void append(StringBuilder lines, CharSequence text) {
        if (text == null || text.length() == 0) return;
        if (lines.length() + text.length() + 1 > app.hisn.core.TelegramSearch.MAX_CHARS) return;
        lines.append(text.toString().replace('\n', ' ')).append('\n');
    }

    /** BACK closes the search or the channel; the heartbeat presses again while it is still there. */
    private void leaveTelegram() {
        long now = SystemClock.elapsedRealtime();
        telegramSearchClosings++;
        wordInterventions++;
        inspectionOutcome = "telegram-search-closed";
        handler.removeCallbacks(inspect);
        inspectPending = false;
        if (!performGlobalAction(GLOBAL_ACTION_BACK)) homeFailures++;
        scheduleHeartbeat(600);
        if (now - lastTelegramNote < 1500) { cooldownEnforcements++; return; }
        lastTelegramNote = now;
        lastIntervention = now;
        pendingWordReason = true;
        pendingScheduleReason = false;
        pendingFocusReason = false;
        pendingPrayerReason = false;
        pendingLimitReason = false;
        pendingVisualReason = false;
        pendingShortVideoReason = false;
        pendingBlockedApp = null;
        handler.removeCallbacks(showRestriction);
        handler.postDelayed(showRestriction, 350);
    }
    private long lastPrivateTabNote;

    /** The blocked site shown in this browser's address bar, or null. The bar is read only when
     * it is not being typed in, so a half-typed address or a search phrase is never judged. */
    private String blockedAddress(AccessibilityNodeInfo root, String app, PolicyStore.Snapshot rules) {
        String bar = ShortVideoSurfaces.urlBarViewId(app);
        if (bar == null) return null;
        java.util.List<AccessibilityNodeInfo> found = root.findAccessibilityNodeInfosByViewId(bar);
        if (found == null) return null;
        String blocked = null;
        for (AccessibilityNodeInfo node : found) {
            if (blocked == null && node.isVisibleToUser() && !node.isFocused()) {
                CharSequence address = node.getText();
                String host = AddressBarHost.host(address);
                if (AddressBarCheck.blocks(this, rules, host)) blocked = host;
                else if (host != null && explicitSearch(address)) blocked = host;
                else if (host != null && AddressBarQuery.query(address) == null
                        && PageSearchBox.searchSite(host) && explicitPageSearch(root, bar)) blocked = host;
            }
            node.recycle();
        }
        return blocked;
    }

    static volatile long typedSearchInterventions;
    private static final int TYPED_NONE = 0, TYPED_PENDING = 1, TYPED_BLOCK = 2;
    /** How long after an adult search was last seen typed a field that lost focus counts as that
     * search being sent. */
    private static final long TYPED_SENT_MILLIS = 4000;
    /** The adult search last seen typed, in which app, since when unchanged, and when last seen. */
    private String typedSearchApp, typedSearchSeen;
    private long typedSearchSince, typedSearchLastAt;
    /** The app whose search box or address bar is being typed in, and until when that holds. Its
     * screen text is not judged meanwhile: suggestions echo the half-typed words ("porn" on the
     * way to "porn addiction help"), and the typed phrase is judged here, by the search rule. */
    private static volatile String searchTypingApp;
    private static volatile long searchTypingUntil;
    private static final long SEARCH_TYPING_MILLIS = 1500;

    private static boolean typingSearch(String app) {
        return app != null && app.equals(searchTypingApp) && SystemClock.elapsedRealtime() < searchTypingUntil;
    }

    /**
     * The focused field of this window, when it is a search box or the browser's address bar
     * (core PageSearchBox.searchField) holding an adult search (the same rule as a results page's
     * search, AdultTextPolicy.blocksSearch) or a blocked site's address. A phrase still being typed
     * waits until it has stayed the same for PageSearchBox.SETTLE_MILLIS; one sent sooner (the
     * field lost focus with it in) counts at once. On a block the field is emptied, so the search
     * cannot be sent. A chat box, a form or a password is never read, and nothing read is kept
     * beyond the one pending phrase.
     */
    private int typedSearch(AccessibilityNodeInfo root, String app, PolicyStore.Snapshot rules) {
        long now = SystemClock.elapsedRealtime();
        AccessibilityNodeInfo input = null;
        try {
            input = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
            boolean field = input != null && input.isEditable() && !input.isPassword() && input.isVisibleToUser()
                    && PageSearchBox.searchField(input.getViewIdResourceName(), input.getClassName(),
                            Build.VERSION.SDK_INT >= 26 ? input.getHintText() : null,
                            input.getContentDescription(), ShortVideoSurfaces.urlBarViewId(app));
            if (field) {
                searchTypingApp = app;
                searchTypingUntil = now + SEARCH_TYPING_MILLIS;
            } else if (app.equals(searchTypingApp)) {
                searchTypingApp = null;
            }
            if (!field) {
                // The search box lost focus while it held an adult search: the search was sent.
                boolean sent = typedSearchSeen != null && app.equals(typedSearchApp)
                        && now - typedSearchLastAt < TYPED_SENT_MILLIS;
                typedSearchSeen = null;
                return sent ? TYPED_BLOCK : TYPED_NONE;
            }
            String phrase = Build.VERSION.SDK_INT >= 26 && input.isShowingHintText() ? null
                    : PageSearchBox.phrase(input.getText());
            boolean blocks = false;
            if (phrase != null) {
                AdultPolicyAssets.ensureLoaded(this);
                AdultTextPolicy adult = AdultPolicyAssets.policy();
                try {
                    blocks = (adult != null && adult.blocksSearch(phrase))
                            || AddressBarCheck.blocks(this, rules, AddressBarHost.host(phrase));
                } catch (IllegalArgumentException oversized) { blocks = false; }
            }
            if (!blocks) {
                typedSearchSeen = null;
                return TYPED_NONE;
            }
            if (!phrase.equals(typedSearchSeen) || !app.equals(typedSearchApp)) {
                typedSearchApp = app;
                typedSearchSeen = phrase;
                typedSearchSince = now;
            }
            typedSearchLastAt = now;
            if (now - typedSearchSince < PageSearchBox.SETTLE_MILLIS) return TYPED_PENDING;
            typedSearchSeen = null;
            android.os.Bundle empty = new android.os.Bundle();
            empty.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "");
            input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, empty);
            return TYPED_BLOCK;
        } catch (RuntimeException unavailable) {
            return TYPED_NONE;
        } finally {
            if (input != null) input.recycle();
        }
    }

    /** Most fields a search page's tree is walked for; a results page holds far fewer. */
    private static final int PAGE_SEARCH_NODES = 1500;

    /** The search site's own search box holds an explicit search. Samsung Internet's bar shows
     * the host alone, so its search phrase is read here; as with the bar, a field being typed in
     * is never judged, only the phrase the results page was opened for. */
    private boolean explicitPageSearch(AccessibilityNodeInfo root, String barId) {
        AdultPolicyAssets.ensureLoaded(this);
        app.hisn.core.AdultTextPolicy adult = AdultPolicyAssets.policy();
        if (adult == null) return false;
        java.util.ArrayDeque<AccessibilityNodeInfo> queue = new java.util.ArrayDeque<>();
        queue.add(AccessibilityNodeInfo.obtain(root));
        int seen = 0;
        boolean found = false;
        while (!queue.isEmpty()) {
            AccessibilityNodeInfo node = queue.poll();
            try {
                if (found || ++seen > PAGE_SEARCH_NODES) continue;
                if (node.isEditable() && node.isVisibleToUser() && !node.isFocused()
                        && !barId.equals(node.getViewIdResourceName())
                        && (android.os.Build.VERSION.SDK_INT < 26 || !node.isShowingHintText())) {
                    String phrase = PageSearchBox.phrase(node.getText());
                    if (phrase != null) {
                        try { found = adult.blocksSearch(phrase); }
                        catch (IllegalArgumentException oversized) { /* not a typed search */ }
                    }
                }
                for (int i = 0; !found && i < node.getChildCount(); i++) {
                    AccessibilityNodeInfo child = node.getChild(i);
                    if (child != null) queue.add(child);
                }
            } finally { node.recycle(); }
        }
        return found;
    }

    /** The open page is a search for adult content: results that are mostly pictures, with no
     * text for the word check. A search about quitting or blocking it is never one. */
    private boolean explicitSearch(CharSequence address) {
        String query = app.hisn.core.AddressBarQuery.query(address);
        if (query == null) return false;
        AdultPolicyAssets.ensureLoaded(this);
        app.hisn.core.AdultTextPolicy adult = AdultPolicyAssets.policy();
        try { return adult != null && adult.blocksSearch(query); }
        catch (IllegalArgumentException oversized) { return false; }
    }

    /** A visible Shorts or Reels player, found by its view ID, or a browser's address bar showing
     * a short-video page. Only the address bar's text is read, and not while it is being typed in:
     * the address counts once the page is open, not while it is being written. */
    private static boolean showsShortVideo(AccessibilityNodeInfo root, String app) {
                else if (host != null && AddressBarQuery.query(address) == null
                        && PageSearchBox.searchSite(host) && explicitPageSearch(root, bar)) blocked = host;
        String bar = ShortVideoSurfaces.urlBarViewId(app);
        if (bar != null) {
            java.util.List<AccessibilityNodeInfo> found = root.findAccessibilityNodeInfosByViewId(bar);
            boolean link = false;
            if (found != null) {
                for (AccessibilityNodeInfo node : found) {
    /** Most fields a search page's tree is walked for; a results page holds far fewer. */
    private static final int PAGE_SEARCH_NODES = 1500;

    /** The search site's own search box holds an explicit search. Samsung Internet's bar shows
     * the host alone, so its search phrase is read here; as with the bar, a field being typed in
     * is never judged, only the phrase the results page was opened for. */
    private boolean explicitPageSearch(AccessibilityNodeInfo root, String barId) {
        AdultPolicyAssets.ensureLoaded(this);
        app.hisn.core.AdultTextPolicy adult = AdultPolicyAssets.policy();
        if (adult == null) return false;
        java.util.ArrayDeque<AccessibilityNodeInfo> queue = new java.util.ArrayDeque<>();
        queue.add(AccessibilityNodeInfo.obtain(root));
        int seen = 0;
        boolean found = false;
        while (!queue.isEmpty()) {
            AccessibilityNodeInfo node = queue.poll();
            try {
                if (found || ++seen > PAGE_SEARCH_NODES) continue;
                if (node.isEditable() && node.isVisibleToUser() && !node.isFocused()
                        && !barId.equals(node.getViewIdResourceName())
                        && (android.os.Build.VERSION.SDK_INT < 26 || !node.isShowingHintText())) {
                    String phrase = PageSearchBox.phrase(node.getText());
                    if (phrase != null) {
                        try { found = adult.blocksSearch(phrase); }
                        catch (IllegalArgumentException oversized) { /* not a typed search */ }
                    }
                }
                for (int i = 0; !found && i < node.getChildCount(); i++) {
                    AccessibilityNodeInfo child = node.getChild(i);
                    if (child != null) queue.add(child);
                }
            } finally { node.recycle(); }
        }
        return found;
    }

                    if (node.isVisibleToUser() && !node.isFocused()
                            && ShortVideoSurfaces.shortVideoLink(node.getText())) link = true;
                    node.recycle();
                }
            }
            if (link) return true;
        }
        for (String id : ShortVideoSurfaces.surfaceViewIds(app)) {
            java.util.List<AccessibilityNodeInfo> found = root.findAccessibilityNodeInfosByViewId(id);
            if (found == null) continue;
            boolean visible = false;
            for (AccessibilityNodeInfo node : found) {
                if (node.isVisibleToUser()) visible = true;
                node.recycle();
            }
            if (visible) return true;
        }
        return ShortVideoSurfaces.labelsPlayer(app) && showsLabelledPlayer(root, app);
    }

    /** Most views a labelled-player search reads; Facebook's Reels screens hold about 100. */
    private static final int LABELLED_PLAYER_BUDGET = 400;

    /**
     * Facebook names none of its views, so its Reels player is found by its label and shape
     * (rule and phone readings in core ShortVideoSurfaces.isLabelledPlayer). Breadth first, so the
     * large views near the top are read before the many small ones inside them.
     */
    private static boolean showsLabelledPlayer(AccessibilityNodeInfo root, String app) {
        android.graphics.Rect bounds = new android.graphics.Rect();
        root.getBoundsInScreen(bounds);
        int windowWidth = bounds.width();
        if (windowWidth <= 0) return false;
        java.util.ArrayDeque<AccessibilityNodeInfo> queue = new java.util.ArrayDeque<>();
        for (int i = 0; i < root.getChildCount(); i++) {
            AccessibilityNodeInfo child = root.getChild(i);
            if (child != null) queue.add(child);
        }
        int read = 0;
        boolean found = false;
        try {
            while (!queue.isEmpty() && read < LABELLED_PLAYER_BUDGET && !found) {
                AccessibilityNodeInfo node = queue.poll();
                read++;
                try {
                    if (!node.isVisibleToUser()) continue;
                    CharSequence label = node.getContentDescription();
                    if (label != null) {
                        node.getBoundsInScreen(bounds);
                        if (ShortVideoSurfaces.isLabelledPlayer(app, label, bounds.width(), bounds.height(), windowWidth)) {
                            found = true;
                            continue;
                        }
                    }
                    for (int i = 0; i < node.getChildCount(); i++) {
                        AccessibilityNodeInfo child = node.getChild(i);
                        if (child != null) queue.add(child);
                    }
                } finally {
                    node.recycle();
                }
            }
        } finally {
            for (AccessibilityNodeInfo left : queue) left.recycle();
        }
        return found;
    }

    /**
     * Leave a short-video feed. Inside YouTube or Instagram, BACK leaves Shorts or Reels and
     * keeps the rest of the app usable; a whole short-video app goes HOME like any blocked app.
     */
    private void interveneShortVideo(boolean wholeApp, String app) {
        long now = SystemClock.elapsedRealtime();
        inspectionOutcome = "short-video-intervention";
        shortVideoInterventions++;
        handler.removeCallbacks(heartbeat);
        handler.removeCallbacks(inspect);
        inspectPending = false;
        pendingPackage = null;
        if (!performGlobalAction(wholeApp ? GLOBAL_ACTION_HOME : GLOBAL_ACTION_BACK)) {
            homeFailures++;
            inspectionOutcome += "-leave-failed";
            performGlobalAction(wholeApp ? GLOBAL_ACTION_BACK : GLOBAL_ACTION_HOME);
        }
        if (now - lastIntervention < 1500) { cooldownEnforcements++; return; }
        lastIntervention = now;
        pendingWordReason = false;
        pendingScheduleReason = false;
        pendingFocusReason = false;
        pendingPrayerReason = false;
        pendingLimitReason = false;
        pendingVisualReason = false;
        pendingShortVideoReason = true;
        pendingBlockedApp = app;
        handler.removeCallbacks(showRestriction);
        handler.postDelayed(showRestriction, 350);
    }

    /**
     * The removal guard is armed while blocking is on (App protection not paused
     * inside the app), by the explicit keep switch, or by any running protection
     * lock. To remove the app, the person turns blocking off inside it first.
     * Unreadable settings keep the explicit switch's value but cannot prove a
     * lock; the dashboard reports the unreadable state instead of inventing
     * protection.
     */
    private boolean screenGuardKeep(PolicyStore store) {
        boolean keep = store.uninstallLock() || !GuardPause.paused(this);
        try { return keep || ProtectionLock.locked(store.remainingMillis()); }
        catch (RuntimeException unreadable) { return keep; }
    }

    /**
     * Direct builds only: leave Hisn's uninstall, App info, admin-deactivation or
     * accessibility-toggle screen, a new app's install confirmation, or the power
     * menu's Safe Mode prompt, while the owner's switches are on. Text of watched
     * system windows is read only then, and never retained.
     */
    private void checkSelfProtection() {
        selfCheckQueued = false;
        if (!BuildConfig.SELF_PROTECTION) return;
        AccessibilityNodeInfo root = null;
        try {
            PolicyStore store = PolicyStore.get(this);
            boolean keep = screenGuardKeep(store), install = store.installLock();
            if (!SelfProtectionScreens.active(keep, install)) return;
            root = getRootInActiveWindow();
            String name = root == null || root.getPackageName() == null ? null : root.getPackageName().toString();
            if (!SelfProtectionScreens.watches(name)) {
                // The window-state event can arrive before Android makes that window the active root.
                if (selfRetries-- > 0) handler.postDelayed(selfCheck, 30);
                return;
            }
            // Watched, but not by a switch that is on: no tree walk for a screen
            // the guard could not act on anyway.
            if (!SelfProtectionScreens.watches(name, keep, install)) return;
            AccessibilityNodeInfo sampleRoot = root;
            root = null; // LabelScan.sample takes ownership and releases the root.
            Nodes nodes = new Nodes();
            String text = LabelScan.sample(nodes, sampleRoot, LabelScan.NODE_BUDGET).text();
            Guard guard = SelfProtectionScreens.classify(name, text, selfNames(), keep, install);
            if (guard == Guard.NONE) return;
            leaveTamperScreen(guard);
        } catch (RuntimeException unavailable) {
            recordInspection(InspectionHealth.Outcome.INCOMPLETE);
            inspectionOutcome = "self-protection-unavailable";
        } finally { if (root != null) root.recycle(); }
    }

    /** Event text alone (a dialog's title and message) is often enough to act before any tree walk. */
    private boolean leaveIfTamperEvent(String name, AccessibilityEvent event) {
        try {
            PolicyStore store = PolicyStore.get(this);
            boolean keep = screenGuardKeep(store), install = store.installLock();
            if (!SelfProtectionScreens.active(keep, install)) return false;
            StringBuilder text = new StringBuilder();
            for (CharSequence line : event.getText()) if (line != null) text.append(line).append('\n');
            if (event.getContentDescription() != null) text.append(event.getContentDescription());
            Guard guard = SelfProtectionScreens.classify(name, text.toString(), selfNames(), keep, install);
            if (guard == Guard.NONE) return false;
            leaveTamperScreen(guard);
            return true;
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    private java.util.List<String> selfNames() {
        if (selfNames == null) {
            java.util.List<String> names = new java.util.ArrayList<>(SelfProtectionScreens.LABELS);
            names.add(getApplicationInfo().loadLabel(getPackageManager()).toString());
            names.add(getPackageName());
            selfNames = names;
        }
        return selfNames;
    }

    private void leaveTamperScreen(Guard guard) {
        handler.removeCallbacks(selfCheck);
        selfCheckQueued = false;
        selfProtectionInterventions++;
        inspectionOutcome = "self-protection-intervention";
        // BACK cancels a dialog or leaves App info; HOME then leaves Settings entirely.
        performGlobalAction(GLOBAL_ACTION_BACK);
        // Put a touch-blocking accessibility overlay over the Settings window before
        // leaving it. This closes the gap where a second tap could reach Uninstall or
        // Force stop while the Home transition and ShieldActivity are starting.
        showGuardOverlay();
        if (!performGlobalAction(GLOBAL_ACTION_HOME)) homeFailures++;
        pendingGuard = guard;
        long now = SystemClock.elapsedRealtime();
        if (now - lastIntervention < 1500) cooldownEnforcements++;
        else lastIntervention = now;
        handler.removeCallbacks(showShield);
        // Show the shield quickly, but leave the home transition enough time to
        // settle; an immediate start was covered by that transition on Samsung.
        handler.postDelayed(showShield, 100);
    }

    /**
     * The wait screen as an activity, and the overlay if the activity has not appeared two seconds
     * later: Xiaomi's and vivo's background pop-up switch drops the activity without an error.
     * A slow activity that appears after all removes the overlay itself.
     */
    private void showOpenWait(String app, long launchedAt) {
        boolean overlayOnly = BuildConfig.DEBUG && android.provider.Settings.Global.getInt(
                getContentResolver(), "hisn_debug_wait_overlay", 0) == 1;
        if (!overlayOnly) {
            try {
                startActivity(new Intent(this, OpenWaitActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
                        .putExtra(OpenWaitActivity.EXTRA_APP, app));
            } catch (RuntimeException refused) {
                overlayOnly = true;
            }
        }
        if (overlayOnly) {
            OpenWaitOverlay.show(this, app);
            return;
        }
        handler.postDelayed(() -> {
            boolean appeared = app.equals(OpenWaitActivity.getResumedFor())
                    && OpenWaitActivity.getResumedAt() >= launchedAt;
            if (!appeared && !destroyed) {
                waitOverlayFallbacks++;
                OpenWaitOverlay.show(this, app);
            }
        }, 2000);
    }

    private void showGuardOverlay() {
        if (Build.VERSION.SDK_INT < 30 || guardOverlay != null) return;
        try {
            WindowManager manager = (WindowManager) getSystemService(WINDOW_SERVICE);
            if (manager == null) return;
            TextView view = new TextView(this);
            view.setText(R.string.shield_overlay);
            view.setTextColor(0xffffffff);
            view.setTextSize(20);
            view.setGravity(Gravity.CENTER);
            view.setBackgroundColor(0xe6000000);
            view.setClickable(true);
            view.setOnClickListener(click -> { });
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT);
            params.setFitInsetsTypes(WindowInsets.Type.systemBars());
            params.gravity = Gravity.TOP | Gravity.START;
            manager.addView(view, params);
            guardOverlay = view;
            guardOverlayManager = manager;
        } catch (RuntimeException unavailable) {
            // The 100 ms ShieldActivity path remains as the fallback.
        }
    }

    private void removeGuardOverlay() {
        if (guardOverlay == null || guardOverlayManager == null) return;
        try { guardOverlayManager.removeView(guardOverlay); }
        catch (RuntimeException alreadyGone) { }
        guardOverlay = null;
        guardOverlayManager = null;
    }

    private void scheduleHeartbeat() { scheduleHeartbeat(1000); }

    private void scheduleHeartbeat(long delay) {
        handler.removeCallbacks(heartbeat);
        handler.postDelayed(heartbeat, delay);
    }

    private boolean retryRoot(String expectedPackage) {
        // Window-state events can precede Android's window transition.
        // Retry only this selected package; never inspect a different app's text.
        if (rootRetries-- > 0 && expectedPackage.equals(pendingPackage)) {
            inspectPending = true;
            handler.postDelayed(inspect, 150);
            return true;
        }
        return false;
    }

    private static boolean isPrivateNode(AccessibilityNodeInfo node) {
        CharSequence type = node.getClassName();
        return node.isPassword() || node.isEditable() || (type != null && type.toString().contains("EditText"));
    }

    /** Leaf labels, plus a card or button's own label when nothing inside it has text or an
     * input field (rule and tests in core {@link LabelScan}). Counts the nodes it obtains, so the
     * windows inspected together share one budget. */
    private static final class Nodes implements LabelScan.Tree<AccessibilityNodeInfo> {
        int obtained = 1; // The root.
        @Override public boolean isPrivate(AccessibilityNodeInfo node) { return isPrivateNode(node); }
        @Override public boolean isVisible(AccessibilityNodeInfo node) { return node.isVisibleToUser(); }
        @Override public int childCount(AccessibilityNodeInfo node) { return node.getChildCount(); }
        @Override public AccessibilityNodeInfo child(AccessibilityNodeInfo node, int index) {
            obtained++;
            return node.getChild(index);
        }
        @Override public CharSequence text(AccessibilityNodeInfo node) { return node.getText(); }
        @Override public CharSequence description(AccessibilityNodeInfo node) { return node.getContentDescription(); }
        @Override public void release(AccessibilityNodeInfo node) { node.recycle(); }
    }

    /** Acts on the offending app: closes its window when that is picture-in-picture, else Home.
     * Not again for a while on the same window while Home has left it on screen and out of use
     * (rule and tests in core InterventionRepeat); reopening a held app always acts. */
    private boolean intervene(String app, int window, boolean active, boolean word, boolean schedule,
            boolean visualReason, boolean limit, boolean held) {
        long now = SystemClock.elapsedRealtime();
        if (!held && repeat.wait(app, window, active, now) > 0) { repeatHoldOffs++; return false; }
        // This screen is about to be left: a scan still reading it cannot decide for the next one.
        clearScanTimeout();
        activeScan = 0;
        scanGeneration++;
        if (app != null) repeat.acted(app, window, now);
        inspectionOutcome = held ? "hold-intervention" : schedule ? "schedule-intervention"
                : limit ? "time-limit-intervention"
                : word ? "word-intervention" : visualReason ? "visual-intervention" : "app-intervention";
        // Debug builds only: which layer acted, on which app; never what was on screen.
        if (BuildConfig.DEBUG) android.util.Log.i("HisnGuard", "intervene " + inspectionOutcome + " " + app);
        if (word && !held) wordInterventions++;
        if (schedule) scheduleInterventions++;
        if (limit) timeLimitInterventions++;
        if ((word || visualReason) && !held) {
            // The hold starts at the block itself; reopening does not extend it.
            String blocked = app != null ? app : activePackage();
            if (blocked != null && excluded != null && !excluded.contains(blocked)) {
                heldPackage = blocked;
                heldUntil = now + BLOCK_HOLD_MILLIS;
                heldWord = word;
                heldVisual = visualReason;
            }
        }
        handler.removeCallbacks(heartbeat);
        handler.removeCallbacks(inspect);
        inspectPending = false;
        pendingPackage = null;
        // Never debounce enforcement: reopening during the warning cooldown
        // must still leave the restricted app immediately.
        if (dismissPictureInPicture(app, window)) inspectionOutcome += "-pip-dismissed";
        else if (!performGlobalAction(GLOBAL_ACTION_HOME)) {
            // For example under screen pinning. BACK at least leaves the current screen.
            homeFailures++;
            inspectionOutcome += "-home-failed";
            performGlobalAction(GLOBAL_ACTION_BACK);
        }
        if (now - lastIntervention < 1500) { cooldownEnforcements++; return true; }
        lastIntervention = now;
        pendingWordReason = word;
        pendingScheduleReason = schedule;
        pendingFocusReason = false;
        pendingPrayerReason = false;
        pendingLimitReason = limit;
        pendingVisualReason = visualReason;
        pendingShortVideoReason = false;
        pendingBlockedApp = app;
        handler.removeCallbacks(showRestriction);
        // HOME is asynchronous. Launching immediately lets its pending task
        // transition cover the explanation screen on Samsung Android 16.
        handler.postDelayed(showRestriction, 350);
        return true;
    }

    /** A picture-in-picture window of the offending app is closed with Android's own dismiss action,
     * leaving the app in use alone (Home does not close it). False when the window is not one or
     * Android refuses; Home then applies, as for any other window. */
    private boolean dismissPictureInPicture(String app, int id) {
        if (app == null || id < 0) return false;
        try {
            for (AccessibilityWindowInfo window : getWindows()) {
                if (window.getId() != id) continue;
                if (!Compat.inPictureInPicture(window)) return false;
                AccessibilityNodeInfo root = window.getRoot();
                if (root == null) return false;
                try {
                    return app.equals(packageOf(root)) && root.performAction(AccessibilityNodeInfo.ACTION_DISMISS);
                } finally { root.recycle(); }
            }
        } catch (RuntimeException unavailable) { /* Home instead. */ }
        return false;
    }

    private String activePackage() {
        AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            return packageOf(root);
        } catch (RuntimeException unavailable) {
            return null;
        } finally { if (root != null) root.recycle(); }
    }

    @Override public void onInterrupt() {
        // Android interrupts feedback here, not the service connection. In particular,
        // AccessibilityManager.interrupt() can be called by another app. Stopping the
        // heartbeat would leave a static selected screen unchecked until its next event.
        // Hisn has no speech or vibration to cancel; keep existing protection running.
        feedbackInterrupts++;
        if (connected && started && !destroyed && excluded != null) {
            textDirty = true;
            inspectedKey = null;
            if (!discoverPending) {
                discoverPending = true;
                handler.post(discover);
            }
        }
    }

    /** Release inspection work only when Android actually disconnects or destroys the service. */
    private void stopGuardChecks() {
        if (watchedRules != null) {
            watchedRules.unwatchGuardRules(guardRulesChanged);
            watchedRules = null;
        }
        clearScanTimeout();
        activeScan = 0;
        scanGeneration++;
        if (visual != null) visual.close();
        visual = null;
        handler.removeCallbacks(inspect);
        handler.removeCallbacks(discover);
        handler.removeCallbacks(showRestriction);
        handler.removeCallbacks(showShield);
        handler.removeCallbacks(heartbeat);
        handler.removeCallbacks(selfCheck);
        selfCheckQueued = false;
        pendingGuard = Guard.NONE;
        inspectPending = false;
        discoverPending = false;
        pendingPackage = null;
        inspectedKey = null;
        textDirty = true;
    }

    @Override public boolean onUnbind(Intent intent) {
        connected = false;
        ready = false;
        ProtectionNotificationReceiver.syncGuardStatus(this);
        started = false;
        handler.removeCallbacks(checkpoint);
        stopGuardChecks();
        // true asks Android to call onRebind when this accessibility service is
        // bound again. Without it a rebound instance stayed alive with `connected`
        // false until a screen event happened to arrive.
        return true;
    }

    @Override public void onRebind(Intent intent) {
        super.onRebind(intent);
        connected = true;
        startGuard();
    }

    @Override public void onDestroy() {
        OpenWaitOverlay.hide(this);
        destroyed = true;
        if (current == this) current = null;
        if (grayWatch != null) {
            try { getContentResolver().unregisterContentObserver(grayWatch); }
            catch (RuntimeException ignored) { /* Already gone with the process. */ }
            grayWatch = null;
        }
        clearScanTimeout();
        activeScan = 0;
        scanner.shutdownNow();
        removeGuardOverlay();
        if (rearmRegistered) {
            try { unregisterReceiver(rearm); } catch (RuntimeException alreadyGone) { /* the process is ending */ }
            rearmRegistered = false;
        }
        connected = false;
        ready = false;
        ProtectionNotificationReceiver.syncGuardStatus(this);
        started = false;
        handler.removeCallbacks(checkpoint);
        stopGuardChecks();
        super.onDestroy();
    }
}
