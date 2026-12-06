package app.hisn.android.nativeshell

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import app.hisn.core.TreeRuns

/*
 * Idea 2 (CleanPath study): the next real reward, as one quiet strip on Today. Seeds open with time
 * taken back from the feeds (TreeRuns: cherry at 3 h, maple at 6 h, lemon at 12 h), so the next closed
 * seed shows that measure while the phone can measure it (usage access). Once every seed is open, or
 * while nothing can be measured, it is the great tree that 30 clean days in a row grow (TreeRuns.GREAT_RUN).
 * One small painted tree, one line, one thin gold bar. Nothing here is a number the app does not keep.
 */

internal class CpUnlock(val art: Int, val title: String, val left: String, val progress: Float, val description: String, val seed: Boolean)

/** What comes next, from the tree rule itself. [givenMinutes] is the time taken back so far; [measured] whether it can grow. */
@Composable
internal fun cpNextUnlock(forest: TreeRuns.Forest, givenMinutes: Long, measured: Boolean): CpUnlock {
    val seed = if (measured) TreeRuns.nextSeed(givenMinutes) else null
    if (seed != null) {
        val need = TreeRuns.seedMinutes(seed).coerceAtLeast(1L)
        val given = givenMinutes.coerceIn(0L, need)
        val left = givenShort(need - given)
        val name = stringResource(treeKindName(seed))
        return CpUnlock(
            art = treeKindArt(seed), title = stringResource(R.string.cp_unlock_seed, name),
            left = stringResource(R.string.cp_unlock_seed_left, left), progress = given.toFloat() / need,
            description = stringResource(R.string.cp_unlock_seed_desc, name, left), seed = true
        )
    }
    // A dry today starts the next run tomorrow: all thirty days are still ahead.
    val days = if (forest.todayDry) TreeRuns.GREAT_RUN else forest.daysToGreat()
    val done = if (forest.todayDry) 0 else forest.inARow % TreeRuns.GREAT_RUN
    val left = pluralStringResource(R.plurals.cp_unlock_days_left, days, days)
    return CpUnlock(
        art = R.drawable.unrot_tree_gold, title = stringResource(R.string.cp_unlock_great), left = left,
        progress = done.toFloat() / TreeRuns.GREAT_RUN, description = stringResource(R.string.cp_unlock_great_desc, left), seed = false
    )
}

/** The strip: the tree that opens next, "N days to go" and a thin gold bar. A tap opens the seed box or the forest. */
@Composable
internal fun CpNextUnlockStrip(unlock: CpUnlock, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val reduce = LocalReduceMotion.current
    val fill = remember { Animatable(if (reduce) unlock.progress else 0f) }
    LaunchedEffect(unlock.progress) {
        if (reduce) fill.snapTo(unlock.progress)
        else fill.animateTo(unlock.progress, tween(1100, delayMillis = 250, easing = FastOutSlowInEasing))
    }
    val shape = RoundedCornerShape(20.dp)
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).touchLift(interaction, 0.975f, shape).unrotFrame(shape).clip(shape)
            .background(scheme.surfaceContainer)
            .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = unlock.description; role = Role.Button }
            .padding(start = 10.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // The painted tree, whole, on a soft round glow.
        Box(
            Modifier.size(48.dp).drawBehind {
                drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .20f), Color.Transparent), radius = size.minDimension * .62f),
                    radius = size.minDimension * .62f)
            },
            contentAlignment = Alignment.Center
        ) { Image(painterResource(unlock.art), contentDescription = null, modifier = Modifier.size(46.dp)) }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(unlock.title, style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 16.sp, fontWeight = FontWeight.Normal),
                    color = S3Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(unlock.left, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = S3Gold2, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
            }
            // The thin gold bar: a groove of stone, and the gold as far as the rule has really come.
            Box(
                Modifier.padding(top = 8.dp).fillMaxWidth().height(4.dp).drawBehind {
                    val r = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(Color.White.copy(alpha = .08f), cornerRadius = r)
                    val w = size.width * fill.value.coerceIn(0f, 1f)
                    if (w > 0f) {
                        drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFFC59A4F), Color(0xFFF8E8C0)), endX = w.coerceAtLeast(1f)),
                            size = Size(w.coerceAtLeast(size.height), size.height), cornerRadius = r)
                    }
                }
            )
        }
    }
}
