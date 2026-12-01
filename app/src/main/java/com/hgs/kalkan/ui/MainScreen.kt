package com.hgs.kalkan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hgs.kalkan.data.PassageStatus
import com.hgs.kalkan.data.TollPassage
import com.hgs.kalkan.ui.theme.StatusGreen
import com.hgs.kalkan.ui.theme.StatusRed
import com.hgs.kalkan.ui.theme.StatusYellow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

/** İzin isteme eylemleri — MainActivity'deki launcher'lara bağlanır. */
data class PermissionActions(
    val requestLocation: () -> Unit,
    val requestBackgroundLocation: () -> Unit,
    val requestNotifications: () -> Unit,
    val openNotificationListenerSettings: () -> Unit,
    val requestSms: () -> Unit,
    val requestCalendar: () -> Unit
)

private val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel, actions: PermissionActions) {
    val passages by viewModel.passages.collectAsState()
    val boothCount by viewModel.boothCount.collectAsState()
    val serviceRunning by viewModel.serviceRunning.collectAsState()
    val nearestBooth by viewModel.nearestBooth.collectAsState()
    val permissions by viewModel.permissions.collectAsState()
    val syncing by viewModel.syncing.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("HGS Kalkanı", fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { ProtectionCard(serviceRunning, permissions, viewModel::setProtection) }
            item { PermissionsCard(permissions, actions) }
            item { BoothCacheCard(boothCount, syncing, viewModel::syncBooths) }
            if (serviceRunning) {
                item {
                    Text(
                        nearestBooth?.let { "En yakın gişe: ${it.name} - ${it.distanceMeters.toInt()} metre" }
                            ?: "En yakın gişe: konum veya gişe verisi bekleniyor",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            item { SimulationPanel(viewModel) }
            item {
                Text(
                    "Son Geçişler",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            if (passages.isEmpty()) {
                item {
                    Text(
                        "Henüz geçiş kaydı yok. Koruma açıkken bir gişeden geçtiğinizde burada görünecek.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            items(passages, key = { it.id }) { passage ->
                PassageCard(passage, viewModel::openEDevlet, viewModel::markPaid, viewModel::markUnpaid)
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ProtectionCard(
    running: Boolean,
    permissions: PermissionsState,
    onToggle: (Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(
                        if (running) StatusGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        CircleShape
                    )
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (running) "Aktif Koruma: AÇIK" else "Aktif Koruma: KAPALI",
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    if (running) {
                        "Gişe yaklaşımları arka planda izleniyor."
                    } else if (!permissions.fineLocation) {
                        "Başlatmak için önce konum izni gerekli."
                    } else {
                        "Korumayı açın; gişeden geçince otomatik kayıt oluşsun."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = running, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun PermissionsCard(permissions: PermissionsState, actions: PermissionActions) {
    var expanded by remember { mutableStateOf(!permissions.allGranted) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "İzinler",
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    if (permissions.allGranted) "Tamam ✓" else "Eksik var",
                    color = if (permissions.allGranted) StatusGreen else StatusYellow,
                    style = MaterialTheme.typography.bodySmall
                )
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null
                    )
                }
            }
            if (expanded) {
                PermissionRow(
                    Icons.Filled.LocationOn, "Konum",
                    permissions.fineLocation, actions.requestLocation
                )
                PermissionRow(
                    Icons.Filled.LocationOn, "Arka Plan Konum (Her zaman izin ver)",
                    permissions.backgroundLocation, actions.requestBackgroundLocation
                )
                PermissionRow(
                    Icons.Filled.Notifications, "Bildirim Gönderme",
                    permissions.notifications, actions.requestNotifications
                )
                PermissionRow(
                    Icons.Filled.Notifications, "Bildirim Erişimi (Banka bildirimlerini okuma)",
                    permissions.notificationListener, actions.openNotificationListenerSettings
                )
                PermissionRow(
                    Icons.Filled.Sms, "SMS Okuma",
                    permissions.sms, actions.requestSms
                )
                PermissionRow(
                    Icons.Filled.CalendarMonth, "Takvim",
                    permissions.calendar, actions.requestCalendar
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    label: String,
    granted: Boolean,
    onRequest: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon, contentDescription = null,
            tint = if (granted) StatusGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium
        )
        if (granted) {
            Icon(
                Icons.Filled.Check, contentDescription = "Verildi",
                tint = StatusGreen, modifier = Modifier.size(20.dp)
            )
        } else {
            TextButton(onClick = onRequest) { Text("İzin Ver") }
        }
    }
}

@Composable
private fun BoothCacheCard(boothCount: Int, syncing: Boolean, onSync: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Gişe Veritabanı", fontWeight = FontWeight.SemiBold)
                Text(
                    "$boothCount gişe önbellekte (OpenStreetMap) — çevrimdışı çalışır",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (syncing) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            } else {
                TextButton(onClick = onSync) {
                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Güncelle")
                }
            }
        }
    }
}

@Composable
private fun SimulationPanel(viewModel: MainViewModel) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "🎬 Video / Test Paneli",
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null
                    )
                }
            }
            if (expanded) {
                Text(
                    "Sahada beklemeden geçişi ve ödeme durumlarını test et. Onay gelmezse kayıt sarı kalır.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = viewModel::simulatePassage,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusYellow, contentColor = Color(0xFF1F1A00)
                    )
                ) { Text("🛣️ Gişe Geçişini Simüle Et") }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = viewModel::simulateSuccessSms,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusGreen, contentColor = Color(0xFF002911)
                    )
                ) { Text("✅ Başarılı Banka SMS'i Simüle Et") }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = viewModel::simulateFailure,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusRed, contentColor = Color(0xFF330505)
                    )
                ) { Text("⚠️ Ödeme Alınamadı Simüle Et") }
            }
        }
    }
}

@Composable
private fun PassageCard(
    passage: TollPassage,
    onQuery: () -> Unit,
    onPaid: (Long) -> Unit,
    onUnpaid: (Long) -> Unit
) {
    val (statusColor, statusText) = when (passage.status) {
        PassageStatus.VERIFIED -> StatusGreen to "ÖDENDİ ✓"
        PassageStatus.PENDING -> StatusYellow to "KONTROL BEKLİYOR"
        PassageStatus.UNPAID -> StatusRed to "ÖDEME ALINAMADI!"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(statusColor, CircleShape)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    passage.boothName,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    dateFormat.format(Date(passage.timestamp)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(statusText, color = statusColor, fontSize = 12.sp)
            }
            if (passage.status == PassageStatus.UNPAID) {
                val remainingDays = ceil(
                    (passage.deadline - System.currentTimeMillis()).toDouble() /
                        TimeUnit.DAYS.toMillis(1)
                ).toInt().coerceAtLeast(0)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "$remainingDays",
                        color = StatusRed,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        "gün kaldı",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            TextButton(onClick = onQuery) { Text("e-Devlet'te Sorgula") }
            Row {
                if (passage.status != PassageStatus.VERIFIED || passage.calendarEventId != null) {
                    TextButton(onClick = { onPaid(passage.id) }) { Text("Ödendi ✓") }
                }
                if (passage.status != PassageStatus.UNPAID) {
                    TextButton(onClick = { onUnpaid(passage.id) }) { Text("İhlal Var (!)") }
                }
            }
            }
        }
    }
}
