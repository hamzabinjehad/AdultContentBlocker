package app.hisn.android.nativeshell

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R

/*
 * Lumen, the AI coach, shown as coming (design/unlure-premium-screens-2026-12-09, owner 9 Dec 2026).
 * Only a teaser before launch: the card on Today and You, and "Meet Lumen" with an example talk,
 * three promises, what it should help with first, and Notify me. Nothing is charged and nothing is
 * sent: the list, the picks and how often it was opened stay in this phone's preferences, so the
 * owner can later count interest without anything the person wrote. Unlure only.
 */

internal object CoachTeaser {
    private const val PREFS = "unlure-coach-teaser"
    val version = mutableIntStateOf(0)
    val picks = listOf("nights" to R.string.lc_o_nights, "why" to R.string.lc_o_why, "week" to R.string.lc_o_week, "calm" to R.string.lc_o_calm)
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun listed(context: Context): Boolean = runCatching { prefs(context).getBoolean("listed", false) }.getOrDefault(false)
    fun picked(context: Context): Set<String> = runCatching { prefs(context).getStringSet("picks", emptySet())!!.toSet() }.getOrDefault(emptySet())
    fun opened(context: Context) {
        val p = prefs(context); p.edit().putInt("opens", p.getInt("opens", 0) + 1).apply()
    }
    fun join(context: Context, picks: Set<String>) {
        prefs(context).edit().putBoolean("listed", true).putStringSet("picks", picks).putLong("listedAt", System.currentTimeMillis()).apply()
        version.intValue++
    }
    fun savePicks(context: Context, picks: Set<String>) { prefs(context).edit().putStringSet("picks", picks).apply() }
}

private val CoachGold = Color(0xFFE2C07C)
private val CoachMuted = Color(0xFFA99D86)
private val BubbleFill = Color(0xFF221E17)

/** The round brass chat object on a dark disc, with a faint gold ring and glow. */
@Composable
private fun CoachAvatar(size: Dp) {
    Box(
        Modifier.size(size)
            .drawBehind { drawCircle(Brush.radialGradient(listOf(CoachGold.copy(alpha = .22f), Color.Transparent), radius = this.size.minDimension * .85f), radius = this.size.minDimension * .85f) }
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color(0xFF3A2C14), Color(0xFF100C07))))
            .border(1.dp, Brush.verticalGradient(listOf(CoachGold.copy(alpha = .6f), CoachGold.copy(alpha = .12f))), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Image(painterResource(R.drawable.unlure_obj_chat), contentDescription = null, modifier = Modifier.size(size * .74f))
    }
}

/** Three dots that rise in turn, as someone typing. */
@Composable
private fun TypingDots(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "typing")
    val p by t.animateFloat(0f, 3f, infiniteRepeatable(tween(1100)), label = "p")
    Row(modifier.heightIn(min = 18.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            val k = (1f - kotlin.math.abs(p - i - .5f)).coerceIn(0f, 1f)
            Box(Modifier.size(6.dp).graphicsLayer { translationY = -3.dp.toPx() * k; alpha = .35f + .65f * k }.background(CoachMuted, CircleShape))
        }
    }
}

@Composable
private fun Bubble(text: String?, mine: Boolean, modifier: Modifier = Modifier) {
    val shape = if (mine) RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp) else RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp)
    Box(
        modifier.widthIn(max = 280.dp).clip(shape)
            .background(if (mine) CoachGold.copy(alpha = .16f) else BubbleFill)
            .border(1.dp, if (mine) CoachGold.copy(alpha = .3f) else Color.White.copy(alpha = .06f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        if (text == null) TypingDots()
        else Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 19.sp), color = Color(0xFFE9E1D2))
    }
}

/** The card on Today and You: Lumen, "coming", one line it might say, and that it stays private. */
@Composable
internal fun CoachTeaserCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val listed = remember(CoachTeaser.version.intValue) { CoachTeaser.listed(context) }
    var open by remember { mutableStateOf(false) }
    if (open) CoachTeaserSheet(onDismiss = { open = false })
    var said by remember { mutableStateOf(reduce) }
    LaunchedEffect(Unit) { if (!said) { kotlinx.coroutines.delay(2200); said = true } }
    val shape = RoundedCornerShape(24.dp)
    val desc = stringResource(R.string.lc_card_desc)
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        modifier.fillMaxWidth().touchLift(interaction, .975f, shape).unrotFrame(shape).clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF1E1B16), Color(0xFF151311))))
            .border(1.dp, CoachGold.copy(alpha = .22f), shape)
            .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button) {
                haptics.nav(); CoachTeaser.opened(context); open = true
            }
            .semantics(mergeDescendants = true) { contentDescription = desc }
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CoachAvatar(44.dp)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.lc_name), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 19.sp, fontWeight = FontWeight.SemiBold))
                Text(stringResource(R.string.lc_sub), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = CoachMuted, maxLines = 1)
            }
            Text(
                stringResource(if (listed) R.string.lc_tag_listed else R.string.lc_tag_coming),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .4.sp),
                color = CoachGold, maxLines = 1,
                modifier = Modifier.border(1.dp, CoachGold.copy(alpha = .4f), CircleShape).padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
        Bubble(if (said) stringResource(R.string.lc_card_say) else null, mine = false, Modifier.padding(top = 12.dp))
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Image(painterResource(R.drawable.unlure_obj_lock), contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.lc_private), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = CoachMuted)
        }
    }
}

/** "Meet Lumen": an example talk that plays line by line, three promises, first help, Notify me. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CoachTeaserSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    var listed by remember { mutableStateOf(CoachTeaser.listed(context)) }
    var picks by remember { mutableStateOf(CoachTeaser.picked(context)) }
    val talk = listOf(
        true to stringResource(R.string.lc_ex_1), false to stringResource(R.string.lc_ex_2),
        true to stringResource(R.string.lc_ex_3), false to stringResource(R.string.lc_ex_4)
    )
    // How many lines are shown, and whether the last coach line is still "typing".
    var shown by remember { mutableIntStateOf(if (reduce) talk.size else 0) }
    var typing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (reduce) return@LaunchedEffect
        kotlinx.coroutines.delay(450)
        for (i in talk.indices) {
            if (!talk[i].first) { typing = true; shown = i + 1; kotlinx.coroutines.delay(1100); typing = false; kotlinx.coroutines.delay(900) }
            else { shown = i + 1; kotlinx.coroutines.delay(700) }
        }
    }
    val toast = stringResource(R.string.lc_listed_toast)
    GlassSheet(onDismiss = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CoachAvatar(76.dp)
            Text(stringResource(R.string.lc_meet), style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 28.sp),
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp).semantics { heading() })
            Text(stringResource(R.string.lc_meet_sub), style = MaterialTheme.typography.bodyMedium, color = CoachMuted)

            // The example talk.
            val chatShape = RoundedCornerShape(22.dp)
            Column(
                Modifier.padding(top = 16.dp).fillMaxWidth().heightIn(min = 230.dp).clip(chatShape)
                    .background(Color.White.copy(alpha = .03f)).border(1.dp, Color.White.copy(alpha = .06f), chatShape).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(stringResource(R.string.lc_example).uppercase(appLocale()), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                    color = CoachMuted, modifier = Modifier.align(Alignment.CenterHorizontally))
                talk.take(shown).forEachIndexed { i, (mine, line) ->
                    val last = i == shown - 1
                    AnimatedVisibility(visible = true, enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 3 },
                        modifier = Modifier.align(if (mine) Alignment.End else Alignment.Start)) {
                        Bubble(if (!mine && last && typing) null else line, mine)
                    }
                }
            }

            // Three promises.
            Column(Modifier.padding(top = 16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(
                    Triple(R.drawable.unlure_obj_moon, R.string.lc_p1, R.string.lc_p1_b),
                    Triple(R.drawable.unlure_obj_lock, R.string.lc_p2, R.string.lc_p2_b),
                    Triple(R.drawable.unlure_obj_target, R.string.lc_p3, R.string.lc_p3_b)
                ).forEach { (icon, title, body) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(36.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(title), style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                            Text(stringResource(body), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = CoachMuted)
                        }
                    }
                }
            }

            Text(stringResource(R.string.lc_first), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = CoachMuted, modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CoachTeaser.picks.forEach { (key, label) ->
                    val on = key in picks
                    Text(
                        stringResource(label),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                        color = if (on) Color(0xFF1C1404) else Color(0xFFE9E1D2),
                        modifier = Modifier.heightIn(min = 40.dp).clip(CircleShape)
                            .background(if (on) CoachGold else Color.White.copy(alpha = .05f))
                            .border(1.dp, if (on) CoachGold else Color.White.copy(alpha = .12f), CircleShape)
                            .clickable(role = Role.Checkbox) {
                                haptics.tick()
                                picks = if (on) picks - key else picks + key
                                CoachTeaser.savePicks(context, picks)
                            }
                            .semantics { selected = on }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            var closing by remember { mutableStateOf(false) }
            LaunchedEffect(closing) { if (closing) { kotlinx.coroutines.delay(900); onDismiss() } }
            UnrotGoldButton(
                stringResource(if (listed) R.string.lc_listed else R.string.lc_notify),
                Modifier.fillMaxWidth().padding(top = 18.dp)
            ) {
                if (listed) { onDismiss(); return@UnrotGoldButton }
                haptics.confirm(); CoachTeaser.join(context, picks); listed = true
                android.widget.Toast.makeText(context, toast, android.widget.Toast.LENGTH_SHORT).show()
                closing = true
            }
            Text(stringResource(R.string.lc_free), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = CoachMuted,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
        }
    }
}
