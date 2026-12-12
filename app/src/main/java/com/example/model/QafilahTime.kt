package com.example.model

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object QafilahTime {
    val RIYADH_ZONE: ZoneId = ZoneId.of("Asia/Riyadh")
    const val DUE_LEAD_MIN = 20
    const val MISS_AFTER_MIN = 35
    const val UPCOMING_HORIZON_MIN = 180

    private val AR_LOCALE = Locale("ar", "EG")

    private val ARABIC_DAYS = mapOf(
        1 to "الاثنين",
        2 to "الثلاثاء",
        3 to "الأربعاء",
        4 to "الخميس",
        5 to "الجمعة",
        6 to "السبت",
        7 to "الأحد"
    )

    private val ARABIC_MONTHS = mapOf(
        1 to "يناير",
        2 to "فبراير",
        3 to "مارس",
        4 to "أبريل",
        5 to "مايو",
        6 to "يونيو",
        7 to "يوليو",
        8 to "أغسطس",
        9 to "سبتمبر",
        10 to "أكتوبر",
        11 to "نوفمبر",
        12 to "ديسمبر"
    )

    fun nowRiyadh(): ZonedDateTime = ZonedDateTime.now(RIYADH_ZONE)

    fun todayRiyadh(): String = nowRiyadh().toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)

    fun nowMinutesRiyadh(): Int {
        val z = nowRiyadh()
        return z.hour * 60 + z.minute
    }

    fun addDays(dateStr: String, offsetDays: Long): String {
        val base = runCatching { LocalDate.parse(dateStr) }.getOrElse { nowRiyadh().toLocalDate() }
        return base.plusDays(offsetDays).format(DateTimeFormatter.ISO_LOCAL_DATE)
    }

    fun parseTimeMinutes(timeLabel: String): Int? {
        val parts = timeLabel.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun normalizeTimeLabel(raw: String): String? {
        val clean = raw.trim()
        val match = Regex("^(\\d{1,2}):(\\d{2})$").find(clean) ?: return null
        val h = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return "%02d:%02d".format(Locale.US, h, m)
    }

    fun parseTimesList(raw: String): List<String> {
        return raw.split(",", "،", " ", "\n")
            .mapNotNull { normalizeTimeLabel(it) }
            .distinct()
            .sorted()
            .take(12)
    }

    @Volatile
    var useArabicDigits: Boolean = true

    fun formatArabic12h(timeLabel: String): String {
        val mins = parseTimeMinutes(timeLabel) ?: return toArabicDigitsStr(timeLabel)
        val h24 = mins / 60
        val m = mins % 60
        val suffix = if (h24 < 12) "ص" else "م"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        val formatted = "%d:%02d %s".format(Locale.US, h12, m, suffix)
        return toArabicDigitsStr(formatted)
    }

    fun formatArabicDate(dateStr: String): String {
        val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return dateStr
        val dayName = ARABIC_DAYS[date.dayOfWeek.value] ?: ""
        val monthName = ARABIC_MONTHS[date.monthValue] ?: ""
        return "$dayName ${toArabicDigits(date.dayOfMonth)} $monthName ${toArabicDigits(date.year)}"
    }

    fun formatArabicShortDate(dateStr: String): String {
        val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return dateStr
        val monthName = ARABIC_MONTHS[date.monthValue] ?: ""
        return "${toArabicDigits(date.dayOfMonth)} $monthName"
    }

    fun tripDayLabel(startDate: String, totalDays: Long, todayStr: String = todayRiyadh()): String {
        val start = runCatching { LocalDate.parse(startDate) }.getOrNull() ?: return "يوم ${toArabicDigits(1)}"
        val today = runCatching { LocalDate.parse(todayStr) }.getOrNull() ?: return "يوم ${toArabicDigits(1)}"
        val diff = ChronoUnit.DAYS.between(start, today) + 1
        return when {
            diff < 1 -> "قبل السفر بـ ${toArabicDigits((1 - diff).toInt())} يوم"
            diff > totalDays -> "اكتملت الرحلة (${toArabicDigits(totalDays.toInt())} يوماً)"
            else -> "اليوم ${toArabicDigits(diff.toInt())} من ${toArabicDigits(totalDays.toInt())}"
        }
    }

    fun slotState(timeLabel: String, taken: Boolean, nowMinutes: Int = nowMinutesRiyadh()): Pair<DoseSlotState, Int> {
        val slotMin = parseTimeMinutes(timeLabel) ?: return DoseSlotState.UPCOMING to 0
        val delta = nowMinutes - slotMin
        if (taken) return DoseSlotState.TAKEN to delta
        return when {
            nowMinutes < slotMin - DUE_LEAD_MIN -> DoseSlotState.UPCOMING to delta
            nowMinutes <= slotMin + MISS_AFTER_MIN -> DoseSlotState.DUE to delta
            else -> DoseSlotState.MISSED to delta
        }
    }

    fun formatRelativeMinutes(deltaMinutes: Int): String {
        val absMin = kotlin.math.abs(deltaMinutes)
        return when {
            absMin < 2 -> "الآن"
            deltaMinutes > 0 -> {
                if (absMin >= 60) "منذ ${toArabicDigits(absMin / 60)} س ${toArabicDigits(absMin % 60)} د"
                else "منذ ${toArabicDigits(absMin)} د"
            }
            else -> {
                if (absMin >= 60) "بعد ${toArabicDigits(absMin / 60)} س ${toArabicDigits(absMin % 60)} د"
                else "بعد ${toArabicDigits(absMin)} د"
            }
        }
    }

    fun toArabicDigits(value: Int): String {
        if (!useArabicDigits) return value.toString()
        val map = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
        return value.toString().map { ch ->
            if (ch in '0'..'9') map[ch - '0'] else ch
        }.joinToString("")
    }

    fun toArabicDigitsStr(text: String): String {
        if (!useArabicDigits) return text
        val map = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
        return text.map { ch ->
            if (ch in '0'..'9') map[ch - '0'] else ch
        }.joinToString("")
    }
}
