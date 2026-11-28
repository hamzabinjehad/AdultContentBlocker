package app.hisn.android.nativeshell

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.PauseEntry
import app.hisn.android.PrayerCalm

// ---------------- "I'm about to give in": the prototype's support page ----------------

/** What to do with this minute, Islam's advice first: breathe with dhikr, wuḍūʾ and prayer, refuge, patience. */
@Composable
internal fun SupportPage(onBack: () -> Unit, onNavigate: (String) -> Unit = {}) {
    val look = LocalLook.current
    val context = LocalContext.current
    IslamicPage(ia("Get support", "اطلب العون"), onBack, Brush.verticalGradient(listOf(look.t.helpTop, look.t.helpBottom))) {
        Text(ia("Wait… you haven't fallen yet", "انتظر… لم تسقط بعد"), color = look.t.helpInk, fontSize = 26.sp, fontFamily = HisnType.title(),
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        Text(ia("How do you want to get through this minute? You have the strength for it.", "كيف تريد أن تتجاوز هذه الدقيقة؟ عندك القوّة لذلك."),
            color = look.t.helpInk.copy(alpha = 0.8f), fontSize = 14.5.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp))
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = if (look.dark) 0.08f else 0.7f))
                .border(1.5.dp, look.t.help, RoundedCornerShape(16.dp))
                .clickable(role = Role.Button) { onNavigate("hisn:notnow") }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HisnIcon("hourglass", 40.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(ia("Not now… in 15 minutes", "ليس الآن… بعد 15 دقيقة"), color = look.t.helpInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(ia("Put the urge off and take six steps, one by one.", "أجّل الرغبة، وامشِ ست خطوات واحدة بعد أخرى."), color = look.t.helpInk.copy(alpha = 0.8f), fontSize = 13.sp)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = if (look.dark) 0.08f else 0.7f))
                .clickable(role = Role.Button) { context.startActivity(PauseEntry.intent(context)) }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HisnIcon("misbaha", 40.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(ia("Breathe with dhikr", "تنفّس مع الذكر"), color = look.t.helpInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(ia("Three slow breaths with astaghfirullāh. 30 seconds.", "ثلاثة أنفاس هادئة مع الاستغفار. 30 ثانية."), color = look.t.helpInk.copy(alpha = 0.8f), fontSize = 13.sp)
            }
        }
        TricksCard()
        AdviceCard("ibrik", ia("Make wuḍūʾ and pray two rakʿahs", "توضّأ وصلِّ ركعتين"),
            "إِنَّ ٱلصَّلَوٰةَ تَنْهَىٰ عَنِ ٱلْفَحْشَآءِ وَٱلْمُنكَرِ", ia("“Lo! worship preserveth from lewdness and iniquity.” (Pickthall) · al-ʿAnkabūt 45", "سورة العنكبوت، الآية 45"),
            ia("Get up from where you are now.", "قم من مكانك الآن."))
        AdviceCard(null, ia("Seek refuge in Allah and change your place", "استعذ بالله وغيّر مكانك"),
            "وَإِمَّا يَنزَغَنَّكَ مِنَ ٱلشَّيْطَٰنِ نَزْغٌ فَٱسْتَعِذْ بِٱللَّهِ", ia("“And if a slander from the devil wound thee, then seek refuge in Allah.” (Pickthall) · al-Aʿrāf 200", "سورة الأعراف، الآية 200"),
            ia("Say: aʿūdhu billāhi mina sh-shayṭāni r-rajīm. Leave the room, and do not stay alone.", "قل: أعوذ بالله من الشيطان الرجيم، واخرج من الغرفة، ولا تبقَ وحدك."))
        AdviceCard(null, ia("This is a test, and Allah sees your patience now", "هذا اختبار، والله يرى صبرك الآن"),
            "أَحَسِبَ ٱلنَّاسُ أَن يُتْرَكُوٓا۟ أَن يَقُولُوٓا۟ ءَامَنَّا وَهُمْ لَا يُفْتَنُونَ", ia("“Do men imagine that they will be left (at ease) because they say, We believe, and will not be tested with affliction?” (Pickthall) · al-ʿAnkabūt 2", "سورة العنكبوت، الآية 2"),
            ia("Be patient for this one minute, for Allah.", "اصبر هذه الدقيقة لله."))
        Spacer(Modifier.height(14.dp))
        // Ibn al-Qayyim's words as the prototype quotes them, with its English line.
        Text(rtlLine("«يا مُعرقلًا في شَرَك الهوى، جَمزةُ عزمٍ وقد خرقتَ الشبكة.»"), color = look.t.helpInk, fontSize = 19.sp, lineHeight = 34.sp,
            fontFamily = HisnType.saying(), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (!isArabicUi()) Text("You who are tangled in the snare of desire: one leap of resolve and you have torn the net.",
            color = look.t.helpInk.copy(alpha = 0.8f), fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        Text(ia("— Ibn al-Qayyim, al-Fawāʾid, p. 95", rtlLine("— ابن القيم، الفوائد، ص 95")), color = look.t.helpInk.copy(alpha = 0.7f), fontSize = 12.sp,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    }
}

// ---------------- Milestone ----------------

/** The station just reached, once: Home shows it the first time the nights cross it. */
internal object HisnMilestones {
    private fun prefs(c: Context) = c.getSharedPreferences("hisn-native", Context.MODE_PRIVATE)
    /** The station to celebrate now, or null. A station already passed when this shipped is marked silently. */
    fun pending(c: Context, nights: Int): Station? {
        val reached = ISLAMIC_STATIONS.filter { nights >= it.nights }
        val shown = prefs(c).getStringSet("milestones.shown", null)
        if (shown == null) {
            prefs(c).edit().putStringSet("milestones.shown", reached.map { it.nights.toString() }.toSet()).apply()
            return null
        }
        return reached.lastOrNull { it.nights.toString() !in shown }
    }
    fun markShown(c: Context, station: Station) {
        val shown = prefs(c).getStringSet("milestones.shown", emptySet()).orEmpty() + station.nights.toString()
        prefs(c).edit().putStringSet("milestones.shown", shown).apply()
    }
}

@Composable
internal fun MilestonePage(station: Station, onContinue: () -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    val title = when (station.nights) { 7 -> ia("Your first week", "أسبوعك الأول"); else -> station.name }
    Column(Modifier.fillMaxSize().background(look.t.deep).statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp)) {
        Column(
            Modifier.weight(1f).widthIn(max = 560.dp).align(Alignment.CenterHorizontally).verticalScroll(rememberScrollState()).padding(top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(ia("Milestone reached", "بلغتَ محطة"), color = look.t.deepInk.copy(alpha = 0.75f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            HisnIcon(station.icon, 110.dp)
            Text(title, color = look.t.deepInk, fontSize = 30.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(ia("${station.nights} nights of light. Alḥamdulillāh.", "${nums(station.nights)} ليالٍ من النور. الحمد لله."), color = look.t.deepInk.copy(alpha = 0.85f), fontSize = 15.sp)
            Text("﴿ وَمَن يَتَّقِ ٱللَّهَ يَجْعَل لَّهُۥ مَخْرَجًا ﴾", color = look.t.deepInk, fontSize = 22.sp, lineHeight = 40.sp, fontFamily = HisnType.quran(),
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            Text(ia("“And whosoever keepeth his duty to Allah, Allah will appoint a way out for him.” (Pickthall) · aṭ-Ṭalāq 2", "سورة الطلاق، الآية 2"),
                color = look.t.deepInk.copy(alpha = 0.7f), fontSize = 12.5.sp, textAlign = TextAlign.Center)
            Text(rtlLine("«إذا طلع نجمُ الهمّة في ظلام ليل البطالة، وردِفه قمرُ العزيمة؛ أشرقت أرضُ القلب بنور ربّها.»"), color = look.t.deepInk, fontSize = 18.sp,
                lineHeight = 32.sp, fontFamily = HisnType.saying(), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
            if (!isArabicUi()) Text("When the star of aspiration rises in the dark night of idleness, followed by the moon of resolve, the land of the heart shines with the light of its Lord.",
                color = look.t.deepInk.copy(alpha = 0.75f), fontSize = 13.sp, textAlign = TextAlign.Center)
            Text(ia("— Ibn al-Qayyim, al-Fawāʾid, p. 69", rtlLine("— ابن القيم، الفوائد، ص 69")), color = look.t.deepInk.copy(alpha = 0.7f), fontSize = 12.sp)
        }
        Column(Modifier.widthIn(max = 560.dp).align(Alignment.CenterHorizontally).padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // The share card names the nights and the station only; nothing about what is blocked.
            Text(ia("Share the card", "شارك البطاقة"), color = look.t.deep, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Color.White).clickable(role = Role.Button) {
                    val text = ia("${station.nights} nights of light · $title\n«وَمَن يَتَّقِ ٱللَّهَ يَجْعَل لَّهُۥ مَخْرَجًا»",
                        "${nums(station.nights)} ليالٍ من النور · $title\n«وَمَن يَتَّقِ ٱللَّهَ يَجْعَل لَّهُۥ مَخْرَجًا»")
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
                }.padding(vertical = 15.dp))
            Text(ia("Continue", "متابعة"), color = look.t.deepInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).clickable(role = Role.Button, onClick = onContinue).padding(vertical = 13.dp))
        }
    }
}

// ---------------- Prayer calm ----------------

/** The switch under the prayer times on Home, as in the prototype. */
@Composable
internal fun PrayerCalmRow(onPreview: () -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    var on by remember { mutableStateOf(PrayerCalm.enabled(context)) }
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(ia("Prayer calm", "هدوء الصلاة"), color = look.t.ink, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            Text(ia("At the adhān the phone goes quiet for 20 minutes: every app closes except calls.",
                "عند الأذان يهدأ الهاتف 20 دقيقة: تُغلق كل التطبيقات ما عدا الاتصال."), color = look.t.sub, fontSize = 12.5.sp, lineHeight = 18.sp)
            Text(ia("See how it looks", "شاهد كيف يظهر"), color = if (look.dark) look.t.acc else look.t.pri, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp).clickable(role = Role.Button, onClick = onPreview))
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = on, onCheckedChange = { on = it; PrayerCalm.setEnabled(context, it) },
            colors = SwitchDefaults.colors(checkedTrackColor = look.t.kept))
    }
}

/** What an app shows while the phone is quiet for the prayer. */
@Composable
internal fun PrayerCalmPage(prayer: Int, minutes: Int, onPrayed: () -> Unit, onUrgent: () -> Unit) {
    val look = LocalLook.current
    val name = HisnPrayers.name(prayer.coerceIn(0, 4))
    Column(Modifier.fillMaxSize().background(look.t.deep).statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp)) {
        Column(
            Modifier.weight(1f).widthIn(max = 560.dp).align(Alignment.CenterHorizontally).verticalScroll(rememberScrollState()).padding(top = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HisnIcon("rug", 110.dp)
            Text(ia("It is time for $name", "حان وقت صلاة $name"), color = look.t.deepInk, fontSize = 28.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(ia("Your phone is quiet for $minutes minutes. Get up and pray; it will be here when you come back.",
                "هاتفك في هدوء ${nums(minutes)} دقيقة. قم إلى صلاتك، وسيبقى هنا حتى تعود."),
                color = look.t.deepInk.copy(alpha = 0.85f), fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
            Text("﴿ إِنَّ ٱلصَّلَوٰةَ كَانَتْ عَلَى ٱلْمُؤْمِنِينَ كِتَٰبًا مَّوْقُوتًا ﴾", color = look.t.deepInk, fontSize = 22.sp, lineHeight = 40.sp,
                fontFamily = HisnType.quran(), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            Text(ia("“Worship at fixed times hath been enjoined on the believers.” (Pickthall) · an-Nisāʾ 103", "سورة النساء، الآية 103"),
                color = look.t.deepInk.copy(alpha = 0.7f), fontSize = 12.5.sp, textAlign = TextAlign.Center)
        }
        Column(Modifier.widthIn(max = 560.dp).align(Alignment.CenterHorizontally).padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(ia("I prayed", "صلّيت"), color = look.t.deep, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Color.White).clickable(role = Role.Button, onClick = onPrayed).padding(vertical = 15.dp))
            Text(ia("I need the phone for something urgent", "أحتاج الهاتف لأمر ضروري"), color = look.t.deepInk.copy(alpha = 0.85f), fontSize = 14.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).clickable(role = Role.Button, onClick = onUrgent).padding(vertical = 13.dp))
        }
    }
}
