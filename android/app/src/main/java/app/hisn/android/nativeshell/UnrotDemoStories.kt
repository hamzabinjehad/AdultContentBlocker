package app.hisn.android.nativeshell

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import kotlin.math.roundToInt

/*
 * "See it work", rebuilt (27 Nov 2026): each of the three demos is a small film that plays by itself
 * inside a phone. The brass hand does what the person would do, and Unrot answers with its own
 * screen, drawn with the same parts the real screens use (the breath flower, the gold button, the
 * brass objects) at their real size and then scaled down. The legend under it lights the line that
 * is happening now. With reduced motion it rests on the moment that matters. Unrot only.
 */

private val DGold = Color(0xFFE7C684)
private val DGoldHi = Color(0xFFF8E8C0)
private val DInk = Color(0xFFF5F1E9)
private val DMut = Color(0xFFA9A399)
private const val FRAME_W = 196
private const val FRAME_H = 344
private const val INNER_W = 343
private const val INNER_H = 602

private fun ramp(from: Float, to: Float, p: Float): Float { val c = ((p - from) / (to - from)).coerceIn(0f, 1f); return c * c * (3f - 2f * c) }

/**
 * Plays demo [page] (0 an adult page closes, 1 feed closes, 2 a breath first, 3 the night) and returns
 * which legend line is happening, 0..2.
 */
@Composable
internal fun DemoStory(shown: Int, reason: String = "", apps: List<String> = emptyList()): Pair<Int, Int> {
    // Round 4: the adult page has its own film with the prototype's timings (UnrotSetup3Round4C.kt).
    if (shown == 0) return S3AdultFilm(reason) to 0
    // The three feed films keep their own numbers (0..2); the adult page is the new first one.
    val page = shown - 1
    val reduce = LocalReduceMotion.current
    val t = rememberInfiniteTransition(label = "demo")
    // One loop is 8.4 s (prototype); four loops in a row, so the breath film can name a new app each loop.
    val loops = apps.size.coerceAtLeast(1)
    val clock by t.animateFloat(0f, loops.toFloat(), infiniteRepeatable(tween(8400 * loops, easing = LinearEasing)), label = "p")
    val loop = if (reduce) 0 else clock.toInt().coerceIn(0, loops - 1)
    val raw = clock - clock.toInt()
    val app = apps.getOrNull(loop).orEmpty()
    val p = if (reduce) (if (page == 1) .60f else .70f) else raw
    val marks = when (page) { -1 -> floatArrayOf(.36f, .72f); 0 -> floatArrayOf(.22f, .58f); 1 -> floatArrayOf(.22f, .72f); else -> floatArrayOf(.34f, .60f) }
    val step = if (p < marks[0]) 0 else if (p < marks[1]) 1 else 2
    val shape = RoundedCornerShape(30.dp)
    Box(Modifier.fillMaxWidth().height((FRAME_H + 6).dp).clearAndSetSemantics { }, contentAlignment = Alignment.TopCenter) {
        Box(Modifier.width(FRAME_W.dp).height(FRAME_H.dp).drawBehind {
            drawCircle(Brush.radialGradient(listOf(DGold.copy(alpha = .16f), Color.Transparent), radius = size.height * .8f), size.height * .8f)
        }.unrotFrame(shape).clip(shape).background(Color(0xFF0B0B0D))) {
            // The scene at the app's real size, scaled into the little phone.
            Box(Modifier.align(Alignment.Center).requiredSize(INNER_W.dp, INNER_H.dp).graphicsLayer {
                scaleX = FRAME_W / INNER_W.toFloat(); scaleY = scaleX
                alpha = if (reduce) 1f else ramp(0f, .04f, p) * (1f - ramp(.95f, 1f, p))
            }) {
                when (page) { -1 -> AdultPageCloses(p); 0 -> FeedCloses(p); 1 -> BreathFirst(p, app); else -> NightFalls(p) }
            }
            if (!reduce) when (page) {
                -1 -> StoryHand(.50f, .075f, ramp(.04f, .10f, p) * (1f - ramp(.18f, .24f, p)), ramp(.11f, .14f, p) * (1f - ramp(.16f, .19f, p)), (p - .14f) / .10f)
                0 -> StoryHand(.66f, .075f, ramp(.05f, .12f, p) * (1f - ramp(.20f, .26f, p)), ramp(.13f, .16f, p) * (1f - ramp(.18f, .21f, p)), (p - .16f) / .10f)
                1 -> {
                    StoryHand(.27f, .40f, ramp(.04f, .11f, p) * (1f - ramp(.19f, .24f, p)), ramp(.12f, .15f, p) * (1f - ramp(.17f, .20f, p)), (p - .15f) / .10f)
                    StoryHand(.50f, .80f, ramp(.78f, .84f, p) * (1f - ramp(.92f, .96f, p)), ramp(.85f, .88f, p) * (1f - ramp(.90f, .93f, p)), (p - .88f) / .08f)
                }
                else -> StoryHand(.27f, .44f, ramp(.62f, .68f, p) * (1f - ramp(.80f, .86f, p)), ramp(.69f, .72f, p) * (1f - ramp(.74f, .77f, p)), (p - .72f) / .10f)
            }
        }
    }
    return step to loop
}

/** The brass finger at a place in the little phone ([fx], [fy] of its size): how far it has come in, how hard it presses, and the ring from its touch. */
@Composable
private fun StoryHand(fx: Float, fy: Float, come: Float, press: Float, ring: Float) {
    if (come <= 0f) return
    val hand = 46
    Box(Modifier.offset { IntOffset(((fx * FRAME_W - TipX * hand).dp.toPx() + (1f - come) * 20.dp.toPx()).roundToInt(), ((fy * FRAME_H - TipY * hand).dp.toPx() + (1f - come) * 26.dp.toPx()).roundToInt()) }
        .size(hand.dp).graphicsLayer { alpha = come.coerceIn(0f, 1f) }.drawBehind {
            val tip = Offset(size.width * TipX, size.height * TipY)
            if (ring in 0f..1f) drawCircle(DGoldHi.copy(alpha = .8f * (1f - ring)), 6.dp.toPx() + 22.dp.toPx() * ring, tip, style = Stroke(2.dp.toPx()))
            if (press > 0f) drawCircle(DGoldHi.copy(alpha = .35f * press), 10.dp.toPx(), tip)
        }) {
        Image(painterResource(R.drawable.unrot_3d_point), contentDescription = null, modifier = Modifier.fillMaxSize().graphicsLayer {
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(TipX, TipY); val s = 1f - .09f * press; scaleX = s; scaleY = s
        })
    }
}

// ── 0. An adult page opens. It closes before it loads. ──

/**
 * A browser address bar with a page that starts to load, and Unlure's calm closed page over it before
 * anything shows: the shield in a gold ring, the words, and the way to a breath. Nothing of the page
 * itself is ever drawn.
 */
@Composable
private fun AdultPageCloses(p: Float) {
    val load = ramp(.16f, .30f, p)
    val closed = ramp(.28f, .36f, p)
    val reason = ramp(.40f, .50f, p)
    val breathe = ramp(.52f, .62f, p)
    Box(Modifier.fillMaxSize().background(Color(0xFF101012))) {
        Column(Modifier.fillMaxSize()) {
            // the address bar, with no address: what the page was is never shown
            Box(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 30.dp).height(46.dp)
                .background(Color.White.copy(alpha = .09f), RoundedCornerShape(23.dp)), contentAlignment = Alignment.CenterStart) {
                Text(stringResource(R.string.demo_0_bar), style = MaterialTheme.typography.bodyLarge, color = DMut, modifier = Modifier.padding(horizontal = 20.dp))
            }
            Box(Modifier.padding(top = 10.dp).fillMaxWidth(load * .55f).height(3.dp).background(DGold.copy(alpha = .7f)))
            // the page that never arrives: blank grey blocks
            Column(Modifier.padding(22.dp).graphicsLayer { alpha = .5f * load }, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.fillMaxWidth().height(170.dp).background(Color.White.copy(alpha = .06f), RoundedCornerShape(14.dp)))
                Box(Modifier.fillMaxWidth(.8f).height(14.dp).background(Color.White.copy(alpha = .06f), RoundedCornerShape(7.dp)))
                Box(Modifier.fillMaxWidth(.6f).height(14.dp).background(Color.White.copy(alpha = .06f), RoundedCornerShape(7.dp)))
            }
        }
        if (closed > 0f) Column(
            Modifier.fillMaxSize().graphicsLayer { alpha = closed }.background(Color(0xFF060607)).drawBehind {
                drawCircle(Brush.radialGradient(listOf(DGold.copy(alpha = .20f), Color.Transparent), center = Offset(size.width / 2f, size.height * .36f), radius = size.width * .7f), size.width * .7f, Offset(size.width / 2f, size.height * .36f))
            }.padding(horizontal = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            Box(Modifier.size(150.dp).graphicsLayer { val s = .9f + .1f * closed; scaleX = s; scaleY = s }.drawBehind {
                drawCircle(DGold.copy(alpha = .85f), size.minDimension / 2f - 3.dp.toPx(), style = Stroke(3.dp.toPx()))
            }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.unrot_3d_shield), contentDescription = null, modifier = Modifier.size(104.dp))
            }
            Text(stringResource(R.string.demo_0_closed), style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 32.sp, fontWeight = FontWeight.Normal),
                color = DInk, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 22.dp))
            Text(stringResource(R.string.demo_0_wave), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 21.sp, lineHeight = 29.sp, fontWeight = FontWeight.Normal),
                color = DGoldHi, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp).graphicsLayer { alpha = reason; translationY = (1f - reason) * 10.dp.toPx() })
            // the way to a breath, drawn as an outline so the real gold button below stays the only one
            Box(Modifier.padding(top = 30.dp).fillMaxWidth().height(56.dp).graphicsLayer { alpha = breathe }
                .drawBehind { drawRoundRect(DGold, style = Stroke(2.dp.toPx()), cornerRadius = CornerRadius(28.dp.toPx())) },
                contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.demo_0_breathe), style = MaterialTheme.typography.titleMedium, color = DGoldHi)
            }
        }
    }
}

// ── 1. You open the feed. It closes. ──

@Composable
private fun FeedCloses(p: Float) {
    val scroll = ramp(.20f, .50f, p)
    val closed = ramp(.50f, .58f, p)
    Box(Modifier.fillMaxSize().background(Color(0xFF101012))) {
        // another app's short-video feed, as plain shapes: it is not ours to draw in detail
        Canvas(Modifier.fillMaxSize()) {
            val h = size.height * .86f; val top = 54.dp.toPx()
            val colours = listOf(Color(0xFF3A2A22) to Color(0xFF7A4A32), Color(0xFF22303A) to Color(0xFF3D6276), Color(0xFF30263A) to Color(0xFF6A4A86))
            for (i in 0..2) {
                val y = top + i * (h + 10.dp.toPx()) - scroll * (h + 10.dp.toPx()) * 1.6f
                drawRoundRect(Brush.verticalGradient(listOf(colours[i].second, colours[i].first), y, y + h), Offset(8.dp.toPx(), y), Size(size.width - 16.dp.toPx(), h), CornerRadius(18.dp.toPx()))
                for (k in 0..3) drawCircle(Color.White.copy(alpha = .30f), 13.dp.toPx(), Offset(size.width - 34.dp.toPx(), y + h - (60 + k * 46).dp.toPx()))
                drawRoundRect(Color.White.copy(alpha = .35f), Offset(24.dp.toPx(), y + h - 56.dp.toPx()), Size(150.dp.toPx(), 10.dp.toPx()), CornerRadius(5.dp.toPx()))
                drawRoundRect(Color.White.copy(alpha = .22f), Offset(24.dp.toPx(), y + h - 36.dp.toPx()), Size(210.dp.toPx(), 8.dp.toPx()), CornerRadius(4.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xE6101012), Color.Transparent))).padding(top = 18.dp, bottom = 22.dp),
            horizontalArrangement = Arrangement.Center) {
            val tabs = stringResource(R.string.demo_tabs).split(" ")
            Text(tabs.firstOrNull().orEmpty(), color = Color.White.copy(alpha = .55f), style = MaterialTheme.typography.titleMedium)
            Text(tabs.drop(1).joinToString(" ").trim(), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 26.dp).drawBehind { drawRect(Color.White, Offset(0f, size.height + 6.dp.toPx()), Size(size.width, 3.dp.toPx())) })
        }
        // Unrot's own page comes up over it
        if (closed > 0f) Column(
            Modifier.fillMaxSize().graphicsLayer { translationY = (1f - closed) * size.height }.background(Color(0xFF060607)).drawBehind {
                drawCircle(Brush.radialGradient(listOf(DGold.copy(alpha = .22f), Color.Transparent), center = Offset(size.width / 2f, size.height * .30f), radius = size.width * .7f), size.width * .7f, Offset(size.width / 2f, size.height * .30f))
            }.padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            Image(painterResource(R.drawable.unrot_3d_pause), contentDescription = null, modifier = Modifier.size(120.dp))
            Text(stringResource(R.string.demo_feed_closed), style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 34.sp, fontWeight = FontWeight.Normal),
                color = DInk, modifier = Modifier.padding(top = 18.dp))
            Text(stringResource(R.string.demo_note), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 21.sp, lineHeight = 29.sp, fontWeight = FontWeight.Normal),
                color = DGoldHi, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
            Text(stringResource(R.string.demo_still_work), style = MaterialTheme.typography.bodyLarge, color = DMut, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 26.dp).graphicsLayer { alpha = ramp(.62f, .70f, p) })
        }
    }
}

// ── 2. You open the app. A breath first. ──

@Composable
private fun AppTile(art: Int, hot: Boolean, asleep: Float = 0f, modifier: Modifier = Modifier) {
    val grey = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    Image(painterResource(art), contentDescription = null, colorFilter = if (asleep > .5f) grey else null,
        modifier = modifier.size(74.dp).graphicsLayer { alpha = (if (hot) 1f else .62f) * (1f - .6f * asleep) })
}

@Composable
private fun HomeGrid(asleep: Float = 0f, awake: Float = 0f) {
    Column(Modifier.fillMaxSize().padding(top = 200.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(26.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(30.dp)) {
            AppTile(R.drawable.unrot_3d_appplay, hot = true, asleep = asleep)
            AppTile(R.drawable.unrot_3d_appcam, hot = false, asleep = asleep)
            AppTile(R.drawable.unrot_3d_globe, hot = false)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(30.dp)) {
            AppTile(R.drawable.unrot_3d_handset, hot = awake > 0f, modifier = Modifier.drawBehind { if (awake > 0f) drawCircle(DGold.copy(alpha = .30f * awake), size.width * .7f) })
            AppTile(R.drawable.unrot_3d_bell, hot = awake > 0f, modifier = Modifier.drawBehind { if (awake > 0f) drawCircle(DGold.copy(alpha = .30f * awake), size.width * .7f) })
            AppTile(R.drawable.unrot_3d_notebook, hot = false)
        }
    }
}

@Composable
private fun BreathFirst(p: Float, app: String = "") {
    val up = ramp(.20f, .27f, p)
    Box(Modifier.fillMaxSize().background(Color(0xFF101012))) {
        HomeGrid()
        if (up > 0f) Column(
            Modifier.fillMaxSize().graphicsLayer { alpha = up }.background(Color(0xFF060607)).padding(horizontal = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            // the same flower the real pause draws: it opens on the in-breath and closes on the out-breath
            val breathe = if (p < .50f) ramp(.27f, .50f, p) else 1f - ramp(.50f, .72f, p)
            val whole = ((p - .27f) / .45f).coerceIn(0f, 1f)
            Box(contentAlignment = Alignment.Center) {
                BreathFlower(.2f + .8f * breathe, whole, Modifier.size(250.dp))
                Text("${(10 - (whole * 3f).toInt()).coerceAtLeast(8)}", style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 24.sp), color = Color(0xFF3A2A08))
            }
            Text(stringResource(R.string.try_live_in), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 26.sp, fontWeight = FontWeight.Normal),
                color = DInk, modifier = Modifier.padding(top = 20.dp))
            Column(Modifier.padding(top = 30.dp).graphicsLayer { alpha = ramp(.70f, .76f, p) }, horizontalAlignment = Alignment.CenterHorizontally) {
                UnrotGoldButton(stringResource(R.string.try_live_close), Modifier.fillMaxWidth()) { }
                Text(if (app.isNotEmpty()) stringResource(R.string.s3_demo_open_app, app) else stringResource(R.string.demo_open_anyway), style = MaterialTheme.typography.bodyLarge, color = DMut, modifier = Modifier.padding(top = 14.dp))
            }
        }
    }
}

// ── 3. At night, the apps you chose sleep. ──

@Composable
private fun NightFalls(p: Float) {
    val night = ramp(.18f, .34f, p)
    val note = ramp(.72f, .79f, p)
    Box(Modifier.fillMaxSize().background(Color(0xFF101012))) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = night }.background(Brush.verticalGradient(listOf(Color(0xFF1B2140), Color(0xFF0B0D1A)))))
        Text(if (p < .18f) "21:59" else "22:00", style = MaterialTheme.typography.displayMedium.storySerif().copy(fontSize = 54.sp, fontWeight = FontWeight.Normal),
            color = DInk, modifier = Modifier.align(Alignment.TopCenter).padding(top = 46.dp))
        Image(painterResource(R.drawable.unrot_3d_moon), contentDescription = null,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 116.dp).size(64.dp).graphicsLayer { alpha = night; translationY = (1f - night) * 40.dp.toPx() })
        HomeGrid(asleep = night, awake = ramp(.60f, .68f, p) * (1f - ramp(.90f, .95f, p)))
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 42.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.demo_quiet), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 26.sp, fontWeight = FontWeight.Normal),
                color = DInk, modifier = Modifier.graphicsLayer { alpha = ramp(.34f, .42f, p) })
            Text(stringResource(R.string.demo_asleep), style = MaterialTheme.typography.bodyLarge, color = Color(0xFFC9CBE0), textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp).graphicsLayer { alpha = ramp(.38f, .46f, p) })
            Text(stringResource(R.string.demo_note), style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 18.sp, lineHeight = 25.sp), color = DGoldHi,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp).graphicsLayer { alpha = note; translationY = (1f - note) * 12.dp.toPx() })
        }
    }
}
