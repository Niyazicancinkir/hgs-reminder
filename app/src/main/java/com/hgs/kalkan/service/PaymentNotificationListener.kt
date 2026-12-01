package com.hgs.kalkan.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.hgs.kalkan.data.Graph
import com.hgs.kalkan.logic.PassageManager
import com.hgs.kalkan.logic.PaymentParser
import kotlinx.coroutines.launch

/**
 * Banka/operatör uygulamalarının bildirimlerini yalnızca cihaz üzerinde tarar;
 * HGS tahsilat onayı veya ihlal mesajı yakalarsa geçiş kaydını günceller.
 */
class PaymentNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()

        handleIncomingMessage(this, "$title $text $bigText")
    }
}

/** Bildirim ve SMS dinleyicilerinin ortak işleme noktası. */
fun handleIncomingMessage(context: android.content.Context, messageText: String) {
    Graph.init(context.applicationContext)
    when (PaymentParser.parse(messageText)) {
        PaymentParser.Result.SUCCESS -> Graph.appScope.launch {
            PassageManager.markLatestPendingVerified(context)
        }
        PaymentParser.Result.FAILURE -> Graph.appScope.launch {
            PassageManager.markLatestPendingUnpaid(context)
        }
        PaymentParser.Result.NONE -> Unit
    }
}
