package com.younes95m.goldapk

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import kotlinx.coroutines.launch
import java.util.UUID

private data class Tab(val key: String, val label: String, val icon: String)

private val tabs = listOf(
    Tab("invoices", "الفواتير", "▤"),
    Tab("catalog", "السلعة", "▧"),
    Tab("customers", "الكليان", "♙"),
    Tab("more", "المزيد", "▦")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = AppRepository(applicationContext)
        setContent { InyadApp(repository) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InyadApp(repository: AppRepository) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf(repository.load()) }
    var selectedTab by remember { mutableStateOf(data.settings.defaultTab) }
    var section by remember { mutableStateOf<String?>(null) }
    var invoiceFilter by remember { mutableStateOf("all") }
    var invoiceSearch by remember { mutableStateOf("") }
    var productSearch by remember { mutableStateOf("") }
    var productCategory by remember { mutableStateOf("الكل") }
    var customerSearch by remember { mutableStateOf("") }
    var selectedInvoice by remember { mutableStateOf<Invoice?>(null) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showProductEditor by remember { mutableStateOf(false) }
    var showCustomerEditor by remember { mutableStateOf(false) }
    var showSupplierEditor by remember { mutableStateOf(false) }
    var showPurchaseEditor by remember { mutableStateOf(false) }
    var showCheckout by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var showResetConfirmation by remember { mutableStateOf(false) }
    val cart = remember { mutableStateMapOf<String, Int>() }

    BackHandler(enabled = section != null) { section = null }

    fun update(next: AppData) {
        repository.save(next)
        data = next
    }

    fun notify(message: String) {
        scope.launch { snackbar.showSnackbar(message) }
    }

    val backupExport = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(repository.encode(data))
                } ?: error("تعذّر فتح ملف النسخة الاحتياطية")
            }.onSuccess { notify("تحمّلات النسخة الاحتياطية") }
                .onFailure { notify("ما قدرناش نحفظو النسخة: ${it.localizedMessage ?: ""}") }
        }
    }
    val backupImport = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("تعذّر قراءة الملف")
                repository.decode(json)
            }.onSuccess {
                update(it)
                notify("ترجّعات المعلومات بنجاح")
            }.onFailure { notify("هاد الملف ماشي نسخة احتياطية صالحة") }
        }
    }

    val scheme = if (data.settings.darkMode) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbar) },
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(sectionTitle(section, selectedTab), fontWeight = FontWeight.Bold)
                                if (section != null) TextButton(onClick = { section = null }) {
                                    Text("رجوع للقائمة")
                                }
                            }
                        },
                        actions = {
                            TextButton(onClick = {
                                update(data.copy(settings = data.settings.copy(darkMode = !data.settings.darkMode)))
                            }) { Text(if (data.settings.darkMode) "☀️" else "🌙", fontSize = 20.sp) }
                        }
                    )
                },
                bottomBar = {
                    NavigationBar {
                        tabs.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab.key,
                                onClick = { selectedTab = tab.key; section = null },
                                icon = { Text(tab.icon, fontSize = 20.sp) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            ) { padding ->
                when {
                    section != null -> MoreSection(
                        section = section!!,
                        data = data,
                        onSettings = { showSettings = true },
                        onAddPurchase = { showPurchaseEditor = true },
                        onAddSupplier = { showSupplierEditor = true },
                        onSettleSupplier = { supplier ->
                            update(data.copy(suppliers = data.suppliers.map {
                                if (it.id == supplier.id) it.copy(payable = 0.0) else it
                            }))
                            notify("تصفّى حساب الفورنيسور")
                        },
                        onExportBackup = { backupExport.launch("inyad-backup.json") },
                        onImportBackup = { backupImport.launch(arrayOf("application/json")) },
                        onReset = { showResetConfirmation = true }
                    )
                    selectedTab == "catalog" -> CatalogScreen(
                        data = data,
                        search = productSearch,
                        category = productCategory,
                        cart = cart,
                        onSearch = { productSearch = it },
                        onCategory = { productCategory = it },
                        onAddProduct = { editingProduct = null; showProductEditor = true },
                        onEditProduct = { editingProduct = it; showProductEditor = true },
                        onCartChange = { product, delta ->
                            val next = (cart[product.id] ?: 0) + delta
                            if (next <= 0) cart.remove(product.id)
                            else if (next > product.stock) notify("ما بقاتش كمية كافية فالستوك")
                            else cart[product.id] = next
                        },
                        onCheckout = { showCheckout = true },
                        modifier = Modifier.padding(padding)
                    )
                    selectedTab == "customers" -> CustomersScreen(
                        data, customerSearch, { customerSearch = it },
                        onAdd = { showCustomerEditor = true },
                        onOpen = { selectedCustomer = it },
                        modifier = Modifier.padding(padding)
                    )
                    selectedTab == "invoices" -> InvoicesScreen(
                        data, invoiceSearch, invoiceFilter,
                        onSearch = { invoiceSearch = it },
                        onFilter = { invoiceFilter = it },
                        onOpen = { selectedInvoice = it },
                        onNew = { selectedTab = "catalog"; notify("زيد السلع للسلة باش تخرج فاتورة") },
                        modifier = Modifier.padding(padding)
                    )
                    else -> MoreMenu(
                        onOpen = { section = it },
                        onToggleTheme = {
                            update(data.copy(settings = data.settings.copy(darkMode = !data.settings.darkMode)))
                        },
                        darkMode = data.settings.darkMode,
                        storeName = data.settings.storeName,
                        modifier = Modifier.padding(padding)
                    )
                }
            }
        }
    }

    if (showProductEditor) ProductEditorDialog(
        product = editingProduct,
        onDismiss = { showProductEditor = false },
        onSave = { product ->
            val products = if (editingProduct == null) listOf(product) + data.products
            else data.products.map { if (it.id == product.id) product else it }
            update(data.copy(products = products))
            showProductEditor = false
            notify(if (editingProduct == null) "تزادت السلعة" else "تعدّلات السلعة")
        },
        onDelete = { product ->
            update(data.copy(products = data.products.filterNot { it.id == product.id }))
            cart.remove(product.id)
            showProductEditor = false
            notify("تمسحات السلعة")
        }
    )
    if (showCustomerEditor) CustomerEditorDialog(
        onDismiss = { showCustomerEditor = false },
        onSave = { customer ->
            update(data.copy(customers = listOf(customer) + data.customers))
            showCustomerEditor = false
            notify("تزاد الكليان")
        }
    )
    if (showSupplierEditor) SupplierEditorDialog(
        onDismiss = { showSupplierEditor = false },
        onSave = { supplier ->
            update(data.copy(suppliers = listOf(supplier) + data.suppliers))
            showSupplierEditor = false
            notify("تزاد الفورنيسور")
        }
    )
    if (showPurchaseEditor) PurchaseEditorDialog(
        products = data.products,
        suppliers = data.suppliers,
        onDismiss = { showPurchaseEditor = false },
        onSave = { purchase, productId ->
            val products = data.products.map {
                if (it.id == productId) it.copy(stock = it.stock + purchase.quantity) else it
            }
            update(data.copy(products = products, purchases = listOf(purchase) + data.purchases))
            showPurchaseEditor = false
            notify("تسجّلات التقدية وتزاد الستوك")
        }
    )
    if (showCheckout) CheckoutDialog(
        customers = data.customers,
        cartItems = cart.mapNotNull { (id, quantity) ->
            data.products.find { it.id == id }?.let { it to quantity }
        },
        currency = data.settings.currency,
        onDismiss = { showCheckout = false },
        onConfirm = { customer, isPaid ->
            val items = cart.mapNotNull { (id, quantity) ->
                data.products.find { it.id == id }?.let {
                    InvoiceItem(it.id, it.name, quantity, it.price)
                }
            }
            if (items.isEmpty()) {
                showCheckout = false
                notify("السلة خاوية")
            } else {
                val total = items.sumOf { it.price * it.quantity }
                val invoiceNumber = (data.invoices.maxOfOrNull {
                    it.id.filter(Char::isDigit).toIntOrNull() ?: 1000
                } ?: 1000) + 1
                val invoice = Invoice(
                    "INV-$invoiceNumber", customer?.id ?: "walkin",
                    customer?.name ?: "كليان عابر", AppRepository.today(), isPaid, items, total
                )
                val updatedCustomers = data.customers.map {
                    if (customer?.id == it.id) it.copy(
                        totalSpent = it.totalSpent + total,
                        balance = it.balance + if (isPaid) 0.0 else total
                    ) else it
                }
                val updatedProducts = data.products.map { product ->
                    val sold = cart[product.id] ?: 0
                    if (sold == 0) product else product.copy(stock = (product.stock - sold).coerceAtLeast(0))
                }
                update(data.copy(
                    products = updatedProducts,
                    customers = updatedCustomers,
                    invoices = listOf(invoice) + data.invoices
                ))
                cart.clear()
                selectedTab = "invoices"
                showCheckout = false
                notify("خرجات الفاتورة بنجاح")
            }
        }
    )
    selectedCustomer?.let { customer ->
        CustomerDetailsDialog(
            customer = customer,
            invoices = data.invoices.filter { it.customerId == customer.id },
            currency = data.settings.currency,
            onDismiss = { selectedCustomer = null },
            onSettle = {
                update(data.copy(
                    customers = data.customers.map {
                        if (it.id == customer.id) it.copy(balance = 0.0) else it
                    },
                    invoices = data.invoices.map {
                        if (it.customerId == customer.id && !it.paid) it.copy(paid = true) else it
                    }
                ))
                selectedCustomer = null
                notify("تصفّى الكريدي ديال الكليان")
            },
            onReminder = { openWhatsApp(context, customer.phone, reminderMessage(customer, data)) }
        )
    }
    selectedInvoice?.let { invoice ->
        InvoiceDetailsDialog(
            invoice, data.settings, onDismiss = { selectedInvoice = null },
            onTogglePaid = {
                val updatedInvoice = invoice.copy(paid = !invoice.paid)
                val change = if (invoice.paid) invoice.total else -invoice.total
                update(data.copy(
                    invoices = data.invoices.map { if (it.id == invoice.id) updatedInvoice else it },
                    customers = data.customers.map {
                        if (it.id == invoice.customerId) it.copy(balance = (it.balance + change).coerceAtLeast(0.0))
                        else it
                    }
                ))
                selectedInvoice = updatedInvoice
            },
            onDelete = {
                update(data.copy(
                    invoices = data.invoices.filterNot { it.id == invoice.id },
                    products = data.products.map { product ->
                        val returned = invoice.items.filter { it.productId == product.id }.sumOf { it.quantity }
                        product.copy(stock = product.stock + returned)
                    },
                    customers = data.customers.map {
                        if (it.id == invoice.customerId) it.copy(
                            totalSpent = (it.totalSpent - invoice.total).coerceAtLeast(0.0),
                            balance = (it.balance - if (invoice.paid) 0.0 else invoice.total).coerceAtLeast(0.0)
                        ) else it
                    }
                ))
                selectedInvoice = null
                notify("تمسحات الفاتورة ورجعات السلعة للستوك")
            },
            onReminder = {
                val customer = data.customers.find { it.id == invoice.customerId }
                if (customer == null) notify("هاد الكليان ما مسجّلاش")
                else openWhatsApp(context, customer.phone, invoiceReminderMessage(invoice, data.settings))
            }
        )
    }
    if (showSettings) SettingsDialog(
        settings = data.settings,
        onDismiss = { showSettings = false },
        onSave = {
            update(data.copy(settings = it))
            showSettings = false
            notify("تْسجّلو الإعدادات")
        }
    )
    if (showResetConfirmation) AlertDialog(
        onDismissRequest = { showResetConfirmation = false },
        title = { Text("إرجاع المعلومات الأولية") },
        text = { Text("غادي تتمسح المعلومات الحالية وترجع البيانات التجريبية.") },
        confirmButton = {
            TextButton(onClick = {
                update(AppData())
                cart.clear()
                showResetConfirmation = false
                notify("رجّعنا المعلومات الأولية")
            }) { Text("إرجاع") }
        },
        dismissButton = { TextButton(onClick = { showResetConfirmation = false }) { Text("إلغاء") } }
    )
}

private fun sectionTitle(section: String?, tab: String): String =
    section ?: tabs.firstOrNull { it.key == tab }?.label ?: "إنياد برو"

@Composable
private fun ScreenColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
private fun SummaryCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(5.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun InvoicesScreen(
    data: AppData,
    search: String,
    filter: String,
    onSearch: (String) -> Unit,
    onFilter: (String) -> Unit,
    onOpen: (Invoice) -> Unit,
    onNew: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paidTotal = data.invoices.filter { it.paid }.sumOf { it.total }
    val creditTotal = data.invoices.filterNot { it.paid }.sumOf { it.total }
    val invoices = data.invoices.filter {
        (filter == "all" || it.paid == (filter == "paid")) &&
            (search.isBlank() || it.id.contains(search, true) || it.customerName.contains(search, true))
    }
    ScreenColumn(modifier.verticalScroll(rememberScrollState())) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryCard("الفلوس اللي دخلات", money(paidTotal, data.settings.currency), Modifier.weight(1f))
            SummaryCard("الكريدي باقي", money(creditTotal, data.settings.currency), Modifier.weight(1f))
        }
        OutlinedTextField(search, onSearch, Modifier.fillMaxWidth(), label = { Text("قلّب برقم الفاتورة ولا سمية الكليان") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to "الكل", "paid" to "مخلّصة", "unpaid" to "ما مخلصاش").forEach { (key, label) ->
                FilterChip(selected = filter == key, onClick = { onFilter(key) }, label = { Text(label) })
            }
        }
        Button(onClick = onNew, modifier = Modifier.fillMaxWidth()) { Text("+ فاتورة جديدة") }
        if (invoices.isEmpty()) EmptyCard("ما كاين حتى فاتورة")
        invoices.forEach { invoice ->
            Card(onClick = { onOpen(invoice) }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(invoice.customerName, fontWeight = FontWeight.Bold)
                        Text("${invoice.id} • ${invoice.date}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (invoice.paid) "مخلّصة" else "ما مخلصاش")
                    }
                    Text(money(invoice.total, data.settings.currency), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CatalogScreen(
    data: AppData,
    search: String,
    category: String,
    cart: Map<String, Int>,
    onSearch: (String) -> Unit,
    onCategory: (String) -> Unit,
    onAddProduct: () -> Unit,
    onEditProduct: (Product) -> Unit,
    onCartChange: (Product, Int) -> Unit,
    onCheckout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val categories = listOf("الكل") + data.products.map { it.category }.distinct()
    val products = data.products.filter {
        (category == "الكل" || it.category == category) &&
            (search.isBlank() || it.name.contains(search, true) || it.sku.contains(search, true))
    }
    val units = data.products.sumOf { it.stock }
    val stockCost = data.products.sumOf { it.stock * it.cost }
    val cartCount = cart.values.sum()
    val cartTotal = cart.entries.sumOf { (id, quantity) ->
        (data.products.find { it.id == id }?.price ?: 0.0) * quantity
    }
    ScreenColumn(modifier.verticalScroll(rememberScrollState())) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryCard("الأنواع فالستوك", "${data.products.size} نوع • $units بياسة", Modifier.weight(1f))
            SummaryCard("قيمة راس المال", money(stockCost, data.settings.currency), Modifier.weight(1f))
        }
        OutlinedTextField(search, onSearch, Modifier.fillMaxWidth(), label = { Text("قلّب على سلعة ولا الكود") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { name ->
                FilterChip(selected = category == name, onClick = { onCategory(name) }, label = { Text(name) })
            }
        }
        Button(onClick = onAddProduct, modifier = Modifier.fillMaxWidth()) { Text("+ زيد سلعة") }
        products.forEach { product ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(product.name, fontWeight = FontWeight.Bold)
                            Text("${product.category} • ${product.sku} • الستوك: ${product.stock}")
                        }
                        TextButton(onClick = { onEditProduct(product) }) { Text("تعديل") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(money(product.price, data.settings.currency), fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if ((cart[product.id] ?: 0) > 0) {
                                TextButton(onClick = { onCartChange(product, -1) }) { Text("−") }
                                Text("${cart[product.id]}")
                            }
                            Button(onClick = { onCartChange(product, 1) }) { Text("+") }
                        }
                    }
                }
            }
        }
        if (cartCount > 0) Button(onClick = onCheckout, modifier = Modifier.fillMaxWidth()) {
            Text("كمّل الفاتورة ($cartCount) • ${money(cartTotal, data.settings.currency)}")
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun CustomersScreen(
    data: AppData,
    search: String,
    onSearch: (String) -> Unit,
    onAdd: () -> Unit,
    onOpen: (Customer) -> Unit,
    modifier: Modifier = Modifier
) {
    val customers = data.customers.filter {
        search.isBlank() || it.name.contains(search, true) || it.phone.contains(search)
    }
    ScreenColumn(modifier.verticalScroll(rememberScrollState())) {
        OutlinedTextField(search, onSearch, Modifier.fillMaxWidth(), label = { Text("قلّب بسمية الكليان ولا النمرة") }, singleLine = true)
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Text("+ زيد كليان") }
        if (customers.isEmpty()) EmptyCard("ما كاين حتى كليان")
        customers.forEach { customer ->
            Card(onClick = { onOpen(customer) }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(customer.name, fontWeight = FontWeight.Bold)
                        Text("${customer.phone} • ${customer.city}")
                    }
                    Text(if (customer.balance > 0) "كيتسال ${money(customer.balance, data.settings.currency)}" else "مخلّص")
                }
            }
        }
    }
}

@Composable
private fun MoreMenu(
    onOpen: (String) -> Unit,
    onToggleTheme: () -> Unit,
    darkMode: Boolean,
    storeName: String,
    modifier: Modifier = Modifier
) {
    ScreenColumn(modifier.verticalScroll(rememberScrollState())) {
        Text(storeName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        listOf(
            "purchases" to "المشتريات والتقدية",
            "suppliers" to "الفورنيسورات",
            "reports" to "الحسابات والتقارير",
            "payments" to "الخلاص الإلكتروني"
        ).forEach { (key, label) -> MenuCard(label) { onOpen(key) } }
        MenuCard("الإعدادات والنسخ الاحتياطي") { onOpen("settings") }
        Card {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("الوضع الليلي")
                Switch(checked = darkMode, onCheckedChange = { onToggleTheme() })
            }
        }
    }
}

@Composable
private fun MoreSection(
    section: String,
    data: AppData,
    onSettings: () -> Unit,
    onAddPurchase: () -> Unit,
    onAddSupplier: () -> Unit,
    onSettleSupplier: (Supplier) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onReset: () -> Unit
) {
    ScreenColumn(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        when (section) {
            "purchases" -> {
                Button(onClick = onAddPurchase, modifier = Modifier.fillMaxWidth()) { Text("+ تقضية جديدة") }
                if (data.purchases.isEmpty()) EmptyCard("ما كاين حتى تقدية مسجّلة")
                data.purchases.forEach {
                    InfoCard(it.productName, "${it.supplierName} • ${it.date}", "${it.quantity} × • ${money(it.totalCost, data.settings.currency)}")
                }
            }
            "suppliers" -> {
                Button(onClick = onAddSupplier, modifier = Modifier.fillMaxWidth()) { Text("+ فورنيسور") }
                data.suppliers.forEach { supplier ->
                    Card {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(supplier.name, fontWeight = FontWeight.Bold)
                                Text("${supplier.phone} • ${supplier.category}")
                                Text("كيتسال: ${money(supplier.payable, data.settings.currency)}")
                            }
                            if (supplier.payable > 0) TextButton(onClick = { onSettleSupplier(supplier) }) { Text("خلّص") }
                        }
                    }
                }
            }
            "reports" -> ReportsScreen(data)
            "payments" -> {
                InfoCard("RIB", data.settings.rib, "استعمل هاد الرقم للتحويل البنكي")
                InfoCard("الأداء الإلكتروني", "CMI • تحويل بنكي • محفظة", "طرق الأداء المتاحة")
            }
            "settings" -> {
                Button(onClick = onSettings, modifier = Modifier.fillMaxWidth()) { Text("تعديل معلومات المحل") }
                InfoCard("المحل", data.settings.storeName, "${data.settings.phone} • ${data.settings.address}")
                Button(onClick = onExportBackup, modifier = Modifier.fillMaxWidth()) { Text("حمّل نسخة احتياطية") }
                OutlinedButton(onClick = onImportBackup, modifier = Modifier.fillMaxWidth()) { Text("رجّع نسخة قديمة") }
                OutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) { Text("رجّع المعلومات الأولية") }
            }
        }
    }
}

@Composable
private fun ReportsScreen(data: AppData) {
    val sales = data.invoices.sumOf { it.total }
    val collected = data.invoices.filter { it.paid }.sumOf { it.total }
    val credit = data.invoices.filterNot { it.paid }.sumOf { it.total }
    val profit = data.invoices.sumOf { invoice ->
        invoice.items.sumOf { item ->
            val cost = data.products.find { it.id == item.productId }?.cost ?: item.price * 0.6
            (item.price - cost) * item.quantity
        }
    }
    val bestSelling = data.invoices.flatMap { it.items }
        .groupBy { it.name }
        .mapValues { (_, items) -> items.sumOf { it.quantity } }
        .entries.sortedByDescending { it.value }.take(5)
    val collectionRate = if (sales == 0.0) 0 else (collected / sales * 100).toInt()
    SummaryCard("مجموع المبيعات", money(sales, data.settings.currency), Modifier.fillMaxWidth())
    SummaryCard("الرباح التقريبي", money(profit, data.settings.currency), Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SummaryCard("المخلّص", money(collected, data.settings.currency), Modifier.weight(1f))
        SummaryCard("الكريدي", money(credit, data.settings.currency), Modifier.weight(1f))
    }
    InfoCard("نسبة التحصيل", "$collectionRate%", "${data.invoices.size} فاتورة")
    Text("أكثر السلع مبيعاً", fontWeight = FontWeight.Bold)
    bestSelling.forEachIndexed { index, item -> InfoCard("#${index + 1} ${item.key}", "${item.value} بياسة", "") }
    val bestCustomers = data.customers.sortedByDescending { it.totalSpent }.take(3)
    Text("أكثر الكليان تقدية", fontWeight = FontWeight.Bold)
    bestCustomers.forEach { InfoCard(it.name, it.city, money(it.totalSpent, data.settings.currency)) }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun MenuCard(label: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("‹", fontSize = 22.sp)
        }
    }
}

@Composable
private fun InfoCard(title: String, subtitle: String, value: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (value.isNotBlank()) Text(value, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun EmptyCard(text: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Text(text, Modifier.padding(24.dp).fillMaxWidth(), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun money(amount: Double, currency: String): String =
    "%,.2f %s".format(java.util.Locale.US, amount, currency)

private fun reminderMessage(customer: Customer, data: AppData): String =
    "السلام عليكم ${customer.name}، تذكير بالحساب اللي باقي فذمتكم عند ${data.settings.storeName}: " +
        money(customer.balance, data.settings.currency)

private fun invoiceReminderMessage(invoice: Invoice, settings: StoreSettings): String =
    "تذكير بالفاتورة ${invoice.id} بتاريخ ${invoice.date} عند ${settings.storeName}: " +
        money(invoice.total, settings.currency)

private fun openWhatsApp(context: android.content.Context, phone: String, message: String) {
    val digits = phone.filter(Char::isDigit).let {
        when {
            it.startsWith("0") -> "212${it.drop(1)}"
            it.startsWith("212") -> it
            else -> it
        }
    }
    if (digits.length < 9) {
        Toast.makeText(context, "نمرة الكليان ما مقاداش مزيان", Toast.LENGTH_SHORT).show()
        return
    }
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=${Uri.encode(message)}"))
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "ما قدرناش نحلّو واتساب", Toast.LENGTH_SHORT).show() }
}

@Composable
private fun ProductEditorDialog(
    product: Product?,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit,
    onDelete: (Product) -> Unit
) {
    var name by remember(product?.id) { mutableStateOf(product?.name.orEmpty()) }
    var category by remember(product?.id) { mutableStateOf(product?.category.orEmpty()) }
    var price by remember(product?.id) { mutableStateOf(product?.price?.toString().orEmpty()) }
    var cost by remember(product?.id) { mutableStateOf(product?.cost?.toString().orEmpty()) }
    var stock by remember(product?.id) { mutableStateOf(product?.stock?.toString().orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (product == null) "زيد سلعة جديدة" else "تعديل السلعة") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("سمية السلعة") }, singleLine = true)
                OutlinedTextField(category, { category = it }, label = { Text("النوع") }, singleLine = true)
                NumberField("ثمن البيع", price, { price = it })
                NumberField("راس المال", cost, { cost = it })
                NumberField("الكمية فالستوك", stock, { stock = it }, integer = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank()) return@TextButton
                onSave(Product(
                    product?.id ?: UUID.randomUUID().toString(),
                    name.trim(), category.trim().ifBlank { "عام" },
                    price.toDoubleOrNull() ?: 0.0, cost.toDoubleOrNull() ?: 0.0,
                    (stock.toDoubleOrNull() ?: 0.0).toInt().coerceAtLeast(0),
                    product?.sku ?: "PRD-${(100..999).random()}"
                ))
            }) { Text("حفظ") }
        },
        dismissButton = {
            Row {
                if (product != null) TextButton(onClick = { onDelete(product) }) { Text("مسح") }
                TextButton(onClick = onDismiss) { Text("إلغاء") }
            }
        }
    )
}

@Composable
private fun CustomerEditorDialog(onDismiss: () -> Unit, onSave: (Customer) -> Unit) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("زيد كليان جديد") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("سمية الكليان") })
                OutlinedTextField(phone, { phone = it }, label = { Text("نمرة التيليفون") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                OutlinedTextField(city, { city = it }, label = { Text("المدينة") })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) onSave(Customer(UUID.randomUUID().toString(), name.trim(), phone.trim(), city.trim().ifBlank { "المغرب" }))
            }) { Text("سجّل") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun SupplierEditorDialog(onDismiss: () -> Unit, onSave: (Supplier) -> Unit) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("زيد فورنيسور") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("سمية الشركة") })
                OutlinedTextField(phone, { phone = it }, label = { Text("التيليفون") })
                OutlinedTextField(category, { category = it }, label = { Text("التخصص") })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) onSave(Supplier(UUID.randomUUID().toString(), name.trim(), phone.trim(), category.trim().ifBlank { "عام" }))
            }) { Text("سجّل") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun PurchaseEditorDialog(
    products: List<Product>,
    suppliers: List<Supplier>,
    onDismiss: () -> Unit,
    onSave: (Purchase, String?) -> Unit
) {
    var productName by remember { mutableStateOf("") }
    var supplierName by remember { mutableStateOf(suppliers.firstOrNull()?.name.orEmpty()) }
    var quantity by remember { mutableStateOf("1") }
    var cost by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("سجّل تقدية جديدة") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(productName, { productName = it }, label = { Text("سمية السلعة") })
                OutlinedTextField(supplierName, { supplierName = it }, label = { Text("سمية الفورنيسور") })
                NumberField("الكمية", quantity, { quantity = it }, integer = true)
                NumberField("الطوطال بالدرهم", cost, { cost = it })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (productName.isBlank()) return@TextButton
                val qty = (quantity.toDoubleOrNull() ?: 1.0).toInt().coerceAtLeast(1)
                val existing = products.find { it.name.equals(productName.trim(), true) }
                onSave(
                    Purchase(UUID.randomUUID().toString(), supplierName.trim().ifBlank { "فورنيسور" },
                        productName.trim(), qty, cost.toDoubleOrNull() ?: 0.0, AppRepository.today()),
                    existing?.id
                )
            }) { Text("سجّل") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun CheckoutDialog(
    customers: List<Customer>,
    cartItems: List<Pair<Product, Int>>,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (Customer?, Boolean) -> Unit
) {
    var customerId by remember { mutableStateOf("walkin") }
    var isPaid by remember { mutableStateOf(true) }
    val total = cartItems.sumOf { it.first.price * it.second }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("كمّل الفاتورة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("الكليان")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = customerId == "walkin", onClick = { customerId = "walkin" }, label = { Text("عابر") })
                    customers.take(2).forEach {
                        FilterChip(selected = customerId == it.id, onClick = { customerId = it.id }, label = { Text(it.name) })
                    }
                }
                if (customers.size > 2) {
                    customers.drop(2).forEach {
                        FilterChip(selected = customerId == it.id, onClick = { customerId = it.id }, label = { Text(it.name) })
                    }
                }
                Text("حالة الخلاص")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = isPaid, onClick = { isPaid = true }, label = { Text("مخلّص") })
                    FilterChip(selected = !isPaid, onClick = { isPaid = false }, label = { Text("كريدي") })
                }
                cartItems.forEach { (product, quantity) -> Text("${product.name} × $quantity") }
                Text("المجموع: ${money(total, currency)}", fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(customers.find { it.id == customerId }, isPaid) }) { Text("أكّد وخرج الفاتورة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun CustomerDetailsDialog(
    customer: Customer,
    invoices: List<Invoice>,
    currency: String,
    onDismiss: () -> Unit,
    onSettle: () -> Unit,
    onReminder: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(customer.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("التيليفون: ${customer.phone}")
                Text("المدينة: ${customer.city}")
                Text("مجموع التقدية: ${money(customer.totalSpent, currency)}")
                Text("الكريدي: ${money(customer.balance, currency)}")
                Text("الفواتير: ${invoices.size}")
            }
        },
        confirmButton = {
            Row {
                if (customer.balance > 0) {
                    TextButton(onClick = onReminder) { Text("واتساب") }
                    TextButton(onClick = onSettle) { Text("خلّص الكريدي") }
                }
                TextButton(onClick = onDismiss) { Text("سدّ") }
            }
        }
    )
}

@Composable
private fun InvoiceDetailsDialog(
    invoice: Invoice,
    settings: StoreSettings,
    onDismiss: () -> Unit,
    onTogglePaid: () -> Unit,
    onDelete: () -> Unit,
    onReminder: () -> Unit
) {
    var confirmDelete by remember(invoice.id) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(invoice.id) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(settings.storeName, fontWeight = FontWeight.Bold)
                Text("${invoice.customerName} • ${invoice.date}")
                invoice.items.forEach { Text("${it.name} × ${it.quantity} — ${money(it.price * it.quantity, settings.currency)}") }
                Text("المجموع: ${money(invoice.total, settings.currency)}", fontWeight = FontWeight.Bold)
                Text(if (invoice.paid) "مخلّصة" else "ما مخلصاش")
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (!invoice.paid) TextButton(onClick = onReminder) { Text("تذكير واتساب") }
                TextButton(onClick = onTogglePaid) { Text(if (invoice.paid) "رجّعها كريدي" else "سجّلها مخلّصة") }
                TextButton(onClick = { confirmDelete = true }) { Text("مسح الفاتورة") }
                TextButton(onClick = onDismiss) { Text("سدّ") }
            }
        }
    )
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("مسح الفاتورة؟") },
        text = { Text("غادي ترجع السلعة للستوك.") },
        confirmButton = { TextButton(onClick = onDelete) { Text("مسح") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") } }
    )
}

@Composable
private fun SettingsDialog(
    settings: StoreSettings,
    onDismiss: () -> Unit,
    onSave: (StoreSettings) -> Unit
) {
    var storeName by remember { mutableStateOf(settings.storeName) }
    var phone by remember { mutableStateOf(settings.phone) }
    var address by remember { mutableStateOf(settings.address) }
    var rib by remember { mutableStateOf(settings.rib) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إعدادات المحل") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(storeName, { storeName = it }, label = { Text("سمية المحل") })
                OutlinedTextField(phone, { phone = it }, label = { Text("التيليفون") })
                OutlinedTextField(address, { address = it }, label = { Text("العنوان") })
                OutlinedTextField(rib, { rib = it }, label = { Text("RIB") })
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(settings.copy(storeName = storeName.trim(), phone = phone.trim(), address = address.trim(), rib = rib.trim())) }) {
                Text("حفظ")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun NumberField(label: String, value: String, onValue: (String) -> Unit, integer: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> if (input.isEmpty() || input.matches(Regex("\\d*\\.?\\d*"))) onValue(input) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = if (integer) KeyboardType.Number else KeyboardType.Decimal),
        singleLine = true
    )
}
