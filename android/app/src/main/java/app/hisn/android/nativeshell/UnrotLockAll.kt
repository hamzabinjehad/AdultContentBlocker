package app.hisn.android.nativeshell

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.BrowserOnlyStore
import app.hisn.android.PrivateTabsStore
import app.hisn.android.R

/*
 * "Lock everything" (owner, 12 Dec 2026: "a big button and it locks everything"). One big gold
 * button on Protect opens a sheet listing every adult layer; an off one turns on with one tap
 * through its own dialog (Android and Play want each one asked on its own, so they are never
 * chained), then the lock starts for the chosen days after its own confirmation. While locked the
 * button shows how long is left and opens the lock.
 */

@Composable
internal fun UnrotLockAllButton(state: HisnState, panes: List<ShieldPane>, onOpen: (String) -> Unit) {
    val haptics = rememberHisnHaptics()
    val locked = state.lockRemainingMillis > 0L
    var asking by rememberSaveable { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val shape = CircleShape
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(shape)
            .then(
                if (locked) Modifier.background(scheme.surfaceContainer).border(1.dp, scheme.primary.copy(alpha = .45f), shape)
                else Modifier.background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .22f).compositeOver(scheme.primary), scheme.primary)))
            )
            .clickable(role = Role.Button) { haptics.tap(); if (locked) onOpen("lock") else asking = true }
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
    ) {
        Image(painterResource(R.drawable.unrot_3d_lock), contentDescription = null, modifier = Modifier.size(36.dp))
        Text(
            if (locked) stringResource(R.string.la_locked, state.lockLabel) else stringResource(R.string.la_button),
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            color = if (locked) scheme.primary else scheme.onPrimary
        )
    }
    if (asking) LockAllSheet(state, panes, onDismiss = { asking = false })
}

/** One layer in the sheet: its name, whether it is on, and how to turn it on (its own dialog, if any). */
private class LockLayer(val icon: Int, val title: String, val on: Boolean, val turnOn: () -> Unit)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LockAllSheet(state: HisnState, panes: List<ShieldPane>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val resources = androidx.compose.ui.platform.LocalResources.current
    var days by rememberSaveable { mutableIntStateOf(7) }
    // Re-read the two stores whenever the sheet recomposes after a change.
    var tick by remember { mutableIntStateOf(0) }
    val privateOn = remember(tick) { PrivateTabsStore.on(context) }
    val browsersOn = remember(tick) { BrowserOnlyStore.on(context) }
    val length = resources.getQuantityString(R.plurals.days, days, days)
    val layers = buildList {
        panes.forEach { pane -> add(LockLayer(pane.icon, stringResource(pane.title), pane.on) { pane.fix() }) }
        if (android.os.Build.VERSION.SDK_INT >= 34) add(LockLayer(R.drawable.unrot_3d_magic_trick, stringResource(R.string.us_images), state.images.on) { state.images.set(true) })
        add(LockLayer(R.drawable.unrot_3d_lock, stringResource(R.string.us_private), privateOn) { PrivateTabsStore.set(context, true); tick++ })
        add(LockLayer(R.drawable.unrot_3d_globe, stringResource(R.string.rules_browser_only), browsersOn) { BrowserOnlyStore.set(context, true); tick++ })
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    GlassSheet(onDismiss) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            S3Obj(R.drawable.unlure_obj_lock, 72.dp)
            Text(stringResource(R.string.la_button), style = MaterialTheme.typography.headlineSmall.storySerif(),
                modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.la_body), style = MaterialTheme.typography.bodyMedium,
                color = muted, textAlign = TextAlign.Center)
            // Every layer, on or off. An off one turns on with one tap, through its own Android or Unlure dialog,
            // one at a time; the lock then holds everything that is on.
            Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                layers.forEach { layer ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp))
                            .then(if (!layer.on) Modifier.clickable(role = Role.Button) { haptics.tap(); layer.turnOn() } else Modifier)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(painterResource(layer.icon), contentDescription = null, modifier = Modifier.size(28.dp))
                        Text(layer.title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), maxLines = 1,
                            modifier = Modifier.weight(1f))
                        if (layer.on) Text(stringResource(R.string.up_on), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF9FD07A))
                        else Text(stringResource(R.string.la_turn_on), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            FlowRow(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 7, 30, 90).forEach { d ->
                    UnrotChip(resources.getQuantityString(R.plurals.days, d, d), on = d == days) { haptics.tick(); days = d }
                }
            }
            GoldButton(stringResource(R.string.ulk_for, length)) {
                haptics.confirm()
                onDismiss()
                // The lock confirms in its own dialog and holds every switch that is on.
                state.startLock(days)
            }
        }
    }
}
