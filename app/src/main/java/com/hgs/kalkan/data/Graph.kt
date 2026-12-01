package com.hgs.kalkan.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Basit servis bulucu — uygulama genelinde tekil bağımlılıklar.
 */
object Graph {
    lateinit var db: AppDatabase
        private set
    lateinit var prefs: Prefs
        private set

    val passageDao: PassageDao get() = db.passageDao()
    val boothDao: BoothDao get() = db.boothDao()

    /** Receiver/servis gibi kısa ömürlü bileşenlerden güvenle iş başlatmak için. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun init(context: Context) {
        if (!::db.isInitialized) {
            db = AppDatabase.get(context)
            prefs = Prefs(context)
        }
    }
}
