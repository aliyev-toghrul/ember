package dev.toghrul.ember.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import dev.toghrul.ember.data.EmberViewModel
import dev.toghrul.ember.data.GoogleTasksApiClient

/*
 * Shared Google Tasks authorization. The access token lives only in the callback that hands it to one
 * sync call: it is never stored in Room, preferences or logs.
 */

private fun tasksAuthorizationRequest(): AuthorizationRequest =
    AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(GoogleTasksApiClient.READONLY_SCOPE))).build()

/**
 * Background refresh on app open / resume. Never shows UI: when consent is needed, or Play Services or the
 * network fails, it does nothing.
 */
fun syncGoogleTasksSilently(context: Context, model: EmberViewModel) {
    try {
        Identity.getAuthorizationClient(context).authorize(tasksAuthorizationRequest())
            .addOnSuccessListener { auth ->
                val token = auth.accessToken
                if (!auth.hasResolution() && token != null) model.syncGoogleTasks(token, silent = true)
            }
            .addOnFailureListener { /* silent by design */ }
    } catch (_: Exception) { /* Play Services unavailable: silent by design */ }
}

/**
 * Returns a user-initiated sync action (Settings button, Today refresh): launches the consent screen when Google
 * asks for it, otherwise syncs right away. Results and errors are reported through the usual Snackbar.
 * [onBusyChange] reports when authorization starts and ends, for a "Connecting…" state.
 */
@Composable
fun rememberInteractiveGoogleTasksSync(model: EmberViewModel, onBusyChange: (Boolean) -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val busy by rememberUpdatedState(onBusyChange)
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        busy(false)
        val token = runCatching { Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(result.data).accessToken }.getOrNull()
        if (token != null) model.syncGoogleTasks(token) else model.reportError("Google Tasks was not connected.")
    }
    return remember(context, model, consent) {
        {
            busy(true)
            try {
                Identity.getAuthorizationClient(context).authorize(tasksAuthorizationRequest())
                    .addOnSuccessListener { auth ->
                        val pending = auth.pendingIntent
                        if (auth.hasResolution() && pending != null) consent.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                        else { busy(false); auth.accessToken?.let { model.syncGoogleTasks(it) } ?: model.reportError("Google Tasks was not connected.") }
                    }
                    .addOnFailureListener { busy(false); model.reportError("Google sign-in is not available on this device.") }
            } catch (_: Exception) { busy(false); model.reportError("Google sign-in is not available on this device.") }
        }
    }
}
