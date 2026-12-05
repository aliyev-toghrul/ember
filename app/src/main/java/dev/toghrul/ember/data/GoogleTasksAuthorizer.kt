package dev.toghrul.ember.data

import android.content.Context
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Outcome of asking Google for a token without showing any UI. */
sealed interface SilentToken {
    data class Granted(val accessToken: String) : SilentToken
    /** The user must approve access once (first connect, or the scope grew from read-only to read/write). */
    data object NeedsConsent : SilentToken
    data class Unavailable(val message: String) : SilentToken
}

/**
 * Google Tasks authorization through Google Play services. Access tokens are short-lived and only handed to one sync
 * call: they are never written to Room, SharedPreferences, backups or logs.
 */
object GoogleTasksAuthorizer {
    /** Read/write: Ember reads tasks and marks them completed or reopens them. */
    val scopes: List<String> = listOf(GoogleTasksApiClient.TASKS_SCOPE)

    fun request(): AuthorizationRequest = AuthorizationRequest.builder().setRequestedScopes(scopes.map { Scope(it) }).build()

    /** Never shows UI. Safe from a background worker (uses the application context). */
    suspend fun silentToken(context: Context, timeoutMs: Long = 20_000L): SilentToken =
        withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                fun finish(value: SilentToken) { if (cont.isActive) cont.resume(value) }
                try {
                    Identity.getAuthorizationClient(context.applicationContext).authorize(request())
                        .addOnSuccessListener { result ->
                            val token = result.accessToken
                            finish(if (!result.hasResolution() && !token.isNullOrBlank()) SilentToken.Granted(token) else SilentToken.NeedsConsent)
                        }
                        .addOnFailureListener { finish(SilentToken.Unavailable(describeFailure(it))) }
                        .addOnCanceledListener { finish(SilentToken.Unavailable("Google authorization was cancelled.")) }
                } catch (e: Exception) {
                    finish(SilentToken.Unavailable(describeFailure(e)))
                }
            }
        } ?: SilentToken.Unavailable("Google did not respond in time.")

    /** A short explanation of a Play services failure, including the status code so problems can be diagnosed. */
    fun describeFailure(error: Throwable?): String {
        val code = (error as? ApiException)?.statusCode
        return when (code) {
            null -> "Google sign-in is not available on this device."
            // CommonStatusCodes.DEVELOPER_ERROR: package name or signing key not registered for the OAuth client.
            10 -> "This Ember build isn't registered with Google (package or signing key). Install the Ember 1.1 preview APK from this laptop. (code 10)"
            7 -> "No internet connection. Try again when you're online. (code 7)"
            8 -> "Google Play services had an internal error. Try again. (code 8)"
            15 -> "Google took too long to answer. Try again. (code 15)"
            16, 12501 -> "Google Tasks connection was cancelled. (code $code)"
            4, 5 -> "Choose a Google account that's signed in on this phone. (code $code)"
            17 -> "Google Play services is missing or needs an update. (code 17)"
            else -> "Google sign-in failed (code $code)."
        }
    }
}
