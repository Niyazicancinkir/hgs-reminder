package com.hgs.kalkan.logic

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.hgs.kalkan.data.Graph
import com.hgs.kalkan.data.PassageStatus
import com.hgs.kalkan.data.TollPassage
import com.hgs.kalkan.work.ReminderWorker
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

object PassageManager {
    val PENALTY_FREE_PERIOD_MS = TimeUnit.DAYS.toMillis(15)
    private val transitionLock = Mutex()

    suspend fun registerPassage(
        context: Context,
        boothName: String,
        lat: Double,
        lon: Double,
        simulated: Boolean = false
    ): Long = transitionLock.withLock {
        val now = System.currentTimeMillis()
        SoundPlayer.playMemeSound(context.applicationContext)
        val passage = TollPassage(
            boothName = boothName, lat = lat, lon = lon, timestamp = now,
            deadline = now + PENALTY_FREE_PERIOD_MS, isSimulated = simulated
        )
        val id = Graph.passageDao.insert(passage)
        val saved = passage.copy(id = id)
        scheduleReminders(context, saved, intArrayOf(3, 13), pending = true)
        Notifier.showPassageDetected(context, saved)
        id
    }

    // Kept for previously enqueued VerificationTimeoutWorker instances.
    suspend fun handleTimeout(context: Context, passageId: Long) = transitionLock.withLock {
        val passage = Graph.passageDao.getById(passageId)
        if (passage?.status == PassageStatus.PENDING) {
            scheduleReminders(context, passage, intArrayOf(3, 13), pending = true)
        }
    }

    suspend fun scheduleExistingPending(context: Context) = transitionLock.withLock {
        Graph.passageDao.getPending().forEach {
            scheduleReminders(context, it, intArrayOf(3, 13), pending = true)
        }
    }

    suspend fun showReminder(context: Context, id: Long, day: Int, pending: Boolean) =
        transitionLock.withLock {
            val passage = Graph.passageDao.getById(id) ?: return@withLock
            if (pending && passage.status == PassageStatus.PENDING) {
                Notifier.showPendingReminder(context, passage, day)
            } else if (!pending && passage.status == PassageStatus.UNPAID) {
                Notifier.showDeadlineReminder(context, passage, day)
            }
        }

    data class VerifiedResult(val passage: TollPassage, val calendarRemoved: Boolean)

    suspend fun markVerified(context: Context, id: Long): VerifiedResult? =
        transitionLock.withLock {
            val passage = Graph.passageDao.getById(id) ?: return@withLock null
            verify(context, passage)
        }

    suspend fun markLatestPendingVerified(context: Context): TollPassage? =
        transitionLock.withLock {
            val passage = Graph.passageDao.latestPending() ?: return@withLock null
            verify(context, passage).passage
        }

    private suspend fun verify(context: Context, passage: TollPassage): VerifiedResult {
        val calendarRemoved = passage.calendarEventId?.let {
            CalendarHelper.deleteDeadlineEvent(context, it)
        } ?: true
        val updated = passage.copy(
            status = PassageStatus.VERIFIED,
            calendarEventId = if (calendarRemoved) null else passage.calendarEventId
        )
        Graph.passageDao.update(updated)
        cancelReminders(context, passage.id)
        if (passage.status != PassageStatus.VERIFIED) {
            Notifier.showPaymentVerified(context, updated)
        }
        return VerifiedResult(updated, calendarRemoved)
    }

    suspend fun markUnpaid(context: Context, id: Long): TollPassage? =
        transitionLock.withLock {
            val passage = Graph.passageDao.getById(id) ?: return@withLock null
            markUnpaidLocked(context, passage)
        }

    suspend fun markLatestPendingUnpaid(context: Context): TollPassage? =
        transitionLock.withLock {
            val passage = Graph.passageDao.latestPending() ?: return@withLock null
            markUnpaidLocked(context, passage)
        }

    private suspend fun markUnpaidLocked(context: Context, passage: TollPassage): TollPassage {
        if (passage.status == PassageStatus.UNPAID) return passage
        cancelReminders(context, passage.id)
        var updated = passage.copy(status = PassageStatus.UNPAID)
        Graph.passageDao.update(updated)
        if (updated.calendarEventId == null) {
            val eventId = CalendarHelper.addDeadlineEvent(context, updated)
            if (eventId != null) {
                updated = updated.copy(calendarEventId = eventId)
                Graph.passageDao.update(updated)
            }
        }
        scheduleReminders(context, updated, intArrayOf(13, 14), pending = false)
        Notifier.showUnpaidAlert(context, updated)
        return updated
    }

    private fun scheduleReminders(context: Context, passage: TollPassage, days: IntArray, pending: Boolean) {
        for (day in days) {
            val delay = passage.timestamp + TimeUnit.DAYS.toMillis(day.toLong()) - System.currentTimeMillis()
            if (delay <= 0) continue
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(
                    ReminderWorker.KEY_PASSAGE_ID to passage.id,
                    ReminderWorker.KEY_DAY_NO to day,
                    ReminderWorker.KEY_PENDING to pending
                )).build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                reminderName(passage.id, day, pending), ExistingWorkPolicy.KEEP, request
            )
        }
    }

    private fun cancelReminders(context: Context, id: Long) {
        val work = WorkManager.getInstance(context)
        work.cancelUniqueWork("verify_$id")
        for (day in intArrayOf(3, 13, 14)) {
            work.cancelUniqueWork(reminderName(id, day, true))
            work.cancelUniqueWork(reminderName(id, day, false))
            work.cancelUniqueWork("reminder_${id}_$day")
        }
    }

    private fun reminderName(id: Long, day: Int, pending: Boolean) =
        if (pending) "pending_${id}_$day" else "unpaid_${id}_$day"
}
