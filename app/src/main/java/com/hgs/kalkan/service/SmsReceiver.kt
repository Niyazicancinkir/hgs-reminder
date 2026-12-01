package com.hgs.kalkan.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.hgs.kalkan.data.Graph
import com.hgs.kalkan.logic.PassageManager
import com.hgs.kalkan.logic.PaymentParser
import kotlinx.coroutines.launch

/**
 * Gelen SMS'leri yalnızca cihaz üzerinde tarar (HGS anahtar kelimeleri);
 * eşleşme yoksa hiçbir işlem yapmaz.
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val body = messages.joinToString(separator = "") { it.messageBody.orEmpty() }

        val result = PaymentParser.parse(body)
        if (result == PaymentParser.Result.NONE) return

        Graph.init(context.applicationContext)
        val pendingResult = goAsync()
        Graph.appScope.launch {
            try {
                when (result) {
                    PaymentParser.Result.SUCCESS ->
                        PassageManager.markLatestPendingVerified(context)
                    PaymentParser.Result.FAILURE ->
                        PassageManager.markLatestPendingUnpaid(context)
                    PaymentParser.Result.NONE -> Unit
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
