package com.example.data.backup

import android.accounts.Account
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Google sign-in that asks only for access to the app's private Drive folder. */
sealed interface DriveAuthOutcome {
    data class Authorized(
        val accessToken: String,
        val email: String?,
        /** Google account name, e.g. "Venkata Krishna"; null if Google didn't share it. */
        val displayName: String? = null
    ) : DriveAuthOutcome

    /** Google needs the user to pick an account or approve access; launch [intentSender]. */
    data class NeedsUserConsent(val intentSender: IntentSender) : DriveAuthOutcome
}

/** Thrown when a Drive action needs the user to sign in to Google (again). */
class GoogleSignInRequiredException(val intentSender: IntentSender?) :
    Exception("Sign in to Google to use Drive backup")

object DriveAuthorizer {

    /**
     * Requests the `drive.appdata` scope. With [accountEmail] set, Google reuses that account and,
     * once access was granted, returns a token without UI (this is what the background worker uses).
     */
    suspend fun authorize(context: Context, accountEmail: String?): DriveAuthOutcome {
        val builder = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(GoogleDriveClient.SCOPE_DRIVE_APPDATA)))
        if (accountEmail != null) {
            builder.setAccount(Account(accountEmail, GoogleAuthUtil.GOOGLE_ACCOUNT_TYPE))
        }
        val result = Identity.getAuthorizationClient(context).authorize(builder.build()).await()
        return result.toOutcome()
    }

    /** Reads the result of the consent screen launched from [DriveAuthOutcome.NeedsUserConsent]. */
    fun resultFromIntent(context: Context, data: Intent?): DriveAuthOutcome =
        Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data).toOutcome()

    /** Drops a cached token that Drive rejected (401), so the next [authorize] fetches a fresh one. */
    suspend fun invalidateToken(context: Context, token: String) {
        runCatching {
            Identity.getAuthorizationClient(context)
                .clearToken(ClearTokenRequest.builder().setToken(token).build())
                .await()
        }
    }

    /**
     * Sign-out: withdraws this app's Drive access for [accountEmail], so the next sign-in shows the
     * account picker instead of silently reusing this account (needed to switch accounts).
     * Backups already on Drive are kept. Best effort: failures are ignored.
     */
    suspend fun revokeAccess(context: Context, accountEmail: String) {
        runCatching {
            Identity.getAuthorizationClient(context)
                .revokeAccess(
                    RevokeAccessRequest.builder()
                        .setAccount(Account(accountEmail, GoogleAuthUtil.GOOGLE_ACCOUNT_TYPE))
                        .setScopes(listOf(Scope(GoogleDriveClient.SCOPE_DRIVE_APPDATA)))
                        .build()
                )
                .await()
        }
    }

    @Suppress("DEPRECATION") // toGoogleSignInAccount is the only way to read the chosen email here
    private fun AuthorizationResult.toOutcome(): DriveAuthOutcome {
        val pending = pendingIntent
        if (hasResolution() && pending != null) {
            return DriveAuthOutcome.NeedsUserConsent(pending.intentSender)
        }
        val token = accessToken ?: throw IllegalStateException("Google did not return an access token")
        val account = toGoogleSignInAccount()
        return DriveAuthOutcome.Authorized(token, account?.email, account?.displayName?.trim()?.ifBlank { null })
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
        addOnCanceledListener { cont.cancel() }
    }
}
