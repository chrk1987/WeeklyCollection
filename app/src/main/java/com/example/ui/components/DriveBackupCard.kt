package com.example.ui.components

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.backup.BackupFrequency
import com.example.data.backup.DeviceLock
import com.example.data.backup.RemoteBackupFile
import com.example.domain.DateHelper
import com.example.ui.CloudBackupUiState
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DualBlue
import com.example.ui.theme.DualBlueText
import com.example.ui.theme.DualEmeraldText
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusOverdueText
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

/** Callbacks for the Google Drive backup card, wired to the ViewModel. */
data class DriveBackupActions(
    val startSignIn: suspend () -> IntentSender?,
    val completeSignIn: (Intent?) -> Unit,
    val setFrequency: (BackupFrequency) -> Unit,
    val backupNow: () -> Unit,
    val prepareRestore: () -> Unit,
    val confirmRestore: () -> Unit,
    val dismissRestore: () -> Unit,
    /** Final backup, then clear this phone (WhatsApp-style logout). */
    val signOut: () -> Unit,
    val showRestoreChoices: () -> Unit = {},
    val chooseRestore: (RemoteBackupFile) -> Unit = {},
    val dismissRestoreChoices: () -> Unit = {},
    val dismissRescueNotice: () -> Unit = {},
    /** Demo data: delete it and go back to the welcome screen. */
    val exitDemo: () -> Unit = {}
)

/** WhatsApp-style "Google Drive backup" card: sign in, schedule, back up now and restore. */
@Composable
fun DriveBackupCard(
    state: CloudBackupUiState,
    actions: DriveBackupActions,
    onNotify: (String) -> Unit
) {
    var showRestoreConfirm by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    val settings = state.settings
    val busy = state.busyMessage != null

    val startSignIn = rememberDriveSignIn(actions, onNotify)

    if (showRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            containerColor = DarkSurface,
            title = { Text("Restore from Google Drive?", color = TextPrimary) },
            text = {
                Text(
                    "The latest backup will be downloaded so you can check it before anything is replaced.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRestoreConfirm = false
                    actions.prepareRestore()
                }) { Text("Continue", color = DualEmeraldText, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = false }) { Text("Cancel", color = TextMuted) }
            }
        )
    }

    DriveRestoreConfirmDialog(state, actions)

    if (showSignOutConfirm) {
        SignOutConfirmDialog(
            email = settings.accountEmail,
            onConfirm = {
                showSignOutConfirm = false
                actions.signOut()
            },
            onDismiss = { showSignOutConfirm = false }
        )
    }

    FintechCard(contentPadding = 16.dp, modifier = Modifier.testTag("drive_backup_card")) {
        SectionHeader(
            title = "Google Drive Backup",
            subtitle = "Back up and restore on any phone"
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (state.isDemoMode) {
            DemoModeNotice(actions = actions, busy = busy)
        } else if (!settings.isSignedIn) {
            Text(
                text = "Sign in with Google to back up all customers, loans and payments to your Google Drive. " +
                    "Reinstall or switch phones and restore everything by signing in with the same account. " +
                    "The backup is kept in a private app folder of your Drive and includes customer phone and " +
                    "Aadhaar numbers, so use your own Google account.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))
            PrimaryButton(
                label = "Sign in with Google",
                icon = { Icon(Icons.Rounded.AccountCircle, null, Modifier.size(18.dp)) },
                enabled = !busy,
                testTag = "drive_sign_in_button",
                onClick = startSignIn
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AccountCircle, null, tint = DualBlueText, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = settings.accountEmail.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { showSignOutConfirm = true },
                    enabled = !busy,
                    modifier = Modifier.testTag("drive_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(14.dp), tint = TextMuted)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Sign out", color = TextMuted, style = MaterialTheme.typography.labelMedium)
                }
            }
            Text(
                text = "Active on this phone (${DeviceLock.thisDeviceName()}). Signing in on another phone moves it there.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            Text(
                text = if (settings.lastBackupMillis > 0) {
                    "Last backup: ${formatMillis(settings.lastBackupMillis)} • ${formatSize(settings.lastBackupSizeBytes)}"
                } else {
                    "Last backup: never"
                },
                style = MaterialTheme.typography.bodySmall,
                color = DualEmeraldText,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.testTag("drive_last_backup_text")
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                Icon(
                    if (state.hasUnsyncedChanges) Icons.Rounded.CloudUpload else Icons.Rounded.CloudDone,
                    null,
                    tint = if (state.hasUnsyncedChanges) StatusOverdueText else DualEmeraldText,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (state.hasUnsyncedChanges) {
                        "Changes not backed up yet. Tap Back up before switching phones."
                    } else {
                        "All changes are on Google Drive"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.hasUnsyncedChanges) StatusOverdueText else DualEmeraldText,
                    modifier = Modifier.testTag("drive_sync_status_text")
                )
            }

            state.rescueNotice?.let { rescue ->
                Spacer(modifier = Modifier.height(10.dp))
                FintechCard(contentPadding = 12.dp, modifier = Modifier.testTag("drive_rescue_notice")) {
                    Text(
                        text = "${rescue.deviceName ?: "Your old phone"} saved changes on ${formatMillis(rescue.modifiedTimeMillis)} " +
                            "that were not in the backup this phone restored.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Restoring it replaces the data on this phone (the current data is kept as a local snapshot).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = actions.showRestoreChoices, enabled = !busy) {
                            Text("Review", color = DualBlueText, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = actions.dismissRescueNotice, enabled = !busy) {
                            Text("Keep current data", color = TextMuted)
                        }
                    }
                }
            }

            val problem = if (state.needsSignIn) "Google access expired. Sign in again to keep backing up." else settings.lastError
            if (problem != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.WarningAmber, null, tint = StatusOverdueText, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(problem, style = MaterialTheme.typography.bodySmall, color = StatusOverdueText)
                }
                if (state.needsSignIn) {
                    Spacer(modifier = Modifier.height(8.dp))
                    PrimaryButton(
                        label = "Sign in again",
                        icon = { Icon(Icons.Rounded.AccountCircle, null, Modifier.size(18.dp)) },
                        enabled = !busy,
                        testTag = "drive_reauth_button",
                        onClick = startSignIn
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Back up to Google Drive",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BackupFrequency.entries.forEach { frequency ->
                    FilterChip(
                        selected = settings.frequency == frequency,
                        onClick = { if (settings.frequency != frequency) actions.setFrequency(frequency) },
                        label = { Text(frequency.label, maxLines = 1, softWrap = false) },
                        colors = blueFilterChipColors(),
                        modifier = Modifier.testTag("drive_frequency_${frequency.name.lowercase()}")
                    )
                }
            }
            Text(
                text = if (settings.frequency == BackupFrequency.OFF) {
                    "Only when you tap Back up."
                } else {
                    "Also backs up a minute after every change, when the phone is online."
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = actions.backupNow,
                    enabled = !busy,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("drive_backup_now_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DualBlue, contentColor = PureWhite)
                ) {
                    Icon(Icons.Rounded.CloudUpload, null, Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Back up", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = { showRestoreConfirm = true },
                    enabled = !busy,
                    border = BorderStroke(1.dp, DarkBorder),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("drive_restore_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.CloudDownload, null, Modifier.size(16.dp), tint = DualBlueText)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore", style = MaterialTheme.typography.labelMedium, color = DualBlueText, maxLines = 1, softWrap = false)
                }
            }
        }

        state.busyMessage?.let { message ->
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = DualBlue)
            Spacer(modifier = Modifier.height(4.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

/**
 * "Sign out of this phone?": explains that everything is backed up first, then the phone is
 * cleared. Shared by the Google account card (More) and the Google Drive Backup card.
 */
@Composable
fun SignOutConfirmDialog(email: String?, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        title = { Text("Sign out of this phone?", color = TextPrimary) },
        text = {
            Text(
                "All changes are first saved to Google Drive (${email ?: "your Google account"}) and checked. " +
                    "Then all customers, loans and payments are removed from this phone. " +
                    "Sign in on any phone, or with this account again, to restore them.\n\n" +
                    "After signing out you can sign in with a different Google account.\n\n" +
                    "Needs internet. If the backup can't be saved, nothing is deleted.",
                color = TextSecondary
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_drive_sign_out_button")
            ) { Text("Back up & sign out", color = StatusOverdueText, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
        }
    )
}

/**
 * Google account card at the top of More: who is signed in, whether everything is backed up, and
 * a clear Sign out button (to stop using this phone or to switch to another Google account).
 */
@Composable
fun GoogleAccountCard(
    state: CloudBackupUiState,
    actions: DriveBackupActions,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = state.settings
    val busy = state.busyMessage != null
    var showSignOutConfirm by remember { mutableStateOf(false) }
    val startSignIn = rememberDriveSignIn(actions, onNotify)

    if (showSignOutConfirm) {
        SignOutConfirmDialog(
            email = settings.accountEmail,
            onConfirm = {
                showSignOutConfirm = false
                actions.signOut()
            },
            onDismiss = { showSignOutConfirm = false }
        )
    }

    if (state.isDemoMode) {
        FintechCard(contentPadding = 14.dp, modifier = modifier.fillMaxWidth().testTag("google_account_card")) {
            DemoModeNotice(actions = actions, busy = busy)
        }
        return
    }

    FintechCard(contentPadding = 14.dp, modifier = modifier.fillMaxWidth().testTag("google_account_card")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AccountCircle, null, tint = DualBlueText, modifier = Modifier.size(32.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Google account",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted
                )
                Text(
                    text = settings.accountEmail ?: "Not signed in",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("google_account_email")
                )
                Text(
                    text = when {
                        !settings.isSignedIn -> "Sign in to back up to Google Drive"
                        state.hasUnsyncedChanges -> "Changes not backed up yet"
                        else -> "All changes are on Google Drive"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (settings.isSignedIn && state.hasUnsyncedChanges) StatusOverdueText else TextSecondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (settings.isSignedIn) {
                OutlinedButton(
                    onClick = { showSignOutConfirm = true },
                    enabled = !busy,
                    border = BorderStroke(1.dp, StatusOverdueText),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(38.dp).testTag("more_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(16.dp), tint = StatusOverdueText)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sign out", color = StatusOverdueText, style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Button(
                    onClick = startSignIn,
                    enabled = !busy,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DualBlue, contentColor = PureWhite),
                    modifier = Modifier.height(38.dp).testTag("more_sign_in_button")
                ) { Text("Sign in", style = MaterialTheme.typography.labelLarge) }
            }
        }
        state.busyMessage?.let { message ->
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = DualBlue)
            Spacer(modifier = Modifier.height(4.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

/**
 * Demo data in use: no Google sign-in or backup (demo data must never become an account's backup).
 * "Exit demo" deletes the demo data and returns to the welcome screen.
 */
@Composable
private fun DemoModeNotice(actions: DriveBackupActions, busy: Boolean) {
    var showConfirm by remember { mutableStateOf(false) }
    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            containerColor = DarkSurface,
            title = { Text("Exit demo?", color = TextPrimary) },
            text = {
                Text(
                    "All demo customers, loans and payments are deleted from this phone. Then you can restore " +
                        "your data from Google Drive, sign in with Google as a new user, or start fresh.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirm = false
                        actions.exitDemo()
                    },
                    modifier = Modifier.testTag("confirm_exit_demo_button")
                ) { Text("Exit demo", color = StatusOverdueText, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text("Cancel", color = TextMuted) }
            }
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("demo_mode_notice")) {
        Icon(Icons.Rounded.Science, null, tint = DualBlueText, modifier = Modifier.size(32.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Demo mode", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Text(
                "You are exploring sample data. It is not backed up. Exit the demo to use your own " +
                    "customers with Google Drive backup.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedButton(
            onClick = { showConfirm = true },
            enabled = !busy,
            border = BorderStroke(1.dp, StatusOverdueText),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.height(38.dp).testTag("exit_demo_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(16.dp), tint = StatusOverdueText)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Exit demo", color = StatusOverdueText, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Returns an action that starts Google sign-in (account picker + Drive consent when needed). */
@Composable
fun rememberDriveSignIn(actions: DriveBackupActions, onNotify: (String) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val signInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            actions.completeSignIn(result.data)
        } else {
            // Also what a wrong Google Cloud setup looks like: the Google screen closes at once
            onNotify(
                "Google sign-in was cancelled. If the Google screen closed by itself, check the app's " +
                    "Google Cloud setup: Android OAuth client, SHA-1 and test user (README, section 5)"
            )
        }
    }
    return {
        scope.launch {
            actions.startSignIn()?.let { sender ->
                signInLauncher.launch(IntentSenderRequest.Builder(sender).build())
            }
        }
    }
}

/** "Replace data on this phone?" with the backup's counts, shown once a Drive backup is downloaded. */
@Composable
fun DriveRestoreConfirmDialog(state: CloudBackupUiState, actions: DriveBackupActions) {
    state.restoreChoices?.let { choices ->
        DriveRestoreChoicesDialog(choices.files, actions)
        return
    }
    val pending = state.pendingRestore ?: return
    val p = pending.preview
    val takenAt = if (p.exportedAtMillis > 0) formatMillis(p.exportedAtMillis) else "unknown date"
    val source = pending.file?.let { f ->
        val kind = if (f.isRescue) "Rescue copy" else "Backup"
        "$kind from ${f.deviceName ?: "an earlier phone"}"
    } ?: "Backup"
    val other = pending.takeoverFrom
    AlertDialog(
        onDismissRequest = actions.dismissRestore,
        containerColor = DarkSurface,
        title = {
            Text(
                when {
                    other != null -> "Move WeeklyCollect to this phone?"
                    pending.askedOnSignIn -> "Backup found on Google Drive"
                    else -> "Replace data on this phone?"
                },
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (pending.askedOnSignIn) {
                    Text(
                        "This Google account already has a backup that is different from the data on this " +
                            "phone. Restore it, or keep this phone's data. If you keep it, this phone's data " +
                            "becomes the newest backup and the earlier backup stays under Choose another backup.",
                        color = StatusOverdueText
                    )
                }
                if (other != null) {
                    Text(
                        "WeeklyCollect is active on ${other.deviceName}. Only one phone can use this " +
                            "Google account. Continuing logs that phone out, and it stops backing up.",
                        color = StatusOverdueText
                    )
                }
                Text(
                    "$source, $takenAt: ${p.customerCount} customer(s), ${p.accountCount} account(s) " +
                        "and ${p.paymentCount} payment(s). All customers, accounts and payments on this " +
                        "phone will be replaced.",
                    color = TextSecondary
                )
                if (other != null) {
                    Text(
                        "If ${other.deviceName} is with you, open WeeklyCollect on it and tap Sign out first: " +
                            "that saves its newest changes. If it is lost or broken, continue; any changes it " +
                            "still has are saved as a rescue copy when it next comes online.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
                if (pending.hasOtherChoices) {
                    TextButton(
                        onClick = actions.showRestoreChoices,
                        modifier = Modifier.testTag("drive_restore_choose_other_button")
                    ) { Text("Choose another backup", color = DualBlueText) }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = actions.confirmRestore,
                modifier = Modifier.testTag("confirm_drive_restore_button")
            ) {
                Text(
                    if (other != null) "Restore & use here" else "Restore",
                    color = DualEmeraldText,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = actions.dismissRestore,
                modifier = Modifier.testTag("dismiss_drive_restore_button")
            ) { Text(if (pending.askedOnSignIn) "Keep this phone's data" else "Cancel", color = TextMuted) }
        }
    )
}

/** Every backup and rescue copy on Drive, newest first; tapping one shows its contents to confirm. */
@Composable
private fun DriveRestoreChoicesDialog(files: List<RemoteBackupFile>, actions: DriveBackupActions) {
    AlertDialog(
        onDismissRequest = actions.dismissRestoreChoices,
        containerColor = DarkSurface,
        title = { Text("Choose a backup", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                files.forEachIndexed { index, file ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { actions.chooseRestore(file) }
                            .padding(vertical = 8.dp)
                            .testTag("drive_restore_choice_$index")
                    ) {
                        Text(
                            text = formatMillis(file.modifiedTimeMillis) + if (index == 0) "  (newest)" else "",
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = buildString {
                                append(if (file.isRescue) "Rescue copy" else "Backup")
                                append(" from ").append(file.deviceName ?: "an earlier phone")
                                append(" • ").append(formatSize(file.sizeBytes))
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (file.isRescue) StatusOverdueText else TextSecondary
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = actions.dismissRestoreChoices) { Text("Cancel", color = TextMuted) }
        }
    )
}

@Composable
private fun PrimaryButton(
    label: String,
    icon: @Composable () -> Unit,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = DualBlue, contentColor = PureWhite)
    ) {
        icon()
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, maxLines = 1, softWrap = false)
    }
}

private fun formatMillis(millis: Long): String =
    "${DateHelper.formatFullDate(DateHelper.millisToEpochDay(millis))} • ${DateHelper.formatTime(millis)}"

private fun formatSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes B"
}
