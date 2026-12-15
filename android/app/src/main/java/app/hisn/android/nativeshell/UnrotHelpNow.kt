package app.hisn.android.nativeshell

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R

private val SosRed = Color(0xFFE5484D)
private val SosRedHi = Color(0xFFFF7A70)
private val SosRedLo = Color(0xFFB3262C)

/**
 * The dock's lifebuoy (owner, 14 Dec: "I get just breathing, the hard moment button isn't red and
 * unique"). One red button for the urge right now, then the quieter ways through it.
 */
@Composable
internal fun UnrotHelpNowSheet(state: HisnState, onOpen: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    var hard by rememberSaveable { mutableStateOf(false) }
    var instead by rememberSaveable { mutableStateOf(false) }
    if (hard) {
        val day = state.personal.day.coerceAtLeast(1)
        val forest = remember { UnrotTrees.read(context, day) }
        UnrotHardMomentSheet(state, forest, onDismiss = { hard = false; onDismiss() })
        return
    }
    if (instead) { UnrotInsteadSheet(state, onDismiss = { instead = false; onDismiss() }); return }

    // The urge ridden out: finishing it seals today's tree with gold (BreatheActivity).
    fun urge() {
        onDismiss()
        context.startActivity(app.hisn.android.PauseEntry.intent(context).putExtra(app.hisn.android.BreatheActivity.EXTRA_URGE, true))
    }
    GlassSheet(onDismiss = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = 22.dp).padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(stringResource(R.string.ut_help_now), style = MaterialTheme.typography.headlineSmall.storySerif(),
                modifier = Modifier.semantics { heading() }.padding(bottom = 4.dp))
            SosButton(stringResource(R.string.hn_sos), stringResource(R.string.hn_sos_body)) { haptics.confirm(); urge() }
            HelpRow(R.drawable.unlure_obj_heart, stringResource(R.string.hn_slipped), stringResource(R.string.ut_more_hard_body)) { haptics.tap(); hard = true }
            HelpRow(R.drawable.unlure_obj_lifebuoy, stringResource(R.string.hn_breathe), stringResource(R.string.ut_more_help_body)) { haptics.nav(); onDismiss(); state.openPause() }
            HelpRow(R.drawable.unrot_3d_rocket, stringResource(R.string.ut_more_instead), stringResource(R.string.hn_instead_body)) { haptics.tap(); instead = true }
            HelpRow(R.drawable.unlure_obj_pencil, stringResource(R.string.ut_more_notes), stringResource(R.string.hn_notes_body)) { haptics.nav(); onDismiss(); onOpen("notes") }
            HelpRow(R.drawable.unlure_obj_book, stringResource(R.string.ln_title), stringResource(R.string.hn_lines_body)) { haptics.nav(); onDismiss(); onOpen("lines") }
        }
    }
}

/** The one red thing in the app: a glowing, softly breathing button for the urge right now. */
@Composable
private fun SosButton(title: String, body: String, onClick: () -> Unit) {
    val pulse by rememberInfiniteTransition(label = "sos").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sos-glow"
    )
    val shape = RoundedCornerShape(26.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 92.dp)
            .drawBehind {
                // A red halo that swells and settles, like a slow breath.
                val grow = (6 + 8 * pulse).dp.toPx()
                drawRoundRect(SosRed.copy(alpha = .16f + .14f * pulse),
                    topLeft = androidx.compose.ui.geometry.Offset(-grow, -grow),
                    size = androidx.compose.ui.geometry.Size(size.width + 2 * grow, size.height + 2 * grow),
                    cornerRadius = CornerRadius(26.dp.toPx() + grow))
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(SosRedHi, SosRed, SosRedLo)))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .55f), Color.Transparent)), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(painterResource(R.drawable.unlure_obj_lifebuoy), contentDescription = null, modifier = Modifier.size(48.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp)
            Text(body, color = Color.White.copy(alpha = .88f), fontSize = 14.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun HelpRow(art: Int, title: String, body: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF1C1B19)).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(painterResource(art), contentDescription = null, modifier = Modifier.size(38.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
