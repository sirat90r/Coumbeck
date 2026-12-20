package com.example.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

object AppStrings {
    private val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    fun digits(value: Int, lang: String = "bn"): String = digits(value.toString(), lang)
    fun digits(value: Long, lang: String = "bn"): String = digits(value.toString(), lang)

    fun digits(raw: String, lang: String = "bn"): String {
        if (lang != "bn") return raw
        val sb = StringBuilder(raw.length)
        for (c in raw) {
            if (c in '0'..'9') sb.append(bnDigits[c - '0']) else sb.append(c)
        }
        return sb.toString()
    }

    fun greetingPart(hour: Int, lang: String): String {
        return if (lang == "en") {
            when (hour) {
                in 4..11 -> "Good Morning"
                in 12..15 -> "Good Noon"
                in 16..17 -> "Good Afternoon"
                in 18..19 -> "Good Evening"
                else -> "Good Night"
            }
        } else {
            when (hour) {
                in 4..11 -> "শুভ সকাল"
                in 12..15 -> "শুভ দুপুর"
                in 16..17 -> "শুভ বিকেল"
                in 18..19 -> "শুভ সন্ধ্যা"
                else -> "শুভ রাত্রি"
            }
        }
    }

    fun periodOfDay(hour: Int, lang: String): String {
        return if (lang == "en") {
            if (hour < 12) "AM" else "PM"
        } else {
            when (hour) {
                in 4..11 -> "সকাল"
                in 12..15 -> "দুপুর"
                in 16..17 -> "বিকেল"
                in 18..19 -> "সন্ধ্যা"
                else -> "রাত"
            }
        }
    }

    fun formatMinute12h(minuteOfDay: Int, lang: String): String {
        val m = ((minuteOfDay % 1440) + 1440) % 1440
        val h24 = m / 60
        val min = m % 60
        val h12 = when (val mod = h24 % 12) {
            0 -> 12
            else -> mod
        }
        val period = periodOfDay(h24, lang)
        val raw = String.format(Locale.US, "%d:%02d", h12, min)
        return if (lang == "bn") "$period ${digits(raw, "bn")}" else "$raw $period"
    }

    fun formatTime12hWithSeconds(time: LocalTime, lang: String): Pair<String, String> {
        val h24 = time.hour
        val h12 = if (h24 % 12 == 0) 12 else h24 % 12
        val period = periodOfDay(h24, lang)
        val clock = String.format(Locale.US, "%d:%02d", h12, time.minute)
        return digits(clock, lang) to period
    }

    fun formatDateFull(date: LocalDate, lang: String): String {
        return if (lang == "en") {
            val dayName = date.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
            val monthName = date.month.name.lowercase().replaceFirstChar { it.uppercase() }
            "$dayName, ${date.dayOfMonth} $monthName ${date.year}"
        } else {
            val weekdays = listOf(
                "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার", "রবিবার"
            )
            val months = listOf(
                "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
                "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
            )
            val w = weekdays[(date.dayOfWeek.value - 1).coerceIn(0, 6)]
            val m = months[(date.monthValue - 1).coerceIn(0, 11)]
            "$w, ${digits(date.dayOfMonth, "bn")} $m ${digits(date.year, "bn")}"
        }
    }

    fun formatShortDateRange(startEpochDay: Long, endEpochDay: Long, lang: String): String {
        val s = LocalDate.ofEpochDay(startEpochDay)
        val e = LocalDate.ofEpochDay(endEpochDay)
        val sStr = "${digits(s.dayOfMonth, lang)}/${digits(s.monthValue, lang)}"
        val eStr = "${digits(e.dayOfMonth, lang)}/${digits(e.monthValue, lang)}"
        return "$sStr–$eStr"
    }

    fun formatDurationMinutes(totalMinutes: Long, lang: String): String {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return if (lang == "en") {
            if (h > 0) "${h}h ${m}m" else "${m}m"
        } else {
            if (h > 0) "${digits(h, "bn")} ঘণ্টা ${digits(m, "bn")} মি." else "${digits(m, "bn")} মি."
        }
    }

    fun formatCountdown(millisRemaining: Long, lang: String): String {
        val totalSec = (millisRemaining / 1000).coerceAtLeast(0)
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        val raw = String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
        return digits(raw, lang)
    }

    fun formatCountdownHoursMinutes(millisRemaining: Long, lang: String): String {
        val totalMinutes = (millisRemaining.coerceAtLeast(0L) + 59_999L) / 60_000L
        val h = totalMinutes / 60L
        val m = totalMinutes % 60L
        return if (lang == "en") {
            when {
                totalMinutes <= 0L -> "< 1 min"
                h > 0L && m > 0L -> "${h} hr ${m} min"
                h > 0L -> "${h} hr"
                else -> "${m} min"
            }
        } else {
            when {
                totalMinutes <= 0L -> "১ মিনিটের কম"
                h > 0L && m > 0L -> "${digits(h, "bn")} ঘণ্টা ${digits(m, "bn")} মিনিট"
                h > 0L -> "${digits(h, "bn")} ঘণ্টা"
                else -> "${digits(m, "bn")} মিনিট"
            }
        }
    }

    fun formatClock12hShort(minuteOfDay: Int, lang: String): String {
        val m = ((minuteOfDay % 1440) + 1440) % 1440
        val h12 = if ((m / 60) % 12 == 0) 12 else (m / 60) % 12
        val min = m % 60
        val raw = String.format(Locale.US, "%d:%02d", h12, min)
        return digits(raw, lang)
    }

    fun formatEpochTime(epochMillis: Long, lang: String): String {
        if (epochMillis <= 0L) return if (lang == "en") "None" else "নেই"
        val dt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalTime()
        return formatMinute12h(dt.hour * 60 + dt.minute, lang)
    }

    val prayerKeys: List<String> = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")

    fun prayerName(key: String, lang: String): String {
        return if (lang == "en") {
            when (key) {
                "fajr" -> "Fajr"
                "dhuhr" -> "Dhuhr"
                "asr" -> "Asr"
                "maghrib" -> "Maghrib"
                "isha" -> "Isha"
                else -> key
            }
        } else {
            when (key) {
                "fajr" -> "ফজর"
                "dhuhr" -> "যোহর"
                "asr" -> "আসর"
                "maghrib" -> "মাগরিব"
                "isha" -> "এশা"
                else -> key
            }
        }
    }

    fun defaultCategories(lang: String): List<String> = if (lang == "en") {
        listOf("Worship", "Health", "Study", "Work")
    } else {
        listOf("ইবাদত", "স্বাস্থ্য", "পড়াশোনা", "কাজ")
    }

    fun t(key: String, lang: String): String {
        val en = lang == "en"
        return when (key) {
            "app_label" -> "COMEBACK"
            "tab_today" -> if (en) "Today" else "আজ"
            "tab_general" -> if (en) "General" else "সাধারণ কাজ"
            "tab_stats" -> if (en) "Stats" else "পরিসংখ্যান"
            "tab_profile" -> if (en) "Profile" else "প্রোফাইল"
            "greeting" -> if (en) "Assalamu Alaikum" else "আসসালামু আলাইকুম"
            "self_control" -> if (en) "Self-Control" else "আত্মসংযম"
            "next_prayer" -> if (en) "Next Prayer" else "পরের নামাজ"
            "plan_word" -> if (en) "Plan" else "প্ল্যান"
            "day_word" -> if (en) "Day" else "দিন"
            "pin_title" -> if (en) "Enter PIN" else "PIN দিন"
            "pin_create_title" -> if (en) "Create 4-digit PIN" else "নতুন ৪ সংখ্যার PIN দিন"
            "pin_confirm_title" -> if (en) "Confirm PIN" else "PIN আবার দিন"
            "pin_delete" -> if (en) "Erase" else "মুছুন"
            "pin_forgot" -> if (en) "Forgot PIN?" else "PIN ভুলে গেছেন?"
            "pin_mismatch" -> if (en) "PINs do not match" else "PIN মেলেনি, আবার চেষ্টা করুন"
            "pin_wrong" -> if (en) "Incorrect PIN" else "ভুল PIN"
            "perm_wizard_title" -> if (en) "Permission Setup" else "অনুমতি সেটআপ"
            "perm_gate_title" -> if (en) "Grant Permissions" else "অনুমতি দিন"
            "perm_granted" -> if (en) "Granted" else "অনুমতি দেওয়া আছে"
            "perm_pending" -> if (en) "Pending" else "বাকি আছে"
            "perm_retry" -> if (en) "Try Again" else "আবার চেষ্টা করুন"
            "perm_i_did_it" -> if (en) "I have done this" else "আমি করেছি"
            "perm_next" -> if (en) "Next" else "পরবর্তী"
            "perm_finish" -> if (en) "Continue" else "এগিয়ে যান"
            "status_done" -> if (en) "Done" else "সম্পন্ন"
            "status_missed" -> if (en) "Missed" else "মিস হয়েছে"
            "status_active" -> if (en) "Active now — tap to tick" else "চলছে — টিক দিন"
            "status_upcoming" -> if (en) "Upcoming" else "আসছে"
            "lock_starts_at" -> if (en) "App lock" else "অ্যাপ লক"
            else -> key
        }
    }
}
