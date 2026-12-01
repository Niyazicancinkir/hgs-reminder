package com.hgs.kalkan.ui

import android.Manifest
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hgs.kalkan.data.Graph
import com.hgs.kalkan.data.OverpassClient
import com.hgs.kalkan.data.TollPassage
import com.hgs.kalkan.logic.PassageManager
import com.hgs.kalkan.logic.Notifier
import com.hgs.kalkan.service.LocationService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PermissionsState(
    val fineLocation: Boolean = false,
    val backgroundLocation: Boolean = false,
    val notifications: Boolean = false,
    val notificationListener: Boolean = false,
    val sms: Boolean = false,
    val calendar: Boolean = false
) {
    val allGranted: Boolean
        get() = fineLocation && backgroundLocation && notifications &&
            notificationListener && sms && calendar
}

class MainViewModel(app: Application) : AndroidViewModel(app) {

    init {
        Graph.init(app)
        // İlk açılış: gişe önbelleği boşsa Overpass'tan indirmeyi dene.
        viewModelScope.launch {
            if (Graph.boothDao.count() == 0) syncBooths()
        }
    }

    val passages: StateFlow<List<TollPassage>> = Graph.passageDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val boothCount: StateFlow<Int> = Graph.boothDao.observeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val serviceRunning: StateFlow<Boolean> = LocationService.running
    val nearestBooth = LocationService.nearestBooth

    private val _permissions = MutableStateFlow(PermissionsState())
    val permissions: StateFlow<PermissionsState> = _permissions

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages

    fun refreshPermissions() {
        val ctx = getApplication<Application>()
        fun has(p: String) =
            ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

        _permissions.value = PermissionsState(
            fineLocation = has(Manifest.permission.ACCESS_FINE_LOCATION),
            backgroundLocation = has(Manifest.permission.ACCESS_BACKGROUND_LOCATION),
            notifications = Build.VERSION.SDK_INT < 33 ||
                has(Manifest.permission.POST_NOTIFICATIONS),
            notificationListener = NotificationManagerCompat
                .getEnabledListenerPackages(ctx).contains(ctx.packageName),
            sms = has(Manifest.permission.RECEIVE_SMS),
            calendar = has(Manifest.permission.WRITE_CALENDAR) &&
                has(Manifest.permission.READ_CALENDAR)
        )
    }

    fun setProtection(enabled: Boolean) {
        val ctx = getApplication<Application>()
        Graph.prefs.protectionEnabled = enabled
        if (enabled) {
            if (!_permissions.value.fineLocation) {
                _messages.tryEmit("Önce konum iznini verin.")
                Graph.prefs.protectionEnabled = false
                return
            }
            LocationService.start(ctx)
            _messages.tryEmit("Koruma aktif: gişeler izleniyor.")
        } else {
            LocationService.stop(ctx)
            _messages.tryEmit("Koruma kapatıldı.")
        }
    }

    fun syncBooths() {
        if (_syncing.value) return
        _syncing.value = true
        viewModelScope.launch {
            try {
                val booths = OverpassClient.fetchTurkeyTollBooths()
                if (booths.isNotEmpty()) {
                    Graph.boothDao.deleteAll()
                    Graph.boothDao.insertAll(booths)
                    Graph.prefs.lastBoothSync = System.currentTimeMillis()
                    _messages.emit("${booths.size} gişe indirildi ve önbelleğe alındı.")
                } else {
                    _messages.emit("Overpass sonuç döndürmedi, mevcut önbellek korunuyor.")
                }
            } catch (e: Exception) {
                if (Graph.boothDao.count() == 0) {
                    Graph.boothDao.insertAll(OverpassClient.fallbackBooths)
                    _messages.emit("İnternet yok: İzmir çevresi yedek gişe listesi yüklendi.")
                } else {
                    _messages.emit("Gişe güncellemesi başarısız: ${e.message}")
                }
            } finally {
                _syncing.value = false
            }
        }
    }

    // ---- Simülasyon / video çekim paneli ----

    fun openEDevlet() {
        val context = getApplication<Application>()
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(Notifier.EDEVLET_URL))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: ActivityNotFoundException) {
            _messages.tryEmit("Bağlantıyı açacak bir tarayıcı bulunamadı.")
        }
    }

    fun markPaid(id: Long) {
        viewModelScope.launch {
            val result = PassageManager.markVerified(getApplication(), id)
            _messages.emit(when {
                result == null -> "Geçiş kaydı bulunamadı."
                !result.calendarRemoved -> "Ödendi olarak işaretlendi; takvim etkinliği silinemedi. Takvim iznini kontrol edip tekrar deneyin."
                else -> "Geçiş ödendi olarak işaretlendi."
            })
        }
    }

    fun markUnpaid(id: Long) {
        viewModelScope.launch {
            val result = PassageManager.markUnpaid(getApplication(), id)
            _messages.emit(
                if (result == null) "Geçiş kaydı bulunamadı."
                else if (result.calendarEventId == null) "Riskli olarak işaretlendi; takvim etkinliği eklenemedi. Takvim iznini ve takviminizi kontrol edin."
                else "Geçiş riskli olarak işaretlendi."
            )
        }
    }

    fun simulatePassage() {
        viewModelScope.launch {
            PassageManager.registerPassage(
                getApplication(),
                boothName = "TEST — Işıkkent Gişeleri (Simülasyon)",
                lat = 38.4052,
                lon = 27.2455,
                simulated = true
            )
            _messages.emit("Gişe geçişi simüle edildi — kontrol bekleniyor.")
        }
    }

    fun simulateSuccessSms() {
        viewModelScope.launch {
            val verified = PassageManager.markLatestPendingVerified(getApplication())
            _messages.emit(
                if (verified != null) "Ödeme onayı yakalandı: kayıt YEŞİL (ÖDENDİ)."
                else "Bekleyen (sarı) geçiş kaydı yok — önce geçiş simüle edin."
            )
        }
    }

    fun simulateFailure() {
        viewModelScope.launch {
            val unpaid = PassageManager.markLatestPendingUnpaid(getApplication())
            _messages.emit(
                if (unpaid != null) {
                    if (unpaid.calendarEventId != null) "Kayıt riskli: uyarı ve takvim etkinliği oluşturuldu."
                    else "Kayıt riskli: takvim etkinliği eklenemedi; takvim iznini ve takviminizi kontrol edin."
                } else {
                    "Bekleyen (sarı) geçiş kaydı yok — önce geçiş simüle edin."
                }
            )
        }
    }
}
