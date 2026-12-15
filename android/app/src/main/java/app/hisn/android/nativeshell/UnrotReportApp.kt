package app.hisn.android.nativeshell

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.BuildConfig
import app.hisn.android.R
import app.hisn.core.AdultApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * Report an app (design/unlure-report-app-2026-12-12): someone sees adult content in an app, finds
 * it in a search of their own apps, and it is blocked on this phone at once (their own "always
 * blocked" list, so it works offline and follows the lock like every other rule). The report to
 * Unlure is the app's name and package only, sent by the person's own email app; we review it and
 * add it to blocklist/adult_apps.txt, which every phone gets with the next signed list.
 */

private const val REPORT_ADDRESS = "info@unlure.app"
private const val NEW_DAYS = 7L

private class ReportCandidate(val packageName: String, val label: String, val installedAt: Long)

/** The apps a person may report: launchable, never Unlure or a phone's core app. Newest first in a group. */
private fun reportCandidates(context: android.content.Context): List<ReportCandidate> {
    val manager = context.packageManager
    return installedApps(context).filter {
        // Unlure itself, its test copies and the Islamic edition are never something to report.
        it.packageName !in AdultApps.NEVER && !it.packageName.startsWith("app.hisn.") && !it.packageName.startsWith("app.unlure")
    }.map { app ->
        val installed = runCatching { manager.getPackageInfo(app.packageName, 0).firstInstallTime }.getOrDefault(0L)
        ReportCandidate(app.packageName, app.label, installed)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UnrotReportAppSheet(state: HisnState, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val snackbar = LocalHisnSnackbar.current
    val apps by produceState<List<ReportCandidate>?>(null) {
        value = withContext(Dispatchers.IO) { reportCandidates(context) }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var reported by rememberSaveable { mutableStateOf(false) }
    val seen = remember { mutableStateListOf<Int>() }
    var send by rememberSaveable { mutableStateOf(true) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val gold = MaterialTheme.colorScheme.primary
    val noMail = stringResource(R.string.rp_no_mail)

    GlassSheet(onDismiss) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val list = apps
            val pick = list?.firstOrNull { it.packageName == chosen }
            if (!reported || pick == null) {
                Text(stringResource(R.string.rp_title), style = MaterialTheme.typography.headlineSmall.storySerif(),
                    modifier = Modifier.semantics { heading() })
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text(stringResource(R.string.rp_search)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = muted) },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = gold, unfocusedBorderColor = Color.White.copy(alpha = .12f)),
                    modifier = Modifier.fillMaxWidth()
                )
                val needle = query.trim().lowercase()
                val shown = list.orEmpty().filter { needle.isEmpty() || it.label.lowercase().contains(needle) || it.packageName.contains(needle) }
                val since = System.currentTimeMillis() - NEW_DAYS * 86_400_000L
                val fresh = if (needle.isEmpty()) shown.filter { it.installedAt >= since }.sortedByDescending { it.installedAt }.take(5) else emptyList()
                val rest = shown.filter { it !in fresh }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    if (list == null) item { Text("…", color = muted, modifier = Modifier.padding(12.dp)) }
                    else if (shown.isEmpty()) item { Text(stringResource(R.string.rp_none), color = muted, modifier = Modifier.padding(12.dp)) }
                    if (fresh.isNotEmpty()) item { GroupLabel(stringResource(R.string.rp_new)) }
                    items(fresh, key = { "n" + it.packageName }) { app ->
                        AppChoice(app, app.packageName == chosen, state.isAppBlocked(app.packageName)) { haptics.tick(); chosen = app.packageName }
                    }
                    if (fresh.isNotEmpty() && rest.isNotEmpty()) item { GroupLabel(stringResource(R.string.rp_all)) }
                    items(rest, key = { it.packageName }) { app ->
                        AppChoice(app, app.packageName == chosen, state.isAppBlocked(app.packageName)) { haptics.tick(); chosen = app.packageName }
                    }
                }
                if (pick != null) GoldButton(stringResource(R.string.rp_report, pick.label)) {
                    haptics.confirm()
                    // Blocked here first: the report is a request to us, the block is the person's own rule.
                    state.setAppBlocked(pick.packageName, true)
                    reported = true
                }
            } else {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(68.dp).border(2.dp, gold, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = gold, modifier = Modifier.size(34.dp))
                    }
                    Text(stringResource(R.string.rp_done_title), style = MaterialTheme.typography.headlineSmall.storySerif(),
                        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp).semantics { heading() })
                    Text(stringResource(R.string.rp_done_body, pick.label), style = MaterialTheme.typography.bodyMedium,
                        color = muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                }
                GroupLabel(stringResource(R.string.rp_seen))
                val kinds = listOf(R.string.rp_seen_videos, R.string.rp_seen_pictures, R.string.rp_seen_ads, R.string.rp_seen_links)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    kinds.forEach { kind ->
                        UnrotChip(stringResource(kind), kind in seen) { haptics.tick(); if (kind in seen) seen.remove(kind) else seen.add(kind) }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFF1A1915))
                        .clickable(role = Role.Switch) { send = !send }.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.rp_send), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                        Text(stringResource(R.string.rp_send_body), style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                    UnrotSwitch(send) { send = it }
                }
                val seenWords = kinds.filter { it in seen }.map { context.getString(it) }
                GoldButton(stringResource(R.string.rp_done)) {
                    haptics.confirm()
                    if (send) {
                        // Only the app: its name, package and what kind of thing was seen. No account, no device id.
                        val body = "App: ${pick.label}\nPackage: ${pick.packageName}\n" +
                            (if (seenWords.isNotEmpty()) "Seen: ${seenWords.joinToString(", ")}\n" else "") +
                            "Unlure ${BuildConfig.VERSION_NAME}"
                        val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$REPORT_ADDRESS")).apply {
                            putExtra(Intent.EXTRA_EMAIL, arrayOf(REPORT_ADDRESS))
                            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.rp_mail_subject, pick.label))
                            putExtra(Intent.EXTRA_TEXT, body)
                        }
                        runCatching { context.startActivity(mail) }.onFailure { snackbar(HisnMessage(noMail)) }
                    }
                    onDismiss()
                }
            }
        }
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp))
}

@Composable
private fun AppChoice(app: ReportCandidate, picked: Boolean, blocked: Boolean, onClick: () -> Unit) {
    val gold = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
            .then(if (picked) Modifier.background(gold.copy(alpha = .12f)).border(1.dp, gold.copy(alpha = .5f), RoundedCornerShape(14.dp)) else Modifier)
            .clickable(role = Role.RadioButton, onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AppIcon(app.packageName, 36.dp)
        Text(app.label, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        when {
            picked -> Icon(Icons.Rounded.Check, contentDescription = null, tint = gold)
            blocked -> Text(stringResource(R.string.rp_blocked_mark), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
