package com.younes95m.goldapk

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonParseException
import java.time.LocalDate

data class StoreSettings(
    val storeName: String = "محل يونس للإكسسوارات والتجهيزات",
    val currency: String = "د.م.",
    val phone: String = "0661-234567",
    val address: String = "فاس - المغرب",
    val rib: String = "007 270 0012345678901234 55",
    val defaultTab: String = "more",
    val darkMode: Boolean = true
)

data class Product(
    val id: String,
    val name: String,
    val category: String,
    val price: Double,
    val cost: Double,
    val stock: Int,
    val sku: String
)

data class Customer(
    val id: String,
    val name: String,
    val phone: String,
    val city: String,
    val totalSpent: Double = 0.0,
    val balance: Double = 0.0
)

data class Supplier(
    val id: String,
    val name: String,
    val phone: String,
    val category: String,
    val payable: Double = 0.0
)

data class InvoiceItem(
    val productId: String,
    val name: String,
    val quantity: Int,
    val price: Double
)

data class Invoice(
    val id: String,
    val customerId: String,
    val customerName: String,
    val date: String,
    val paid: Boolean,
    val items: List<InvoiceItem>,
    val total: Double
)

data class Purchase(
    val id: String,
    val supplierName: String,
    val productName: String,
    val quantity: Int,
    val totalCost: Double,
    val date: String
)

data class AppData(
    val settings: StoreSettings = StoreSettings(),
    val products: List<Product> = sampleProducts(),
    val customers: List<Customer> = sampleCustomers(),
    val suppliers: List<Supplier> = sampleSuppliers(),
    val invoices: List<Invoice> = sampleInvoices(),
    val purchases: List<Purchase> = samplePurchases()
)

private fun sampleProducts() = listOf(
    Product("p1", "شارجور سريع 65W Type-C أوريجينال", "شواحن وكابليات", 140.0, 75.0, 30, "PRD-101"),
    Product("p2", "كيت بلوتوث AirPods Pro", "كيتات", 250.0, 130.0, 18, "PRD-102"),
    Product("p3", "كابلي شارج سريع آيفون / سامسونج", "شواحن وكابليات", 45.0, 18.0, 50, "PRD-103"),
    Product("p4", "سوبور تيليفون مغناطيسي للطموبيل", "إكسسوارات", 85.0, 40.0, 22, "PRD-104"),
    Product("p5", "باور بانك 20000mAh شارج سريع", "بطاريات", 290.0, 165.0, 10, "PRD-105"),
    Product("p6", "أونتي كاس زاج ضد التهراس", "حماية", 35.0, 10.0, 60, "PRD-106")
)

private fun sampleCustomers() = listOf(
    Customer("c1", "أحمد المنصوري", "0661-458912", "فاس", 1280.0, 0.0),
    Customer("c2", "سلمى بناني", "0662-983410", "الرباط", 840.0, 280.0),
    Customer("c3", "كريم الإدريسي", "0670-112233", "مكناس", 2150.0, 0.0),
    Customer("c4", "نادية التازي", "0665-774411", "الدار البيضاء", 450.0, 450.0)
)

private fun sampleSuppliers() = listOf(
    Supplier("s1", "شركة الأطلس للتوزيع", "0535-621100", "شواحن وكابليات", 1200.0),
    Supplier("s2", "مؤسسة التقنية الحديثة", "0522-489920", "كيتات وإكسسوارات")
)

private fun sampleInvoices() = listOf(
    Invoice(
        "INV-1003", "c1", "أحمد المنصوري", "2026-12-11", true,
        listOf(
            InvoiceItem("p2", "كيت بلوتوث AirPods Pro", 1, 250.0),
            InvoiceItem("p1", "شارجور سريع 65W Type-C أوريجينال", 1, 140.0)
        ), 390.0
    ),
    Invoice(
        "INV-1002", "c2", "سلمى بناني", "2026-12-10", false,
        listOf(InvoiceItem("p5", "باور بانك 20000mAh شارج سريع", 1, 290.0)), 290.0
    )
)

private fun samplePurchases() = listOf(
    Purchase("PUR-201", "شركة الأطلس للتوزيع", "شارجور سريع 65W Type-C أوريجينال", 20, 1500.0, "2026-12-05")
)

class AppRepository(context: Context) {
    private val preferences = context.getSharedPreferences("inyad_pro_native", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun load(): AppData {
        val saved = preferences.getString(DATA_KEY, null) ?: return AppData()
        return try {
            gson.fromJson(saved, AppData::class.java) ?: AppData()
        } catch (_: JsonParseException) {
            AppData()
        } catch (_: IllegalStateException) {
            AppData()
        }
    }

    fun save(data: AppData) {
        check(preferences.edit().putString(DATA_KEY, gson.toJson(data)).commit()) {
            "Unable to save application data"
        }
    }

    fun encode(data: AppData): String = gson.toJson(data)

    fun decode(json: String): AppData =
        gson.fromJson(json, AppData::class.java) ?: throw IllegalArgumentException("Invalid backup file")

    companion object {
        private const val DATA_KEY = "application_data"
        fun today(): String = LocalDate.now().toString()
    }
}
