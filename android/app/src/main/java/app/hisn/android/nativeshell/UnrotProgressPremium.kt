package app.hisn.android.nativeshell

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import java.time.format.DateTimeFormatter

/*
 * Progress pieces from the premium prototype (design/unrot-premium-2026-11-25) that sit between
 * the wood and the questions: the one big number, and the seed box with the next kind of tree.
 * They use the wood's own numbers and the strings the wood already has.
 */

/** The one number of the page: all the time given back, large, under the wood. */
@Composable
internal fun UnrotTotalLine(w: WinsSummary) {
    val locale = appLocale()
    val since = remember(w.start, locale) { w.start.format(DateTimeFormatter.ofPattern("d MMM", locale)) }
    val label = stringResource(R.string.wins_given_since, since)
    val value = Wins.short(w.givenBackMs)
    Column(
        Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp).semantics(mergeDescendants = true) { contentDescription = "$label: $value"; heading() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            label.uppercase(locale), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.6.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clearAndSetSemantics { }
        )
        Text(
            value, style = MaterialTheme.typography.displayMedium.storySerif(), color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center, modifier = Modifier.clearAndSetSemantics { }
        )
    }
}

/**
 * The seed box: every kind of tree on the way, the earned ones in colour, the next one waiting
 * with a slow pulse, and how far it is. Something close to look forward to, and nothing to lose.
 */
@Composable
internal fun UnrotSeedBoxCard(day: Int) {
    val kinds = TreeKind.entries
    val next = kinds.firstOrNull { it.unlockDay > day }
    val art = rememberTreeArt()
    val names = kinds.associateWith { stringResource(it.label) }
    val colors = MaterialTheme.colorScheme
    val gold = colors.primary
    val shape = RoundedCornerShape(24.dp)
    val reduce = LocalReduceMotion.current
    val pulse = rememberInfiniteTransition(label = "seed-next")
    val beat by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(2000), RepeatMode.Restart), label = "b")
    val grey = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }

    fun picture(k: TreeKind): ImageBitmap = when (k) {
        TreeKind.PINE -> art.pine; TreeKind.CHERRY -> art.cherry; TreeKind.LEMON -> art.lemon
        TreeKind.OLIVE -> art.olive; TreeKind.WILLOW -> art.willow; else -> art.oak
    }

    Column(
        Modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(colors.surfaceContainer).padding(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (next != null) {
            val before = kinds.last { it.unlockDay <= day.coerceAtLeast(1) }.unlockDay
            val part = ((day - before).toFloat() / (next.unlockDay - before).coerceAtLeast(1)).coerceIn(0f, 1f)
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).background(Color.White.copy(alpha = .05f), RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                    Image(bitmap = picture(next), contentDescription = null, colorFilter = grey, modifier = Modifier.size(44.dp).alpha(.55f))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        stringResource(R.string.wood_next, names[next] ?: "", next.unlockDay),
                        style = MaterialTheme.typography.titleSmall, color = colors.onSurface, modifier = Modifier.semantics { heading() }
                    )
                    Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(colors.surfaceVariant)) {
                        Box(Modifier.fillMaxWidth(grow(part, delayMs = 200).coerceAtLeast(.02f)).height(5.dp).background(Brush.horizontalGradient(listOf(Color(0xFFCFA558), Color(0xFFF7E6BB)))))
                    }
                }
            }
        }
        // the path of kinds: 1, 7, 14, 21, 30, 45 days
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 26.dp).offset(y = 21.dp).height(2.dp).background(colors.surfaceVariant))
            Row(Modifier.fillMaxWidth()) {
                kinds.forEach { k ->
                    val won = day >= k.unlockDay
                    val isNext = k == next
                    Column(
                        Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "${names[k]}, ${k.unlockDay}" },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isNext && !reduce) {
                                Box(Modifier.size(44.dp).scale(1f + .45f * beat).alpha((1f - beat) * .8f).border(1.5.dp, gold, CircleShape))
                            }
                            Box(
                                Modifier.size(44.dp)
                                    .background(if (won) Brush.radialGradient(listOf(gold.copy(alpha = .34f), colors.surfaceContainerHigh)) else Brush.radialGradient(listOf(colors.surfaceContainerHigh, colors.surfaceContainerHigh)), CircleShape)
                                    .border(1.5.dp, if (won) gold else if (isNext) gold.copy(alpha = .7f) else Color.White.copy(alpha = .08f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = picture(k), contentDescription = null,
                                    colorFilter = if (won) null else grey,
                                    modifier = Modifier.size(34.dp).alpha(if (won) 1f else if (isNext) .7f else .4f)
                                )
                            }
                        }
                        Text(
                            k.unlockDay.toString(), style = MaterialTheme.typography.labelLarge.storySerif(),
                            color = if (won) gold else if (isNext) colors.onSurface else colors.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
