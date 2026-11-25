package app.hisn.android.nativeshell

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.HardHoursNudge
import app.hisn.android.HisnReminders
import app.hisn.core.PrayerTimes
import app.hisn.core.ReminderPlan

/**
 * Every reminder Hisn sends, in one place: what each is, when it comes, a switch for each, and a
 * button that sends one now so the person sees it before trusting it.
 */
@Composable
internal fun HisnRemindersPage(state: HisnState, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    // Bumped after every change, so the rows re-read what was saved.
    var version by remember { mutableIntStateOf(0) }
    val s = remember(version) { HisnReminders.settings(context) }
    val allowed = state.permissions["notifications"] ?: remember(version) { HisnReminders.canNotify(context) }
    val times = remember { HisnPrayers.today(context).five() }
    val goals = remember { context.getSharedPreferences("hisn-native", android.content.Context.MODE_PRIVATE).getString("onboard.goals", "").orEmpty().split(',') }
    fun set(key: String, value: Boolean) { HisnReminders.set(context, key, value); version++ }
    fun set(key: String, value: Int) { HisnReminders.set(context, key, value); version++ }

    IslamicPage(ia("Reminders", "التذكيرات"), onBack) {
        if (!allowed) {
            GroupCard {
                ToolRow(Icons.Filled.NotificationsOff, ia("Notifications are off", "الإشعارات متوقفة"),
                    ia("Android is not letting Hisn show them. Tap to allow.", "أندرويد لا يسمح لحصن بإظهارها. اضغط للسماح."), tint = look.t.help) {
                    state.openPermission("notifications")
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        GroupCard {
            ToolRow(Icons.Filled.Notifications, ia("Reminders", "التذكيرات"),
                ia("Three a day at most, prayer times aside. The longer you are away, the fewer.", "ثلاثة في اليوم على الأكثر، غير مواقيت الصلاة. وكلما غبتَ قلّت."),
                switch = s.on, onSwitch = { set("on", it) })
        }

        if (s.on) {
            GroupTitle(ia("Your day", "يومك"))
            GroupCard {
                val morningAt = PrayerTimes.hhmm(ReminderPlan.morningMinute(s, times[0]))
                ToolRow(Icons.Filled.FormatQuote, ia("A word in the morning", "كلمة الصباح"),
                    ia("A scholar's saying with its book and page · $morningAt", "حكمة من كلام العلماء بكتابها وصفحتها · $morningAt"),
                    switch = s.morning, onSwitch = { set("morning", it) })
                if (s.morning) {
                    // Four chips do not fit beside the indent on a phone, so the row scrolls instead of crushing the last one.
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 64.dp, end = 14.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Choice(ia("After Fajr", "بعد الفجر"), s.morningAfterFajr) { HisnReminders.set(context, "morning_fajr", true); version++ }
                        listOf(6 * 60, 7 * 60, 8 * 60).forEach { minute ->
                            Choice(PrayerTimes.hhmm(minute), !s.morningAfterFajr && s.morningMinute == minute) {
                                HisnReminders.set(context, "morning_fajr", false); set("morning_minute", minute)
                            }
                        }
                    }
                }
                RowLine()
                ToolRow(Icons.Filled.MenuBook, ia("Today's reading", "ورد اليوم"),
                    ia("After ʿAṣr, only if you have not read it", "بعد العصر، إن لم تكن قرأته"),
                    switch = s.wird, onSwitch = { set("wird", it) })
                RowLine()
                ToolRow(Icons.Filled.Bedtime, ia("Reckoning before sleep", "محاسبة قبل النوم"),
                    ia("After ʿIshāʾ · ${PrayerTimes.hhmm(ReminderPlan.eveningMinute(times[4]))}, only if you have not written it",
                        "بعد العشاء · ${PrayerTimes.hhmm(ReminderPlan.eveningMinute(times[4]))}، إن لم تكن كتبتها"),
                    switch = s.evening, onSwitch = { set("evening", it) })
            }

            GroupTitle(ia("Prayer", "الصلاة"))
            GroupCard {
                ToolRow(Icons.Filled.NightsStay, ia("Before each prayer", "قبل كل صلاة"),
                    ia("Worked out for ${placeName(context)} on this phone. Tick “I prayed” from the reminder.", "تُحسب لمدينة ${placeName(context)} على هاتفك. وتسجّل «صلّيتُ» من التذكير نفسه."),
                    switch = s.prayers, onSwitch = { set("prayers", it) })
                if (s.prayers) {
                    Row(Modifier.padding(start = 64.dp, end = 14.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(5, 10, 15, 20).forEach { lead ->
                            Choice(ia("$lead min", "$lead د"), s.prayerLead == lead) { set("prayer_lead", lead) }
                        }
                    }
                }
            }

            GroupTitle(ia("From your answers", "من إجاباتك"))
            GroupCard {
                ToolRow(Icons.Filled.Restaurant, ia("Fasting Monday and Thursday", "صيام الاثنين والخميس"),
                    if ("fast" in goals) ia("One of your goals · the evening before", "من أهدافك · في المساء الذي قبله") else ia("The evening before", "في المساء الذي قبله"),
                    switch = s.fast, onSwitch = { set("fast", it) })
                RowLine()
                val peak = remember(version) { HardHoursNudge.peakStart(context) }
                var hard by remember { mutableStateOf(HardHoursNudge.isOn(context)) }
                ToolRow(Icons.Filled.Timer, ia("Before your hard hours", "قبل ساعاتك الصعبة"),
                    if (peak < 0) ia("Starts once Hisn has seen when your pauses come", "يبدأ حين يعرف حصن متى تأتي وقفاتك")
                    else ia("At ${HardHoursNudge.time(HardHoursNudge.nudgeMinute(peak))}, with your own reason", "عند ${HardHoursNudge.time(HardHoursNudge.nudgeMinute(peak))}، مع سببك الذي كتبته"),
                    switch = hard, onSwitch = { hard = it; HardHoursNudge.set(context, it) })
            }

            Spacer(Modifier.height(16.dp))
            PrimaryButton(ia("Send me one now", "أرسل لي واحدًا الآن")) {
                if (!HisnReminders.preview(context, ReminderPlan.Kind.MORNING)) state.openPermission("notifications")
            }
            Text(
                ia("Hisn never sends “your streak is in danger”, ads or news, and never names what it closed.",
                    "حصن لا يرسل «سلسلتك في خطر»، ولا إعلانات ولا أخبارًا، ولا يذكر ما أغلقه."),
                color = look.t.sub, fontSize = 12.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp)
            )
        }
    }
}

/** One of a few choices under a row: flat, outlined when it is the one in use. */
@Composable
private fun Choice(label: String, on: Boolean, onClick: () -> Unit) {
    val look = LocalLook.current
    Text(
        label, color = if (on) look.t.pri else look.t.sub, fontSize = 12.5.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1, softWrap = false,
        modifier = Modifier.clip(CircleShape).background(look.t.soft)
            .then(if (on) Modifier.border(1.5.dp, look.t.pri, CircleShape) else Modifier)
            .clickable(role = Role.RadioButton, onClick = onClick).padding(horizontal = 11.dp, vertical = 6.dp)
    )
}
