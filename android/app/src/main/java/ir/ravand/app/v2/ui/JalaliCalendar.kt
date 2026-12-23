package ir.ravand.app.v2.ui

import java.util.Calendar
import java.util.Locale

data class JalaliDate(val year: Int, val month: Int, val day: Int) {
    fun toIsoNumeric(): String = "%04d/%02d/%02d".format(Locale.US, year, month, day)
    fun toPersianNumeric(): String = toPersianDigits(toIsoNumeric())
    fun toPersianFull(): String = "${toPersianDigits(day.toString())} ${JalaliCalendar.monthName(month)} ${toPersianDigits(year.toString())}"
    fun toGregorianIso(): String {
        val (gy, gm, gd) = JalaliCalendar.jalaliToGregorian(year, month, day)
        return "%04d-%02d-%02d".format(Locale.US, gy, gm, gd)
    }
}

fun toPersianDigits(input: String): String {
    val map = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    val sb = StringBuilder(input.length)
    for (ch in input) {
        if (ch in '0'..'9') sb.append(map[ch - '0']) else sb.append(ch)
    }
    return sb.toString()
}

/**
 * تبدیل دقیق تقویم میلادی ↔ هجری شمسی (بدون نیاز به کتابخانه خارجی و کاملاً آفلاین)
 */
object JalaliCalendar {
    val MONTHS = listOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند",
    )

    val WEEKDAYS_SHORT = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

    fun monthName(month: Int): String = MONTHS.getOrElse(month - 1) { "" }

    fun isLeapYear(jy: Int): Boolean {
        val a = ((jy - 474) % 2820) + 474
        return (((a + 38) * 682) % 2816) < 682
    }

    fun daysInMonth(jy: Int, jm: Int): Int = when {
        jm in 1..6 -> 31
        jm in 7..11 -> 30
        jm == 12 -> if (isLeapYear(jy)) 30 else 29
        else -> 30
    }

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gDaysInMonth = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        var gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gDaysInMonth[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return JalaliDate(jy, jm, jd)
    }

    fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        var jy2 = jy + 1595
        var days = -355668 + (365 * jy2) + ((jy2 / 33) * 8) + (((jy2 % 33) + 3) / 4) + jd + (if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186)
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * (--days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val isGregLeap = (gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)
        val salA = intArrayOf(0, 31, if (isGregLeap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 0
        while (gm < 13 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return Triple(gy, gm, gd)
    }

    /** 0 = شنبه ، 1 = یکشنبه ... 6 = جمعه */
    fun weekdayOf(jy: Int, jm: Int, jd: Int): Int {
        val (gy, gm, gd) = jalaliToGregorian(jy, jm, jd)
        val cal = Calendar.getInstance().apply { set(gy, gm - 1, gd, 12, 0, 0) }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> 0
            Calendar.SUNDAY -> 1
            Calendar.MONDAY -> 2
            Calendar.TUESDAY -> 3
            Calendar.WEDNESDAY -> 4
            Calendar.THURSDAY -> 5
            else -> 6
        }
    }

    fun today(): JalaliDate {
        val cal = Calendar.getInstance()
        return gregorianToJalali(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    fun parseGregorianIso(iso: String): JalaliDate? {
        val part = iso.trim().take(10)
        val m = Regex("""^(\d{4})-(\d{2})-(\d{2})$""").matchEntire(part) ?: return null
        val (gy, gm, gd) = m.destructured
        return gregorianToJalali(gy.toInt(), gm.toInt(), gd.toInt())
    }

    fun formatIsoDateToPersian(iso: String): String {
        return parseGregorianIso(iso)?.toPersianFull() ?: toPersianDigits(iso)
    }

    fun formatIsoDateTimeToPersian(isoDateTime: String): String {
        val trimmed = isoDateTime.trim()
        val jDate = parseGregorianIso(trimmed) ?: return toPersianDigits(trimmed)
        val time = if (trimmed.length >= 16) trimmed.substring(11, 16) else ""
        return if (time.isNotBlank()) "${jDate.toPersianFull()} · ${toPersianDigits(time)}" else jDate.toPersianFull()
    }

    fun monthRangeGregorian(jy: Int, jm: Int): Pair<String, String> {
        val start = JalaliDate(jy, jm, 1).toGregorianIso()
        val end = JalaliDate(jy, jm, daysInMonth(jy, jm)).toGregorianIso()
        return start to end
    }
}
