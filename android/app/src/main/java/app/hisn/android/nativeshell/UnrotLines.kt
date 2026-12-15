package app.hisn.android.nativeshell

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import app.hisn.core.BookLines

/**
 * Lines from books (assets/lines/lines.tsv in the general flavor): one on Today, all of them on
 * their own page with topics and search. Every line is the book's own wording, checked letter for
 * letter by tools/unlure-lines/check_lines.py; the app never edits one.
 */
internal object UnrotLines {
    @Volatile private var cached: BookLines? = null
    @Volatile private var about: Map<String, String> = emptyMap()
    @Volatile private var missing = false

    /** The id of a line to open once when the lines page next shows (set from the widget's tap). */
    @Volatile var openOnce: String? = null

    /** Moves when a line is saved, hidden or brought back, so every place showing lines reads again. */
    val version = mutableIntStateOf(0)

    /** The bundled lines, read once; null in a build without them (the Islamic edition). */
    fun load(context: Context): BookLines? {
        cached?.let { return it }
        if (missing) return null
        val assets = context.applicationContext.assets
        return runCatching {
            assets.open("lines/lines.tsv").use { BookLines.parse(String(it.readBytes(), Charsets.UTF_8)) }
        }.onFailure { missing = true }.getOrNull()?.also {
            about = runCatching { assets.open("lines/about.tsv").use { a -> BookLines.parseAbout(String(a.readBytes(), Charsets.UTF_8)) } }.getOrDefault(emptyMap())
            cached = it
        }
    }

    /** One sentence about the book, in Unlure's words; null when there is none. */
    fun about(book: BookLines.Book): String? = about[book.key]

    fun topicName(topic: String): Int = when (topic) {
        "urge" -> R.string.ln_t_urge
        "habit" -> R.string.ln_t_habit
        "time" -> R.string.ln_t_time
        "focus" -> R.string.ln_t_focus
        "self" -> R.string.ln_t_self
        else -> R.string.ln_t_fall
    }

    /** "Seneca, Moral Letters to Lucilius" */
    fun byline(context: Context, line: BookLines.Line): String =
        context.getString(R.string.ln_byline, line.book.author, line.book.title)

    fun share(context: Context, line: BookLines.Line) {
        val text = "“" + line.text + "”\n— " + byline(context, line)
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        runCatching { context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    // What the person keeps and what they never want to see again. On the phone only.
    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("unlure_lines", Context.MODE_PRIVATE)

    /** Saved line ids, the newest save first. */
    fun saved(context: Context): List<String> =
        prefs(context).getString("saved", "").orEmpty().split('\n').filter { it.isNotEmpty() }

    /** Ids of the lines marked "Not for me": they leave Today, the hard moment and the list. */
    fun hidden(context: Context): Set<String> = prefs(context).getStringSet("hidden", emptySet()).orEmpty().toSet()

    fun isSaved(context: Context, line: BookLines.Line) = line.id in saved(context)

    fun setSaved(context: Context, line: BookLines.Line, on: Boolean) {
        val next = (if (on) listOf(line.id) else emptyList()) + saved(context).filter { it != line.id }
        prefs(context).edit().putString("saved", next.joinToString("\n")).apply()
        version.intValue++
    }

    /** "Not for me": the line goes, and with it its place among the saved. */
    fun hide(context: Context, line: BookLines.Line) {
        prefs(context).edit()
            .putStringSet("hidden", hidden(context) + line.id)
            .putString("saved", saved(context).filter { it != line.id }.joinToString("\n"))
            .apply()
        version.intValue++
        app.hisn.android.LinesWidget.update(context)
    }

    fun showHidden(context: Context) {
        prefs(context).edit().remove("hidden").apply()
        version.intValue++
        app.hisn.android.LinesWidget.update(context)
    }

    /** A brief line for a hard moment ("urge") or after a slip ("fall"); the next one each time it is asked. */
    fun momentLine(context: Context, topic: String): BookLines.Line? {
        val lib = load(context) ?: return null
        val turn = prefs(context).getLong("turn_$topic", 0L)
        prefs(context).edit().putLong("turn_$topic", turn + 1).apply()
        return lib.forMoment(topic, turn, hidden(context))
    }
}

/** Today's line: the words, then who wrote them. Tapping opens the line: save it, share it, send it away, or see them all. */
@Composable
internal fun TodayBookLine(line: BookLines.Line, modifier: Modifier = Modifier, onAll: () -> Unit) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(22.dp)
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    if (open) BookLineSheet(line, all = stringResource(R.string.ln_all_lines), onAll = { open = false; onAll() }) { open = false }
    Column(
        modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(scheme.surfaceContainer)
            .clickable(role = Role.Button) { open = true }.padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(painterResource(R.drawable.unrot_3d_book), contentDescription = null, modifier = Modifier.size(22.dp))
            Text(stringResource(R.string.ln_today), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
        }
        Text("“" + line.text + "”", style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 19.sp, lineHeight = 26.sp))
        Text(UnrotLines.byline(context, line), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = scheme.onSurfaceVariant)
    }
}

/**
 * One line, opened: the words, the book in one sentence, then Save, Share and "Not for me".
 * [all] is the quiet link under them ("All lines" from Today, "More from this book" on the page).
 */
@Composable
internal fun BookLineSheet(line: BookLines.Line, all: String?, onAll: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val saved = remember(line, UnrotLines.version.intValue) { UnrotLines.isSaved(context, line) }
    val ink = LocalContentColor.current
    GlassSheet(onDismiss = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("“" + line.text + "”", style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 20.sp, lineHeight = 28.sp))
            Text(UnrotLines.byline(context, line), style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = .8f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                line.topics.firstOrNull()?.let { topic ->
                    Text(stringResource(UnrotLines.topicName(topic)), style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                        color = LineGold, modifier = Modifier.border(1.dp, LineGold.copy(alpha = .4f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp))
                }
                Text(if (line.book.translator.isEmpty()) line.place else stringResource(R.string.ln_place_tr, line.place, line.book.translator),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontStyle = FontStyle.Italic), color = ink.copy(alpha = .6f))
            }
            UnrotLines.about(line.book)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp), color = ink.copy(alpha = .6f))
            }
            UnrotGoldButton(stringResource(if (saved) R.string.ln_saved else R.string.ln_save), Modifier.padding(top = 10.dp).testTag("line-save")) {
                haptics.confirm(); UnrotLines.setSaved(context, line, !saved)
            }
            UnrotStoneButton(stringResource(R.string.ln_share)) { haptics.tap(); UnrotLines.share(context, line) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (all != null) SheetLink(all, Modifier.weight(1f)) { haptics.nav(); onAll() }
                SheetLink(stringResource(R.string.ln_hide), Modifier.weight(1f).testTag("line-hide")) { haptics.tap(); UnrotLines.hide(context, line); onDismiss() }
            }
        }
    }
}

@Composable
private fun SheetLink(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp), color = LocalContentColor.current.copy(alpha = .7f),
            textAlign = TextAlign.Center)
    }
}

/**
 * A line for the hard moment, on the page that kept an adult page closed: its own gold-lined card
 * with the book, the words, who wrote them, and a quiet Save.
 */
@Composable
internal fun MomentBookLine(line: BookLines.Line, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val saved = remember(line, UnrotLines.version.intValue) { UnrotLines.isSaved(context, line) }
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(LineGold.copy(alpha = .07f)).border(1.dp, LineGold.copy(alpha = .28f), shape)
            .padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(painterResource(R.drawable.unrot_3d_book), contentDescription = null, modifier = Modifier.size(22.dp))
            Text(stringResource(R.string.ln_today), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f))
            Box(
                Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { haptics.confirm(); UnrotLines.setSaved(context, line, !saved) }
                    .padding(horizontal = 12.dp).testTag("moment-save"),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(if (saved) R.string.ln_saved else R.string.ln_save), style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp), color = LineGold)
            }
        }
        Text("“" + line.text + "”", style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 19.sp, lineHeight = 27.sp),
            modifier = Modifier.padding(end = 10.dp))
        Text(UnrotLines.byline(context, line), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Every line: topics as chips (Saved among them once something is saved), a search over words, authors and books, then the lines. */
@Composable
internal fun UnrotLinesPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val lib = remember { UnrotLines.load(context) }
    // On Free the two topics a hard moment needs stay open; the rest of the library opens with the key (PlusGate.LIBRARY).
    val locked = remember(UnrotPlus.version.intValue) { PlusKeys.locked(context, app.hisn.core.PlusGate.Feature.LIBRARY) }
    var keyFor by remember { mutableStateOf<app.hisn.core.PlusGate.Feature?>(null) }
    PlusKeySheet(keyFor) { keyFor = null }
    var topic by rememberSaveable(locked) { mutableStateOf(if (locked) "urge" else "") }
    var query by rememberSaveable { mutableStateOf("") }
    // "More from this book": one book's lines, until the chip is tapped away.
    var book by rememberSaveable { mutableStateOf("") }
    var openId by rememberSaveable { mutableStateOf(UnrotLines.openOnce.orEmpty().also { UnrotLines.openOnce = null }) }
    val kept = UnrotLines.version.intValue
    val saved = remember(kept) { UnrotLines.saved(context) }
    val hidden = remember(kept) { UnrotLines.hidden(context) }
    if (topic == SAVED && saved.isEmpty()) topic = if (locked) "urge" else ""
    val shown = remember(lib, topic, query, book, kept) {
        when {
            lib == null -> emptyList()
            book.isNotEmpty() -> lib.fromBook(book).filter { it.id !in hidden }
            topic == SAVED -> lib.filter("", query, hidden).let { found -> lib.saved(saved).filter { it in found } }
            else -> lib.filter(topic, query, hidden)
        }
    }
    lib?.byId(openId)?.let { line ->
        val more = !locked && book.isEmpty() && lib.fromBook(line.book.key).size > 1
        BookLineSheet(line, all = if (more) stringResource(R.string.ln_more_book) else null,
            onAll = { book = line.book.key; openId = "" }) { openId = "" }
    }
    UnrotPage(back = stringResource(R.string.tab_today), title = stringResource(R.string.ln_title), sub = null, onBack = onBack) {
        if (!locked && book.isEmpty()) item(key = "search") {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(60) },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.ln_search)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) {
                    { IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.ln_clear)) } }
                } else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            )
        }
        item(key = "topics") {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val chipColors = FilterChipDefaults.filterChipColors(selectedContainerColor = chosenFill(), selectedLabelColor = MaterialTheme.colorScheme.onSurface)
                val one = lib?.books?.firstOrNull { it.key == book }
                if (one != null) {
                    // One book is open: its title is the only chip, and a tap goes back to every line.
                    FilterChip(
                        selected = true,
                        onClick = { haptics.tick(); book = "" },
                        label = { Text(one.title) },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.ln_all), modifier = Modifier.size(18.dp)) },
                        colors = chipColors
                    )
                } else (listOf("") + (if (saved.isNotEmpty()) listOf(SAVED) else emptyList()) + BookLines.TOPICS.toList()).forEach { key ->
                    val closed = locked && key != SAVED && !app.hisn.core.PlusGate.freeTopic(key)
                    FilterChip(
                        selected = topic == key,
                        onClick = { haptics.tick(); if (closed) keyFor = app.hisn.core.PlusGate.Feature.LIBRARY else topic = key },
                        label = { Text(stringResource(if (key.isEmpty()) R.string.ln_all else if (key == SAVED) R.string.ln_saved else UnrotLines.topicName(key))) },
                        trailingIcon = if (closed) { { PlusKeyBadge(size = 18.dp) } } else null,
                        colors = chipColors
                    )
                }
            }
        }
        if (shown.isEmpty()) item(key = "none") {
            Text(stringResource(R.string.ln_none), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 24.dp))
        }
        items(shown.size, key = { "line-" + shown[it].index }) { i ->
            BookLineCard(shown[i], shown[i].id in saved, Modifier.padding(top = 10.dp).testTag("line-card")) { haptics.tap(); openId = shown[i].id }
        }
        if (hidden.isNotEmpty() && book.isEmpty()) item(key = "hidden") {
            Box(
                Modifier.fillMaxWidth().padding(top = 14.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { haptics.tap(); UnrotLines.showHidden(context) }.testTag("lines-show-hidden"),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.ln_show_hidden), style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private const val SAVED = "saved"
private val LineGold = androidx.compose.ui.graphics.Color(0xFFE7C684)

@Composable
private fun BookLineCard(line: BookLines.Line, saved: Boolean, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(20.dp)
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(scheme.surfaceContainer)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(line.text, style = MaterialTheme.typography.bodyLarge.storySerif().copy(fontSize = 17.sp, lineHeight = 24.sp))
        Text(UnrotLines.byline(context, line), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = scheme.onSurfaceVariant)
        val where = if (line.book.translator.isEmpty()) line.place
            else stringResource(R.string.ln_place_tr, line.place, line.book.translator)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(where, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, fontStyle = FontStyle.Italic),
                color = scheme.onSurfaceVariant.copy(alpha = .75f), modifier = Modifier.weight(1f))
            if (saved) Text(stringResource(R.string.ln_saved), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp), color = scheme.primary)
        }
    }
}
