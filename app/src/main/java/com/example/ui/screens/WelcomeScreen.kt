package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.DateHelper
import com.example.ui.CloudBackupUiState
import com.example.ui.components.DriveBackupActions
import com.example.ui.components.DriveRestoreConfirmDialog
import com.example.ui.components.rememberDriveSignIn
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DualBlue
import com.example.ui.theme.DualBlueSoft
import com.example.ui.theme.DualBlueText
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusOverdueBg
import com.example.ui.theme.StatusOverdueText
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * First launch after install, like WhatsApp's "Restore backup": restore from Google Drive,
 * start with an empty book, or explore with demo data. Shown only before any data exists.
 */
@Composable
fun WelcomeScreen(
    cloudBackup: CloudBackupUiState,
    driveActions: DriveBackupActions,
    onStartFresh: (withDemoData: Boolean) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val startSignIn = rememberDriveSignIn(driveActions, onNotify)
    val busy = cloudBackup.busyMessage != null
    val signedInEmail = cloudBackup.settings.accountEmail

    DriveRestoreConfirmDialog(cloudBackup, driveActions)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp)
            .testTag("welcome_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(32.dp))
        Box(
            modifier = Modifier
                .size(88.dp)
                .background(DualBlueSoft, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.CloudDownload, null, tint = DualBlueText, modifier = Modifier.size(44.dp))
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Welcome to WeeklyCollect",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Used WeeklyCollect before? Restore your customers, loans and payments from " +
                "Google Drive by signing in with the same Google account.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = startSignIn,
            enabled = !busy,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("welcome_restore_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = DualBlue, contentColor = PureWhite)
        ) {
            Icon(Icons.Rounded.CloudDownload, null, Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Restore from Google Drive", fontWeight = FontWeight.SemiBold)
        }

        if (signedInEmail != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AccountCircle, null, tint = TextMuted, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Signed in as $signedInEmail",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }

        cloudBackup.busyMessage?.let { message ->
            Spacer(modifier = Modifier.height(14.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = DualBlue)
            Spacer(modifier = Modifier.height(6.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }

        Spacer(modifier = Modifier.height(28.dp))
        Text(
            text = "New here?",
            style = MaterialTheme.typography.labelLarge,
            color = TextMuted
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = { onStartFresh(false) },
            enabled = !busy,
            border = BorderStroke(1.dp, DarkBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("welcome_start_fresh_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Rounded.PersonAdd, null, Modifier.size(20.dp), tint = TextPrimary)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Start fresh", color = TextPrimary)
        }
        Spacer(modifier = Modifier.height(6.dp))
        TextButton(
            onClick = { onStartFresh(true) },
            enabled = !busy,
            modifier = Modifier.testTag("welcome_demo_data_button")
        ) {
            Icon(Icons.Rounded.Science, null, Modifier.size(18.dp), tint = DualBlueText)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Explore with demo data", color = DualBlueText)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "You can turn on Google Drive backup any time in More → Backup & Restore.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}

/**
 * This phone was logged out because the same Google account signed in on another phone (one active
 * phone per account, like WhatsApp). Local data stays but is locked; "Use on this phone" signs in
 * again, restores the latest backup and logs the other phone out.
 */
@Composable
fun LoggedOutScreen(
    cloudBackup: CloudBackupUiState,
    driveActions: DriveBackupActions,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val startSignIn = rememberDriveSignIn(driveActions, onNotify)
    val settings = cloudBackup.settings
    val busy = cloudBackup.busyMessage != null
    val since = if (settings.loggedOutAtMillis > 0) {
        " since ${DateHelper.formatFullDate(DateHelper.millisToEpochDay(settings.loggedOutAtMillis))} " +
            DateHelper.formatTime(settings.loggedOutAtMillis)
    } else ""

    DriveRestoreConfirmDialog(cloudBackup, driveActions)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp)
            .testTag("logged_out_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(32.dp))
        Box(
            modifier = Modifier
                .size(88.dp)
                .background(StatusOverdueBg, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.PhonelinkLock, null, tint = StatusOverdueText, modifier = Modifier.size(44.dp))
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Logged out on this phone",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "WeeklyCollect is now active on ${settings.loggedOutBy ?: "another phone"}$since " +
                "with ${settings.accountEmail ?: "your Google account"}. Only one phone can use an account at a time.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = when {
                settings.rescuePending ->
                    "This phone has changes that are not on Google Drive yet. They upload as a rescue copy " +
                        "as soon as the phone is online, then the data on this phone is removed."
                else ->
                    "All data from this phone is safe on Google Drive and was removed from this phone. " +
                        "Its last changes, if any, were saved as a rescue copy you can restore."
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = startSignIn,
            enabled = !busy,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("logged_out_use_here_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = DualBlue, contentColor = PureWhite)
        ) {
            Icon(Icons.Rounded.CloudDownload, null, Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Use on this phone", fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Signs in, downloads the latest data from Google Drive and logs the other phone out.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            textAlign = TextAlign.Center
        )

        cloudBackup.busyMessage?.let { message ->
            Spacer(modifier = Modifier.height(14.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = DualBlue)
            Spacer(modifier = Modifier.height(6.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}
