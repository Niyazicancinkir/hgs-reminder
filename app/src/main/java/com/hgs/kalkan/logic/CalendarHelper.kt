package com.hgs.kalkan.logic

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.util.Log
import androidx.core.content.ContextCompat
import com.hgs.kalkan.data.TollPassage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * UNPAID duruma düşen geçişler için cihaz takvimine
 * "geçiş + 14 gün" tarihli hatırlatıcılı etkinlik ekler.
 */
object CalendarHelper {

    private val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR"))

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    fun deleteDeadlineEvent(context: Context, eventId: Long): Boolean {
        if (!hasPermission(context)) {
            Log.w("CalendarHelper", "Takvim etkinliği silinemedi: izin eksik")
            return false
        }
        return try {
            context.contentResolver.delete(
                ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId),
                null, null
            )
            true
        } catch (e: SecurityException) {
            Log.e("CalendarHelper", "Takvim etkinliği silinemedi", e)
            false
        } catch (e: IllegalArgumentException) {
            Log.e("CalendarHelper", "Takvim etkinliği silinemedi", e)
            false
        }
    }

    fun addDeadlineEvent(context: Context, passage: TollPassage): Long? {
        if (!hasPermission(context)) return null
        val calendarId = findWritableCalendarId(context) ?: return null

        val start = passage.timestamp + TimeUnit.DAYS.toMillis(14)
        val values = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.TITLE, "HGS İhlalli Geçiş Son Ödeme Günü (Ceza Öncesi)")
            put(
                CalendarContract.Events.DESCRIPTION,
                "HGS Kalkanı: ${passage.boothName} gişesinden " +
                    "${dateFormat.format(Date(passage.timestamp))} tarihinde yapılan geçişin " +
                    "ödemesi doğrulanamadı. Cezasız son ödeme için bugün son gün!"
            )
            put(CalendarContract.Events.DTSTART, start)
            put(CalendarContract.Events.DTEND, start + TimeUnit.HOURS.toMillis(1))
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            put(CalendarContract.Events.HAS_ALARM, 1)
        }

        return try {
            val eventUri = context.contentResolver
                .insert(CalendarContract.Events.CONTENT_URI, values) ?: return null
            val eventId = ContentUris.parseId(eventUri)

            // 24 saat ve 1 saat öncesine hatırlatıcı ekle.
            for (minutes in listOf(24 * 60, 60)) {
                context.contentResolver.insert(
                    CalendarContract.Reminders.CONTENT_URI,
                    ContentValues().apply {
                        put(CalendarContract.Reminders.EVENT_ID, eventId)
                        put(CalendarContract.Reminders.MINUTES, minutes)
                        put(
                            CalendarContract.Reminders.METHOD,
                            CalendarContract.Reminders.METHOD_ALERT
                        )
                    }
                )
            }
            eventId
        } catch (e: Exception) {
            Log.e("CalendarHelper", "Takvim etkinliği eklenemedi", e)
            null
        }
    }

    private fun findWritableCalendarId(context: Context): Long? {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
            CalendarContract.Calendars.IS_PRIMARY
        )
        return try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI, projection, null, null, null
            )?.use { cursor ->
                var fallback: Long? = null
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val access = cursor.getInt(1)
                    val isPrimary = cursor.getInt(2) == 1
                    if (access >= CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR) {
                        if (isPrimary) return@use id
                        if (fallback == null) fallback = id
                    }
                }
                fallback
            }
        } catch (e: Exception) {
            Log.e("CalendarHelper", "Takvim bulunamadı", e)
            null
        }
    }
}
