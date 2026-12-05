package dev.toghrul.ember.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.auth.api.identity.Identity
import dev.toghrul.ember.data.EmberViewModel
import dev.toghrul.ember.data.GoogleTasksAuthorizer

/*
 * User-initiated Google Tasks authorization. The access token lives only in the callback that hands it to one
 * sync call: it is never stored in Room, preferences or logs.
 */

/**
 * Returns a user-initiated sync action (Settings button, Today refresh): shows Google's consent screen when access
 * still has to be approved, otherwise syncs right away. Results and errors are reported through the usual Snackbar.
 * [onBusyChange] reports when authorization starts and ends, for a "Connecting…" state.
 */
@Composable
fun rememberInteractiveGoogleTasksSync(model: EmberViewModel, onBusyChange: (Boolean) -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val busy by rememberUpdatedState(onBusyChange)
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        busy(false)
        if (result.resultCode != Activity.RESULT_OK) {
            model.reportError("Google Tasks connection was cancelled.")
            return@rememberLauncherForActivityResult
        }
        try {
            val token = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(result.data).accessToken
            if (!token.isNullOrBlank()) model.syncGoogleTasks(token) else model.reportError("Google didn't return access. Try connecting again.")
        } catch (e: Exception) {
            model.reportError(GoogleTasksAuthorizer.describeFailure(e))
        }
    }
    return remember(context, model, consent) {
        {
            busy(true)
            try {
                Identity.getAuthorizationClient(context).authorize(GoogleTasksAuthorizer.request())
                    .addOnSuccessListener { auth ->
                        val pending = auth.pendingIntent
                        if (auth.hasResolution() && pending != null) {
                            try { consent.launch(IntentSenderRequest.Builder(pending.intentSender).build()) }
                            catch (e: Exception) { busy(false); model.reportError(GoogleTasksAuthorizer.describeFailure(e)) }
                        } else {
                            busy(false)
                            val token = auth.accessToken
                            if (!token.isNullOrBlank()) model.syncGoogleTasks(token) else model.reportError("Google didn't return access. Try connecting again.")
                        }
                    }
                    .addOnFailureListener { busy(false); model.reportError(GoogleTasksAuthorizer.describeFailure(it)) }
            } catch (e: Exception) {
                busy(false); model.reportError(GoogleTasksAuthorizer.describeFailure(e))
            }
        }
    }
}
