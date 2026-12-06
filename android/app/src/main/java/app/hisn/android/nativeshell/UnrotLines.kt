package app.hisn.android.nativeshell

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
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
    @Volatile private var missing = false

    /** The bundled lines, read once; null in a build without them (the Islamic edition). */
    fun load(context: Context): BookLines? {
        cached?.let { return it }
        if (missing) return null
        return runCatching {
            context.applicationContext.assets.open("lines/lines.tsv").use { BookLines.parse(String(it.readBytes(), Charsets.UTF_8)) }
        }.onFailure { missing = true }.getOrNull()?.also { cached = it }
    }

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
}

/** Today's line: the words, then who wrote them. Tapping opens every line. */
@Composable
internal fun TodayBookLine(line: BookLines.Line, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(22.dp)
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(scheme.surfaceContainer)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 18.dp, vertical = 16.dp),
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

/** Every line: topics as chips, a search over words, authors and books, then the lines. */
@Composable
internal fun UnrotLinesPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val lib = remember { UnrotLines.load(context) }
    var topic by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(lib, topic, query) { lib?.filter(topic, query).orEmpty() }
    UnrotPage(back = stringResource(R.string.tab_today), title = stringResource(R.string.ln_title), sub = null, onBack = onBack) {
        item(key = "search") {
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
                (listOf("") + BookLines.TOPICS.toList()).forEach { key ->
                    FilterChip(
                        selected = topic == key,
                        onClick = { haptics.tick(); topic = key },
                        label = { Text(stringResource(if (key.isEmpty()) R.string.ln_all else UnrotLines.topicName(key))) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = chosenFill(),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            }
        }
        if (shown.isEmpty()) item(key = "none") {
            Text(stringResource(R.string.ln_none), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 24.dp))
        }
        items(shown.size, key = { "line-" + shown[it].index }) { i ->
            BookLineCard(shown[i], Modifier.padding(top = 10.dp)) { haptics.tap(); UnrotLines.share(context, shown[i]) }
        }
    }
}

@Composable
private fun BookLineCard(line: BookLines.Line, modifier: Modifier = Modifier, onShare: () -> Unit) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(20.dp)
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(scheme.surfaceContainer)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.ln_share), onClick = onShare)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(line.text, style = MaterialTheme.typography.bodyLarge.storySerif().copy(fontSize = 17.sp, lineHeight = 24.sp))
        Text(UnrotLines.byline(context, line), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = scheme.onSurfaceVariant)
        val where = if (line.book.translator.isEmpty()) line.place
            else stringResource(R.string.ln_place_tr, line.place, line.book.translator)
        Text(where, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, fontStyle = FontStyle.Italic),
            color = scheme.onSurfaceVariant.copy(alpha = .75f))
    }
}
