package com.example.util

import kotlin.math.roundToLong

/**
 * Converts Taka amounts into clear South Asian English words and Bengali words
 * for display in the branded Memo "Taka (In Word):" box.
 */
object NumberToWords {
    private val enUnits = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
        "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
        "Seventeen", "Eighteen", "Nineteen"
    )
    private val enTens = arrayOf(
        "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    )

    private val bnUnits = arrayOf(
        "শূন্য", "এক", "দুই", "তিন", "চার", "পাঁচ", "ছয়", "সাত", "আট", "নয়",
        "দশ", "এগারো", "বারো", "তেরো", "চৌদ্দ", "পনেরো", "ষোল", "সতেরো", "আঠারো", "উনিশ",
        "বিশ", "একুশ", "বাইশ", "তেইশ", "চব্বিশ", "পঁচিশ", "ছাব্বিশ", "সাতাশ", "আটাশ", "উনত্রিশ",
        "ত্রিশ", "একত্রিশ", "বত্রিশ", "তেত্রিশ", "চৌত্রিশ", "পঁয়ত্রিশ", "ছত্রিশ", "সাঁইত্রিশ", "আটত্রিশ", "উনচল্লিশ",
        "চল্লিশ", "একচল্লিশ", "বিয়াল্লিশ", "তেতাল্লিশ", "চুয়াল্লিশ", "পঁয়তাল্লিশ", "ছেচল্লিশ", "সাতচল্লিশ", "আটচল্লিশ", "উনপঞ্চাশ",
        "পঞ্চাশ", "একান্ন", "বায়ান্ন", "তিপ্পান্ন", "চুয়ান্ন", "পঞ্চান্ন", "ছাপ্পান্ন", "সাতান্ন", "আটান্ন", "উনষাট",
        "ষাট", "একষট্টি", "বাষট্টি", "তেষট্টি", "চৌষট্টি", "পঁয়ষট্টি", "ছেষট্টি", "সাতষট্টি", "আটষট্টি", "উনসত্তর",
        "সত্তর", "একাত্তর", "বাহাত্তর", "তিয়াত্তর", "চুয়াত্তর", "পঁচাত্তর", "ছিয়াত্তর", "সাতাত্তর", "আটাত্তর", "উনাশি",
        "আশি", "একাশি", "বিরাশি", "তিরাশি", "চুরাশি", "পঁচাশি", "ছিয়াশি", "সাতাশি", "আটাশি", "উননব্বই",
        "নব্বই", "একানব্বই", "বিরানব্বই", "তিরানব্বই", "চুরানব্বই", "পঁচানব্বই", "ছিয়ানব্বই", "সাতানব্বই", "আটানব্বই", "নিরানব্বই"
    )

    fun toTakaInWordsEnglish(amount: Double): String {
        val rounded = amount.coerceAtLeast(0.0).roundToLong()
        if (rounded == 0L) return "Zero Taka Only"
        return "${convertEnglish(rounded).trim()} Taka Only"
    }

    fun toTakaInWordsBengali(amount: Double): String {
        val rounded = amount.coerceAtLeast(0.0).roundToLong()
        if (rounded == 0L) return "শূন্য টাকা মাত্র"
        return "${convertBengali(rounded).trim()} টাকা মাত্র"
    }

    private fun convertEnglish(n: Long): String {
        if (n < 20) return enUnits[n.toInt()]
        if (n < 100) {
            val rem = n % 10
            return enTens[(n / 10).toInt()] + if (rem > 0) " ${enUnits[rem.toInt()]}" else ""
        }
        if (n < 1_000) {
            val rem = n % 100
            return "${enUnits[(n / 100).toInt()]} Hundred" + if (rem > 0) " ${convertEnglish(rem)}" else ""
        }
        if (n < 100_000) {
            val rem = n % 1_000
            return "${convertEnglish(n / 1_000)} Thousand" + if (rem > 0) " ${convertEnglish(rem)}" else ""
        }
        if (n < 10_000_000) {
            val rem = n % 100_000
            return "${convertEnglish(n / 100_000)} Lakh" + if (rem > 0) " ${convertEnglish(rem)}" else ""
        }
        val rem = n % 10_000_000
        return "${convertEnglish(n / 10_000_000)} Crore" + if (rem > 0) " ${convertEnglish(rem)}" else ""
    }

    private fun convertBengali(n: Long): String {
        if (n < 100) return bnUnits[n.toInt()]
        if (n < 1_000) {
            val rem = n % 100
            return "${bnUnits[(n / 100).toInt()]}শত" + if (rem > 0) " ${convertBengali(rem)}" else ""
        }
        if (n < 100_000) {
            val rem = n % 1_000
            return "${convertBengali(n / 1_000)} হাজার" + if (rem > 0) " ${convertBengali(rem)}" else ""
        }
        if (n < 10_000_000) {
            val rem = n % 100_000
            return "${convertBengali(n / 100_000)} লক্ষ" + if (rem > 0) " ${convertBengali(rem)}" else ""
        }
        val rem = n % 10_000_000
        return "${convertBengali(n / 10_000_000)} কোটি" + if (rem > 0) " ${convertBengali(rem)}" else ""
    }
}
