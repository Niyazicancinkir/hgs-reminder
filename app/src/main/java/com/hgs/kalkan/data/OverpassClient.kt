package com.hgs.kalkan.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * OpenStreetMap Overpass API'den Türkiye genelindeki `barrier=toll_booth`
 * düğümlerini çeker. Veri yerel Room önbelleğine yazılır; uygulama sonrasında
 * tamamen çevrimdışı çalışır.
 */
object OverpassClient {

    private val ENDPOINTS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter",
        "https://overpass.private.coffee/api/interpreter"
    )

    private const val USER_AGENT = "HGSKalkan/1.0 (Android; yerel gise onbellegi)"

    private const val QUERY = """
        [out:json][timeout:90];
        area["ISO3166-1"="TR"][admin_level=2]->.tr;
        node["barrier"="toll_booth"](area.tr);
        out body;
    """

    suspend fun fetchTurkeyTollBooths(): List<TollBooth> = withContext(Dispatchers.IO) {
        var lastError: Exception? = null
        for (endpoint in ENDPOINTS) {
            try {
                val booths = fetchFrom(endpoint)
                if (booths.isNotEmpty()) return@withContext booths
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Overpass sonuç döndürmedi")
    }

    private fun fetchFrom(endpoint: String): List<TollBooth> {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 120_000
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        return try {
            conn.outputStream.use {
                it.write(("data=" + URLEncoder.encode(QUERY, "UTF-8")).toByteArray())
            }
            if (conn.responseCode != 200) {
                throw IllegalStateException("Overpass HTTP ${conn.responseCode}")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parse(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(json: String): List<TollBooth> {
        val elements = JSONObject(json).optJSONArray("elements") ?: return emptyList()
        val result = ArrayList<TollBooth>(elements.length())
        for (i in 0 until elements.length()) {
            val el = elements.getJSONObject(i)
            if (el.optString("type") != "node") continue
            val id = el.optLong("id")
            val lat = el.optDouble("lat", Double.NaN)
            val lon = el.optDouble("lon", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) continue
            val tags = el.optJSONObject("tags")
            val name = tags?.optString("name")?.takeIf { it.isNotBlank() } ?: "Gişe #$id"
            result.add(TollBooth(id = id, name = name, lat = lat, lon = lon))
        }
        return result
    }

    /**
     * Overpass'a hiç erişilemezse kullanılan, İzmir çevresi ağırlıklı yaklaşık
     * yedek gişe listesi. Senkronizasyon başarılı olunca gerçek OSM verisiyle
     * değiştirilir.
     */
    val fallbackBooths: List<TollBooth> = listOf(
        TollBooth(-1, "Işıkkent Gişeleri (O-31 İzmir-Aydın)", 38.4052, 27.2455),
        TollBooth(-2, "Kemalpaşa Gişeleri (O-31)", 38.4300, 27.3600),
        TollBooth(-3, "Belevi Gişeleri (O-31 Selçuk)", 38.0120, 27.4550),
        TollBooth(-4, "Zeytinler Gişeleri (O-32 İzmir-Çeşme)", 38.3160, 26.5890),
        TollBooth(-5, "Urla Gişeleri (O-32)", 38.3450, 26.7700),
        TollBooth(-6, "Işıklar Gişeleri (O-30 İzmir Çevre Yolu)", 38.4660, 27.2800)
    )
}
