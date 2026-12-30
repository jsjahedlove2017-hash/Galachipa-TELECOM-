package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val SHOP_NAME_BN = "গলাচিপা টেলিকম অ্যান্ড মার্ট"
const val SHOP_NAME_EN = "GALACHIPA TELECOM & MART"
const val SHOP_TAGLINE = "Smart Shopping • Better Life"
const val SHOP_PHONE = "01791699610"
const val SHOP_ADDRESS = "গলাচিপা কলেজপাড়া"

enum class PaymentChannel(val key: String, val labelBn: String, val labelEn: String) {
    CASH("cash", "হাতে ক্যাশ", "Cash"),
    BKASH("bkash", "বিকাশ", "bKash"),
    NAGAD("nagad", "নগদ", "Nagad"),
    BANK("bank", "ব্যাংক", "Bank");

    companion object {
        fun fromKey(raw: String?): PaymentChannel =
            entries.firstOrNull { it.key == raw } ?: CASH
    }
}

enum class PrintSize(val key: String, val label: String) {
    THERMAL_58("58mm", "58mm থার্মাল"),
    THERMAL_80("80mm", "80mm থার্মাল"),
    A4("A4", "A4 ইনভয়েস");

    companion object {
        fun fromKey(raw: String?): PrintSize =
            entries.firstOrNull { it.key == raw } ?: THERMAL_58
    }
}

enum class ProductUnit(val label: String) {
    PIECE("পিস"),
    DOZEN("ডজন"),
    YARD("গজ");

    companion object {
        val allLabels: List<String> = entries.map { it.label }
        fun normalize(raw: String?): String {
            val cleaned = raw?.trim().orEmpty()
            return entries.firstOrNull { it.label == cleaned }?.label
                ?: when (cleaned.lowercase()) {
                    "dz", "dozen" -> DOZEN.label
                    "yd", "yard", "goj" -> YARD.label
                    else -> PIECE.label
                }
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ShopSettings(
    @DocumentId val id: String = "shop",
    val shopName: String = SHOP_NAME_BN,
    val phone: String = SHOP_PHONE,
    val address: String = SHOP_ADDRESS,
    val pinHash: String = "",
    val pinSalt: String = "",
    val defaultPrintSize: String = PrintSize.THERMAL_58.key,
    val catalogSeeded: Boolean = false,
    val memoCounter: Long = 0L,
    val lowStockThreshold: Long = 20L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val name: String = "",
    val discountPercent: Double = 0.0,
    val imageKey: String = "mobile",
    val subcategories: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val name: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val subcategory: String = "",
    val unit: String = ProductUnit.PIECE.label,
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val stock: Double = 1000.0,
    val lowStockThreshold: Double = 20.0,
    val priceEditable: Boolean = false,
    val imageKey: String = "mobile",
    val imageUrl: String? = null,
    val localImagePath: String? = null,
    val featured: Boolean = false,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val stockValueAtCost: Double get() = stock * purchasePrice
    val stockValueAtSale: Double get() = stock * sellingPrice
    val lowStock: Boolean get() = stock <= lowStockThreshold
}

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val totalPurchased: Double = 0.0,
    val totalDue: Double = 0.0,
    val openingDue: Double = 0.0,
    val routeGroup: String = "",
    val lastDueDate: String? = null,
    val lastMemoDate: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemoItem(
    val productId: String = "",
    val name: String = "",
    val unit: String = ProductUnit.PIECE.label,
    val qty: Double = 1.0,
    val price: Double = 0.0,
    val purchasePrice: Double = 0.0,
    val lineTotal: Double = 0.0,
    val manual: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class Memo(
    @DocumentId val id: String = "",
    val memoNumber: String = "",
    val dateStr: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerAddress: String = "",
    val customerRoute: String = "",
    val items: List<Map<String, Any?>> = emptyList(),
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val dueAmount: Double = 0.0,
    val previousDueIncluded: Boolean = false,
    val previousDueAmount: Double = 0.0,
    val grandTotalWithDue: Double = 0.0,
    val paymentChannel: String = PaymentChannel.CASH.key,
    val dueDateStr: String? = null,
    val delivered: Boolean = true,
    val deliveredAt: String? = null,
    val staffName: String = "Admin",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedItems(): List<MemoItem> = items.map { raw ->
        MemoItem(
            productId = raw["productId"] as? String ?: "",
            name = raw["name"] as? String ?: "",
            unit = raw["unit"] as? String ?: ProductUnit.PIECE.label,
            qty = (raw["qty"] as? Number)?.toDouble() ?: 0.0,
            price = (raw["price"] as? Number)?.toDouble() ?: 0.0,
            purchasePrice = (raw["purchasePrice"] as? Number)?.toDouble() ?: 0.0,
            lineTotal = (raw["lineTotal"] as? Number)?.toDouble() ?: 0.0,
            manual = raw["manual"] as? Boolean ?: false
        )
    }

    val estimatedProfit: Double
        get() {
            val itemProfit = parsedItems().sumOf { item ->
                if (item.purchasePrice > 0.0) (item.price - item.purchasePrice) * item.qty else 0.0
            }
            return (itemProfit - discount).coerceAtLeast(0.0)
        }
}

@Keep
@IgnoreExtraProperties
data class DuePayment(
    @DocumentId val id: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val memoNumber: String? = null,
    val amount: Double = 0.0,
    val previousDue: Double = 0.0,
    val remainingDue: Double = 0.0,
    val paymentChannel: String = PaymentChannel.CASH.key,
    val dateStr: String = "",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CashTransaction(
    @DocumentId val id: String = "",
    val channel: String = PaymentChannel.CASH.key,
    val txType: String = "in", // "in", "out", "transfer"
    val amount: Double = 0.0,
    val targetChannel: String? = null,
    val referenceId: String? = null,
    val note: String = "",
    val dateStr: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "সাধারণ",
    val amount: Double = 0.0,
    val paymentChannel: String = PaymentChannel.CASH.key,
    val dateStr: String = "",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val name: String = "",
    val role: String = "সেলসম্যান",
    val phone: String = "",
    val monthlySalary: Double = 0.0,
    val paidSalary: Double = 0.0,
    val memoCount: Long = 0L,
    val lastPaidDate: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val name: String = "",
    val company: String = "",
    val phone: String = "",
    val totalPurchased: Double = 0.0,
    val totalPaid: Double = 0.0,
    val dueAmount: Double = 0.0,
    val lastPurchaseDate: String = "",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
