package dev.toghrul.ember.data

import android.content.Context

/** Local visual preference only; independent of sessions, backups and collection consent. */
class FocusAppearancePreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("focus_appearance", Context.MODE_PRIVATE)
    fun isNight(): Boolean = preferences.getBoolean("night", true)
    fun setNight(value: Boolean) { preferences.edit().putBoolean("night", value).apply() }
}
