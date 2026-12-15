package app.hisn.android;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.LinkProperties;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.ParcelFileDescriptor;
import android.os.Parcel;
import android.os.SystemClock;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructPollfd;

import app.hisn.core.DnsCheck;
import app.hisn.core.DnsExchange;
import app.hisn.core.DnsHealth;
import app.hisn.core.DnsNotice;
import app.hisn.core.SetupGuide;
import app.hisn.core.DnsPacketKind;
import app.hisn.core.DnsPolicy;
import app.hisn.core.SafeSearch;
import app.hisn.core.DnsTunnelProbe;
import app.hisn.core.DnsTcpServer;
import app.hisn.core.DomainPolicy;
import app.hisn.core.HostDecision;
import app.hisn.core.HostTermPolicy;
import app.hisn.core.EncryptedDnsProviders;
import app.hisn.core.EncryptedDnsResolvers;
import app.hisn.core.Ipv4DnsPacket;
import app.hisn.core.Ipv6DnsPacket;
import app.hisn.core.UdpDnsPacket;
import app.hisn.core.TcpDnsPacket;
import app.hisn.core.PolicyReceipt;
import app.hisn.core.TlsDnsTransport;
import app.hisn.core.UnderlyingNetwork;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Experimental DNS-only VPN. The tunnel carries DNS queries only; declaring always-on support
 * keeps that filter connected across reboots without routing ordinary traffic, and managed
 * lockdown never enables VPN lockdown. A full-tunnel service would be a separate project.
 */
public final class DnsVpnService extends VpnService {
    /** Read from the active Android VPN (Android 10+); null when unavailable. */
    public static volatile Boolean alwaysOn, lockdown;

    static void refreshAndroidVpnSettings() {
        if (Build.VERSION.SDK_INT < 29) return;
        DnsVpnService current;
        synchronized (CHECK_LOCK) { current = activeService; }
        if (current == null) return;
        Boolean seenAlwaysOn = null;
        Boolean seenLockdown = null;
        try {
            seenAlwaysOn = current.isAlwaysOn();
            seenLockdown = current.isLockdownEnabled();
        } catch (RuntimeException unavailable) {
            // Android may be replacing or revoking this VPN.
        }
        synchronized (CHECK_LOCK) {
            if (activeService != current) return;
            alwaysOn = seenAlwaysOn;
            lockdown = seenLockdown;
        }
    }

    public enum State { OFF, STARTING, RUNNING, DEGRADED, ERROR }
    public enum CheckState { IDLE, CHECKING, PASSED, FAILED, STALE }
    /** A completed check verifies only this DNS tunnel path, not every app's DNS or traffic. */
    public static final class ConnectionCheck {
        public final CheckState state;
        public final boolean localBlockPassed;
        public final long elapsedMillis;
        public final DnsTunnelProbe.Failure failure;
        public final boolean tcpPassed;
        /** When this result was published, or 0 for a check that has not completed. */
        public final long checkedAt;
        /** The completed check's policy/session/network receipt; null when it certified nothing. */
        public final PolicyReceipt receipt;

        private ConnectionCheck(CheckState state, boolean localBlockPassed, long elapsedMillis,
                DnsTunnelProbe.Failure failure) {
            this(state, localBlockPassed, elapsedMillis, failure, false, 0, null);
        }

        private ConnectionCheck(CheckState state, boolean localBlockPassed, long elapsedMillis,
                DnsTunnelProbe.Failure failure, boolean tcpPassed) {
            this(state, localBlockPassed, elapsedMillis, failure, tcpPassed, 0, null);
        }

        private ConnectionCheck(CheckState state, boolean localBlockPassed, long elapsedMillis,
                DnsTunnelProbe.Failure failure, boolean tcpPassed, long checkedAt) {
            this(state, localBlockPassed, elapsedMillis, failure, tcpPassed, checkedAt, null);
        }

        private ConnectionCheck(CheckState state, boolean localBlockPassed, long elapsedMillis,
                DnsTunnelProbe.Failure failure, boolean tcpPassed, long checkedAt,
                PolicyReceipt receipt) {
            this.state = state;
            this.localBlockPassed = localBlockPassed;
            this.elapsedMillis = elapsedMillis;
            this.failure = failure;
            this.tcpPassed = tcpPassed;
            this.checkedAt = checkedAt;
            this.receipt = receipt;
        }
    }
    private static final String CHANNEL = "dns_filter";
    private static final String ALERT_CHANNEL = "dns_alerts";
    private static final int STATUS_ID = 1;
    private static final int ALERT_ID = 2;
    static final String PREFS = "hisn_dns";
    static final String SAFE_SEARCH = "safe_search";
    private static final String RESUME = "resume_after_boot";
    private static final String REVOKED = "revoked_by_android";
    /** Android took the VPN slot from a running filter (another VPN started, or it was disconnected
     *  in Android settings) and the filter has not started again since. While it holds, browsers
     *  with their own VPN are closed (core TunnelBrowsers.blocks): turning Aloha's VPN on is what
     *  pushes the filter out. Loaded from the saved value by {@link #loadRevoked}. */
    public static volatile boolean revoked;

    /** Reads the saved value; the guard calls this when it connects, before any DNS service exists. */
    public static void loadRevoked(Context context) {
        try { revoked = context.getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(REVOKED, false); }
        catch (RuntimeException unavailable) { /* Keeps the value already held. */ }
    }

    private static void setRevoked(Context context, boolean value) {
        revoked = value;
        context.getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(REVOKED, value).apply();
    }
    private static final byte[] SERVER = {10, 111, 0, 2};
    private static final byte[] SERVER6 = {(byte) 0xfd, 0, 0x01, 0x11, 0, 0, 0, 0,
            0, 0, 0, 0, 0, 0, 0, 0x02};
    private static final Object CHECK_LOCK = new Object();
    private static DnsVpnService activeService;
    public static volatile ConnectionCheck connectionCheck = idleCheck();
    public static volatile State state = State.OFF;
    /** Increments when a new tunnel session starts; a receipt from an earlier one is stale. */
    public static volatile int serviceSession;
    public static volatile int domains;
    public static final AtomicLong blocked = new AtomicLong();
    public static final AtomicLong forwarded = new AtomicLong();
    public static final AtomicLong rewritten = new AtomicLong();
    public static final AtomicLong errors = new AtomicLong();
    public static final AtomicLong unsupportedPackets = new AtomicLong();
    public static final AtomicLong malformedPackets = new AtomicLong();
    public static final AtomicLong unsupportedTcpPackets = new AtomicLong();
    public static final AtomicLong networkChanges = new AtomicLong();
    public static final AtomicLong cancelledNetworkRequests = new AtomicLong();
    public static final AtomicLong tcpQueries = new AtomicLong();
    public static final AtomicLong tcpReplies = new AtomicLong();
    public static final AtomicLong udpTruncated = new AtomicLong();
    /** Unrelated packets (other protocols or ports): counted, never treated as DNS failures. */
    public static final AtomicLong ignoredPackets = new AtomicLong();
    public static final AtomicLong blockedResolvers = new AtomicLong();
    public static final AtomicLong refusedTlsConnections = new AtomicLong();
    public static final AtomicLong recoveries = new AtomicLong();
    /** Strict Private DNS (a provider hostname) on the underlying network lets system DNS bypass this tunnel. */
    public static volatile boolean privateDnsStrict;
    public static volatile boolean networkMonitoring;
    // Diagnostic category only: never retain a question, answer, hostname or exception message.
    public static volatile String lastDnsFailure = "NONE";
    private volatile Session session;

    private static ConnectionCheck idleCheck() {
        return new ConnectionCheck(CheckState.IDLE, false, 0, DnsTunnelProbe.Failure.NONE);
    }

    /** True only while the owner left DNS filtering on; an Android revocation clears it. */
    /** True when the person left DNS filtering on and Android still holds the VPN approval. */
    public static boolean resumeRequested(Context context) {
        return context.getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(RESUME, false);
    }

    static void setResumeRequested(Context context, boolean resume) {
        context.getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(RESUME, resume).apply();
    }

    /** On unless a saved choice says otherwise. No screen saved one before 2026-11-28, so the
     *  filter ran without SafeSearch and Google or Bing image results showed adult pictures. */
    static final boolean SAFE_SEARCH_DEFAULT = true;

    /** SafeSearch CNAME rewriting, read per query.
     *  Writes go through {@link PolicyStore#updateSafeSearch} so the protection
     *  lock covers this rule like every other one. */
    static boolean safeSearchEnabled(Context context) {
        return context.getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(SAFE_SEARCH, SAFE_SEARCH_DEFAULT);
    }

    /** A visible notice that filtering is off, so a vanished VPN key icon is not the only signal. */
    static void notifyStopped(Context context, int body) {
        NotificationManager notifications = context.getSystemService(NotificationManager.class);
        Compat.createChannel(context, ALERT_CHANNEL, R.string.dns_alert_channel,
                NotificationManager.IMPORTANCE_DEFAULT);
        PendingIntent open = PendingIntent.getActivity(context, 0, new Intent(context, ShellActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        notifications.notify(ALERT_ID, Compat.builder(context, ALERT_CHANNEL,
                NotificationManager.IMPORTANCE_DEFAULT)
                .setSmallIcon(R.drawable.ic_shield).setColor(context.getColor(R.color.accent))
                .setContentTitle(context.getString(R.string.dns_stopped_title))
                .setContentText(context.getString(body))
                .setStyle(new Notification.BigTextStyle().bigText(context.getString(body)))
                .setContentIntent(open).setAutoCancel(true)
                .setCategory(Notification.CATEGORY_ERROR).build());
    }

    /** Debug fixture only: simulate a callback without changing Android network settings. */
    static boolean simulateNetworkChange() {
        if (!BuildConfig.DEBUG) return false;
        synchronized (CHECK_LOCK) {
            Session current = activeService == null ? null : activeService.session;
            if (current == null || current.closed || current.transport == null) return false;
            current.networkChanged();
            return true;
        }
    }

    /** Debug fixture only: make the live reader fail as a dropped tunnel would. */
    static boolean simulateReaderFailure() {
        if (!BuildConfig.DEBUG) return false;
        synchronized (CHECK_LOCK) {
            Session current = activeService == null ? null : activeService.session;
            if (current == null || current.closed || current.transport == null) return false;
            current.injectedFailure = true;
            return true;
        }
    }

    static boolean simulateOldNetworkFailure() {
        if (!BuildConfig.DEBUG) return false;
        synchronized (CHECK_LOCK) {
            Session current = activeService == null ? null : activeService.session;
            return current != null && current.networkEpoch > 0
                    && current.recordRequestFailure("IO", current.networkEpoch - 1);
        }
    }

    /** Debug fixture only. Fills the resolver queue with bounded no-network work. */
    static AutoCloseable holdResolverWorkersForTest() {
        if (!BuildConfig.DEBUG) throw new IllegalStateException("Debug fixture unavailable");
        synchronized (CHECK_LOCK) {
            Session current = activeService == null ? null : activeService.session;
            if (current == null || current.closed || state != State.RUNNING) {
                throw new IllegalStateException("Start the test VPN first");
            }
            ThreadPoolExecutor workers = current.workers;
            java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
            Runnable parked = () -> {
                try {
                    release.await(15, TimeUnit.SECONDS);
                } catch (InterruptedException cancelled) {
                    Thread.currentThread().interrupt();
                }
            };
            AutoCloseable cleanup = () -> {
                while (workers.remove(parked)) { /* Remove all queued copies. */ }
                release.countDown();
            };
            int slots = workers.getMaximumPoolSize() + workers.getQueue().remainingCapacity();
            for (int i = 0; i < slots; i++) {
                try {
                    workers.execute(parked);
                } catch (RejectedExecutionException full) {
                    break;
                }
            }
            if (workers.getQueue().remainingCapacity() != 0) {
                release.countDown();
                throw new IllegalStateException("Could not fill the test queue");
            }
            return cleanup;
        }
    }

    /** Shell-only debug fixture arms an additive, fixed-host lease, never a saved rule. */
    static boolean setBrowserCanary(boolean enabled) {
        if (!BuildConfig.DEBUG) return false;
        synchronized (CHECK_LOCK) {
            Session current = activeService == null ? null : activeService.session;
            if (current == null || current.closed || current.transport == null) return false;
            if (enabled) current.browserTest.arm(); else current.browserTest.clear();
            return true;
        }
    }

    static String browserCanaryStatus() {
        if (!BuildConfig.DEBUG) return "BROWSER_CANARY_UNAVAILABLE";
        synchronized (CHECK_LOCK) {
            Session current = activeService == null ? null : activeService.session;
            return current == null || current.closed ? "BROWSER_CANARY_NO_SESSION" : current.browserTest.status();
        }
    }

    /** Call only after the owner confirms the public example.com test in the UI.
     * No automatic, periodic, protected-socket or fallback check is performed. */
    public static boolean requestConnectionCheck() {
        synchronized (CHECK_LOCK) {
            DnsVpnService service = activeService;
            Session current = service == null ? null : service.session;
            if (current == null || current.closed || (state != State.RUNNING && state != State.DEGRADED)
                    || connectionCheck.state == CheckState.CHECKING) return false;
            try {
                DnsTunnelProbe probe = new DnsTunnelProbe(
                        new InetSocketAddress(InetAddress.getByAddress(SERVER), 53), 3500, DnsTunnelProbe.Protocol.BOTH);
                long selfCheckBefore = current.selfCheckSeen.get();
                long tcpCheckBefore = current.selfCheckTcpSeen.get();
                long networkBefore = current.networkEpoch;
                long failuresBefore = current.failureEpoch;
                long policyBefore = PolicyEvidence.dns(PolicyStore.get(service), HostListStore.generation(service));
                int sessionBefore = serviceSession;
                current.checkProbe = probe;
                connectionCheck = new ConnectionCheck(CheckState.CHECKING, false, 0, DnsTunnelProbe.Failure.NONE);
                current.checkWorker.execute(() -> {
                    DnsTunnelProbe.Result result;
                    try {
                        result = probe.run();
                    } catch (RuntimeException unavailable) {
                        probe.close();
                        synchronized (CHECK_LOCK) {
                            if (activeService == service && service.session == current && !current.closed
                                    && current.checkProbe == probe) {
                                current.checkProbe = null;
                                connectionCheck = new ConnectionCheck(CheckState.FAILED, false, 0,
                                        DnsTunnelProbe.Failure.BLOCK_CHECK);
                            }
                        }
                        return;
                    }
                    synchronized (CHECK_LOCK) {
                        // An old session/check may not publish after stop, revoke or restart.
                        if (activeService == service && service.session == current && !current.closed
                                && current.checkProbe == probe) {
                            current.checkProbe = null;
                            boolean tcpObserved = current.selfCheckTcpSeen.get() > tcpCheckBefore;
                            boolean observedHere = current.selfCheckSeen.get() > selfCheckBefore && tcpObserved;
                            boolean unchanged = current.networkEpoch == networkBefore && current.failureEpoch == failuresBefore;
                            // A policy or service-session change while the probe ran means this
                            // result belongs to an older policy; it must not certify the new one.
                            boolean policyCurrent;
                            try {
                                policyCurrent = PolicyEvidence.dns(PolicyStore.get(service), HostListStore.generation(service)) == policyBefore;
                            } catch (RuntimeException unreadable) {
                                policyCurrent = false;
                            }
                            DnsCheck.Outcome outcome = DnsCheck.outcome(result.passed, observedHere,
                                    unchanged, policyCurrent, serviceSession == sessionBefore);
                            CheckState checked = outcome == DnsCheck.Outcome.PASSED ? CheckState.PASSED
                                    : outcome == DnsCheck.Outcome.STALE ? CheckState.STALE
                                    : CheckState.FAILED;
                            long completedAt = SystemClock.elapsedRealtime();
                            PolicyReceipt receipt = checked == CheckState.PASSED
                                    ? new PolicyReceipt(policyBefore, sessionBefore, networkBefore,
                                            PolicyReceipt.Kind.ROUTE_CHECK, PolicyReceipt.Result.PASSED,
                                            completedAt)
                                    : null;
                            connectionCheck = new ConnectionCheck(checked,
                                    result.localBlockPassed && observedHere, result.elapsedMillis,
                                    result.failure != DnsTunnelProbe.Failure.NONE ? result.failure
                                            : observedHere ? result.failure : DnsTunnelProbe.Failure.BLOCK_CHECK,
                                    result.tcpPassed && tcpObserved,
                                    checked == CheckState.PASSED ? completedAt : 0, receipt);
                        }
                    }
                });
                return true;
            } catch (IOException | RuntimeException unavailable) {
                DnsTunnelProbe pending = current.checkProbe;
                if (pending != null) pending.close();
                current.checkProbe = null;
                connectionCheck = new ConnectionCheck(CheckState.FAILED, false, 0, DnsTunnelProbe.Failure.BLOCK_CHECK);
                return false;
            }
        }
    }

    /** The app's own switch: the system keeps a bound VPN service alive, so stopService() alone
     *  does not end the tunnel. This action clears the saved intent and closes the session. */
    public static final String ACTION_STOP = "app.hisn.android.action.STOP_DNS";

    static final String ACTION_RESUME = "app.hisn.android.action.RESUME_DNS";

    // Called on the main thread, including from the notification, so a saved resume
    // and the live tunnel are cleared together.
    static void stopFiltering(Context context) {
        setResumeRequested(context, false);
        setRevoked(context, false);
        DnsVpnService current = activeService;
        if (current != null) current.closeSession();
        state = State.OFF;
        context.stopService(new Intent(context, DnsVpnService.class));
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopFiltering(this);
            return START_NOT_STICKY;
        }
        if (session != null) return START_STICKY;
        if (intent == null || ACTION_RESUME.equals(intent.getAction())) {
            // A queued background start must never turn a filter back on after Stop.
            boolean allowed;
            try { allowed = resumeRequested(this) && VpnService.prepare(this) == null; }
            catch (RuntimeException unavailable) { allowed = false; }
            if (!allowed) { stopSelf(); return START_NOT_STICKY; }
        }
        serviceSession++;
        try {
            // Same channel id as before, so existing installs get the corrected name.
            Compat.createChannel(this, CHANNEL, R.string.dns_channel,
                    NotificationManager.IMPORTANCE_LOW);
            startForeground(STATUS_ID, statusNotification(DnsNotice.STARTING));
            setResumeRequested(this, true);
            // Hisn holds the VPN slot again, so no other VPN does.
            setRevoked(this, false);
            // The owner has now left DNS on; keep the background loss check scheduled.
            try { LayerWatchdog.syncSchedule(this); }
            catch (RuntimeException ignored) { /* The next app open retries. */ }
            getSystemService(NotificationManager.class).cancel(ALERT_ID);
            domains = 0; blocked.set(0); forwarded.set(0); rewritten.set(0); errors.set(0); lastDnsFailure = "NONE";
            unsupportedPackets.set(0); malformedPackets.set(0); unsupportedTcpPackets.set(0);
            ignoredPackets.set(0); blockedResolvers.set(0); refusedTlsConnections.set(0); recoveries.set(0);
            networkChanges.set(0); networkMonitoring = false; privateDnsStrict = false;
            cancelledNetworkRequests.set(0);
            tcpQueries.set(0); tcpReplies.set(0); udpTruncated.set(0);
            Session next = new Session();
            synchronized (CHECK_LOCK) {
                state = State.STARTING;
                connectionCheck = idleCheck();
                session = next;
                activeService = this;
            }
            ProtectionNotificationReceiver.syncGuardStatus(this);
            new Thread(next::run, "hisn-dns-reader").start();
            // A device owner can keep this DNS-only tunnel always on while managed
            // lockdown holds. A non-owner is a no-op; the VPN must already be prepared.
            try { UninstallProtectionController.sync(this); }
            catch (RuntimeException ignored) { /* The status screen reports any gap. */ }
        } catch (RuntimeException unavailable) {
            state = State.ERROR;
            alert(R.string.dns_failed_body);
            stopSelf();
            return START_NOT_STICKY;
        }
        // Sticky: if Android kills the process for memory, it restarts the filter (see above).
        return START_STICKY;
    }

    private static final long[] RETRY_DELAYS = {2000, 8000, 30000};
    private static final long RETRY_WINDOW = 10 * 60 * 1000;
    private int retries;
    private long firstRetryAt;
    /** Set in onDestroy: a retry posted before the service ended must not start a new one. */
    private volatile boolean destroyed;

    /**
     * A failed reader gets up to three rebuilds in ten minutes before the service gives up and
     * alerts. Returns false when the budget is spent. Call with CHECK_LOCK held.
     */
    private boolean scheduleRetry() {
        long now = android.os.SystemClock.elapsedRealtime();
        if (retries == 0 || now - firstRetryAt > RETRY_WINDOW) { retries = 0; firstRetryAt = now; }
        if (retries >= RETRY_DELAYS.length) return false;
        long delay = RETRY_DELAYS[retries++];
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            synchronized (CHECK_LOCK) {
                // The failed session has already closed itself, which cleared activeService, so
                // that cannot be the test (it made every retry return and left DNS unfiltered).
                // Stopped, revoked, destroyed or already restarted while waiting: nothing to rebuild.
                if (destroyed || session != null || !resumeRequested(this)) return;
            }
            closeSession();
            try {
                if (VpnService.prepare(this) != null) throw new IllegalStateException("VPN approval is gone");
                startService(new Intent(this, DnsVpnService.class).setAction(ACTION_RESUME));
            } catch (RuntimeException unavailable) {
                state = State.ERROR;
                alert(R.string.dns_failed_body);
                stopSelf();
            }
        }, delay);
        return true;
    }

    /** Another VPN took over or the owner disconnected Hisn in Android settings. */
    @Override public void onRevoke() {
        setResumeRequested(this, false);
        setRevoked(this, true);
        // Close first so a reader failing on the reset tunnel cannot replace this OFF state or notice.
        closeSession();
        state = State.OFF;
        alert(R.string.dns_stopped_body);
        try { UninstallProtectionController.sync(this); }
        catch (RuntimeException ignored) { /* The next app open retries. */ }
        stopSelf();
    }

    /** The ongoing notification states the session as it is, never more than the dashboard does. */
    private Notification statusNotification(DnsNotice notice) {
        int text;
        switch (notice) {
            case FILTERING: text = R.string.dns_running; break;
            case DEGRADED: text = R.string.dns_degraded; break;
            case PRIVATE_DNS_BYPASS: text = R.string.dns_notification_private_dns; break;
            default: text = R.string.dns_starting;
        }
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, ShellActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder builder = Compat.builder(this, CHANNEL, NotificationManager.IMPORTANCE_LOW)
                .setSmallIcon(R.drawable.ic_shield).setColor(getColor(R.color.accent))
                .setContentTitle(getString(R.string.dns_notification_title))
                .setContentText(getString(text))
                .setStyle(new Notification.BigTextStyle().bigText(getString(text) + "\n" + getString(R.string.dns_notification_body)))
                .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
                .setShowWhen(false).setCategory(Notification.CATEGORY_SERVICE);
        return ProtectionNotificationReceiver.addControls(this, builder)
                .addAction(new Notification.Action.Builder(
                        android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_breath),
                        getString(R.string.today_tool_breathe),
                        PendingIntent.getActivity(this, 1, PauseEntry.intent(this)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build())
                .build();
    }

    private void alert(int body) {
        try { notifyStopped(this, body); }
        catch (RuntimeException unavailable) { /* The dashboard still shows the state. */ }
    }

    @Override public void onDestroy() {
        destroyed = true;
        closeSession();
        if (state != State.ERROR) state = State.OFF;
        Compat.stopForeground(this);
        ProtectionNotificationReceiver.syncGuardStatus(this);
        // DNS may have been stopped or revoked; cancel the check when nothing else is armed.
        try { LayerWatchdog.syncSchedule(this); }
        catch (RuntimeException ignored) { /* A stale periodic check is harmless. */ }
        super.onDestroy();
    }

    private void closeSession() {
        Session current;
        synchronized (CHECK_LOCK) {
            current = session;
            session = null;
            if (activeService == this) {
                activeService = null;
                connectionCheck = idleCheck();
                networkMonitoring = false;
                privateDnsStrict = false;
            }
        }
        if (current != null) current.close();
    }

    private final class Session {
        private final AtomicLong selfCheckSeen = new AtomicLong();
        private final AtomicLong selfCheckTcpSeen = new AtomicLong();
        private final DnsTcpServer tcp = new DnsTcpServer();
        private final BrowserTestHooks browserTest = new BrowserTestHooks();
        // Accessed under CHECK_LOCK.
        private final DnsHealth health = new DnsHealth();
        // Android's strict Private DNS hostname. Android may resolve it through this tunnel, and
        // strict mode fails closed, so it is never answered NXDOMAIN.
        private volatile String privateDnsName;
        private volatile boolean closed;
        // Debug fixture only (simulateReaderFailure).
        private volatile boolean injectedFailure;
        // Reader thread only: what the ongoing notification currently says.
        private DnsNotice postedNotice = DnsNotice.STARTING;
        private volatile ParcelFileDescriptor tunnel;
        private volatile TlsDnsTransport transport;
        private DnsTunnelProbe checkProbe;
        // Accessed under CHECK_LOCK. Old requests must not change current-network health.
        private long networkEpoch;
        private long failureEpoch;
        private final Object monitorLock = new Object();
        // Under monitorLock. The network protected resolver sockets use: Android names it on 12+.
        private final UnderlyingNetwork<Network> underlying = new UnderlyingNetwork<>(Build.VERSION.SDK_INT >= 31);
        private final Map<Network, String> privateDnsNames = new HashMap<>();
        // Under monitorLock. Once callbacks report link properties, the pre-tunnel reading is dropped.
        private boolean privateDnsTracked;
        private ConnectivityManager connectivity;
        private ConnectivityManager.NetworkCallback callback;
        private HandlerThread monitorThread;
        // Never wait for a response on a packet-processing worker: this query enters the TUN itself.
        private final ThreadPoolExecutor checkWorker = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(1), job -> new Thread(job, "hisn-dns-self-check"));
        // Saving commitment progress writes two files with fsync; never on the packet loop. One pending save at most.
        private final ThreadPoolExecutor saver = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(1), job -> new Thread(job, "hisn-settings-save"), new ThreadPoolExecutor.DiscardPolicy());
        private final Object outputLock = new Object();
        private final ThreadPoolExecutor workers = new ThreadPoolExecutor(4, 4, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(64), new ThreadPoolExecutor.AbortPolicy());
        // The composed rule set changes only when the saved rules, the active list
        // generation or its terms change; the compiled object itself is immutable.
        private volatile ComposedPolicy composed;

        /** Reuses the compiled rule set while its three inputs are the same objects. */
        private HostDecision.Policy composedPolicy(HostListStore.Active active,
                PolicyStore.Snapshot rules, HostTermPolicy terms) {
            ComposedPolicy held = composed;
            if (held != null && held.active == active && held.rules == rules && held.terms == terms) {
                return held.policy;
            }
            HostDecision.Policy next = new HostDecision.Policy(rules.domains, active.policy,
                    active.available(), active.generation, terms);
            composed = new ComposedPolicy(active, rules, terms, next);
            return next;
        }

        private static final class ComposedPolicy {
            final HostListStore.Active active;
            final PolicyStore.Snapshot rules;
            final HostTermPolicy terms;
            final HostDecision.Policy policy;
            ComposedPolicy(HostListStore.Active active, PolicyStore.Snapshot rules,
                    HostTermPolicy terms, HostDecision.Policy policy) {
                this.active = active;
                this.rules = rules;
                this.terms = terms;
                this.policy = policy;
            }
        }

        void run() {
            try {
                HostListStore.Active list = HostListStore.active(DnsVpnService.this);
                if (!list.available()) throw new IOException("Domain list unavailable");
                if (closed) return;
                domains = list.policy.blockedRules().size();
                // The hostname layer comes from the active generation's signed
                // terms when it has them, otherwise the APK-pinned asset. It is
                // read synchronously before the tunnel exists; a failure leaves
                // the domain list enforcing and the keyword layer off, never an
                // unverified vocabulary.
                HostTermPolicy hostTerms = list.hostTerms;
                if (hostTerms == null) {
                    try {
                        hostTerms = AdultPolicyAssets.loadHostPolicy(DnsVpnService.this);
                    } catch (Exception unavailable) {
                        hostTerms = null;
                    }
                }
                final HostTermPolicy fallbackHostTerms = hostTerms;
                readPrivateDns();
                Builder builder = new Builder().setSession(getString(R.string.dns_notification_title))
                        .setMtu(1500).addAddress("10.111.0.1", 32).addAddress("fd00:111::1", 128)
                        .addDnsServer("10.111.0.2").addRoute("10.111.0.2", 32)
                        .addDnsServer("fd00:111::2").addRoute("fd00:111::2", 128)
                        .allowFamily(OsConstants.AF_INET6);
                // Apps that hard-code a public encrypted-DNS resolver never ask Hisn's
                // server. Route those fixed addresses here and drop them in the reader.
                for (String address : EncryptedDnsResolvers.ipv4()) builder.addRoute(address, 32);
                for (String address : EncryptedDnsResolvers.ipv6()) builder.addRoute(address, 128);
                // Apps targeting API 29+ get a metered VPN by default, which makes Wi-Fi look metered to
                // every app. false inherits the underlying network's metered state instead.
                if (Build.VERSION.SDK_INT >= 29) builder.setMetered(false);
                ParcelFileDescriptor established = builder.establish();
                if (established == null) throw new IOException("VPN permission unavailable");
                tunnel = established;
                if (closed) { established.close(); return; }
                // The tunnel exists now, so a device owner's always-on request can be
                // applied without racing the VPN preparation. Non-owners are a no-op.
                try { UninstallProtectionController.sync(DnsVpnService.this); }
                catch (RuntimeException ignored) { /* The status screen reports any gap. */ }
                refreshAndroidVpnSettings();
                PolicyStore settings = PolicyStore.get(DnsVpnService.this);
                DnsPolicy.Rules savedRules = hostname -> {
                    // One composed order, shared with the read-only site check:
                    // personal block, adult TLD, hostname term, then published list.
                    HostListStore.Active active = HostListStore.peek();
                    if (active == null) active = HostListStore.active(DnsVpnService.this);
                    // A running tunnel re-reads the active generation for every
                    // decision, so a newly adopted terms file reaches DNS without
                    // a service restart. The captured value is only the fallback
                    // when the active generation has no usable terms.
                    HostTermPolicy terms = active.hostTerms != null ? active.hostTerms : fallbackHostTerms;
                    HostDecision.Policy current = composedPolicy(active, settings.snapshot(), terms);
                    return current.enforce(hostname);
                };
                // Adult blocking runs with or without Unlimited (owner, 15 Dec 2026): no paywall check here.
                DnsPolicy.Rules rules = hostname -> EncryptedDnsProviders.blocks(hostname, privateDnsName)
                        ? DomainPolicy.Decision.BLOCK : browserTest.evaluate(hostname, savedRules);
                android.content.SharedPreferences dnsChoices = getSharedPreferences(PREFS, MODE_PRIVATE);
                DnsPolicy.Rewriter rewrite = hostname -> dnsChoices.getBoolean(SAFE_SEARCH, SAFE_SEARCH_DEFAULT)
                        ? SafeSearch.target(hostname) : null;
                DnsPolicy policy = new DnsPolicy(hostname -> {
                    // This reserved test name must always be handled locally, regardless of user rules.
                    if (DnsTunnelProbe.BLOCKED_HOST.equalsIgnoreCase(hostname)) {
                        selfCheckSeen.incrementAndGet();
                        return DomainPolicy.Decision.BLOCK;
                    }
                    return rules.evaluate(hostname);
                }, rewrite);
                DnsPolicy tcpPolicy = new DnsPolicy(hostname -> {
                    if (DnsTunnelProbe.BLOCKED_HOST.equalsIgnoreCase(hostname)) {
                        selfCheckTcpSeen.incrementAndGet(); return DomainPolicy.Decision.BLOCK;
                    }
                    return rules.evaluate(hostname);
                }, rewrite);
                // Cloudflare for Families at 1.1.1.3, or 1.0.0.3 with the same TLS identity when 1.1.1.3
                // cannot be reached or times out. Never plaintext, never an unfiltered resolver.
                // Android 6 needs the bundled SSL.com anchor for the resolver's chain; newer
                // releases already trust it, and a missing anchor falls back to the platform store.
                javax.net.ssl.SSLSocketFactory resolverTls = ResolverTls.factory(DnsVpnService.this);
                transport = resolverTls == null
                        ? TlsDnsTransport.cloudflareFamily(2000, DnsVpnService.this::protect)
                        : TlsDnsTransport.cloudflareFamily(2000, DnsVpnService.this::protect, resolverTls);
                DnsExchange exchange = new DnsExchange(policy, transport);
                DnsExchange tcpExchange = new DnsExchange(tcpPolicy, transport);
                try (InputStream input = new ParcelFileDescriptor.AutoCloseInputStream(ParcelFileDescriptor.dup(established.getFileDescriptor()));
                     OutputStream output = new ParcelFileDescriptor.AutoCloseOutputStream(ParcelFileDescriptor.dup(established.getFileDescriptor()))) {
                    synchronized (CHECK_LOCK) {
                        if (closed || session != this) return;
                        state = State.RUNNING;
                    }
                    startMonitoring();
                    StructPollfd poll = new StructPollfd();
                    poll.fd = established.getFileDescriptor();
                    poll.events = (short) OsConstants.POLLIN;
                    StructPollfd[] descriptors = { poll };
                    byte[] buffer = new byte[1501];
                    long checkpointAt = android.os.SystemClock.elapsedRealtime();
                    while (!closed) {
                        if (injectedFailure) throw new IOException("Injected reader failure");
                        refreshNotice();
                        if (!tcp.idle()) emitTcp(tcp.poll(android.os.SystemClock.elapsedRealtime()), tcpExchange, output);
                        if (android.os.SystemClock.elapsedRealtime() - checkpointAt >= 60000) {
                            checkpointAt = android.os.SystemClock.elapsedRealtime();
                            // Retried next minute; failing to save commitment progress must not stop DNS filtering.
                            saver.execute(() -> {
                                try { settings.checkpoint(); } catch (RuntimeException unsaved) { /* Retry next minute. */ }
                            });
                        }
                        // TCP flows need quarter-second timers; with none open only the notice and the
                        // minute checkpoint depend on this wake-up, and a packet still wakes it at once.
                        if (Os.poll(descriptors, tcp.idle() ? 2000 : 250) == 0) continue;
                        if ((poll.revents & (OsConstants.POLLERR | OsConstants.POLLHUP | OsConstants.POLLNVAL)) != 0) {
                            throw new IOException("Tunnel disconnected");
                        }
                        if ((poll.revents & OsConstants.POLLIN) == 0) continue;
                        int size = input.read(buffer);
                        if (size <= 0) continue;
                        // Adapters retain only the endpoint and payload they need; the next read
                        // reuses the buffer, including when a resolver reply is still in flight.
                        UdpDnsPacket packet = (buffer[0] & 0xf0) == 0x60
                                ? Ipv6DnsPacket.parse(buffer, size, SERVER6)
                                : Ipv4DnsPacket.parse(buffer, size, SERVER);
                        if (packet != null) {
                            receiveUdp(packet, exchange, output);
                            continue;
                        }
                        TcpDnsPacket tcpPacket = TcpDnsPacket.parse(buffer, size, SERVER, SERVER6, 53);
                        if (tcpPacket != null) {
                            emitTcp(tcp.receive(tcpPacket, android.os.SystemClock.elapsedRealtime()), tcpExchange, output);
                            continue;
                        }
                        if (EncryptedDnsResolvers.blocks(buffer, size)) {
                            blockedResolvers.incrementAndGet();
                            ignoredPackets.incrementAndGet();
                            continue;
                        }
                        TcpDnsPacket tlsPacket = TcpDnsPacket.parse(buffer, size, SERVER, SERVER6, 853);
                        if (tlsPacket != null) refuseTls(tlsPacket, output);
                        else recordUnsupported(DnsPacketKind.classify(buffer, size, SERVER, SERVER6));
                    }
                }
            } catch (Exception failure) {
                synchronized (CHECK_LOCK) {
                    if (!closed && session == this) {
                        errors.incrementAndGet();
                        if (scheduleRetry()) {
                            // The tunnel is rebuilt shortly; the dashboard and the ongoing
                            // notification show the gap until then, never "filtering".
                            state = State.DEGRADED;
                            if (postedNotice != DnsNotice.DEGRADED) {
                                postedNotice = DnsNotice.DEGRADED;
                                try { getSystemService(NotificationManager.class).notify(STATUS_ID, statusNotification(DnsNotice.DEGRADED)); }
                                catch (RuntimeException unavailable) { /* The dashboard still shows the state. */ }
                            }
                        } else {
                            state = State.ERROR; stopSelf();
                            // Posted under the lock so a concurrent revocation's notice always lands last.
                            alert(R.string.dns_failed_body);
                        }
                    }
                }
            } finally {
                close();
            }
        }

        private void emitTcp(DnsTcpServer.Result result, DnsExchange exchange, OutputStream output) throws IOException {
            synchronized (outputLock) {
                if (closed) return;
                for (byte[] packet : result.packets) output.write(packet);
            }
            for (DnsTcpServer.Request request : result.requests) {
                synchronized (CHECK_LOCK) {
                    if (closed || session != this || !tcp.isPending(request)) continue;
                    tcpQueries.incrementAndGet();
                }
                DnsExchange.PreparedQuery prepared;
                try {
                    prepared = exchange.prepare(request.dns);
                } catch (IOException | RuntimeException unsupported) {
                    recordRequestFailure(failureCategory(unsupported));
                    finishTcp(request, null, exchange, output);
                    continue;
                }
                DnsExchange.Resolution local = prepared.localAnswer();
                if (local != null) {
                    sendTcpAnswer(request, local, exchange, output, -1);
                    continue;
                }
                long queuedAt = android.os.SystemClock.elapsedRealtime();
                try {
                    workers.execute(() -> {
                        if (closed || !tcp.isPending(request)) return;
                        if (android.os.SystemClock.elapsedRealtime() - queuedAt > 4000) {
                            recordRequestFailure("QUEUE_EXPIRED");
                            finishTcp(request, prepared.failureAnswer(), exchange, output);
                        } else handleTcp(request, prepared, exchange, output);
                    });
                } catch (RejectedExecutionException full) {
                    recordRequestFailure("QUEUE_FULL");
                    emitTcp(tcp.fail(request, android.os.SystemClock.elapsedRealtime()), exchange, output);
                }
            }
        }

        /** Android's automatic Private DNS probes port 853 on the advertised server; an immediate
         * reset lets it fall back to filtered port 53 instead of waiting for a connect timeout. */
        private void refuseTls(TcpDnsPacket packet, OutputStream output) throws IOException {
            byte[] reset = DnsTcpServer.refuse(packet);
            if (reset != null) {
                synchronized (outputLock) {
                    if (closed) return;
                    output.write(reset);
                }
            }
            synchronized (CHECK_LOCK) {
                if (closed || session != this) return;
                if ((packet.flags & (TcpDnsPacket.SYN | TcpDnsPacket.ACK)) == TcpDnsPacket.SYN)
                    refusedTlsConnections.incrementAndGet();
                else ignoredPackets.incrementAndGet();
            }
        }

        /** Re-posts the ongoing notification only when what it says changes. Posted under CHECK_LOCK
         * while this session is current, so it can never land after stopForeground removed it. */
        private void refreshNotice() {
            synchronized (CHECK_LOCK) {
                if (closed || session != this) return;
                DnsNotice next = DnsNotice.of(SetupGuide.Network.valueOf(state.name()), privateDnsStrict);
                if (next == postedNotice || next == DnsNotice.STOPPED) return;
                postedNotice = next;
                try { getSystemService(NotificationManager.class).notify(STATUS_ID, statusNotification(next)); }
                catch (RuntimeException unavailable) { /* The dashboard still shows the state. */ }
            }
        }

        private void recordUnsupported(DnsPacketKind kind) {
            synchronized (CHECK_LOCK) {
                if (closed || session != this) return;
                if (kind.benign()) { ignoredPackets.incrementAndGet(); return; }
                if (kind == DnsPacketKind.MALFORMED) malformedPackets.incrementAndGet();
                else {
                    unsupportedPackets.incrementAndGet();
                    if (kind == DnsPacketKind.TCP_DNS_UNSUPPORTED) unsupportedTcpPackets.incrementAndGet();
                }
                markFailure();
            }
        }

        // Called with CHECK_LOCK held. Counters stay cumulative for the whole session.
        private void markFailure() {
            errors.incrementAndGet();
            health.failure(android.os.SystemClock.elapsedRealtime());
            state = State.DEGRADED;
        }

        // Called with CHECK_LOCK held after a validated upstream answer. A failed network
        // monitor registration keeps the session degraded.
        private void markSuccess() {
            if (networkMonitoring && health.success(android.os.SystemClock.elapsedRealtime())
                    && state == State.DEGRADED) {
                state = State.RUNNING;
                recoveries.incrementAndGet();
            }
        }

        private void finishTcp(DnsTcpServer.Request request, byte[] response, DnsExchange exchange, OutputStream output) {
            if (closed) return;
            try {
                emitTcp(response == null ? tcp.fail(request, android.os.SystemClock.elapsedRealtime())
                        : tcp.complete(request, response, android.os.SystemClock.elapsedRealtime()), exchange, output);
            } catch (IOException | RuntimeException failed) { recordRequestFailure("TCP_OUTPUT"); }
        }

        private void handleTcp(DnsTcpServer.Request request, DnsExchange.PreparedQuery prepared,
                DnsExchange exchange, OutputStream output) {
            final long requestEpoch;
            synchronized (CHECK_LOCK) {
                if (closed || session != this || !tcp.isPending(request)) return;
                requestEpoch = networkEpoch;
            }
            try {
                sendTcpAnswer(request, exchange.resolvePrepared(prepared), exchange, output, requestEpoch);
            } catch (IOException | RuntimeException failure) {
                if (recordRequestFailure(failureCategory(failure), requestEpoch))
                    finishTcp(request, prepared.failureAnswer(), exchange, output);
            }
        }

        private void sendTcpAnswer(DnsTcpServer.Request request, DnsExchange.Resolution resolution,
                DnsExchange exchange, OutputStream output, long requestEpoch) throws IOException {
            synchronized (CHECK_LOCK) {
                if (closed || session != this || !tcp.isPending(request)) return;
                // A local reply has no resolver connection or network epoch.
                if (requestEpoch >= 0 && requestEpoch != networkEpoch) throw new IOException("DNS connection invalidated");
                tcpReplies.incrementAndGet();
                recordResolution(resolution);
            }
            finishTcp(request, resolution.answer, exchange, output);
        }

        private void networkChanged() {
            // Serialize invalidation with check creation/publication. No query is sent.
            synchronized (CHECK_LOCK) {
                if (closed || session != this || activeService != DnsVpnService.this) return;
                networkChanges.incrementAndGet();
                networkEpoch++;
                if (checkProbe != null) { checkProbe.close(); checkProbe = null; }
                connectionCheck = new ConnectionCheck(CheckState.STALE, false, 0, DnsTunnelProbe.Failure.NONE);
                TlsDnsTransport current = transport;
                if (current != null) current.invalidateConnections();
            }
        }

        private void startMonitoring() {
            synchronized (monitorLock) {
                if (closed) return;
                connectivity = getSystemService(ConnectivityManager.class);
                // Only the network that protected resolver sockets use matters (UnderlyingNetwork):
                // changes on a standby network, such as mobile data beside Wi-Fi, keep connections.
                callback = new ConnectivityManager.NetworkCallback() {
                    @Override public void onAvailable(Network network) {
                        boolean changed;
                        synchronized (monitorLock) {
                            if (closed) return;
                            changed = underlying.available(network);
                        }
                        if (changed) networkChanged();
                    }
                    @Override public void onLost(Network network) {
                        boolean changed;
                        synchronized (monitorLock) {
                            if (closed) return;
                            changed = underlying.lost(network);
                            trackPrivateDns(network, null);
                        }
                        if (changed) networkChanged();
                    }
                    @Override public void onLinkPropertiesChanged(Network network, LinkProperties properties) {
                        boolean changed;
                        synchronized (monitorLock) {
                            if (closed || !underlying.tracks(network)) return;
                            trackPrivateDns(network, properties);
                            changed = underlying.link(network, snapshotLinks(properties));
                        }
                        if (changed) networkChanged();
                    }
                    @Override public void onCapabilitiesChanged(Network network, NetworkCapabilities capabilities) {
                        // Signal strength and bandwidth churn are ignored: only what ranks the network,
                        // and its validation and captive-portal state, are passed on.
                        UnderlyingNetwork.Transport transport =
                                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? UnderlyingNetwork.Transport.ETHERNET
                                : capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? UnderlyingNetwork.Transport.WIFI
                                : capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? UnderlyingNetwork.Transport.CELLULAR
                                : UnderlyingNetwork.Transport.OTHER;
                        boolean foreground = Build.VERSION.SDK_INT < 28
                                || capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_FOREGROUND);
                        boolean changed;
                        synchronized (monitorLock) {
                            if (closed) return;
                            changed = underlying.capabilities(network, transport,
                                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL), foreground);
                        }
                        if (changed) networkChanged();
                    }
                };
                try {
                    NetworkRequest request = new NetworkRequest.Builder()
                            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build();
                    // Callbacks close sockets, so they must not run on the main thread. Android 8
                    // added the handler overload; on Android 6 and 7 the callback runs on
                    // ConnectivityThread, which is also a background thread.
                    if (Build.VERSION.SDK_INT >= 26) {
                        monitorThread = new HandlerThread("hisn-dns-network");
                        monitorThread.start();
                        Handler handler = new Handler(monitorThread.getLooper());
                        // Android 12+ reports the best non-VPN network, the one protected sockets use;
                        // before that every Internet network is reported and UnderlyingNetwork ranks them.
                        if (Build.VERSION.SDK_INT >= 31) connectivity.registerBestMatchingNetworkCallback(request, callback, handler);
                        else connectivity.registerNetworkCallback(request, callback, handler);
                    } else {
                        connectivity.registerNetworkCallback(request, callback);
                    }
                    synchronized (CHECK_LOCK) {
                        if (!closed && session == this && activeService == DnsVpnService.this) networkMonitoring = true;
                    }
                } catch (RuntimeException unavailable) {
                    callback = null;
                    synchronized (CHECK_LOCK) {
                        if (!closed && session == this) {
                            networkMonitoring = false;
                            recordRequestFailure("MONITOR");
                        }
                    }
                }
            }
        }

        /** Learn strict Private DNS before the tunnel exists, so its hostname is never answered NXDOMAIN. */
        private void readPrivateDns() {
            try {
                ConnectivityManager manager = getSystemService(ConnectivityManager.class);
                Network active = manager.getActiveNetwork();
                NetworkCapabilities capabilities = active == null ? null : manager.getNetworkCapabilities(active);
                // Match the callback: another VPN that is still active is never tracked.
                if (capabilities == null || !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) return;
                String name = privateDnsServerName(manager.getLinkProperties(active));
                synchronized (monitorLock) { if (!closed && !privateDnsTracked) publishPrivateDns(name); }
            } catch (RuntimeException unavailable) { /* The network callback reports it later. */ }
        }

        // Called with monitorLock held. Only strict mode exposes a provider hostname; the setting
        // is global, so any tracked underlying network reports the same name. Read-only. A network
        // no longer followed (lost, or replaced as Android's reported default) no longer counts.
        private void trackPrivateDns(Network network, LinkProperties properties) {
            privateDnsTracked = true;
            String name = privateDnsServerName(properties);
            if (name == null) privateDnsNames.remove(network); else privateDnsNames.put(network, name);
            privateDnsNames.keySet().removeIf(known -> !underlying.tracks(known));
            publishPrivateDns(privateDnsNames.isEmpty() ? null : privateDnsNames.values().iterator().next());
        }

        private void publishPrivateDns(String name) {
            privateDnsName = name;
            synchronized (CHECK_LOCK) {
                if (!closed && session == this) privateDnsStrict = name != null;
            }
        }

        private String privateDnsServerName(LinkProperties properties) {
            if (properties == null || Build.VERSION.SDK_INT < 28) return null;
            String name = properties.getPrivateDnsServerName();
            return name == null || name.isEmpty() ? null : name;
        }

        private LinkProperties snapshotLinks(LinkProperties properties) {
            // The SDK copy constructor is hidden; Parcelable provides an independent
            // snapshot using public API, so later mutations cannot defeat comparison.
            Parcel parcel = Parcel.obtain();
            try {
                properties.writeToParcel(parcel, 0);
                parcel.setDataPosition(0);
                return LinkProperties.CREATOR.createFromParcel(parcel);
            } finally { parcel.recycle(); }
        }

        private boolean recordRequestFailure(String category) {
            return recordRequestFailure(category, -1);
        }

        private boolean recordRequestFailure(String category, long requestEpoch) {
            synchronized (CHECK_LOCK) {
                if (closed || session != this || activeService != DnsVpnService.this) return false;
                if (requestEpoch >= 0 && requestEpoch != networkEpoch) {
                    cancelledNetworkRequests.incrementAndGet();
                    errors.incrementAndGet();
                    return true; // Reply SERVFAIL, but do not contaminate the new network's health.
                }
                failureEpoch++;
                lastDnsFailure = category;
                markFailure();
                if (connectionCheck.state == CheckState.PASSED) {
                    connectionCheck = new ConnectionCheck(CheckState.STALE, false, 0, DnsTunnelProbe.Failure.NONE);
                }
                return true;
            }
        }

        private void stopMonitoring() {
            synchronized (monitorLock) {
                ConnectivityManager.NetworkCallback previous = callback;
                callback = null;
                if (previous != null && connectivity != null) {
                    try { connectivity.unregisterNetworkCallback(previous); }
                    catch (RuntimeException alreadyGone) { /* No permission or live callback left. */ }
                }
                if (monitorThread != null) monitorThread.quitSafely();
                monitorThread = null;
                underlying.clear(); privateDnsNames.clear();
            }
        }

        private void receiveUdp(UdpDnsPacket packet, DnsExchange exchange, OutputStream output) {
            DnsExchange.PreparedQuery prepared;
            try {
                prepared = exchange.prepare(packet.getDns());
            } catch (IOException | RuntimeException unsupported) {
                recordRequestFailure(failureCategory(unsupported));
                return;
            }
            DnsExchange.Resolution local = prepared.localAnswer();
            if (local != null) {
                try {
                    sendUdpAnswer(packet, prepared, local, output);
                } catch (IOException | IllegalArgumentException failed) {
                    recordRequestFailure(failureCategory(failed));
                }
                return;
            }
            long queuedAt = android.os.SystemClock.elapsedRealtime();
            try {
                workers.execute(() -> {
                    if (closed) return;
                    if (android.os.SystemClock.elapsedRealtime() - queuedAt > 4000) {
                        recordRequestFailure("QUEUE_EXPIRED");
                        sendUdpFailure(packet, prepared, output);
                    } else handleUdp(packet, prepared, exchange, output);
                });
            } catch (RejectedExecutionException full) {
                recordRequestFailure("QUEUE_FULL");
                sendUdpFailure(packet, prepared, output);
            }
        }

        private void handleUdp(UdpDnsPacket packet, DnsExchange.PreparedQuery prepared,
                DnsExchange exchange, OutputStream output) {
            final long requestEpoch;
            synchronized (CHECK_LOCK) {
                if (closed || session != this || activeService != DnsVpnService.this) return;
                requestEpoch = networkEpoch;
            }
            try {
                DnsExchange.Resolution resolution = exchange.resolvePrepared(prepared);
                synchronized (CHECK_LOCK) {
                    if (requestEpoch != networkEpoch) throw new IOException("DNS connection invalidated");
                }
                sendUdpAnswer(packet, prepared, resolution, output);
            } catch (IOException | RuntimeException failure) {
                if (recordRequestFailure(failureCategory(failure), requestEpoch)) sendUdpFailure(packet, prepared, output);
            }
        }

        private void sendUdpAnswer(UdpDnsPacket packet, DnsExchange.PreparedQuery prepared,
                DnsExchange.Resolution resolution, OutputStream output) throws IOException {
            boolean truncated = resolution.answer.length > prepared.udpResponseLimit();
            byte[] response = packet.response(truncated ? prepared.truncatedAnswer() : resolution.answer);
            synchronized (outputLock) {
                if (closed) return;
                output.write(response);
            }
            synchronized (CHECK_LOCK) {
                if (closed || session != this || activeService != DnsVpnService.this) return;
                if (truncated) udpTruncated.incrementAndGet();
                recordResolution(resolution);
            }
        }

        /** Caller holds CHECK_LOCK and has checked this session is current. */
        private void recordResolution(DnsExchange.Resolution resolution) {
            if (resolution.rewrite) rewritten.incrementAndGet();
            else if (resolution.blocked) { blocked.incrementAndGet(); StepIns.siteBlocked(DnsVpnService.this); }
            else {
                forwarded.incrementAndGet();
                markSuccess();
            }
        }

        private String failureCategory(Exception failure) {
            return failure instanceof javax.net.ssl.SSLException ? "TLS"
                            : failure instanceof java.net.SocketTimeoutException ? "TIMEOUT"
                            : failure instanceof java.net.ConnectException ? "CONNECT"
                            : "Invalid or truncated DNS reply".equals(failure.getMessage()) ? "REPLY_HEADER"
                            : "DNS question mismatch".equals(failure.getMessage()) ? "REPLY_QUESTION"
                            : "Invalid or unsupported DNS reply structure".equals(failure.getMessage()) ? "REPLY_STRUCTURE"
                            : "Could not protect resolver socket".equals(failure.getMessage()) ? "PROTECT"
                            : "Invalid DNS frame size".equals(failure.getMessage()) ? "FRAME"
                            : "Unsupported DNS request".equals(failure.getMessage()) ? "QUERY_UNSUPPORTED"
                            : failure instanceof java.io.EOFException ? "EOF"
                            : failure instanceof java.net.SocketException ? "SOCKET"
                            : failure instanceof IllegalArgumentException ? "PACKET"
                            : "IO";
        }

        private void sendUdpFailure(UdpDnsPacket packet, DnsExchange.PreparedQuery prepared, OutputStream output) {
            try {
                synchronized (outputLock) {
                    if (!closed) output.write(packet.response(prepared.failureAnswer()));
                }
            } catch (IOException | IllegalArgumentException ignored) {
                recordRequestFailure("UDP_OUTPUT");
            }
        }

        void close() {
            synchronized (CHECK_LOCK) {
                closed = true;
                if (checkProbe != null) { checkProbe.close(); checkProbe = null; }
                if (session == this) {
                    session = null;
                    if (activeService == DnsVpnService.this) {
                        activeService = null;
                        connectionCheck = idleCheck();
                        networkMonitoring = false;
                        privateDnsStrict = false;
                    }
                }
            }
            stopMonitoring();
            browserTest.clear();
            tcp.close();
            checkWorker.shutdownNow();
            // Let a save in progress finish; interrupting it would only lose that minute.
            saver.shutdown();
            workers.shutdownNow();
            TlsDnsTransport currentTransport = transport;
            if (currentTransport != null) currentTransport.close();
            ParcelFileDescriptor current = tunnel;
            if (current != null) try { current.close(); } catch (IOException ignored) { }
        }
    }
}
