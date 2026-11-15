package dev.toghrul.ember.data

import android.content.Context
import java.util.UUID

/** Source identity and legacy S1 controls; existing Room controls always take precedence. */
class AndroidUsagePreferences(context: Context) : UsagePreferences {
    private val prefs = context.applicationContext.getSharedPreferences("phone_usage", Context.MODE_PRIVATE)
    override fun read(): UsageSettings {
        val id = prefs.getString("device", null) ?: UUID.randomUUID().toString().also {
            check(prefs.edit().putString("device", it).commit()) { "Could not save usage source" }
        }
        return UsageSettings(id, prefs.getBoolean("enabled", false), prefs.getLong("consent", 0),
            prefs.getString("epoch", "none")!!, prefs.getLong("generation", 0), prefs.getLong("floor", 0),
            prefs.getBoolean("awaiting", false), prefs.getBoolean("observed_access", false))
    }
    override fun write(value: UsageSettings) {
        check(prefs.edit().putString("device", value.deviceId).putBoolean("enabled", value.enabled)
            .putLong("consent", value.consentStartMs).putString("epoch", value.collectionEpochId)
            .putLong("generation", value.generation).putLong("floor", value.readFloorMs)
            .putBoolean("awaiting", value.awaitingAccess).putBoolean("observed_access", value.hasObservedAccess)
            .commit()) { "Could not save usage settings" }
    }
}
