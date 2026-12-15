package app.hisn.android.nativeshell

import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.ConfigurationCompat
import app.hisn.android.R
import app.hisn.core.DailyAppSchedule
import java.text.DateFormatSymbols
import java.util.Locale

/**
 * Quiet hours, Unlure's page (premium 25 Nov "quiet"): the 24-hour dial with the moon and sun
 * handles and the length of the quiet in the middle, two tiles for when the phone sleeps and wakes
 * (each opens the exact time picker), then the switch, the days and which apps. Everything the old
 * schedule editor did, saved the same way.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UnrotQuietPage(state: HisnState, onBack: () -> Unit) = UnrotNight {
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptics = rememberHisnHaptics()
    val snackbar = LocalHisnSnackbar.current
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.ENGLISH
    val weekdays = remember(locale) { DateFormatSymbols.getInstance(locale) }
    val locked = state.lockRemainingMillis > 0
    var original by remember { mutableStateOf(state.appSchedule) }
    var enabled by rememberSaveable { mutableStateOf(original.enabled) }
    var start by rememberSaveable { mutableIntStateOf(original.startMinute) }
    var end by rememberSaveable { mutableIntStateOf(original.endMinute) }
    var days by rememberSaveable { mutableIntStateOf(original.days) }
    var keepList by rememberSaveable { mutableStateOf(original.allApps) }
    var blocked by rememberSaveable { mutableStateOf(ArrayList(if (original.allApps) emptySet() else original.apps)) }
    var kept by rememberSaveable { mutableStateOf(ArrayList(if (original.allApps) original.apps else emptySet())) }
    var pickingStart by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    val selected = if (keepList) kept else blocked
    val changed = enabled != original.enabled || start != original.startMinute || end != original.endMinute ||
        days != original.days || keepList != original.allApps || selected.toSet() != original.apps

    pickingStart?.let { selectingStart ->
        DisposableEffect(selectingStart, locked) {
            if (locked) {
                pickingStart = null
                onDispose { }
            } else {
                val current = if (selectingStart) start else end
                val dialog = TimePickerDialog(context, { _, hour, minute ->
                    if (selectingStart) start = hour * 60 + minute else end = hour * 60 + minute
                    error = null
                }, current / 60, current % 60, DateFormat.is24HourFormat(context))
                dialog.setTitle(if (selectingStart) R.string.schedule_window_start else R.string.schedule_window_end)
                dialog.setOnDismissListener { pickingStart = null }
                dialog.show()
                onDispose { dialog.setOnDismissListener(null); dialog.dismiss() }
            }
        }
    }

    fun clock(minute: Int) = String.format(Locale.ROOT, "%02d:%02d", minute / 60, minute % 60)
    val now = remember { java.time.LocalTime.now().let { it.hour * 60 + it.minute } }
    val sub = when {
        locked -> stringResource(R.string.rules_locked)
        !enabled -> stringResource(R.string.bp_quiet_off)
        quietLength(start, now) < quietLength(start, end) -> stringResource(R.string.bp_quiet_now)
        else -> stringResource(R.string.bp_quiet_starts, Wins.short(quietLength(now, start) * 60_000L))
    }

    UnrotPage(stringResource(R.string.tab_protect), stringResource(R.string.shield_row_quiet), sub, onBack, bottom = {
        // What stops the save, said right over the button so it is never scrolled away.
        error?.let { reason ->
            Text(stringResource(reason), color = S3Ember, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        GoldButton(stringResource(R.string.schedule_save), enabled = !locked && changed) save@{
            error = when {
                start == end -> R.string.schedule_invalid_time
                days == 0 -> R.string.schedule_days_error
                enabled && !keepList && selected.isEmpty() -> R.string.schedule_choose_apps_error
                else -> null
            }
            if (error != null) { haptics.reject(); return@save }
            val edited = DailyAppSchedule(enabled, start, end, selected.toSet(), keepList, days)
            if (state.saveSchedule(original, edited)) {
                original = edited
                haptics.confirm()
                snackbar(HisnMessage(resources.getString(R.string.schedule_saved)))
            } else haptics.reject()
        }
    }) {
        item(key = "dial") {
            Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
                QuietDial(start, end, onChange = { s, e -> if (!locked) { start = s; end = e; error = null } }, size = 268.dp, rich = true)
            }
        }
        item(key = "times") {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuietTime(stringResource(R.string.bp_quiet_sleeps), clock(start), Modifier.weight(1f)) { if (!locked) { haptics.tap(); pickingStart = true } }
                QuietTime(stringResource(R.string.bp_quiet_wakes), clock(end), Modifier.weight(1f)) { if (!locked) { haptics.tap(); pickingStart = false } }
            }
        }
        item(key = "on") {
            Column(Modifier.fillMaxWidth().padding(top = 12.dp).s3Lit(20.dp)) {
                BpObjRow(R.drawable.unlure_obj_moon, stringResource(R.string.schedule_enable), "",
                    onClick = if (locked) null else ({ enabled = !enabled; error = null })) {
                    UnrotSwitch(enabled, enabled = !locked) { enabled = it; error = null }
                }
                BpDivider()
                BpObjRow(R.drawable.unlure_obj_phone,
                    stringResource(if (keepList) R.string.schedule_keep_apps else R.string.schedule_choose_apps),
                    pluralStringResource(if (keepList) R.plurals.kept_apps else R.plurals.selected_apps, selected.size, selected.size),
                    onClick = if (locked) null else ({
                        val choosingKeepList = keepList
                        state.pickScheduleApps(choosingKeepList, selected.toSet()) { apps ->
                            if (choosingKeepList) kept = ArrayList(apps) else blocked = ArrayList(apps)
                            error = null
                        }
                    })) { Chevron() }
            }
        }
        item(key = "days-h") { SectionTitle(stringResource(R.string.bp_quiet_days)) }
        item(key = "days") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(7) { index ->
                    val bit = 1 shl index
                    val weekday = (index + 1) % 7 + 1
                    val on = days and bit != 0
                    Box(
                        Modifier.size(42.dp).clip(CircleShape)
                            .background(if (on) S3Gold.copy(alpha = .22f) else androidx.compose.ui.graphics.Color.Transparent)
                            .border(if (on) 1.5.dp else 1.dp, if (on) S3Gold else S3Edge, CircleShape)
                            .selectable(on, enabled = !locked, role = Role.Checkbox) { days = days xor bit; error = null }
                            .semantics { contentDescription = weekdays.weekdays[weekday] },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(weekdays.shortWeekdays[weekday].take(2), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (on) S3Gold2 else S3Ink3)
                    }
                }
            }
        }
        item(key = "mode-h") { SectionTitle(stringResource(R.string.bp_quiet_which)) }
        item(key = "mode") {
            Column(Modifier.fillMaxWidth().s3Lit(20.dp)) {
                listOf(false to R.string.schedule_mode_list, true to R.string.schedule_mode_all).forEachIndexed { i, (keep, label) ->
                    if (i > 0) BpDivider(16.dp)
                    val checked = keepList == keep
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp)
                            .selectable(checked, enabled = !locked, role = Role.RadioButton) { keepList = keep; error = null }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), color = S3Ink, modifier = Modifier.weight(1f))
                        Box(Modifier.size(20.dp).clip(CircleShape).border(1.5.dp, if (checked) S3Gold else S3Ink3, CircleShape), contentAlignment = Alignment.Center) {
                            if (checked) Box(Modifier.size(10.dp).clip(CircleShape).background(S3Gold))
                        }
                    }
                }
            }
        }
        if (keepList) item(key = "keep-help") {
            Text(stringResource(R.string.schedule_all_apps_help), style = MaterialTheme.typography.bodySmall, color = S3Ink3, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** "Phone sleeps 23:00": a lit tile with the time big in the serif; a tap opens the exact picker. */
@Composable
private fun QuietTime(label: String, time: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.s3Lit(18.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 11.dp)
        .semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink3)
        Text(time, style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 26.sp), color = S3Ink)
    }
}
