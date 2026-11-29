package app.hisn.android.nativeshell

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Today as a lit room (design/unrot-premium-2026-11-26-core): the jar stands on a stone ledge under
 * a lamp, growth is one thin line, the four tools stand on a brass shelf, and rows are slabs lit
 * from above. Unrot only. The room is drawn at night (dark theme); Ivory keeps its plain page.
 */

private val Brass = Color(0xFFE7C684)
private val BrassHi = Color(0xFFF8E8C0)

/**
 * The lamp over the jar and the ledge it stands on. Drawn behind the jar's own box and past the
 * page's side padding ([bleed]), so the ledge runs from one screen edge to the other.
 */
@Composable
internal fun Modifier.roomLedge(bleed: Dp, night: Boolean): Modifier {
    if (!LocalDarkTheme.current) return this
    val lamp = if (night) Color(0xFF9DB4E8) else Brass
    return drawBehind {
        val b = bleed.toPx()
        val left = -b; val wide = size.width + 2 * b
        // the lamp: warm light gathered round the jar that is gone before it reaches the top of the page,
        // so the room has no edge under the status bar
        val reach = size.height * .40f + 36.dp.toPx()
        val heart = Offset(size.width / 2f, size.height * .40f)
        drawCircle(
            Brush.radialGradient(0f to lamp.copy(alpha = .26f), .45f to lamp.copy(alpha = .10f), 1f to Color.Transparent, center = heart, radius = reach),
            radius = reach, center = heart
        )
        // a soft shaft from above: a few shafts laid over each other, each a little wider and fainter,
        // so the light has no hard side
        for (k in 0 until 5) {
            val spread = k * .035f
            val shaft = androidx.compose.ui.graphics.Path().apply {
                moveTo(size.width * (.45f - spread * .4f), -36.dp.toPx()); lineTo(size.width * (.55f + spread * .4f), -36.dp.toPx())
                lineTo(size.width * (.74f + spread), size.height * .885f); lineTo(size.width * (.26f - spread), size.height * .885f); close()
            }
            drawPath(shaft, Brush.verticalGradient(0f to Color.Transparent, .3f to lamp.copy(alpha = .012f), 1f to lamp.copy(alpha = .026f), startY = -36.dp.toPx(), endY = size.height * .885f))
        }
        // the ledge: its top catches the lamp, its front face falls into the dark
        val y = size.height * .885f
        val top = 10.dp.toPx(); val deep = 78.dp.toPx()
        drawRect(
            Brush.horizontalGradient(0f to Color(0xFF16130F), .5f to Color(0xFF4A4034), 1f to Color(0xFF16130F), startX = left, endX = left + wide),
            topLeft = Offset(left, y), size = Size(wide, top)
        )
        drawRect(
            Brush.verticalGradient(0f to Color(0xFF211D18), .35f to Color(0xFF12100D), 1f to Color.Transparent, startY = y + top, endY = y + deep),
            topLeft = Offset(left, y + top), size = Size(wide, deep - top)
        )
        drawRect(
            Brush.horizontalGradient(listOf(Color.Transparent, BrassHi.copy(alpha = .55f), Color.Transparent), startX = left, endX = left + wide),
            topLeft = Offset(left, y - 1.dp.toPx()), size = Size(wide, 1.5.dp.toPx())
        )
        // the pool of light the jar stands in, lying on the ledge's top
        val pool = size.width * .34f
        drawOval(
            Brush.radialGradient(listOf(lamp.copy(alpha = .34f), Color.Transparent), center = Offset(size.width / 2f, y + top / 2), radius = pool),
            topLeft = Offset(size.width / 2f - pool, y), size = Size(pool * 2, top)
        )
    }
}

private val ShelfObject = 50.dp

/** A brass shelf: the tools stand on it as objects, with no tiles or rings behind them. */
@Composable
internal fun ToolShelf(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().drawBehind {
            val y = ShelfObject.toPx() + 4.dp.toPx(); val h = 8.dp.toPx()
            drawRoundRect(Color.Black.copy(alpha = .45f), Offset(6.dp.toPx(), y + h), Size(size.width - 12.dp.toPx(), 9.dp.toPx()), CornerRadius(9.dp.toPx()))
            drawRoundRect(
                Brush.verticalGradient(0f to Color(0xFFD9B56F), .22f to Color(0xFF8D6A2C), .34f to Color(0xFF2A2218), 1f to Color(0xFF151310), startY = y, endY = y + h),
                Offset(0f, y), Size(size.width, h), CornerRadius(3.dp.toPx())
            )
        },
        content = content
    )
}

@Composable
internal fun RowScope.ShelfTool(res: Int, label: String, lit: Boolean = false, onClick: () -> Unit) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        Modifier.weight(1f).touchLift(interaction, 0.90f).clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(ShelfObject + 4.dp), contentAlignment = Alignment.BottomCenter) {
            if (lit) Box(Modifier.size(ShelfObject).background(Brush.radialGradient(listOf(Brass.copy(alpha = .45f), Color.Transparent))))
            Image(painterResource(res), contentDescription = null, modifier = Modifier.size(ShelfObject))
        }
        Text(
            label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = if (lit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 17.dp, bottom = 4.dp)
        )
    }
}

/** A slab lit from above: an object, one bold line, an optional quiet line. Without [onClick] it is a statement, not a button. */
@Composable
internal fun TodaySlab(icon: Int, title: String, body: String?, modifier: Modifier = Modifier, onClick: (() -> Unit)?) {
    val shape = RoundedCornerShape(22.dp)
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        modifier.fillMaxWidth().touchLift(interaction, 0.975f, shape).unrotFrame(shape).clip(shape).background(scheme.surfaceContainer)
            .then(if (onClick != null) Modifier.clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(38.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (body != null) Text(body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (onClick != null) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = scheme.onSurfaceVariant)
    }
}

/** A band of light that crosses a gold button now and then, as polished metal catches a lamp. Still with Reduce Motion. */
@Composable
internal fun Modifier.goldSheen(): Modifier {
    if (LocalReduceMotion.current) return this
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "sheen")
    val p = t.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(6500, easing = androidx.compose.animation.core.LinearEasing)),
        label = "p"
    )
    return drawWithContent {
        drawContent()
        // the sweep takes the last fifth of each turn; the rest of the time the button is at rest
        val k = ((p.value - .8f) / .2f)
        if (k > 0f) {
            val x = -size.width * .3f + size.width * 1.6f * k
            drawRect(
                Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = .42f), Color.Transparent),
                    start = Offset(x - size.width * .16f, 0f), end = Offset(x + size.width * .16f, size.height))
            )
        }
    }
}

/** Dew on the dome: one drop for each pause taken today, up to six, each glinting in its own time. */
@Composable
internal fun DewDrops(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    val reduce = LocalReduceMotion.current
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "dew")
    val p = t.animateFloat(0f, 6.2832f, androidx.compose.animation.core.infiniteRepeatable(
        androidx.compose.animation.core.tween(5200, easing = androidx.compose.animation.core.LinearEasing)), label = "p")
    val spots = remember { listOf(.40f to .33f, .59f to .29f, .35f to .47f, .63f to .44f, .47f to .24f, .56f to .53f) }
    androidx.compose.foundation.Canvas(modifier) {
        spots.take(count.coerceAtMost(6)).forEachIndexed { i, (fx, fy) ->
            val k = if (reduce) .6f else .5f + .5f * kotlin.math.sin(p.value + i * 1.3f)
            val c = Offset(size.width * fx, size.height * fy); val r = (3.2f + .7f * k).dp.toPx()
            drawCircle(Brush.radialGradient(listOf(BrassHi.copy(alpha = .30f + .25f * k), Color.Transparent), center = c, radius = r * 2.6f), r * 2.6f, c)
            drawOval(Brush.radialGradient(listOf(Color.White.copy(alpha = .95f), BrassHi.copy(alpha = .55f + .3f * k), Color.Transparent),
                center = Offset(c.x - r * .25f, c.y - r * .35f), radius = r * 1.3f), topLeft = Offset(c.x - r, c.y - r * 1.25f), size = Size(r * 2, r * 2.5f))
        }
    }
}
