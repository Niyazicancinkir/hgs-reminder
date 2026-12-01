package com.hgs.kalkan.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class PassageStatus {
    /** Kullanıcı veya banka tarafından kontrol bekleniyor. */
    PENDING,

    /** Ödeme onayı yakalandı. */
    VERIFIED,

    /** Ödeme alınamadı / süre doldu — 15 günlük sayaç işliyor. */
    UNPAID
}

@Entity(tableName = "passages")
data class TollPassage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val boothName: String,
    val lat: Double,
    val lon: Double,
    val timestamp: Long,
    val status: PassageStatus = PassageStatus.PENDING,
    /** Cezasız son ödeme tarihi (geçiş + 15 gün). */
    val deadline: Long,
    val calendarEventId: Long? = null,
    val isSimulated: Boolean = false
)

@Entity(tableName = "booths")
data class TollBooth(
    @PrimaryKey val id: Long,
    val name: String,
    val lat: Double,
    val lon: Double
)
