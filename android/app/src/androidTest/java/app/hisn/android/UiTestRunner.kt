package app.hisn.android

import android.os.Bundle
import androidx.test.runner.AndroidJUnitRunner
import app.hisn.android.nativeshell.FireMotion

/**
 * The runner for the Compose shell tests (-PhisnUiTests=true). Today is full of motion that never
 * ends (the jar breathing, the streak fire, glints), so Android would never report it idle and every
 * test there would time out. The runner turns the phone's animations off for the run, as Espresso
 * asks, and puts them back afterwards; the app then follows "Remove animations" and holds still.
 * It also keeps the streak fire still and its once-a-day moment closed.
 */
class UiTestRunner : AndroidJUnitRunner() {
    private val scales = listOf("animator_duration_scale", "transition_animation_scale", "window_animation_scale")
    private var before: Map<String, String> = emptyMap()
    private var still = true

    override fun onCreate(arguments: Bundle?) {
        FireMotion.stillForTests = true
        // Screenshot classes (…Shots) want the real motion caught mid-way, so they keep animations,
        // and so does any run given -e animations on.
        val classes = arguments?.getString("class").orEmpty()
        still = arguments?.getString("animations") != "on" &&
            (classes.isEmpty() || classes.split(',').none { it.substringBefore('#').endsWith("Shots") })
        super.onCreate(arguments)
    }

    override fun onStart() {
        if (!still) return super.onStart()
        before = scales.associateWith { shell("settings get global $it").trim().ifEmpty { "null" } }
        scales.forEach { shell("settings put global $it 0") }
        super.onStart()
    }

    override fun finish(resultCode: Int, results: Bundle?) {
        before.forEach { (key, value) ->
            shell(if (value == "null") "settings delete global $key" else "settings put global $key $value")
        }
        super.finish(resultCode, results)
    }

    private fun shell(command: String): String = runCatching {
        val fd = uiAutomation.executeShellCommand(command)
        android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().use { it.readText() }
    }.getOrDefault("")
}
