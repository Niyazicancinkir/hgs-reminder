package com.hgs.kalkan

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.hgs.kalkan.data.Graph
import com.hgs.kalkan.data.PassageStatus
import com.hgs.kalkan.data.TollPassage
import com.hgs.kalkan.logic.PassageManager
import com.hgs.kalkan.logic.PaymentParser
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class PassageFlowTest {
    private val context = ApplicationProvider.getApplicationContext<App>()

    @Test
    fun legacyTimeoutKeepsPendingAndSchedulesChecks() = runBlocking {
        val now = System.currentTimeMillis()
        val id = Graph.passageDao.insert(TollPassage(
            boothName = "Test", lat = 0.0, lon = 0.0, timestamp = now,
            deadline = now + TimeUnit.DAYS.toMillis(15)
        ))
        try {
            PassageManager.handleTimeout(context, id)
            assertEquals(PassageStatus.PENDING, Graph.passageDao.getById(id)?.status)
            val work = WorkManager.getInstance(context)
            for (day in listOf(3, 13)) {
                val info = work.getWorkInfosForUniqueWork("pending_${id}_$day").get()
                assertEquals(WorkInfo.State.ENQUEUED, info.single().state)
                val expected = now + TimeUnit.DAYS.toMillis(day.toLong())
                assertTrue(kotlin.math.abs(info.single().nextScheduleTimeMillis - expected) < 10_000)
            }
            PassageManager.markVerified(context, id)
            assertEquals(PassageStatus.VERIFIED, Graph.passageDao.getById(id)?.status)
            PassageManager.handleTimeout(context, id)
            assertEquals(PassageStatus.VERIFIED, Graph.passageDao.getById(id)?.status)
            for (day in listOf(3, 13)) {
                val info = work.getWorkInfosForUniqueWork("pending_${id}_$day").get()
                assertEquals(WorkInfo.State.CANCELLED, info.single().state)
            }
        } finally {
            Graph.db.openHelper.writableDatabase.execSQL("DELETE FROM passages WHERE id = ?", arrayOf(id))
        }
    }

    @Test
    fun missingCalendarPermissionIsReportedAndEventIdPreserved() = runBlocking {
        val now = System.currentTimeMillis()
        val id = Graph.passageDao.insert(TollPassage(
            boothName = "Test", lat = 0.0, lon = 0.0, timestamp = now,
            deadline = now + TimeUnit.DAYS.toMillis(15),
            status = PassageStatus.UNPAID, calendarEventId = 987654321L
        ))
        try {
            val result = PassageManager.markVerified(context, id)
            assertNotNull(result)
            assertFalse(result!!.calendarRemoved)
            assertEquals(987654321L, result.passage.calendarEventId)
            assertEquals(PassageStatus.VERIFIED, Graph.passageDao.getById(id)?.status)
        } finally {
            Graph.db.openHelper.writableDatabase.execSQL("DELETE FROM passages WHERE id = ?", arrayOf(id))
        }
    }

    @Test
    fun simulationStaysPendingAndManualRiskCanBePaid() = runBlocking {
        val id = PassageManager.registerPassage(context, "Simülasyon", 0.0, 0.0, simulated = true)
        try {
            delay(16_000)
            assertEquals(PassageStatus.PENDING, Graph.passageDao.getById(id)?.status)
            PassageManager.markUnpaid(context, id)
            assertEquals(PassageStatus.UNPAID, Graph.passageDao.getById(id)?.status)
            PassageManager.markVerified(context, id)
            assertEquals(PassageStatus.VERIFIED, Graph.passageDao.getById(id)?.status)
            val work = WorkManager.getInstance(context)
            for (day in listOf(13, 14)) {
                val info = work.getWorkInfosForUniqueWork("unpaid_${id}_$day").get()
                assertEquals(WorkInfo.State.CANCELLED, info.single().state)
            }
        } finally {
            Graph.db.openHelper.writableDatabase.execSQL("DELETE FROM passages WHERE id = ?", arrayOf(id))
        }
    }

    @Test
    fun paymentMessagesRequireRelevantEvidence() {
        assertEquals(PaymentParser.Result.SUCCESS, PaymentParser.parse("HGS geçiş ücreti tahsil edilmiştir"))
        assertEquals(PaymentParser.Result.FAILURE, PaymentParser.parse("İhlalli geçiş"))
        assertEquals(PaymentParser.Result.FAILURE, PaymentParser.parse("HGS yetersiz bakiye"))
        assertEquals(PaymentParser.Result.NONE, PaymentParser.parse("HGS geçişi"))
        assertEquals(PaymentParser.Result.NONE, PaymentParser.parse("Kartınızda yetersiz bakiye"))
    }
}
