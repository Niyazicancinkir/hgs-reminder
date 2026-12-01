package com.hgs.kalkan.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("hgs_kalkan_prefs", Context.MODE_PRIVATE)

    var protectionEnabled: Boolean
        get() = sp.getBoolean("protection_enabled", false)
        set(value) = sp.edit { putBoolean("protection_enabled", value) }

    var lastBoothSync: Long
        get() = sp.getLong("last_booth_sync", 0L)
        set(value) = sp.edit { putLong("last_booth_sync", value) }
}
