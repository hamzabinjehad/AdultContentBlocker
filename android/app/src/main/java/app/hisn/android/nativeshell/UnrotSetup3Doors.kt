package app.hisn.android.nativeshell

import android.content.Context
import android.os.Build
import android.os.UserManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R

/**
 * "Close the back doors" (mockup approved 8 Dec): right after the three adult switches, the ways
 * people slip past a blocker. Private tabs and Only Chrome start on; adult pictures too where Android
 * can run the check (14+). A Samsung Secure Folder is a second profile whose apps Unlure cannot see
 * (the owner's own Samsung Internet lived there), so when one exists the next page offers to block it.
 */
internal object SetupDoors {
    const val SECURE_FOLDER = "com.samsung.knox.securefolder"

    val picturesSupported: Boolean get() = Build.VERSION.SDK_INT >= 34

    /** A Samsung Secure Folder: another profile of this user, with the Secure Folder app present. */
    fun secureFolder(context: Context): Boolean = runCatching {
        val profiles = context.getSystemService(UserManager::class.java)?.userProfiles?.size ?: 1
        profiles > 1 && context.packageManager.getApplicationInfo(SECURE_FOLDER, 0).enabled
    }.getOrDefault(false)

    /** The defaults, set once when the page first opens: both switches on. */
    fun seed(context: Context) {
        app.hisn.android.PrivateTabsStore.set(context, true)
        app.hisn.android.BrowserOnlyStore.set(context, true)
    }
}

/** Page 0: the three back doors, each with its own switch. */
@Composable
internal fun ColumnScope.S3Doors(
    privateOn: Boolean, chromeOn: Boolean, picturesOn: Boolean,
    onPrivate: () -> Unit, onChrome: () -> Unit, onPictures: () -> Unit
) {
    val haptics = rememberHisnHaptics()
    Spacer(Modifier.height(8.dp))
    StoneWell(R.drawable.unlure_obj_door, 104.dp, Modifier.align(Alignment.CenterHorizontally))
    S3Title(stringResource(R.string.s3_doors_title), stringResource(R.string.s3_doors_title_em), Modifier.padding(top = 14.dp), center = true, size = 29.sp)
    S3Sub(stringResource(R.string.s3_doors_sub), Modifier.padding(top = 6.dp), center = true)
    Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        DoorRow(R.drawable.unlure_obj_lock, R.string.s3_doors_private, R.string.s3_doors_private_body, privateOn, 0) { haptics.tick(); onPrivate() }
        DoorRow(R.drawable.unlure_obj_globe, R.string.s3_doors_chrome, R.string.s3_doors_chrome_body, chromeOn, 1) { haptics.tick(); onChrome() }
        if (SetupDoors.picturesSupported)
            DoorRow(R.drawable.unlure_obj_shield, R.string.s3_doors_pictures, R.string.s3_doors_pictures_body, picturesOn, 2) { haptics.tick(); onPictures() }
    }
    Text(stringResource(R.string.s3_doors_later), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
        color = S3Ink3, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
}

/** Page 1: only when the phone has a Secure Folder. */
@Composable
internal fun ColumnScope.S3SecondSpace() {
    Spacer(Modifier.height(8.dp))
    StoneWell(R.drawable.unlure_obj_door, 104.dp, Modifier.align(Alignment.CenterHorizontally))
    S3Title(stringResource(R.string.s3_space_title), modifier = Modifier.padding(top = 14.dp), center = true, size = 29.sp)
    S3Sub(stringResource(R.string.s3_space_sub), Modifier.padding(top = 6.dp), center = true)
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.padding(top = 22.dp).fillMaxWidth().riseIn(0)
            .background(Brush.verticalGradient(listOf(Color(0xFF2E2718), Color(0xFF1E1A11))), shape)
            .border(1.dp, S3Gold.copy(alpha = .35f), shape)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StoneWell(R.drawable.unlure_obj_lock, 56.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.s3_space_name), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), color = S3Gold2)
                Text(stringResource(R.string.s3_space_body), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp, lineHeight = 19.sp), color = S3Ink2)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Info, contentDescription = null, tint = S3Gold, modifier = Modifier.size(16.dp))
            Text(stringResource(R.string.s3_space_note), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = S3Ink2)
        }
    }
}

/** Page 2: what is now closed. */
@Composable
internal fun ColumnScope.S3DoorsClosed(privateOn: Boolean, chromeOn: Boolean, picturesOn: Boolean, spaceBlocked: Boolean, accessOn: Boolean) {
    Spacer(Modifier.height(8.dp))
    StoneWell(R.drawable.unlure_obj_shield, 104.dp, Modifier.align(Alignment.CenterHorizontally))
    S3Title(stringResource(R.string.s3_closed_title), modifier = Modifier.padding(top = 14.dp), center = true, size = 29.sp)
    val lines = buildList {
        if (privateOn) add(R.string.s3_closed_private)
        if (chromeOn) add(R.string.s3_closed_chrome)
        if (picturesOn) add(R.string.s3_closed_pictures)
        if (spaceBlocked) add(R.string.s3_closed_space)
    }
    val summary = when {
        lines.isEmpty() -> R.string.s3_sw_fine_some
        !accessOn -> R.string.attention_guard_permission
        else -> R.string.s3_closed_sub
    }
    S3Sub(stringResource(summary), Modifier.padding(top = 6.dp), center = true)
    if (lines.isEmpty()) return
    Column(Modifier.padding(top = 22.dp).fillMaxWidth().s3Lit(22.dp).padding(vertical = 6.dp)) {
        lines.forEachIndexed { i, line ->
            Row(Modifier.fillMaxWidth().riseIn(i).padding(horizontal = 18.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = S3Gold, modifier = Modifier.size(22.dp))
                Text(stringResource(line), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp), color = S3Ink)
            }
        }
    }
}

@Composable
private fun DoorRow(art: Int, title: Int, body: Int, on: Boolean, index: Int, onToggle: () -> Unit) {
    val stateWord = stringResource(if (on) R.string.unrot_setup_on else R.string.s3_off)
    Row(
        Modifier.fillMaxWidth().riseIn(index).s3Lit(18.dp, on)
            .clickable(role = Role.Switch, onClick = onToggle)
            .semantics(mergeDescendants = true) { stateDescription = stateWord }
            .padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StoneWell(art, 52.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp), color = if (on) S3Gold2 else S3Ink)
            Text(stringResource(body), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 16.5.sp), color = S3Ink2)
        }
        S3Toggle(on)
    }
}
