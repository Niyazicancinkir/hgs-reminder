# HGS Kalkanı 🛡️

Türkiye'deki otoyol/köprü gişelerinden (HGS) geçiş anını **GPS geofencing** ile tespit eden,
banka/operatör **bildirim ve SMS'lerini yalnızca cihaz üzerinde** tarayarak ödeme onayını takip eden
ve ödeme alınamazsa **15 günlük cezasız süre** dolmadan uyaran, tamamen yerel (local-first) Android uygulaması.

> SMS, bildirim ve geçiş kayıtları uygulama tarafından sunucuya gönderilmez. Gişe verilerini
> indirirken Overpass sunucusuyla bağlantı kurulur ve sunucu IP adresinizi görebilir.

## Derleme (tek tık)

1. Projeyi **Android Studio** ile açın (`File > Open` → bu klasör).
2. Gradle senkronizasyonu bitince **Run ▶** veya `Build > Build APK(s)`.

Komut satırından:

```powershell
.\gradlew.bat assembleDebug
# Çıktı: app\build\outputs\apk\debug\app-debug.apk
```

> Gradle için JDK 17 kullanın; Android Studio'da Gradle JDK ayarından seçebilir veya
> komut satırında `JAVA_HOME` ortam değişkenini JDK 17'ye ayarlayabilirsiniz.
> `local.properties` makineye özeldir ve Git'e eklenmez; Android Studio gerekirse kendisi oluşturur.

## 🔊 Meme sesi (kendi MP3'ünü koyma)

Gişe geçişinde çalan ses dosyası şuradadır:

```
app/src/main/res/raw/meme_sound.mp3
```

**Kendi sesinizi kullanmak için MP3 dosyanızı bu konuma, adı tam olarak `meme_sound.mp3`
olacak şekilde kopyalayıp üzerine yazın**
(Android kaynak adları yalnızca küçük harf/rakam/alt çizgi kabul eder). Sonra yeniden derleyin.
Ses dosyasını herkese açık paylaşmadan önce paylaşım haklarına sahip olduğunuzdan emin olun.

Ses, telefon sessiz modda olsa bile **medya ses kanalından** çalınır; medya sesi %60'ın altındaysa
otomatik olarak %80'e yükseltilir.

## İş akışı

```
Gişeye 50 m yaklaşma (hız > ~11 km/s)
  → meme_sound.mp3 çalar + SARI "KONTROL BEKLİYOR" kaydı (5 dk cooldown)
  ├─ Banka bildirimi/SMS ödeme onayı veya kartta "Ödendi" → YEŞİL
  ├─ İhlal bildirimi/SMS veya kartta "İhlal Var" → KIRMIZI + yüksek öncelikli uyarı
  │    → 13. ve 14. gün uyarıları ve izin varsa 14. gün takvim etkinliği
  └─ Onay gelmezse SARI kalır → 3. ve 13. gün e-Devlet kontrol hatırlatıcısı
```

Her karttaki bağlantı [Karayolları ihlalli geçiş ve borç sorgulamasını](https://www.turkiye.gov.tr/karayollari-otoyol-kopru-ve-tunel-gecis-ihlalli-gecis-ve-borc-sorgulama-plakaya-bagli-gercek-kisi) tarayıcıda açar; ödeme durumunu uygulama
otomatik olarak e-Devlet'ten okuyamaz. Ödendi işaretlemek hatırlatıcıları ve
oluşturulmuş takvim etkinliğini iptal eder. Takvim izni geri alınmışsa etkinliğin
silinemediği bildirilir; izin verip karttaki düğmeyi tekrar kullanın.
Mevcut sarı kayıtların henüz gelmemiş hatırlatıcıları güncellemeden sonra planlanır.
Eski kırmızı kayıtlar otomatik değiştirilmez; her birini kontrol edip elle işaretleyin.
WorkManager bildirim zamanları pil tasarrufu ve sistem koşullarına göre gecikebilir.
Gişe konumları ve mesaj eşleştirmeleri kesin ödeme kanıtı değildir; resmi sorguyu kontrol edin.

## Gişe verisi

- İlk açılışta Overpass API'den Türkiye genelindeki `barrier=toll_booth` düğümleri (~500+ gişe)
  indirilir ve Room veritabanına önbelleklenir → **offline çalışır**.
- Ana ekrandaki **Gişe Veritabanı > Güncelle** ile istediğiniz zaman tazeleyebilirsiniz.
- İnternet hiç yoksa İzmir çevresi ağırlıklı yaklaşık koordinatlı yedek liste yüklenir
  (ilk başarılı senkronda gerçek OSM verisiyle değişir).

## İzinler

Ana ekrandaki **İzinler** kartından tek tek, kullanıcı dostu butonlarla istenir:

| İzin | Neden |
|---|---|
| Konum + Arka Plan Konum | Gişe yaklaşımını uygulama kapalıyken de tespit (foreground service) |
| Bildirim Gönderme (API 33+) | Uyarı ve durum bildirimleri |
| Bildirim Erişimi | Banka uygulaması bildirimlerinden ödeme onayını okuma (ayarlar sayfasına yönlendirir) |
| SMS Okuma | Banka/operatör SMS'lerinden ödeme onayını okuma |
| Takvim | Son ödeme günü etkinliği ekleme |

## 🎬 Video / Test Paneli

Ana ekranda **"🎬 Video / Test Paneli"** kartını genişletin:

1. **Gişe Geçişini Simüle Et** — meme sesi çalar ve SARI kayıt açılır; kendiliğinden kırmızıya dönmez.
2. **Başarılı Banka SMS'i Simüle Et** — bekleyen kayıt YEŞİL (ÖDENDİ) olur.
3. **Ödeme Alınamadı Simüle Et** — kayıt KIRMIZI olur, yüksek öncelikli bildirim
   gelir, takvime etkinlik eklenir (takvim izni verildiyse).

## Mimari

- **Kotlin + Jetpack Compose (Material 3, koyu tema)**, minSdk 26 / targetSdk 35
- **Room**: `passages` (geçiş geçmişi + durum + 15 gün sayaç), `booths` (gişe önbelleği)
- **FusedLocationProviderClient** + foreground `LocationService` (50 m yarıçap, 5 dk cooldown)
- **NotificationListenerService** + `SMS_RECEIVED` receiver → `PaymentParser` (yerel anahtar kelime analizi)
- **WorkManager**: sarı kayıtlar için 3./13. gün, riskli kayıtlar için 13./14. gün hatırlatıcıları
- **CalendarContract**: +14 gün hatırlatıcılı takvim etkinliği
- **BootReceiver**: cihaz yeniden başlayınca koruma açıksa servisi geri başlatır
