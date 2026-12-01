package com.hgs.kalkan.logic

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hgs.kalkan.MainActivity
import com.hgs.kalkan.R
import com.hgs.kalkan.data.TollPassage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Notifier {
    const val EDEVLET_URL = "https://www.turkiye.gov.tr/karayollari-otoyol-kopru-ve-tunel-gecis-ihlalli-gecis-ve-borc-sorgulama-plakaya-bagli-gercek-kisi"
    const val CHANNEL_SERVICE = "protection_service"
    const val CHANNEL_ALERT = "payment_alerts"
    const val CHANNEL_INFO = "payment_info"

    const val SERVICE_NOTIFICATION_ID = 1

    private val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR"))

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SERVICE, "Koruma Servisi", NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Arka plan gişe takibi durum bildirimi" }
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ALERT, "Ödeme Uyarıları", NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Ödeme alınamayan geçişler ve son gün uyarıları" }
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_INFO, "Bilgilendirme", NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Sessiz ödeme onayı bildirimleri"
                setSound(null, null)
            }
        )
    }

    private fun contentIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    fun serviceNotification(context: Context): Notification =
        NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("HGS Kalkanı aktif")
            .setContentText("Gişe geçişleri izleniyor…")
            .setOngoing(true)
            .setContentIntent(contentIntent(context))
            .build()

    fun showPassageDetected(context: Context, passage: TollPassage) {
        notifySafe(
            context, passage.id.toInt() + 1000,
            NotificationCompat.Builder(context, CHANNEL_INFO)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Gişe geçişi tespit edildi")
                .setContentText("${passage.boothName} — kontrol bekliyor")
                .setContentIntent(contentIntent(context))
                .setAutoCancel(true)
                .build()
        )
    }

    fun showPaymentVerified(context: Context, passage: TollPassage) {
        notifySafe(
            context, passage.id.toInt() + 2000,
            NotificationCompat.Builder(context, CHANNEL_INFO)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Geçiş onaylandı ✅")
                .setContentText("Geçiş onaylandı, ödeme alındı — ${passage.boothName}")
                .setSilent(true)
                .setContentIntent(contentIntent(context))
                .setAutoCancel(true)
                .build()
        )
    }

    fun showUnpaidAlert(context: Context, passage: TollPassage) {
        notifySafe(
            context, passage.id.toInt() + 3000,
            NotificationCompat.Builder(context, CHANNEL_ALERT)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("⚠️ Riskli geçiş bildirildi!")
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        "Gişe geçişi için ödeme sorunu bildirildi. " +
                            "Geçiş tarihinden itibaren 15 günlük süreyi kontrol edin.\n" +
                            "${passage.boothName} — ${dateFormat.format(Date(passage.timestamp))}"
                    )
                )
                .setContentText("Ödeme sorunu bildirildi. Geçişinizi e-Devlet'ten kontrol edin.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setContentIntent(contentIntent(context))
                .setAutoCancel(true)
                .build()
        )
    }

    fun showPendingReminder(context: Context, passage: TollPassage, dayNo: Int) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(EDEVLET_URL))
        val pendingIntent = PendingIntent.getActivity(
            context, passage.id.toInt() + 5000 + dayNo, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = "Gişe geçişinizin üzerinden $dayNo gün geçti. Bankadan otomatik onay gelmedi, e-Devlet'ten kontrol etmek için dokunun."
        notifySafe(
            context, passage.id.toInt() + 5000 + dayNo,
            NotificationCompat.Builder(context, CHANNEL_ALERT)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("HGS geçişinizi kontrol edin")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()
        )
    }

    fun showDeadlineReminder(context: Context, passage: TollPassage, dayNo: Int) {
        notifySafe(
            context, passage.id.toInt() + 4000 + dayNo,
            NotificationCompat.Builder(context, CHANNEL_ALERT)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("🚨 HGS son ödeme uyarısı ($dayNo. gün)")
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        "Geçişin son ödeme tarihini kontrol edin. " +
                            "${passage.boothName} (${dateFormat.format(Date(passage.timestamp))}) " +
                            "geçişinin ödemesini hemen yapın."
                    )
                )
                .setContentText("Geçişin son ödeme tarihini kontrol edin.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setContentIntent(contentIntent(context))
                .setAutoCancel(true)
                .build()
        )
    }

    private fun notifySafe(context: Context, id: Int, notification: Notification) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED || android.os.Build.VERSION.SDK_INT < 33
        if (!granted) return
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Bildirim izni geri alınmış olabilir; sessizce yoksay.
        }
    }
}
