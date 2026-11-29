package app.hisn.android.nativeshell

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R

/*
 * Unrot's moments (design/unrot-premium-2026-11-26-core/home.html, "Moments"): the screens people
 * meet when the app steps in. One flower for every breath, one gold button for the thing to do,
 * stone for the other choice. Unrot only: the Islamic edition has its own moments.
 */

private val MGold = Color(0xFFE7C684)
private val MGoldHi = Color(0xFFF8E8C0)
private val MGoldLo = Color(0xFFC59A4F)

/**
 * Unrot's breath flower, the one the owner chose and asked to keep (26 Nov 2026: "use the old one"):
 * five solid gold layers with five soft lobes each, from deep gold outside to pale gold at the heart,
 * swelling on the in-breath and sinking on the out-breath. The same drawing as the breathing screen.
 * [open] runs from 0 (small) to 1 (full).
 */
internal fun DrawScope.drawBreathPetals(centre: Offset, radius: Float, open: Float, petals: Int = 8) {
    val scale = open.coerceIn(0f, 1f)
    val colours = listOf(Color(0xFFC98D22), Color(0xFFE0A832), MGold, Color(0xFFFFD978), Color(0xFFFFF1C4))
    drawCircle(
        Brush.radialGradient(listOf(MGold.copy(alpha = 0.35f * scale.coerceIn(0.4f, 1f)), Color.Transparent), center = centre, radius = radius * 1.05f),
        radius * 1.05f, centre
    )
    listOf(1f, 0.8f, 0.6f, 0.41f, 0.22f).forEachIndexed { i, r ->
        val big = radius * r * (0.62f + 0.38f * scale)
        val path = androidx.compose.ui.graphics.Path()
        for (deg in 0..360 step 3) {
            val t = Math.toRadians(deg.toDouble())
            val rr = big * (0.8f + 0.2f * Math.pow(kotlin.math.abs(kotlin.math.cos(2.5 * t)), 0.55).toFloat())
            val x = centre.x + rr * kotlin.math.cos(t - Math.PI / 2).toFloat()
            val y = centre.y + rr * kotlin.math.sin(t - Math.PI / 2).toFloat()
            if (deg == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, colours[i])
    }
}

/** The flower inside a thin ring that fills with [progress]: the wait, or the whole pause. */
@Composable
internal fun BreathFlower(open: Float, progress: Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = 2.5.dp.toPx()
        val r = size.minDimension / 2f - stroke
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(Color.White.copy(alpha = .08f), r, c, style = Stroke(stroke))
        drawArc(MGold, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(stroke, cap = StrokeCap.Round))
        drawBreathPetals(c, r - 22.dp.toPx(), open)
    }
}

/** The one thing to do on a screen: polished gold. */
@Composable
internal fun UnrotGoldButton(text: String, modifier: Modifier = Modifier, icon: Int? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        modifier.fillMaxWidth().heightIn(min = 58.dp).alpha(if (enabled) 1f else .35f).touchLift(interaction, 0.965f, CircleShape, glow = 0.34f)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(MGoldHi, Color(0xFFE4C079), MGoldLo)))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .7f), Color.Transparent)), CircleShape)
            .then(if (enabled) Modifier.goldSheen() else Modifier)
            .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) { Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(26.dp)); Spacer(Modifier.width(10.dp)) }
        Text(text, style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.5.sp, fontWeight = FontWeight.Bold), color = Color(0xFF1C1404),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The other choice: stone, lit from above. */
@Composable
internal fun UnrotStoneButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(
        modifier.fillMaxWidth().heightIn(min = 54.dp).alpha(if (enabled) 1f else .35f).touchLift(interaction, 0.965f, CircleShape)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color(0xFF2A2A2E), Color(0xFF1B1B1E))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .12f), Color.Transparent)), CircleShape)
            .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold), color = Color(0xFFF5F1E9),
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** The shield whole inside its gold ring, in warm light: the mark of a page that stayed closed. */
@Composable
internal fun ShieldInRing(modifier: Modifier = Modifier) {
    Box(modifier.size(150.dp).drawBehind {
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFF0A070).copy(alpha = .26f), Color.Transparent), center = c, radius = size.width * 1.1f), size.width * 1.1f, c)
        val w = 6.dp.toPx(); val r = size.minDimension / 2f - w
        drawCircle(MGold.copy(alpha = .30f), r + 3.dp.toPx(), c, style = Stroke(w + 6.dp.toPx()))
        drawCircle(Brush.sweepGradient(listOf(MGoldLo, MGoldHi, MGold, MGoldLo), c), r, c, style = Stroke(w))
    }, contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.unrot_3d_shield), contentDescription = null, modifier = Modifier.size(84.dp))
    }
}

