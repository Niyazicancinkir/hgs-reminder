package com.hgs.kalkan.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hgs.kalkan.data.Graph
import com.hgs.kalkan.logic.PassageManager

class ReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        Graph.init(applicationContext)
        val passageId = inputData.getLong(KEY_PASSAGE_ID, -1L)
        val dayNo = inputData.getInt(KEY_DAY_NO, 14)
        if (passageId <= 0) return Result.failure()

        val pending = inputData.getBoolean(KEY_PENDING, false)
        PassageManager.showReminder(applicationContext, passageId, dayNo, pending)
        return Result.success()
    }

    companion object {
        const val KEY_PASSAGE_ID = "passage_id"
        const val KEY_DAY_NO = "day_no"
        const val KEY_PENDING = "pending"
    }
}
