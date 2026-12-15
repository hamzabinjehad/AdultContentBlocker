package app.hisn.android;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.SystemClock;

import app.hisn.core.CommitmentClock;
import app.hisn.core.DailyAppSchedule;
import app.hisn.core.DomainPolicy;
import app.hisn.core.ProtectionLock;
import app.hisn.core.UninstallProtection;
import app.hisn.core.PolicyChangeError;
import app.hisn.core.PolicyVersion;
import app.hisn.core.SavedSettings;
import app.hisn.core.WordMatcher;
import app.hisn.core.WordRuleList;

import java.io.File;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Stores chosen rules only. Never receives screen text or browsing history. */
public final class PolicyStore {
    @android.annotation.SuppressLint("StaticFieldLeak") // Holds only the application context.
    private static PolicyStore shared;
    public static synchronized PolicyStore get(Context context) {
        if (shared == null) shared = new PolicyStore(context);
        return shared;
    }
    /** Most apps one list may hold. */
    public static final int MAX_APPS = 200;

    public static final class Snapshot {
        public final DomainPolicy domains;
        public final WordMatcher words;
        public final Set<String> blockedApps;
        public final Set<String> scannedApps;
        public final boolean adultWordsEnabled;
        public final boolean visualEnabled;
        public final boolean shortVideoEnabled;
        public final DailyAppSchedule schedule;
        public final app.hisn.core.AppTimeLimit timeLimits;
        /** The persisted policy version these rules were saved under; 0 for a legacy record. */
        public final long revision;

        Snapshot(String domainText, String wordText, Set<String> apps, Set<String> scans) {
            this(domainText, wordText, apps, scans, false);
        }
        Snapshot(String domainText, String wordText, Set<String> apps, Set<String> scans, boolean adultWordsEnabled) {
            this(domainText, wordText, apps, scans, adultWordsEnabled, DailyAppSchedule.disabled());
        }
        Snapshot(String domainText, String wordText, Set<String> apps, Set<String> scans, boolean adultWordsEnabled,
                DailyAppSchedule schedule) {
            this(domainText, wordText, apps, scans, adultWordsEnabled, schedule, false);
        }
        Snapshot(String domainText, String wordText, Set<String> apps, Set<String> scans, boolean adultWordsEnabled,
                DailyAppSchedule schedule, boolean visualEnabled) {
            this(domainText, wordText, apps, scans, adultWordsEnabled, schedule, visualEnabled, false);
        }
        Snapshot(String domainText, String wordText, Set<String> apps, Set<String> scans, boolean adultWordsEnabled,
                DailyAppSchedule schedule, boolean visualEnabled, boolean shortVideoEnabled) {
            this(domainText, wordText, apps, scans, adultWordsEnabled, schedule, visualEnabled, shortVideoEnabled,
                    app.hisn.core.AppTimeLimit.none());
        }
        Snapshot(String domainText, String wordText, Set<String> apps, Set<String> scans, boolean adultWordsEnabled,
                DailyAppSchedule schedule, boolean visualEnabled, boolean shortVideoEnabled,
                app.hisn.core.AppTimeLimit timeLimits) {
            if (schedule == null) throw new IllegalArgumentException("Missing daily schedule");
            if (timeLimits == null) throw new IllegalArgumentException("Missing time limits");
            if (domainText.length() > 65536 || wordText.length() > 65536) throw new IllegalArgumentException("Rules too long");
            Set<String> names = lines(domainText);
            if (names.size() > 1000) throw new IllegalArgumentException("Too many domain rules");
            domains = new DomainPolicy(names, Collections.emptySet());
            words = wordText.trim().isEmpty() ? new WordMatcher(Collections.emptySet()) : WordRuleList.compile(wordText);
            // Canonicalization can expand Unicode words and IDN hostnames. Stored
            // rules must fit the same limits when a fresh store reads them back.
            if (String.join("\n", domains.blockedRules()).length() > 65536
                    || String.join("\n", words.configuredRules()).length() > 65536) {
                throw new IllegalArgumentException("Normalized rules too long");
            }
            blockedApps = packages(apps);
            scannedApps = packages(scans);
            this.adultWordsEnabled = adultWordsEnabled;
            this.visualEnabled = visualEnabled;
            this.shortVideoEnabled = shortVideoEnabled;
            this.schedule = schedule;
            this.timeLimits = timeLimits;
            this.revision = 0;
        }

        /**
         * The same immutable rules under a newly committed version. A policy receipt
         * captured from this store can then prove which write it enforced.
         */
        Snapshot withRevision(long revision) {
            if (revision < 0) throw new IllegalArgumentException("Invalid policy revision");
            return new Snapshot(this, revision);
        }

        private Snapshot(Snapshot source, long revision) {
            domains = source.domains;
            words = source.words;
            blockedApps = source.blockedApps;
            scannedApps = source.scannedApps;
            adultWordsEnabled = source.adultWordsEnabled;
            visualEnabled = source.visualEnabled;
            shortVideoEnabled = source.shortVideoEnabled;
            schedule = source.schedule;
            timeLimits = source.timeLimits;
            this.revision = revision;
        }

        public boolean hasWordProtection() { return adultWordsEnabled || !words.configuredRules().isEmpty(); }
        public boolean hasConfiguredRestrictions() {
            return !domains.blockedRules().isEmpty() || hasScopedAppRules();
        }

        public boolean hasConfiguredAppProtection() {
            // The built-in adult layer also covers known adult apps and Telegram's search.
            return adultWordsEnabled || hasScopedAppRules();
        }

        private boolean hasScopedAppRules() {
            return !blockedApps.isEmpty() || shortVideoEnabled
                    || schedule.isConfigured() || timeLimits.configured()
                    || (!scannedApps.isEmpty() && (hasWordProtection() || visualEnabled));
        }

        private static Set<String> packages(Set<String> input) {
            if (input == null) throw new IllegalArgumentException("Invalid packages");
            if (input.size() > MAX_APPS) throw new PolicyChangeError.Invalid(PolicyChangeError.TOO_MANY_APPS, "Too many apps");
            Set<String> result = new LinkedHashSet<>();
            for (String name : input) {
                if (name == null || name.length() > 255 || !name.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+")) {
                    throw new IllegalArgumentException("Invalid package");
                }
                result.add(name);
            }
            return Collections.unmodifiableSet(result);
        }

        private static Set<String> lines(String text) {
            Set<String> result = new LinkedHashSet<>();
            for (String line : text.split("\\R")) if (!line.trim().isEmpty()) result.add(line.trim());
            return result;
        }
    }

    /** The second copy's file name is the main name with this suffix. */
    static final String COPY_SUFFIX = "_copy";
    private static final String TAG = "HisnSettings";
    private final Context context;
    private final SharedPreferences prefs;
    private final SharedPreferences copy;
    private final File copyFile;
    // The last values saved to the main file, and whether the copy still lacks them (retried each minute).
    private Map<String, Object> saved;
    private boolean copyBehind;
    private long copyRetryAt;
    private volatile Snapshot snapshot;
    private Handler guardHandler;
    private Runnable guardRefresh;
    private CommitmentClock commitment;
    private long policyRevision;
    private boolean uninstallLock;
    private boolean installLock;
    private boolean managedLockdown;
    private boolean managedStrict;
    private boolean suspendBlocked;
    // Saved with the rules: the commitment could not be read and runs for the longest possible time,
    // and the main file was replaced by its copy and the owner has not yet confirmed the rules.
    private boolean commitmentUnknown, restored;

    public PolicyStore(Context context) {
        this(context, "hisn_policy");
    }

    /**
     * Only this class writes these two files. A damaged main file is replaced by its intact copy; when
     * neither can be trusted although settings were saved, the commitment is kept as unknown for the
     * longest time one can last instead of reading as a new installation (SettingsIntegrity). Clearing
     * app data in Android settings removes both files and starts again with no rules and no commitment.
     */
    PolicyStore(Context context, String name) {
        Context application = context.getApplicationContext();
        // Instrumentation/package contexts need not expose an Application.
        this.context = application == null ? context : application;
        prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE);
        copy = context.getSharedPreferences(name + COPY_SUFFIX, Context.MODE_PRIVATE);
        // The copy's file in Android's preferences folder exists even when it reads as empty. If this
        // path ever differed, only two files damaged at once would go undetected, as before seals;
        // the check after the first save below logs that.
        copyFile = new File(new File(Compat.dataDir(context), "shared_prefs"), name + COPY_SUFFIX + ".xml");
        try {
            int boot = boot();
            // Reading waits for the load, which also restores the backup of an interrupted write.
            Map<String, ?> main = prefs.getAll(), second = copy.getAll();
            // Intact but invalid settings throw here and are left unchanged (SavedSettings.load).
            SavedSettings.Load load = SavedSettings.load(main, second, copyFile.exists(), boot,
                    SystemClock.elapsedRealtime(), PolicyStore::valid);
            SavedSettings loadedSettings = SavedSettings.rules(load.rules);
            policyRevision = loadedSettings.revision;
            snapshot = snapshot(loadedSettings);
            uninstallLock = loadedSettings.uninstallLock;
            installLock = loadedSettings.installLock;
            managedLockdown = loadedSettings.managedLockdown;
            managedStrict = loadedSettings.managedStrict;
            suspendBlocked = loadedSettings.suspendBlocked;
            commitment = load.clock;
            commitmentUnknown = load.unknown;
            restored = load.restored;
            // Repair, seal or mirror at once, so the next start finds two intact files.
            if (load.rewrite) persist(snapshot, commitment.checkpoint(SystemClock.elapsedRealtime(), boot), commitmentUnknown, restored);
            else checkpoint();
            if (!copyBehind && !copyFile.exists()) android.util.Log.e(TAG, "Settings copy not found where expected");
        } catch (RuntimeException invalid) {
            throw new IllegalStateException("Cannot read protection settings", invalid);
        }
    }

    /** Reload through a fresh store when another component updates settings. */
    public Snapshot snapshot() { return snapshot; }

    synchronized void watchGuardRules(Handler handler, Runnable refresh) {
        if (guardRefresh != null) guardHandler.removeCallbacks(guardRefresh);
        guardHandler = handler;
        guardRefresh = refresh;
    }

    synchronized void unwatchGuardRules(Runnable refresh) {
        if (guardRefresh != refresh) return;
        guardHandler.removeCallbacks(refresh);
        guardHandler = null;
        guardRefresh = null;
    }

    /** The committed policy version; 0 for a legacy record that has not changed yet. */
    public synchronized long policyRevision() { return policyRevision; }

    /** True while a commitment runs whose saved end could not be read; it ends within 90 days at most. */
    public synchronized boolean commitmentUnknown() { return commitmentUnknown && remainingMillis() > 0; }

    /** True after the main settings file was replaced by its copy, until the owner confirms the rules. */
    public synchronized boolean restoredFromCopy() { return restored; }

    public synchronized void confirmRestored() {
        if (restored) persist(snapshot, commitment.checkpoint(SystemClock.elapsedRealtime(), boot()), commitmentUnknown, false);
    }

    public synchronized long remainingMillis() {
        long now = SystemClock.elapsedRealtime();
        int boot = boot();
        retryCopy(now);
        long remaining = commitment.remaining(now, boot);
        // Save progress at most once a minute so a restart loses little counted time.
        if (commitment.remainingAtCheckpoint > 0 && (boot != commitment.bootAtCheckpoint
                || now - commitment.elapsedAtCheckpoint >= 60000)) {
            try { checkpoint(); } catch (RuntimeException unsaved) { /* Keep the last saved progress. */ }
        }
        return remaining;
    }

    /** Saves commitment progress. With no commitment running there is nothing to count or save. */
    public synchronized void checkpoint() {
        retryCopy(SystemClock.elapsedRealtime());
        if (commitment.remainingAtCheckpoint == 0) return;
        persist(snapshot, commitment.checkpoint(SystemClock.elapsedRealtime(), boot()), commitmentUnknown, restored);
    }

    /** Opt-in "keep Hisn installed" switch used by the device-owner guard and the direct screen guard. */
    public synchronized boolean uninstallLock() { return uninstallLock; }

    /**
     * Direct build only: the owner also asked the screen guard to leave a new
     * app's install confirmation. Separate from the keep-installed switch so
     * installing an ordinary app stays possible when only removal is locked.
     */
    public synchronized boolean installLock() { return installLock; }

    /**
     * Opt-in managed lockdown: while it is on and the app is held by a
     * commitment or the keep-installed switch, the device owner also blocks
     * Safe Mode, app uninstall/clear-data/force-stop for every app, the
     * Settings factory reset and VPN configuration changes. Off by default;
     * the UI must disclose how broad it is before turning it on.
     */
    public synchronized boolean managedLockdown() { return managedLockdown; }

    /**
     * Separate strict managed-lockdown opt-in: while it is on and managed
     * lockdown holds, the device owner also blocks unknown-source installs and
     * USB debugging. Off by default; it freezes sideloaded updates and ADB.
     */
    public synchronized boolean managedStrict() { return managedStrict; }

    /**
     * Separate opt-in: while managed lockdown holds, apps the owner already
     * blocked are suspended by Android, so they disappear from the launcher.
     * Their data is kept; unblocking or releasing resumes them.
     */
    public synchronized boolean suspendBlocked() { return suspendBlocked; }

    /**
     * Save both managed-device choices together so a failure cannot leave the
     * uninstall block and the restrictions describing different states.
     *
     * Tightening is always allowed. Loosening either switch waits for any
     * commitment to end; otherwise a person could start a commitment, switch
     * protection off, and uninstall Hisn while the saved rules remained
     * ostensibly locked.
     */
    public synchronized void updateManagedChoice(boolean keepInstalled, boolean lockdown) {
        updateManagedChoice(keepInstalled, installLock, lockdown, managedStrict, suspendBlocked);
    }

    /**
     * Save the direct build's two screen-guard choices and the device-owner
     * lockdown in one write. Tightening is always allowed; loosening any switch
     * waits for a commitment to end, for the same reason as before: otherwise a
     * person could start a commitment, turn the guard off, and remove Hisn
     * while the saved rules still looked locked.
     */
    public synchronized void updateManagedChoice(boolean keepInstalled, boolean installLocked, boolean lockdown) {
        updateManagedChoice(keepInstalled, installLocked, lockdown, managedStrict, suspendBlocked);
    }

    /**
     * Save the screen-guard choices, managed lockdown and the strict opt-in in
     * one write. Loosening any switch waits for a commitment to end.
     */
    public synchronized void updateManagedChoice(boolean keepInstalled, boolean installLocked,
                                                 boolean lockdown, boolean strict) {
        updateManagedChoice(keepInstalled, installLocked, lockdown, strict, suspendBlocked);
    }

    /**
     * Save the screen-guard choices, managed lockdown, strict mode and blocked-app
     * suspension in one write. Loosening any switch waits for a commitment to end.
     */
    public synchronized void updateManagedChoice(boolean keepInstalled, boolean installLocked,
                                                 boolean lockdown, boolean strict, boolean suspend) {
        long remaining = remainingMillis();
        if (!keepInstalled && uninstallLock && !mayLoosen(remaining))
            throw new IllegalStateException("Commitment prevents disabling uninstall protection");
        if (!installLocked && installLock && !mayLoosen(remaining))
            throw new IllegalStateException("Commitment prevents disabling install protection");
        if (!lockdown && managedLockdown && !mayLoosen(remaining))
            throw new IllegalStateException("Commitment prevents disabling managed lockdown");
        if (!strict && managedStrict && !mayLoosen(remaining))
            throw new IllegalStateException("Commitment prevents disabling strict lockdown");
        if (!suspend && suspendBlocked && !mayLoosen(remaining))
            throw new IllegalStateException("Commitment prevents disabling blocked-app suspension");
        boolean previousKeep = uninstallLock, previousInstall = installLock, previousLockdown = managedLockdown;
        boolean previousStrict = managedStrict, previousSuspend = suspendBlocked;
        uninstallLock = keepInstalled;
        installLock = installLocked;
        managedLockdown = lockdown;
        managedStrict = strict;
        suspendBlocked = suspend;
        try {
            persist(snapshot, commitment.checkpoint(SystemClock.elapsedRealtime(), boot()), commitmentUnknown, restored);
        } catch (RuntimeException failed) {
            uninstallLock = previousKeep;
            installLock = previousInstall;
            managedLockdown = previousLockdown;
            managedStrict = previousStrict;
            suspendBlocked = previousSuspend;
            throw failed;
        }
    }

    /** A running commitment or a Mac lock (see {@link MacLockStore}) refuses every loosening. */
    private boolean mayLoosen(long remaining) {
        return UninstallProtection.mayChangeLock(remaining) && !MacLockStore.paired(context);
    }

    /** Turn the persistent uninstall guard on or off, leaving the other choices unchanged. */
    public synchronized void updateUninstallLock(boolean enabled) {
        updateManagedChoice(enabled, installLock, managedLockdown);
    }

    /** Turn the direct build's install guard on or off, leaving the other choices unchanged. */
    public synchronized void updateInstallLock(boolean enabled) {
        updateManagedChoice(uninstallLock, enabled, managedLockdown);
    }

    /** Turn managed lockdown on or off, leaving the screen-guard choices unchanged. */
    public synchronized void updateManagedLockdown(boolean enabled) {
        updateManagedChoice(uninstallLock, installLock, enabled, managedStrict, suspendBlocked);
    }

    /** Turn the strict install/debug block on or off, leaving the other choices unchanged. */
    public synchronized void updateManagedStrict(boolean enabled) {
        updateManagedChoice(uninstallLock, installLock, managedLockdown, enabled, suspendBlocked);
    }

    /** Turn blocked-app suspension on or off, leaving the other choices unchanged. */
    public synchronized void updateSuspendBlocked(boolean enabled) {
        updateManagedChoice(uninstallLock, installLock, managedLockdown, managedStrict, enabled);
    }

    public synchronized void startCommitment(int days) {
        if (days != 1 && days != 7 && days != 30 && days != 90) throw new IllegalArgumentException("Invalid duration");
        if (!snapshot.hasConfiguredRestrictions())
            throw new PolicyChangeError.Refused(PolicyChangeError.NEEDS_RULES, "Choose restrictions before a commitment");
        long duration = days * 86400000L;
        if (duration < remainingMillis())
            throw new PolicyChangeError.Refused(PolicyChangeError.COMMITMENT, "Cannot shorten commitment");
        // A chosen commitment has a known end again.
        persist(snapshot, new CommitmentClock(duration, SystemClock.elapsedRealtime(), boot()), false, restored);
    }

    public synchronized void update(String domains, String words, Set<String> apps, Set<String> scans) {
        update(domains, words, apps, scans, snapshot.adultWordsEnabled);
    }

    public synchronized void update(String domains, String words, Set<String> apps, Set<String> scans, boolean adultWordsEnabled) {
        save(new Snapshot(domains, words, apps, scans, adultWordsEnabled, snapshot.schedule, snapshot.visualEnabled,
                snapshot.shortVideoEnabled, snapshot.timeLimits));
    }

    public synchronized void updateVisual(boolean enabled) {
        save(new Snapshot(domainText(), wordText(), snapshot.blockedApps, snapshot.scannedApps,
                snapshot.adultWordsEnabled, snapshot.schedule, enabled, snapshot.shortVideoEnabled,
                snapshot.timeLimits));
    }

    /** Shorts, Reels and TikTok: turning it on always works; off waits for a commitment to end. */
    public synchronized void updateShortVideo(boolean enabled) {
        save(new Snapshot(domainText(), wordText(), snapshot.blockedApps, snapshot.scannedApps,
                snapshot.adultWordsEnabled, snapshot.schedule, snapshot.visualEnabled, enabled,
                snapshot.timeLimits));
    }

    /** Other rule editors never reset a schedule; only this explicit editor changes it. */
    public synchronized void updateSchedule(DailyAppSchedule schedule) {
        save(new Snapshot(domainText(), wordText(), snapshot.blockedApps, snapshot.scannedApps,
                snapshot.adultWordsEnabled, schedule, snapshot.visualEnabled, snapshot.shortVideoEnabled,
                snapshot.timeLimits));
    }

    /** Daily foreground-time limits. The saved rule is frozen by a protection lock like every other rule. */
    public synchronized void updateTimeLimits(app.hisn.core.AppTimeLimit limits) {
        save(new Snapshot(domainText(), wordText(), snapshot.blockedApps, snapshot.scannedApps,
                snapshot.adultWordsEnabled, snapshot.schedule, snapshot.visualEnabled, snapshot.shortVideoEnabled,
                limits));
    }

    /**
     * Saved rules are frozen for the whole protection-lock period. Unlike the
     * earlier "tighten only" rule, adding a restriction is refused too: the
     * promise is that the rules cannot change at all. A guardian-signed policy
     * has its own tighten-only path ({@link #updateFromGuardian}); extending the
     * lock is allowed because it only lengthens the same promise.
     *
     * <p>A no-op save is still accepted so a screen that re-saves unchanged
     * values does not fail. The UI disables the editors as well, but this
     * backend check is what makes the freeze real for every caller.
     */
    private void save(Snapshot next) {
        Snapshot previous = snapshot;
        long remaining = remainingMillis();
        if (ProtectionLock.locked(remaining) && !sameRules(previous, next)) {
            throw new PolicyChangeError.Refused(PolicyChangeError.COMMITMENT,
                    "The protection lock prevents changing rules");
        }
        persist(next, commitment.checkpoint(SystemClock.elapsedRealtime(), boot()), commitmentUnknown, restored);
    }

    /**
     * Guardian policy path: a signed policy may tighten rules while the lock is
     * running, and it may never loosen them. The caller has already verified the
     * signature, device binding, expiry and counter. This path exists because
     * the person-facing editors are fully frozen during a lock; a guardian is
     * the separate authority the product documents.
     */
    public synchronized void updateFromGuardian(String domains, String words, Set<String> apps,
                                                Set<String> scans) {
        Snapshot previous = snapshot;
        Snapshot next = new Snapshot(domains, words, apps, scans, previous.adultWordsEnabled,
                previous.schedule, previous.visualEnabled, previous.shortVideoEnabled, previous.timeLimits);
        if (!tightensOnly(previous, next)) {
            throw new PolicyChangeError.Refused(PolicyChangeError.COMMITMENT,
                    "A guardian policy may only add restrictions");
        }
        persist(next, commitment.checkpoint(SystemClock.elapsedRealtime(), boot()), commitmentUnknown, restored);
    }

    private static boolean sameRules(Snapshot a, Snapshot b) {
        return a.domains.blockedRules().equals(b.domains.blockedRules()) && sameGuardRules(a, b);
    }

    private static boolean sameGuardRules(Snapshot a, Snapshot b) {
        return a.words.configuredRules().equals(b.words.configuredRules())
                && a.blockedApps.equals(b.blockedApps)
                && a.scannedApps.equals(b.scannedApps)
                && a.adultWordsEnabled == b.adultWordsEnabled
                && a.visualEnabled == b.visualEnabled
                && a.shortVideoEnabled == b.shortVideoEnabled
                && a.timeLimits.equals(b.timeLimits)
                && a.schedule.equals(b.schedule);
    }

    /** Every rule the previous snapshot held must still be held, and no switch may turn off. */
    private static boolean tightensOnly(Snapshot previous, Snapshot next) {
        return next.domains.blockedRules().containsAll(previous.domains.blockedRules())
                && next.words.configuredRules().containsAll(previous.words.configuredRules())
                && next.blockedApps.containsAll(previous.blockedApps)
                && next.scannedApps.containsAll(previous.scannedApps)
                && (!previous.adultWordsEnabled || next.adultWordsEnabled)
                && (!previous.visualEnabled || next.visualEnabled)
                && (!previous.shortVideoEnabled || next.shortVideoEnabled)
                && next.timeLimits.tightens(previous.timeLimits)
                && next.schedule.preserves(previous.schedule, next.blockedApps);
    }

    /** SafeSearch rewrite, on by default. It is a saved rule, so the same lock applies. */
    public synchronized boolean safeSearchEnabled() {
        return context.getSharedPreferences(DnsVpnService.PREFS, Context.MODE_PRIVATE)
                .getBoolean(DnsVpnService.SAFE_SEARCH, DnsVpnService.SAFE_SEARCH_DEFAULT);
    }

    public synchronized void updateSafeSearch(boolean enabled) {
        boolean current = safeSearchEnabled();
        if (ProtectionLock.locked(remainingMillis()) && enabled != current) {
            throw new PolicyChangeError.Refused(PolicyChangeError.COMMITMENT,
                    "The protection lock prevents changing rules");
        }
        if (!context.getSharedPreferences(DnsVpnService.PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(DnsVpnService.SAFE_SEARCH, enabled).commit()) {
            throw saveFailed("Cannot save SafeSearch");
        }
    }

    /**
     * Writes every value and its seal to the main file, then the same to the copy. Only a failed main
     * write refuses the change. A failed copy write is logged and retried each minute; until it
     * succeeds, a damaged main file can only be detected, not restored.
     */
    private void persist(Snapshot rules, CommitmentClock clock, boolean unknown, boolean restoredNotice) {
        // A layer version advances only for an effective saved rule change: identical saves,
        // countdown checkpoints, commitments and restores keep the identity already persisted.
        // Managed/removal choices are read back by their own controller and do not invalidate
        // DNS, text or visual evidence.
        boolean guardChanged = !sameGuardRules(snapshot, rules);
        boolean changed = guardChanged || !snapshot.domains.blockedRules().equals(rules.domains.blockedRules());
        long nextRevision;
        try { nextRevision = PolicyVersion.next(policyRevision, changed); }
        catch (IllegalStateException exhausted) { throw saveFailed("Policy revision exhausted"); }
        Map<String, Object> values = SavedSettings.values(String.join("\n", rules.domains.blockedRules()),
                String.join("\n", rules.words.configuredRules()), rules.blockedApps, rules.scannedApps,
                rules.adultWordsEnabled, rules.visualEnabled, rules.shortVideoEnabled, uninstallLock, installLock,
                managedLockdown, managedStrict, suspendBlocked, rules.timeLimits, rules.schedule, clock, unknown,
                restoredNotice);
        SavedSettings.withRevision(values, nextRevision);
        if (!write(prefs, values)) throw saveFailed("Cannot save settings");
        saved = values;
        policyRevision = nextRevision;
        snapshot = rules.withRevision(nextRevision);
        commitment = clock;
        commitmentUnknown = unknown;
        restored = restoredNotice;
        mirror(SystemClock.elapsedRealtime());
        if (guardChanged && guardRefresh != null) {
            // Coalesce queued saves. The service always reads the latest committed snapshot.
            guardHandler.removeCallbacks(guardRefresh);
            guardHandler.post(guardRefresh);
        }
    }

    private void mirror(long now) {
        boolean behind = !write(copy, saved);
        if (behind && !copyBehind) android.util.Log.w(TAG, "Settings copy not saved; retrying");
        copyBehind = behind;
        copyRetryAt = now + 60000;
    }

    private void retryCopy(long now) {
        if (copyBehind && saved != null && now >= copyRetryAt) mirror(now);
    }

    // clear() first, so the file holds exactly the sealed values.
    private static boolean write(SharedPreferences target, Map<String, Object> values) {
        SharedPreferences.Editor editor = target.edit().clear();
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof String) editor.putString(entry.getKey(), (String) value);
            else if (value instanceof Boolean) editor.putBoolean(entry.getKey(), (Boolean) value);
            else if (value instanceof Integer) editor.putInt(entry.getKey(), (Integer) value);
            else if (value instanceof Long) editor.putLong(entry.getKey(), (Long) value);
            else {
                Set<String> names = new LinkedHashSet<>();
                for (Object name : (Set<?>) value) names.add((String) name);
                editor.putStringSet(entry.getKey(), names);
            }
        }
        return editor.commit();
    }

    private static Snapshot rules(Map<String, ?> values) { return snapshot(SavedSettings.rules(values)); }

    private static Snapshot snapshot(SavedSettings saved) {
        return new Snapshot(saved.domains, saved.words, saved.apps, saved.scans, saved.adultWords,
                saved.schedule, saved.visual, saved.shortVideo, saved.timeLimits).withRevision(saved.revision);
    }

    private static boolean valid(Map<String, ?> values) { rules(values); return true; }

    private static PolicyChangeError.Refused saveFailed(String message) {
        return new PolicyChangeError.Refused(PolicyChangeError.SAVE_FAILED, message);
    }

    public String domainText() { return String.join("\n", snapshot.domains.blockedRules()); }
    public String wordText() { return String.join("\n", snapshot.words.configuredRules()); }

    private int boot() {
        return Compat.bootCount(context);
    }
}
