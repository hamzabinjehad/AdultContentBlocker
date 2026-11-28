package app.hisn.android

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import app.hisn.core.StaySetup

/**
 * "Make it stay": the on-phone setup that hands Android's device-owner role to the app, so
 * Android itself refuses to delete it while a lock runs. No computer, no reset: the app talks to
 * this phone's own wireless debugging (see [StayAdb]) and runs one command.
 *
 * Everything the screens show is read from the phone each time, never remembered from a tap.
 * The blocking calls ([blockers], [handOver], [StayAdb.pair]) must run off the main thread.
 */
object Stay {
    /** True when this build carries the ADB client and this Android has wireless debugging. */
    val onPhone: Boolean get() = StayAdb.AVAILABLE && StaySetup.onPhonePossible(Build.VERSION.SDK_INT)

    private const val PREFS = "stay_setup"
    private const val KEY_PAIRED = "paired"
    private const val KEY_PAIR_RESULT = "pair_result"
    private const val CHANNEL = "stay_pair"
    private const val NOTE_ID = 7301
    internal const val ACTION_CODE = "app.hisn.android.STAY_PAIR_CODE"
    internal const val KEY_CODE = "code"

    /** Until when a pairing the person started is expected; the code reader looks only inside it. */
    @Volatile private var pairingUntil = 0L

    /** True for ten minutes after "Show me the code" was pressed, and never in the Play build. */
    @JvmStatic fun wantsCode(): Boolean = StayAdb.AVAILABLE && android.os.SystemClock.elapsedRealtime() < pairingUntil

    internal fun codeTaken() { pairingUntil = 0L }

    /** True when this app's accessibility service is switched on, so it can read the code itself. */
    fun canReadCode(context: Context): Boolean = try {
        val on = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        StayAdb.AVAILABLE && on.split(':').any { it.startsWith(context.packageName + "/") }
    } catch (unavailable: RuntimeException) { false }

    fun isOwner(context: Context): Boolean = try {
        context.getSystemService(DevicePolicyManager::class.java)?.isDeviceOwnerApp(context.packageName) == true
    } catch (unavailable: RuntimeException) { false }

    fun developerOn(context: Context): Boolean =
        Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1

    fun wirelessOn(context: Context): Boolean =
        Settings.Global.getInt(context.contentResolver, "adb_wifi_enabled", 0) == 1

    /** Pairing is remembered, then proven by the next connection; a refused connection clears it. */
    fun paired(context: Context): Boolean = prefs(context).getBoolean(KEY_PAIRED, false)

    internal fun setPaired(context: Context, value: Boolean) = prefs(context).edit().putBoolean(KEY_PAIRED, value).apply()

    /** The last pairing attempt from the notification: a [StayAdb] pair result, or -1 for none yet. */
    fun pairResult(context: Context): Int = prefs(context).getInt(KEY_PAIR_RESULT, -1)

    fun clearPairResult(context: Context) = prefs(context).edit().remove(KEY_PAIR_RESULT).apply()

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** "About phone", where seven taps on the build number switch developer options on. */
    fun openAboutPhone(context: Context) = open(context, Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))

    /** Developer options, scrolled to the wireless debugging row where Android supports that. */
    fun openWireless(context: Context) = open(
        context,
        Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            .putExtra(":settings:fragment_args_key", "toggle_adb_wireless")
    )

    /** The Accounts page of Settings. */
    fun openAccounts(context: Context) = open(context, Intent(Settings.ACTION_SYNC_SETTINGS))

    private fun open(context: Context, intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { context.startActivity(intent) }
        catch (missing: RuntimeException) {
            try { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            catch (ignored: RuntimeException) { }
        }
    }

    /**
     * Posts the notification with a box for the six digits, then opens wireless debugging.
     * Android's pairing dialog closes when you leave Settings, so the code is typed here, in the
     * shade, while the dialog stays open underneath.
     */
    fun startPairing(context: Context) {
        pairingUntil = android.os.SystemClock.elapsedRealtime() + 10 * 60 * 1000L
        clearPairResult(context)
        notify(context, context.getString(R.string.stay_note_title), context.getString(R.string.stay_note_body), withInput = true)
        openWireless(context)
    }

    internal fun notify(context: Context, title: String, body: String, withInput: Boolean) {
        val app = context.applicationContext
        Compat.createChannel(app, CHANNEL, R.string.stay_note_channel, NotificationManager.IMPORTANCE_HIGH)
        val builder = Compat.builder(app, CHANNEL, NotificationManager.IMPORTANCE_HIGH)
            .setSmallIcon(R.drawable.ic_shield).setColor(app.getColor(R.color.accent))
            .setContentTitle(title).setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setOnlyAlertOnce(!withInput).setAutoCancel(!withInput).setOngoing(withInput)
        if (withInput) {
            var flags = PendingIntent.FLAG_UPDATE_CURRENT
            if (Build.VERSION.SDK_INT >= 31) flags = flags or PendingIntent.FLAG_MUTABLE
            val reply = PendingIntent.getBroadcast(app, 0,
                Intent(app, StayPairReceiver::class.java).setAction(ACTION_CODE), flags)
            val input = RemoteInput.Builder(KEY_CODE).setLabel(app.getString(R.string.stay_note_hint)).build()
            builder.addAction(Notification.Action.Builder(null, app.getString(R.string.stay_note_action), reply)
                .addRemoteInput(input).build())
        } else {
            val back = app.packageManager.getLaunchIntentForPackage(app.packageName)
            if (back != null) builder.setContentIntent(PendingIntent.getActivity(app, 1, back,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
        try { app.getSystemService(NotificationManager::class.java)?.notify(NOTE_ID, builder.build()) }
        catch (denied: RuntimeException) { }
    }

    fun cancelNote(context: Context) {
        try { context.getSystemService(NotificationManager::class.java)?.cancel(NOTE_ID) }
        catch (ignored: RuntimeException) { }
    }

    /** One line of the "still signed in" list. */
    data class AccountLine(val service: String, val detail: String)

    /** What still stands between the phone and the handover. Null lists mean "could not be read". */
    data class Blockers(val reachable: Boolean, val needsPairing: Boolean, val accounts: List<AccountLine>?, val extraUsers: List<Int>?) {
        val clear: Boolean get() = accounts != null && accounts.isEmpty() && (extraUsers == null || extraUsers.isEmpty())
    }

    /** Asks the phone which accounts and users are in the way. Blocking. */
    fun blockers(context: Context): Blockers {
        when (StayAdb.connect(context)) {
            StayAdb.CONNECTED -> setPaired(context, true)
            StayAdb.NOT_PAIRED -> { setPaired(context, false); return Blockers(false, true, null, null) }
            else -> return Blockers(false, false, null, null)
        }
        val accounts = StaySetup.accounts(StayAdb.shell(context, "dumpsys account"))
        val users = StaySetup.extraUsers(StayAdb.shell(context, "pm list users"))
        val labels = authenticatorLabels(context)
        val lines = accounts?.map { account ->
            val service = StaySetup.familiarName(account.type) ?: labels[account.type] ?: account.type
            AccountLine(service, StaySetup.shortName(account.name, service))
        }
        return Blockers(true, false, lines, users)
    }

    /** Each account type's own app name, for the types the built-in table does not know. */
    private fun authenticatorLabels(context: Context): Map<String, String> = try {
        val manager = android.accounts.AccountManager.get(context)
        manager.authenticatorTypes.mapNotNull { type ->
            val label = try {
                context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(type.packageName, 0)).toString()
            } catch (hidden: Exception) { null }
            if (label == null) null else type.type to label
        }.toMap()
    } catch (unavailable: RuntimeException) { emptyMap() }

    /** The answer to the handover, with the raw line kept for an unexpected failure. */
    data class Outcome(val result: StaySetup.Handover?, val detail: String)

    /**
     * Runs the one command, checks with Android that the role is really held, turns the lock's
     * guards on, and switches wireless debugging off again. Blocking.
     */
    @Synchronized fun handOver(context: Context): Outcome {
        val app = context.applicationContext
        val admin = app.packageName + "/" + CommitmentAdminReceiver::class.java.name
        val output = if (isOwner(app)) "" else StayAdb.shell(app, "dpm set-device-owner $admin")
            ?: return Outcome(null, StayAdb.lastError)
        if (!isOwner(app)) {
            val parsed = StaySetup.handover(output, admin)
            // Android's own readback decides; a "success" line without the role is still a failure.
            return Outcome(if (parsed == StaySetup.Handover.DONE || parsed == StaySetup.Handover.ALREADY) StaySetup.Handover.FAILED else parsed,
                StaySetup.lastLine(output))
        }
        try {
            val store = PolicyStore.get(app)
            // The lock's guards: no other VPN, no Private DNS, no clock change, no safe mode.
            // They hold only while a lock runs or "keep installed" is on, and let go with it.
            store.updateManagedChoice(store.uninstallLock(), store.installLock(), true, store.managedStrict(), store.suspendBlocked())
        } catch (unavailable: RuntimeException) { }
        try { UninstallProtectionController.sync(app) } catch (unavailable: RuntimeException) { }
        // Leave the door as it was found: debugging off, the connection closed.
        StayAdb.shell(app, "settings put global adb_wifi_enabled 0")
        StayAdb.drop()
        setPaired(app, false)
        cancelNote(app)
        codeTaken()
        return Outcome(StaySetup.Handover.DONE, "")
    }

    /**
     * Turns the lock's guards on when the key was handed over from outside the app (the computer
     * page, or a guardian's cable): the app only learns it is the owner when it is next opened.
     * It never turns anything off, and does nothing when the guards are already chosen.
     */
    fun ensureGuards(context: Context) {
        val app = context.applicationContext
        if (!isOwner(app)) return
        try {
            val store = PolicyStore.get(app)
            if (store.managedLockdown()) return
            store.updateManagedChoice(store.uninstallLock(), store.installLock(), true, store.managedStrict(), store.suspendBlocked())
            UninstallProtectionController.sync(app)
        } catch (unavailable: RuntimeException) { }
    }

    /**
     * Carries on by itself once pairing has succeeded, wherever the code came from: connects,
     * reads what is in the way, and when nothing is, hands over the key there and then. The
     * person finds it done, or finds the list of what is left. Blocking.
     */
    fun finishAfterPairing(context: Context) {
        val app = context.applicationContext
        setPaired(app, true)
        codeTaken()
        val found = blockers(app)
        if (!found.reachable || !found.clear) {
            val left = (found.accounts?.size ?: 0) + (found.extraUsers?.size ?: 0)
            notify(app, app.getString(R.string.stay_note_ok_title),
                if (left > 0) app.getString(R.string.stay_note_left_body, left) else app.getString(R.string.stay_note_ok_body), withInput = false)
            return
        }
        val outcome = handOver(app)
        if (outcome.result == StaySetup.Handover.DONE) {
            notify(app, app.getString(R.string.stay_note_done_title), app.getString(R.string.stay_note_done_body), withInput = false)
        } else {
            notify(app, app.getString(R.string.stay_note_ok_title), app.getString(R.string.stay_note_ok_body), withInput = false)
        }
    }

    /** The guards Android holds right now, for the "done" screen. */
    data class Held(val uninstall: Boolean, val network: Boolean, val clock: Boolean, val safeMode: Boolean, val remainingMillis: Long)

    fun held(context: Context): Held {
        val status = try { UninstallProtectionController.read(context) } catch (unavailable: RuntimeException) { null }
            ?: return Held(false, false, false, false, 0)
        val r = status.restrictions
        return Held(
            uninstall = status.uninstallBlocked,
            network = app.hisn.core.ManagedRestrictions.Restriction.CONFIG_VPN in r,
            clock = app.hisn.core.ManagedRestrictions.Restriction.CONFIG_DATE_TIME in r,
            safeMode = app.hisn.core.ManagedRestrictions.Restriction.SAFE_BOOT in r,
            remainingMillis = status.remainingMillis
        )
    }
}

/** Receives the six digits typed into the notification and pairs with them. */
class StayPairReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Stay.ACTION_CODE) return
        val typed = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(Stay.KEY_CODE)
        val code = StaySetup.pairingCode(typed)
        val app = context.applicationContext
        if (code == null) {
            Stay.notify(app, app.getString(R.string.stay_note_bad_title), app.getString(R.string.stay_note_bad_body), withInput = true)
            return
        }
        val pending = goAsync()
        var released = false
        Thread {
            try {
                val result = StayAdb.pair(app, code)
                app.getSharedPreferences("stay_setup", Context.MODE_PRIVATE).edit().putInt("pair_result", result).apply()
                when (result) {
                    StayAdb.PAIRED -> {
                        Stay.setPaired(app, true)
                        Stay.notify(app, app.getString(R.string.stay_note_ok_title), app.getString(R.string.stay_note_working_body), withInput = false)
                        // The broadcast's ten seconds are for pairing only; the rest runs on.
                        pending.finish(); released = true
                        Stay.finishAfterPairing(app)
                    }
                    StayAdb.NO_DIALOG -> Stay.notify(app, app.getString(R.string.stay_note_nodialog_title),
                        app.getString(R.string.stay_note_nodialog_body), withInput = true)
                    else -> Stay.notify(app, app.getString(R.string.stay_note_bad_title),
                        app.getString(R.string.stay_note_bad_body), withInput = true)
                }
            } finally {
                if (!released) pending.finish()
            }
        }.start()
    }
}

/**
 * Reads the six digits off Android's own pairing box, so nothing has to be typed. It runs
 * inside the app's accessibility service, only in the ten minutes after the person pressed
 * "Show me the code", only on Settings windows, and only acts on a window that shows exactly
 * one six-digit number beside exactly one address-and-port line (see [StaySetup.pairingBox]).
 * The digits are used once, on this phone, and are not kept.
 */
object StayCodeReader {
    @Volatile private var busy = false
    @Volatile private var lastLook = 0L
    private var refused: String? = null

    @JvmStatic
    fun onEvent(service: android.accessibilityservice.AccessibilityService, packageName: String) {
        if (busy || !Stay.wantsCode() || packageName != "com.android.settings") return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastLook < 250) return
        lastLook = now
        val texts = ArrayList<CharSequence>()
        try {
            val root = service.rootInActiveWindow ?: return
            if (root.packageName?.toString() != "com.android.settings") return
            collect(root, texts, 0)
        } catch (unavailable: RuntimeException) { return }
        val box = StaySetup.pairingBox(texts) ?: return
        if (box.code == refused) return
        busy = true
        val app = service.applicationContext
        Thread {
            try {
                val result = StayAdb.pair(app, box.code, box.port)
                if (result != StayAdb.PAIRED) { refused = box.code; return@Thread }
                refused = null
                Stay.setPaired(app, true)
                Stay.codeTaken()
                // Android closes its own box on success. Come back to the app; the rest finishes there.
                try {
                    app.packageManager.getLaunchIntentForPackage(app.packageName)?.let { app.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                } catch (ignored: RuntimeException) { }
                Stay.finishAfterPairing(app)
            } finally {
                busy = false
            }
        }.start()
    }

    private fun collect(node: android.view.accessibility.AccessibilityNodeInfo, out: MutableList<CharSequence>, depth: Int) {
        if (out.size > 200 || depth > 30) return
        node.text?.let { if (it.isNotEmpty()) out.add(it) }
        for (i in 0 until node.childCount) {
            val child = try { node.getChild(i) } catch (stale: RuntimeException) { null } ?: continue
            collect(child, out, depth + 1)
        }
    }
}
