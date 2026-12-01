package com.hgs.kalkan.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hgs.kalkan.data.Graph
import com.hgs.kalkan.logic.PassageManager

/**
 * Eski sürümden kalan zaman aşımı işlerini yeni hatırlatıcılara dönüştürür.
 */
class VerificationTimeoutWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        Graph.init(applicationContext)
        val passageId = inputData.getLong(KEY_PASSAGE_ID, -1L)
        if (passageId <= 0) return Result.failure()
        PassageManager.handleTimeout(applicationContext, passageId)
        return Result.success()
    }

    companion object {
        const val KEY_PASSAGE_ID = "passage_id"
    }
}
