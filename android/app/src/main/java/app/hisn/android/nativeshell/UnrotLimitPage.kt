package app.hisn.android.nativeshell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R

/** Minutes one − or + moves a daily limit (as the old page). */
private const val Step = 5

/**
 * Daily limits, Unlure's page (premium 25 Nov "editor"): the brass hourglass whole beside the title
 * and the on switch, then each limited app on a lit card with its time a day large in the serif,
 * what it used today, − and + (a protection lock only lets it tighten), and × to remove. A tap on
 * an app opens the exact minutes. Suggestions on a first visit, Add apps, and usage access as before.
 */
@Composable
internal fun UnrotLimitPage(state: HisnState, onAddApps: () -> Unit, onBack: () -> Unit) = UnrotNight {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val snackbar = LocalHisnSnackbar.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    var editing by remember { mutableStateOf<String?>(null) }
    var usageAccess by remember { mutableStateOf(Usage.hasAccess(context)) }
    LaunchedEffect(Unit) { usageAccess = Usage.hasAccess(context) }
    val limited = state.appLimits.keys.toList()
    val locked = state.lockRemainingMillis > 0L

    editing?.let { pkg ->
        MinutesDialog(
            appLabel = appLabel(context, pkg),
            initial = state.appLimit(pkg) ?: HisnState.DEFAULT_MINUTES,
            onDismiss = { editing = null },
            onConfirm = confirm@{ minutes ->
                val previous = state.appLimit(pkg)
                if (previous == minutes) { editing = null; return@confirm }
                if (!state.setAppLimit(pkg, minutes)) return@confirm
                editing = null
                haptics.confirm()
            }
        )
    }

    UnrotPage(stringResource(R.string.tab_protect), stringResource(R.string.shield_row_limits), null, onBack, bottom = {
        UnrotStoneButton(stringResource(R.string.bp_limit_add)) { haptics.tick(); onAddApps() }
    }) {
        item(key = "hero") {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp).s3Lit(22.dp).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                S3Obj(R.drawable.unlure_obj_hourglass, 64.dp)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.bp_limit_lede), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 18.sp, lineHeight = 23.sp), color = S3Ink)
                    Text(if (state.limit.on) stringResource(R.string.bp_limit_on, limited.size) else stringResource(R.string.bp_limit_off),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = S3Ink3)
                }
                UnrotSwitch(state.limit.on) { state.limit.set(it) }
            }
        }
        if (limited.isEmpty() && usageAccess) item(key = "suggest") { Box(Modifier.padding(top = 12.dp)) { UnrotLimitSuggestions(state) } }
        if (limited.isEmpty()) item(key = "empty") {
            Text(stringResource(R.string.bp_limit_empty), style = MaterialTheme.typography.bodyMedium, color = S3Ink3, modifier = Modifier.padding(top = 16.dp))
        }
        limited.forEach { pkg ->
            item(key = "app-$pkg") {
                val minutes = state.appLimit(pkg) ?: HisnState.DEFAULT_MINUTES
                val used = if (usageAccess) remember(pkg) { Usage.usedTodayMs(context, pkg) } else null
                val label = appLabel(context, pkg)
                Column(Modifier.fillMaxWidth().padding(top = 10.dp).s3Lit(20.dp)
                    .clickable(role = Role.Button) { haptics.tick(); editing = pkg }.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppIcon(pkg, 38.dp)
                        Column(Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold), color = S3Ink,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (used != null) stringResource(R.string.bp_limit_used, Usage.formatDuration(used)) else stringResource(R.string.bp_limit_a_day),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = S3Ink3)
                        }
                        Text(Wins.short(minutes * 60_000L), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 26.sp), color = S3Gold2)
                    }
                    if (used != null) {
                        val part = (used.toFloat() / (minutes * 60_000f)).coerceIn(0f, 1f)
                        Box(Modifier.fillMaxWidth().padding(top = 10.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = .08f))) {
                            if (part > 0f) Box(Modifier.fillMaxWidth(part).height(4.dp).clip(CircleShape)
                                .background(if (part >= 1f) Brush.horizontalGradient(listOf(S3Ember, S3Ember)) else Brush.horizontalGradient(listOf(Color(0xFFC59A4F), S3Gold2))))
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        // + gives more minutes, which loosens the rule, so a protection lock disables it; − only tightens.
                        LimitStepButton("−", stringResource(R.string.limit_less, label), enabled = minutes > Step) {
                            if (state.setAppLimit(pkg, (minutes - Step).coerceIn(Step, 24 * 60))) haptics.tick()
                        }
                        LimitStepButton("+", stringResource(R.string.limit_more, label), enabled = !locked) {
                            if (state.setAppLimit(pkg, (minutes + Step).coerceIn(Step, 24 * 60))) haptics.tick()
                        }
                        Box(Modifier.weight(1f))
                        LimitStepButton("×", stringResource(R.string.bp_limit_remove, label), enabled = true) {
                            val previous = state.appLimit(pkg) ?: HisnState.DEFAULT_MINUTES
                            if (state.removeAppLimit(pkg)) {
                                haptics.tick()
                                snackbar(HisnMessage(text = resources.getString(R.string.bp_limit_removed), actionLabel = resources.getString(R.string.bp_undo),
                                    onAction = { state.setAppLimit(pkg, previous) }))
                            }
                        }
                    }
                }
            }
        }
        if (!usageAccess) item(key = "usage") {
            Column(Modifier.fillMaxWidth().padding(top = 14.dp).s3Lit(20.dp)) {
                BpObjRow(R.drawable.unlure_obj_dial, stringResource(R.string.bp_limit_usage), stringResource(R.string.bp_limit_usage_body),
                    onClick = { Usage.openSettings(context) }) { Chevron() }
            }
        }
        item(key = "private") {
            Text(stringResource(R.string.bp_limit_private), style = MaterialTheme.typography.bodySmall, color = S3Ink3, modifier = Modifier.padding(top = 14.dp))
        }
    }
}

@Composable
private fun LimitStepButton(text: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = if (enabled) .08f else .03f))
            .border(1.dp, S3Edge, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) { Text(text, style = MaterialTheme.typography.titleMedium, color = if (enabled) S3Ink else S3Ink3.copy(alpha = .4f)) }
}
