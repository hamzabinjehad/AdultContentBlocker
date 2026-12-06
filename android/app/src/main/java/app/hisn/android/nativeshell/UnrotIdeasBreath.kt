package app.hisn.android.nativeshell

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import app.hisn.android.R

/*
 * Idea 3 (CleanPath study): the length of a breath, chosen before it starts. Three lengths in breaths,
 * each with its real time under it, read from the pattern's own timings (BreathPattern: sighing is
 * 3 + 1 + 6 seconds a breath), and the whole session said once: "5 breaths · 50 sec". The choice is
 * kept (BreatheActivity saves it) and the breathing runs for exactly that long.
 */

/** The lengths offered, in breaths. Three is the half minute Today promises. */
internal val CpBreathChoices = listOf(3, 5, 8)

/** "30 sec", "1 min", "1 min 20 sec": how long [millis] of breathing takes. */
@Composable
internal fun cpBreathTime(millis: Long): String {
    val res = LocalResources.current
    val seconds = (millis / 1000).toInt()
    return when {
        seconds < 60 -> res.getString(R.string.brs_length_sec, seconds)
        seconds % 60 == 0 -> res.getString(R.string.brs_length_min, seconds / 60)
        else -> res.getString(R.string.brs_length_min_sec, seconds / 60, seconds % 60)
    }
}

/**
 * The choice on the Breathe start page: a label and the whole session in gold, then a stone track
 * where a gold lens slides to the chosen number. [breathMillis] is one breath of the chosen pattern.
 */
@Composable
internal fun CpBreathLength(rounds: Int, breathMillis: Long, onRounds: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val gold = Color(0xFFF4C34E)
    val cream = Color(0xFFF5EFE3)
    val ink = Color(0xFF1F2A23)
    val line = stringResource(R.string.cp_breath_line, pluralStringResource(R.plurals.cp_breaths, rounds, rounds), cpBreathTime(breathMillis * rounds))
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.cp_breath_label).uppercase(appLocale()),
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp), color = cream.copy(alpha = .7f))
            Spacer(Modifier.weight(1f))
            Text(line, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = gold,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        BoxWithConstraints(
            Modifier.padding(top = 10.dp).fillMaxWidth().height(64.dp)
                .background(cream.copy(alpha = .06f), CircleShape)
                .border(1.dp, cream.copy(alpha = .14f), CircleShape)
                .padding(4.dp)
        ) {
            val index = CpBreathChoices.indexOf(rounds).coerceAtLeast(0)
            val each = maxWidth / CpBreathChoices.size
            val lens by animateDpAsState(each * index, if (reduce) spring(stiffness = 100_000f) else spring(dampingRatio = .82f, stiffness = 420f), label = "lens")
            // The gold lens behind the chosen number.
            Box(
                Modifier.offset(x = lens).width(each).fillMaxHeight()
                    .background(Brush.verticalGradient(listOf(Color(0xFFFFE6A0), gold, Color(0xFFD9A22E))), CircleShape)
            )
            Row(Modifier.fillMaxSize().selectableGroup()) {
                CpBreathChoices.forEach { option ->
                    val selected = option == rounds
                    val description = pluralStringResource(R.plurals.brs_rounds_option, option, option) + ", " + cpBreathTime(breathMillis * option)
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                            .selectable(selected = selected, role = Role.RadioButton) {
                                if (!selected) { haptics.tick(); onRounds(option) }
                            }
                            .semantics { contentDescription = description },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
                    ) {
                        Text("$option", style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 22.sp, lineHeight = 24.sp),
                            color = if (selected) ink else cream)
                        Text(cpBreathTime(breathMillis * option), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = if (selected) ink.copy(alpha = .75f) else cream.copy(alpha = .55f))
                    }
                }
            }
        }
    }
}
