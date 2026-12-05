package dev.toghrul.ember.data

import android.content.Context
import androidx.work.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Background Google Tasks sync about every 15 minutes (Android's minimum), only with a network connection.
 * Pushes completion changes made in Ember and pulls tasks added in Google. Never shows UI: if Google needs the user
 * to approve access, it does nothing until the app is opened and the user taps sync.
 */
class GoogleTasksSyncWorker internal constructor(
    context: Context,
    parameters: WorkerParameters,
    private val token: suspend () -> SilentToken,
    private val sync: suspend (String) -> GoogleTasksSyncResult,
) : CoroutineWorker(context, parameters) {
    constructor(context: Context, parameters: WorkerParameters) : this(context, parameters,
        { GoogleTasksAuthorizer.silentToken(context) },
        { accessToken -> GoogleTasksSyncRepository(EmberStore.get(context), outbox = SharedPrefsGoogleTasksOutbox.get(context)).sync(accessToken) })

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            when (val t = token()) {
                is SilentToken.Granted -> when (val res = sync(t.accessToken)) {
                    is GoogleTasksSyncResult.Failed -> if (res.retryable) Result.retry() else Result.success()
                    else -> Result.success()
                }
                // Consent needed or Play services unavailable: nothing to do in the background; try next period.
                else -> Result.success()
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { Result.retry() }
    }

    companion object {
        const val NAME = "google-tasks-sync"

        /** Idempotent: keeps an existing schedule. Called after every successful sync with a token. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<GoogleTasksSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build()
            try {
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
            } catch (_: IllegalStateException) {
                // WorkManager not initialized (e.g. some unit-test hosts); foreground sync still works.
            }
        }
    }
}
