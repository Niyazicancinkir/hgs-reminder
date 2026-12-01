package com.hgs.kalkan.logic

import java.util.Locale

/**
 * Banka/operatör SMS ve bildirim metinlerini tamamen cihaz üzerinde analiz eder.
 * Hiçbir veri dışarı gönderilmez.
 */
object PaymentParser {

    enum class Result { NONE, SUCCESS, FAILURE }

    private val trLocale = Locale("tr", "TR")

    /** HGS/otoyol bağlamını belirleyen anahtar kelimeler. */
    private val contextKeywords = listOf(
        "hgs", "ogs", "otoyol", "geçiş ücreti", "gişe", "köprü geçiş", "otoyol geçiş"
    )

    /** Başarılı tahsilat kalıpları. */
    private val successKeywords = listOf(
        "tahsil edilmiştir", "tahsil edildi", "ödendi", "ödenmiştir",
        "çekilmiştir", "bakiyenizden düşülmüştür", "bakiyenizden düşüldü", "düşülmüştür"
    )

    /** Başarısız / ihlalli geçiş kalıpları. */
    private val failureKeywords = listOf(
        "yetersiz bakiye", "ihlalli geçiş", "ödemesiz geçiş",
        "tahsil edilemedi", "tahsil edilememiştir", "kaçak geçiş"
    )

    fun parse(text: String): Result {
        if (text.isBlank()) return Result.NONE
        val t = text.lowercase(trLocale)

        val hasContext = contextKeywords.any { t.contains(it) } ||
            listOf("ihlalli geçiş", "ödemesiz geçiş", "kaçak geçiş").any { t.contains(it) }
        if (!hasContext) return Result.NONE

        if (failureKeywords.any { t.contains(it) }) return Result.FAILURE
        if (successKeywords.any { t.contains(it) }) return Result.SUCCESS
        return Result.NONE
    }
}
