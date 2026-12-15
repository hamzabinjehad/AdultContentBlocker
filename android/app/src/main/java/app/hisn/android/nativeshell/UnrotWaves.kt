package app.hisn.android.nativeshell

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import app.hisn.android.Edition
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Unlure's quiet forest under the whole app: one 52 s loop of a quiet spring woodland (Freesound
 * 160893 by ecfike, CC0), softened above 6 kHz, its ends crossfaded so the seam is not heard, played
 * while an Unlure screen is in front. Owner chose it 9 Dec 2026 (round 2, "E") at 15 % volume.
 *
 * On by default, with a switch on You. Quiet when the phone is on silent or vibrate, and never over
 * music the person is already playing; it asks for no audio focus, so it never stops another app.
 * A static AudioTrack loops the sound with no gap. Islamic edition: never.
 */
object UnrotWaves {
    private const val PREFS = "unlure-waves"
    private const val KEY_ON = "on"
    private const val VOLUME = 0.15f
    private const val FADE_MS = 900L
    private const val STEP_MS = 30L

    private val main = Handler(Looper.getMainLooper())
    private var track: AudioTrack? = null
    private var level = 0f
    private var target = 0f
    private var fronts = 0

    /** Read by You's switch so it redraws when the switch is flipped. */
    val version = androidx.compose.runtime.mutableIntStateOf(0)

    fun on(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ON, true)

    fun set(context: Context, on: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ON, on).apply()
        version.intValue++
        if (on && fronts > 0) begin(context.applicationContext) else fadeTo(0f)
    }

    /** An Unlure screen came to the front. */
    fun resumed(context: Context) {
        if (Edition.islamic) return
        fronts++
        if (on(context)) begin(context.applicationContext)
    }

    /** An Unlure screen left the front; the sound fades only if no other one took its place. */
    fun paused() {
        if (Edition.islamic) return
        fronts = (fronts - 1).coerceAtLeast(0)
        main.postDelayed({ if (fronts == 0) fadeTo(0f) }, 350)
    }

    private fun begin(context: Context) {
        val audio = context.getSystemService(AudioManager::class.java)
        if (audio != null) {
            if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
            // The person's own music wins; our own track counts as music too, so only ask when silent.
            if (target == 0f && level == 0f && audio.isMusicActive) return
        }
        val playing = track ?: runCatching { build(context) }.getOrNull()?.also { track = it } ?: return
        if (playing.playState != AudioTrack.PLAYSTATE_PLAYING) runCatching { playing.play() }
        fadeTo(VOLUME)
    }

    private fun build(context: Context): AudioTrack {
        // The file ships in the general edition only (src/general/res/raw), so it is found by name.
        val id = context.resources.getIdentifier("unlure_waves", "raw", context.packageName)
        check(id != 0) { "no waves in this edition" }
        val bytes = context.resources.openRawResource(id).use { it.readBytes() }
        val wav = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        // Walk the RIFF chunks to "fmt " and "data"; the file is 16-bit mono PCM.
        var at = 12
        var rate = 22050
        var dataAt = -1
        var dataSize = 0
        while (at + 8 <= bytes.size) {
            val id = String(bytes, at, 4, Charsets.US_ASCII)
            val size = wav.getInt(at + 4)
            if (id == "fmt ") rate = wav.getInt(at + 12)
            if (id == "data") { dataAt = at + 8; dataSize = minOf(size, bytes.size - dataAt); break }
            at += 8 + size + (size and 1)
        }
        check(dataAt > 0) { "no sound data" }
        val frames = dataSize / 2
        val made = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(frames * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        made.write(bytes, dataAt, frames * 2)
        made.setLoopPoints(0, frames, -1)
        made.setVolume(0f)
        return made
    }

    private val step = object : Runnable {
        override fun run() {
            val t = track ?: return
            val delta = VOLUME * STEP_MS / FADE_MS
            level = if (level < target) minOf(target, level + delta) else maxOf(target, level - delta)
            runCatching { t.setVolume(level) }
            if (level != target) {
                main.postDelayed(this, STEP_MS)
            } else if (level == 0f) {
                // Silent and nobody in front: give the sound memory back.
                runCatching { t.stop(); t.release() }
                track = null
            }
        }
    }

    private fun fadeTo(value: Float) {
        target = value
        main.removeCallbacks(step)
        main.post(step)
    }
}
