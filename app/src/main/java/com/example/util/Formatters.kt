package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.net.toUri
import com.example.R
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Formatters {
    private val currencyFmt = DecimalFormat("#,##0.##")
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val displayDateFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
    private val displayDateTimeFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)

    fun taka(value: Double): String = "${currencyFmt.format(value)}৳"

    fun qty(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else currencyFmt.format(value)

    fun todayStr(): String = dateFmt.format(Date())

    fun nowDateTimeStr(): String = displayDateTimeFmt.format(Date())

    /** Converts Bengali digits to ASCII and strips spaces, hyphens, and 0088/+88 prefix for reliable phone matching. */
    fun normalizePhone(raw: String): String {
        val ascii = buildString(raw.length) {
            raw.forEach { ch ->
                when (ch) {
                    in '০'..'৯' -> append('0' + (ch - '০'))
                    in '0'..'9' -> append(ch)
                }
            }
        }
        return when {
            ascii.startsWith("00880") && ascii.length >= 13 -> ascii.removePrefix("0088")
            ascii.startsWith("880") && ascii.length >= 11 -> ascii.removePrefix("88")
            else -> ascii
        }
    }

    /** Canonical unique key for BD mobile numbers (e.g. +88017..., 88017..., 17... -> 017...). */
    fun canonicalPhone(raw: String): String {
        val norm = normalizePhone(raw)
        return when {
            norm.length == 10 && norm.startsWith("1") -> "0$norm"
            else -> norm
        }
    }

    fun displayDate(isoDate: String): String {
        return try {
            val d = dateFmt.parse(isoDate) ?: return isoDate
            displayDateFmt.format(d)
        } catch (_: Exception) {
            isoDate
        }
    }

    fun daysAgoStr(days: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -days)
        return dateFmt.format(cal.time)
    }

    fun isSameMonth(isoDate: String, referenceIso: String = todayStr()): Boolean {
        return isoDate.length >= 7 && referenceIso.length >= 7 && isoDate.take(7) == referenceIso.take(7)
    }

    fun categoryDrawableRes(imageKey: String): Int = when (imageKey) {
        "electrical" -> R.drawable.img_cat_electrical
        "fan_wire" -> R.drawable.img_cat_fan_wire
        "stationery" -> R.drawable.img_cat_stationery
        else -> R.drawable.img_cat_mobile
    }

    fun dialPhone(context: Context, phone: String) {
        val clean = phone.filter { it.isDigit() || it == '+' }
        if (clean.isBlank()) {
            Toast.makeText(context, "বৈধ ফোন নম্বর পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_DIAL, "tel:$clean".toUri())
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "ডায়ালার খোলা যায়নি", Toast.LENGTH_SHORT).show()
        }
    }

    fun sendSms(context: Context, phones: List<String>, message: String) {
        val valid = phones.map { it.filter { ch -> ch.isDigit() || ch == '+' } }.filter { it.isNotBlank() }
        if (valid.isEmpty()) {
            Toast.makeText(context, "বৈধ ফোন নম্বর পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
            return
        }
        val recipient = valid.joinToString(";")
        try {
            val intent = Intent(Intent.ACTION_SENDTO, "smsto:$recipient".toUri()).apply {
                putExtra("sms_body", message)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "SMS অ্যাপ খোলা যায়নি", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareToWhatsApp(context: Context, text: String, streamUri: Uri? = null, mimeType: String = "image/png") {
        val intent = if (streamUri != null) {
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, streamUri)
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
        }
        try {
            val waIntent = Intent(intent).apply { setPackage("com.whatsapp") }
            context.startActivity(waIntent)
        } catch (_: Exception) {
            try {
                context.startActivity(Intent.createChooser(intent, "মেমো শেয়ার করুন"))
            } catch (_: Exception) {
                Toast.makeText(context, "শেয়ার করার মতো কোনো অ্যাপ পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
