package app.hisn.android

import java.util.UUID

/** A single setup trial. The selected package never goes to disk or into saved UI state. */
internal class SetupTrial(private val nanos: () -> Long = System::nanoTime) {
    private var token: String? = null
    private var target: String? = null
    private var started = 0L
    private var matched = false

    @Synchronized fun begin(app: String): String {
        require(app.isNotBlank())
        val id = UUID.randomUUID().toString()
        token = id
        target = app
        started = nanos()
        matched = false
        return id
    }

    @Synchronized fun mark(app: String?) {
        if (target == null) return
        if (nanos() - started !in 0L..120_000_000_000L) {
            target = null
        } else if (target == app) {
            matched = true
            target = null
        }
    }

    /** Consume the result once. A stale screen must never cancel a newer trial. */
    @Synchronized fun finish(id: String?): Boolean {
        if (id == null || token != id) return false
        token = null
        target = null
        return matched.also { matched = false }
    }
}

internal val ShieldMoments = SetupTrial()
