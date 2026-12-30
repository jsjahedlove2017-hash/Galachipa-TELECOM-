package com.example.data

data class SeedCategory(
    val id: String,
    val name: String,
    val discountPercent: Double,
    val imageKey: String,
    val subcategories: List<String>
)

data class SeedProduct(
    val id: String,
    val name: String,
    val categoryId: String,
    val categoryName: String,
    val subcategory: String,
    val unit: String,
    val purchasePrice: Double,
    val sellingPrice: Double,
    val stock: Double = 1000.0,
    val priceEditable: Boolean = false,
    val imageKey: String,
    val featured: Boolean = false
)

object CatalogSeedData {
    const val CAT_MOBILE_ID = "cat_mobile"
    const val CAT_ELECTRICAL_ID = "cat_electrical"
    const val CAT_STATIONERY_ID = "cat_stationery"

    const val CAT_MOBILE_NAME = "মোবাইল এক্সেসরিজ"
    const val CAT_ELECTRICAL_NAME = "ইলেকট্রিক্যাল"
    const val CAT_STATIONERY_NAME = "মনোহারি ও স্টেশনারি"

    val categories: List<SeedCategory> = listOf(
        SeedCategory(
            id = CAT_MOBILE_ID,
            name = CAT_MOBILE_NAME,
            discountPercent = 14.0,
            imageKey = "mobile",
            subcategories = listOf("চার্জার ও অ্যাডাপ্টার", "USB ক্যাবল", "ব্যাটারি")
        ),
        SeedCategory(
            id = CAT_ELECTRICAL_ID,
            name = CAT_ELECTRICAL_NAME,
            discountPercent = 17.0,
            imageKey = "electrical",
            subcategories = listOf("বাল্ব ও সোলার লাইট", "ইলেকট্রিক এক্সেসরিজ", "ফ্যান", "তার / Cables & Wire")
        ),
        SeedCategory(
            id = CAT_STATIONERY_ID,
            name = CAT_STATIONERY_NAME,
            discountPercent = 0.0,
            imageKey = "stationery",
            subcategories = listOf("মনোহারি", "গ্যাস লাইটার", "স্টেশনারি")
        )
    )

    val products: List<SeedProduct> by lazy {
        val list = mutableListOf<SeedProduct>()
        var idx = 1
        fun add(
            name: String,
            catId: String,
            catName: String,
            sub: String,
            unit: String = ProductUnit.PIECE.label,
            buy: Double,
            sell: Double,
            editable: Boolean = false,
            img: String,
            featured: Boolean = false
        ) {
            list += SeedProduct(
                id = "prod_%03d".format(idx++),
                name = name,
                categoryId = catId,
                categoryName = catName,
                subcategory = sub,
                unit = unit,
                purchasePrice = buy,
                sellingPrice = sell,
                stock = 1000.0,
                priceEditable = editable,
                imageKey = img,
                featured = featured
            )
        }

        // ===== ক্যাটাগরি ১: মোবাইল এক্সেসরিজ (১৪% অফে ক্রয়মূল্য | একক: পিস | স্টক: 1000) =====
        // চার্জার ও অ্যাডাপ্টার
        add("Advance Charger", CAT_MOBILE_ID, CAT_MOBILE_NAME, "চার্জার ও অ্যাডাপ্টার", buy = 64.5, sell = 75.0, img = "mobile", featured = true)
        add("2.1A / 2A Charger", CAT_MOBILE_ID, CAT_MOBILE_NAME, "চার্জার ও অ্যাডাপ্টার", buy = 111.8, sell = 130.0, img = "mobile")
        add("12W FAST CHARGER", CAT_MOBILE_ID, CAT_MOBILE_NAME, "চার্জার ও অ্যাডাপ্টার", buy = 129.0, sell = 150.0, img = "mobile")
        add("15W FAST CHARGER", CAT_MOBILE_ID, CAT_MOBILE_NAME, "চার্জার ও অ্যাডাপ্টার", buy = 163.4, sell = 190.0, img = "mobile")
        add("18W VOOC CHARGER", CAT_MOBILE_ID, CAT_MOBILE_NAME, "চার্জার ও অ্যাডাপ্টার", buy = 223.6, sell = 260.0, img = "mobile", featured = true)
        add("25W Charger", CAT_MOBILE_ID, CAT_MOBILE_NAME, "চার্জার ও অ্যাডাপ্টার", buy = 292.4, sell = 340.0, img = "mobile")
        add("33W FAST CHARGER", CAT_MOBILE_ID, CAT_MOBILE_NAME, "চার্জার ও অ্যাডাপ্টার", buy = 309.6, sell = 360.0, img = "mobile", featured = true)
        add("33W Mi Turbo", CAT_MOBILE_ID, CAT_MOBILE_NAME, "চার্জার ও অ্যাডাপ্টার", buy = 567.6, sell = 660.0, img = "mobile")
        add("45W FAST CHARGER", CAT_MOBILE_ID, CAT_MOBILE_NAME, "চার্জার ও অ্যাডাপ্টার", buy = 378.4, sell = 440.0, img = "mobile")
        add("45W PD (Samsung)", CAT_MOBILE_ID, CAT_MOBILE_NAME, "চার্জার ও অ্যাডাপ্টার", buy = 481.6, sell = 560.0, img = "mobile")
        add("67W FAST CHARGER", CAT_MOBILE_ID, CAT_MOBILE_NAME, "চার্জার ও অ্যাডাপ্টার", buy = 455.8, sell = 530.0, img = "mobile")
        add("100W Charger", CAT_MOBILE_ID, CAT_MOBILE_NAME, "চার্জার ও অ্যাডাপ্টার", buy = 455.8, sell = 530.0, img = "mobile", featured = true)
        add("Torch Charger", CAT_MOBILE_ID, CAT_MOBILE_NAME, "চার্জার ও অ্যাডাপ্টার", buy = 73.1, sell = 85.0, img = "mobile")
        add("12V Adaptor", CAT_MOBILE_ID, CAT_MOBILE_NAME, "চার্জার ও অ্যাডাপ্টার", buy = 94.6, sell = 110.0, img = "mobile")
        add("1A Solar Charger", CAT_MOBILE_ID, CAT_MOBILE_NAME, "চার্জার ও অ্যাডাপ্টার", buy = 68.8, sell = 80.0, img = "mobile")
        add("18w Solar Charger", CAT_MOBILE_ID, CAT_MOBILE_NAME, "চার্জার ও অ্যাডাপ্টার", buy = 154.8, sell = 180.0, img = "mobile")

        // USB ক্যাবল
        add("Flash USB Micro", CAT_MOBILE_ID, CAT_MOBILE_NAME, "USB ক্যাবল", buy = 51.6, sell = 60.0, img = "mobile")
        add("Flash USB Type-C", CAT_MOBILE_ID, CAT_MOBILE_NAME, "USB ক্যাবল", buy = 55.9, sell = 65.0, img = "mobile")
        add("Rubber USB Micro", CAT_MOBILE_ID, CAT_MOBILE_NAME, "USB ক্যাবল", buy = 68.8, sell = 80.0, img = "mobile")
        add("Rubber USB Type-C", CAT_MOBILE_ID, CAT_MOBILE_NAME, "USB ক্যাবল", buy = 73.1, sell = 85.0, img = "mobile")
        add("Metal USB Micro", CAT_MOBILE_ID, CAT_MOBILE_NAME, "USB ক্যাবল", buy = 81.7, sell = 95.0, img = "mobile")
        add("Metal USB Type-C", CAT_MOBILE_ID, CAT_MOBILE_NAME, "USB ক্যাবল", buy = 90.3, sell = 105.0, img = "mobile", featured = true)
        add("Lighting IC USB MC", CAT_MOBILE_ID, CAT_MOBILE_NAME, "USB ক্যাবল", buy = 98.9, sell = 115.0, img = "mobile")
        add("Lighting IC USB Type-C", CAT_MOBILE_ID, CAT_MOBILE_NAME, "USB ক্যাবল", buy = 107.5, sell = 125.0, img = "mobile")
        add("Mi Turbo USB Type-C", CAT_MOBILE_ID, CAT_MOBILE_NAME, "USB ক্যাবল", buy = 103.2, sell = 120.0, img = "mobile")
        add("PD USB", CAT_MOBILE_ID, CAT_MOBILE_NAME, "USB ক্যাবল", buy = 111.8, sell = 130.0, img = "mobile")
        add("Multi USB", CAT_MOBILE_ID, CAT_MOBILE_NAME, "USB ক্যাবল", buy = 159.1, sell = 185.0, img = "mobile")

        // ব্যাটারি (দাম এডিটযোগ্য)
        add("Removeable Battery (BL-5C / Bar Phone Battery)", CAT_MOBILE_ID, CAT_MOBILE_NAME, "ব্যাটারি", buy = 0.0, sell = 0.0, editable = true, img = "mobile")
        add("Non-removeable Battery (BL-20HI / BN53)", CAT_MOBILE_ID, CAT_MOBILE_NAME, "ব্যাটারি", buy = 0.0, sell = 0.0, editable = true, img = "mobile")

        // ===== ক্যাটাগরি ২: ইলেকট্রিক্যাল (বাল্ব/এক্সেসরিজ/ফ্যান ১৭% ও তার ১০% অফ | স্টক: 1000) =====
        // বাল্ব ও সোলার লাইট
        add("05W Bulb (2Y)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 91.3, sell = 110.0, img = "electrical")
        add("07W Bulb (2Y)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 103.75, sell = 125.0, img = "electrical")
        add("09W Bulb (2Y)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 116.2, sell = 140.0, img = "electrical", featured = true)
        add("12W Bulb (2Y)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 145.25, sell = 175.0, img = "electrical")
        add("15W Bulb (2Y)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 157.7, sell = 190.0, img = "electrical")
        add("16W Bulb (2Y)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 166.0, sell = 200.0, img = "electrical")
        add("18W Bulb (2Y)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 182.6, sell = 220.0, img = "electrical")
        add("20W Bulb (1Y/2Y)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 215.8, sell = 260.0, img = "electrical")
        add("30W Bulb (1Y)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 298.8, sell = 360.0, img = "electrical")
        add("40W Bulb (1Y)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 332.0, sell = 400.0, img = "electrical")
        add("50W Bulb (1Y)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 464.8, sell = 560.0, img = "electrical")
        add("AC/DC Bulb (Dual Battery)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 456.5, sell = 550.0, img = "electrical", featured = true)
        add("AC/DC Bulb (Single Battery)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 448.2, sell = 540.0, img = "electrical")
        add("12W Solar Bulb B-22 (1Y)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 83.0, sell = 100.0, img = "electrical")
        add("12W Solar Bulb E-27 (1Y)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 78.85, sell = 95.0, img = "electrical")
        add("T8 Solar Tube / 7W Solar T8", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 66.4, sell = 80.0, img = "electrical")
        add("12w Solar Tube / 12W Solar Batten", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", buy = 124.5, sell = 150.0, img = "electrical")

        // ইলেকট্রিক এক্সেসরিজ
        add("Switch/Socket/Indicator (Premium)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 16.6, sell = 20.0, img = "electrical")
        add("Fan Regulator (Premium)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 58.1, sell = 70.0, img = "electrical")
        add("Black Holder", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 17.29, sell = 20.83, img = "electrical")
        add("Pc Pendant Holder", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 18.68, sell = 22.5, img = "electrical")
        add("Batten Holder", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 20.4, sell = 24.58, img = "electrical")
        add("Solar Pendent (E-27)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 15.22, sell = 18.33, img = "electrical")
        add("Ceiling Rose", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 20.06, sell = 24.17, img = "electrical")
        add("3 Plug Multi (Lighting)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 21.44, sell = 25.83, img = "electrical")
        add("3 Pin Converter / Indu 2 Pin Plug", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 19.71, sell = 23.75, img = "electrical")
        add("Jpn 2 Pin Plug", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 19.37, sell = 23.33, img = "electrical")
        add("Best 2 Pin Plug", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 18.68, sell = 22.5, img = "electrical")
        add("Classic 2 Pin Plug", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 18.33, sell = 22.08, img = "electrical")
        add("Pradise 2 Pin Plug / Bed Switch / Gang Tola", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 15.22, sell = 18.33, img = "electrical")
        add("Ring 2 Pin Plug", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 14.18, sell = 17.08, img = "electrical")
        add("Rubber 2 Pin Plug", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 9.68, sell = 11.67, img = "electrical")
        add("5 Pin Multi Socket", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 149.4, sell = 180.0, img = "electrical")
        add("6 Pin Multi Socket", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 91.3, sell = 110.0, img = "electrical")
        add("8 Pin Multi Socket", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 83.0, sell = 100.0, img = "electrical")
        add("DP Switch (DPH)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 161.85, sell = 195.0, img = "electrical")
        add("DP Switch (DPL)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 153.55, sell = 185.0, img = "electrical")
        add("Tamla Socket", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 31.82, sell = 38.33, img = "electrical")
        // অতিরিক্ত ক্যাটালগ আইটেম (দাম এডিটযোগ্য)
        listOf(
            "Gang Switch", "Multi Switch Board", "Remote Control Switch", "Circuit Breaker",
            "Ceramic Socket", "Super 2 Pin Plug", "2 in 1 Batten Holder",
            "Decorative Ceiling Holder", "Decorative Ceiling Rose"
        ).forEach { name ->
            add(name, CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ইলেকট্রিক এক্সেসরিজ", buy = 0.0, sell = 0.0, editable = true, img = "electrical")
        }

        // ফ্যান
        add("16\" Plastic Jali Fan (Bearing)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ফ্যান", buy = 597.6, sell = 720.0, img = "fan_wire", featured = true)
        add("18\" Plastic Jali Fan (Bearing)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ফ্যান", buy = 780.2, sell = 940.0, img = "fan_wire")
        add("20\" Plastic Jali Fan (Vush)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ফ্যান", buy = 1162.0, sell = 1400.0, img = "fan_wire")
        add("16\" Guna Fan (Bearing)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ফ্যান", buy = 680.6, sell = 820.0, img = "fan_wire")
        add("18\" Guna Fan (Bearing)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ফ্যান", buy = 863.2, sell = 1040.0, img = "fan_wire")
        // অতিরিক্ত ক্যাটালগ ফ্যান (দাম এডিটযোগ্য)
        listOf(
            "Hi-Speed Fan", "Box Fan", "Fan Motor", "Net Fan",
            "Net Fan (Plastic)", "Table Fan", "Rechageable Fan", "Solar Fan"
        ).forEach { name ->
            add(name, CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "ফ্যান", buy = 0.0, sell = 0.0, editable = true, img = "fan_wire")
        }

        // তার / Cables & Wire (একক: গজ, স্টক: 1000)
        val wireUnit = ProductUnit.YARD.label
        add("14/76 FT FR (Med)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 13.05, sell = 14.5, img = "fan_wire")
        add("23/76 FT FR (Med)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 14.85, sell = 16.5, img = "fan_wire")
        add("14/76 FT FR (High)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 17.82, sell = 19.8, img = "fan_wire")
        add("23/76 FT FR (High)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 27.45, sell = 30.5, img = "fan_wire", featured = true)
        add("14/76 TT FR (Med)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 8.1, sell = 9.0, img = "fan_wire")
        add("23/76 TT FR (Med)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 10.35, sell = 11.5, img = "fan_wire")
        add("14/76 TT FR (High)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 14.4, sell = 16.0, img = "fan_wire")
        add("23/76 TT FR (High)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 24.3, sell = 27.0, img = "fan_wire")
        add("23/76 TT FR (Aluminium)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 6.3, sell = 7.0, img = "fan_wire")
        add("1.0 RM Single Core (Red/Black)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 18.45, sell = 20.5, img = "fan_wire")
        add("1.3 RM Single Core (Red/Black)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 22.95, sell = 25.5, img = "fan_wire")
        add("1.5 RM Single Core (Red/Black)", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 27.45, sell = 30.5, img = "fan_wire")
        add("1.0 RM Twin Core", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 46.8, sell = 52.0, img = "fan_wire")
        add("1.3 RM Twin Core", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 55.8, sell = 62.0, img = "fan_wire")
        add("1.5 RM Twin Core", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 51.3, sell = 57.0, img = "fan_wire")
        add("2.0 RM Twin Core", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 71.1, sell = 79.0, img = "fan_wire")
        // অতিরিক্ত ক্যাটালগ আইটেম (দাম এডিটযোগ্য)
        listOf(
            "40/76 TT/FT Cable", "70/76 TT/FT Cable",
            "2.0 RM Single Core", "2.5 RM Single & Twin Core",
            "3.0 RM Single & Twin Core"
        ).forEach { name ->
            add(name, CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "তার / Cables & Wire", unit = wireUnit, buy = 0.0, sell = 0.0, editable = true, img = "fan_wire")
        }
        add("Solar Panel", CAT_ELECTRICAL_ID, CAT_ELECTRICAL_NAME, "বাল্ব ও সোলার লাইট", unit = ProductUnit.PIECE.label, buy = 0.0, sell = 0.0, editable = true, img = "electrical")

        // ===== ক্যাটাগরি ৩: মনোহারি ও স্টেশনারি (একক: পিস | স্টক: 1000 | দাম এডিটযোগ্য) =====
        add("Big Body Super Glue (সুপার গ্লু)", CAT_STATIONERY_ID, CAT_STATIONERY_NAME, "মনোহারি", buy = 0.0, sell = 0.0, editable = true, img = "stationery", featured = true)
        add("Quality Toothbrush (কোয়ালিটি টুথব্রাশ)", CAT_STATIONERY_ID, CAT_STATIONERY_NAME, "মনোহারি", buy = 0.0, sell = 0.0, editable = true, img = "stationery")
        add("Doush Toothbrush (ডাউশ টুথব্রাশ)", CAT_STATIONERY_ID, CAT_STATIONERY_NAME, "মনোহারি", buy = 0.0, sell = 0.0, editable = true, img = "stationery")
        add("China Brush Collection (চায়না ব্রাশ)", CAT_STATIONERY_ID, CAT_STATIONERY_NAME, "মনোহারি", buy = 0.0, sell = 0.0, editable = true, img = "stationery")
        add("High Quality Nail Cutter (নেইল কাটার)", CAT_STATIONERY_ID, CAT_STATIONERY_NAME, "মনোহারি", buy = 0.0, sell = 0.0, editable = true, img = "stationery")
        add("A1 Gas Lighter", CAT_STATIONERY_ID, CAT_STATIONERY_NAME, "গ্যাস লাইটার", buy = 0.0, sell = 0.0, editable = true, img = "stationery")
        add("3G Diamond Lighter", CAT_STATIONERY_ID, CAT_STATIONERY_NAME, "গ্যাস লাইটার", buy = 0.0, sell = 0.0, editable = true, img = "stationery")
        add("Pineapple Gas Lighter", CAT_STATIONERY_ID, CAT_STATIONERY_NAME, "গ্যাস লাইটার", buy = 0.0, sell = 0.0, editable = true, img = "stationery")
        add("Super Dragon Gas Lighter", CAT_STATIONERY_ID, CAT_STATIONERY_NAME, "গ্যাস লাইটার", buy = 0.0, sell = 0.0, editable = true, img = "stationery")
        add("Wood Pencil Pack (কাঠ পেন্সিল প্যাক)", CAT_STATIONERY_ID, CAT_STATIONERY_NAME, "স্টেশনারি", buy = 0.0, sell = 0.0, editable = true, img = "stationery")
        add("Golden Wings Pencil", CAT_STATIONERY_ID, CAT_STATIONERY_NAME, "স্টেশনারি", buy = 0.0, sell = 0.0, editable = true, img = "stationery")
        add("China Stationery Item", CAT_STATIONERY_ID, CAT_STATIONERY_NAME, "স্টেশনারি", buy = 0.0, sell = 0.0, editable = true, img = "stationery")
        add("China Balloon Pack", CAT_STATIONERY_ID, CAT_STATIONERY_NAME, "স্টেশনারি", buy = 0.0, sell = 0.0, editable = true, img = "stationery")

        list
    }
}
