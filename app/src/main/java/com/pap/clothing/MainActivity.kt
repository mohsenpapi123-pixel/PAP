package com.pap.clothing

import android.os.Bundle
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pap.clothing.data.*
import kotlinx.coroutines.launch

private val papBlack = Color(0xFFFFFFFF)
private val papGold = Color(0xFF1976D2)
private val papMuted = Color(0xFF596579)

private fun shareInvoicePdf(context: android.content.Context, invoiceNumber: String, receiptText: String) {
    val directory = File(context.cacheDir, "invoices").apply { mkdirs() }
    val safeName = invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
    val file = File(directory, "$safeName.pdf")
    val pageWidth = 595
    val margin = 42
    val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(31, 41, 55)
        textSize = 14f
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    val layout = StaticLayout.Builder.obtain(
        receiptText, 0, receiptText.length, textPaint, pageWidth - margin * 2
    ).setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setTextDirection(android.text.TextDirectionHeuristics.RTL)
        .setLineSpacing(7f, 1.15f)
        .build()
    val pageHeight = maxOf(842, layout.height + margin * 2 + 70)
    val document = PdfDocument()
    try {
        val page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val canvas = page.canvas
        canvas.drawColor(android.graphics.Color.WHITE)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 112f, headerPaint)
        val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(25, 118, 210)
            textSize = 30f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("PAP", pageWidth / 2f, 48f, logoPaint)
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(31, 41, 55)
            textSize = 15f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("CLOTHING  |  پوشاک پاپ", pageWidth / 2f, 78f, subtitlePaint)
        canvas.save()
        canvas.translate(margin.toFloat(), 142f)
        layout.draw(canvas)
        canvas.restore()
        document.finishPage(page)
        file.outputStream().use { document.writeTo(it) }
    } finally {
        document.close()
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_SUBJECT, "فاکتور فروش $invoiceNumber")
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = android.content.ClipData.newUri(context.contentResolver, "فاکتور فروش", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(sendIntent, "اشتراک‌گذاری فاکتور PDF"))
}


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PapApp() }
    }
}

@Composable
fun PapApp() {
    val context = LocalContext.current
    val database = remember { PapDatabase.getInstance(context) }
    val repository = remember { PapRepository(database) }
    val products by repository.products.collectAsState(initial = emptyList())
    val customers by repository.customers.collectAsState(initial = emptyList())
    val invoices by repository.invoices.collectAsState(initial = emptyList())
    val allInvoiceLines by repository.invoiceLines.collectAsState(initial = emptyList())
    val expenses by repository.expenses.collectAsState(initial = emptyList())
    val totalSales by repository.totalSales.collectAsState(initial = 0L)
    val grossProfit by repository.grossProfit.collectAsState(initial = 0L)
    val totalExpenses by repository.totalExpenses.collectAsState(initial = 0L)
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf("خانه") }
    var message by remember { mutableStateOf<String?>(null) }

    var invoiceShareText by remember { mutableStateOf<String?>(null) }
    var restoreJsonPending by remember { mutableStateOf<String?>(null) }
    var showRestoreConfirmation by remember { mutableStateOf(false) }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val json = repository.createBackupJson()
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(json) }
                    ?: error("امکان ذخیره فایل پشتیبان وجود ندارد.")
            }.onSuccess { message = "نسخه پشتیبان با موفقیت ذخیره شد." }
             .onFailure { message = "پشتیبان‌گیری انجام نشد: ${it.message ?: "خطای نامشخص"}" }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("خواندن فایل انتخاب‌شده ممکن نیست.")
        }.onSuccess { restoreJsonPending = it; showRestoreConfirmation = true }
         .onFailure { message = "خواندن فایل ناموفق بود: ${it.message ?: "خطای نامشخص"}" }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = lightColorScheme(\n            primary = papGold, onPrimary = Color.White,\n            secondary = Color(0xFF0D47A1), onSecondary = Color.White,\n            background = Color.White, onBackground = Color(0xFF1F2937),\n            surface = Color.White, onSurface = Color(0xFF1F2937),\n            surfaceVariant = Color(0xFFF1F5F9), onSurfaceVariant = papMuted,\n            outline = Color(0xFF64748B), error = Color(0xFFB3261E)\n        )) {
            Scaffold(
                containerColor = Color.White,
                topBar = {
                    Row(
                        Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("پوشاک پاپ", color = papGold, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                            Text("مدیریت هوشمند فروشگاه", color = papMuted, fontSize = 11.sp)
                        }
                        Text("PAP", color = Color.White, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(papGold).padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                },
                bottomBar = {
                    NavigationBar(containerColor = Color.White, contentColor = papGold) {
                        listOf(
                            "خانه" to Icons.Default.Home,
                            "فاکتور" to Icons.Default.ReceiptLong,
                            "انبار" to Icons.Default.Inventory2,
                            "مشتریان" to Icons.Default.People,
                            "گزارش" to Icons.Default.BarChart,
                            "سوابق" to Icons.Default.History
                        ).forEach { (label, icon) ->
                            NavigationBarItem(
                                selected = page == label,
                                onClick = { page = label },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },\n                                colors = NavigationBarItemDefaults.colors(\n                                    selectedIconColor = papGold, selectedTextColor = papGold,\n                                    indicatorColor = Color(0xFFE3F2FD),\n                                    unselectedIconColor = papMuted, unselectedTextColor = papMuted\n                                )
                            )
                        }
                    }
                },
                snackbarHost = { SnackbarHost(remember { SnackbarHostState() }) }
            ) { padding ->
                Column(Modifier.padding(padding).fillMaxSize()) {
                    when (page) {
                        "خانه" -> LazyColumn(
                            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(bottom = 20.dp)
                        ) {
                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = papGold), modifier = Modifier.fillMaxWidth()) {
                                    Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text("سلام، به پوشاک پاپ خوش آمدید", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                            Text("مدیریت هوشمند فروشگاه شما", color = Color.White.copy(alpha = 0.88f), fontSize = 12.sp)
                                            Spacer(Modifier.height(12.dp))
                                            Text("مجموع فروش ثبت‌شده", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp)
                                            Text(totalSales.toString() + " تومان", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                                        }
                                        Card(colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.16f))) {
                                            Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("PAP", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                                                Text("CLOTHING", color = Color.White, fontSize = 9.sp, letterSpacing = 1.sp)
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MetricCard("فاکتورهای فروش", invoices.size.toString(), Modifier.weight(1f))
                                    MetricCard("کالاهای انبار", products.size.toString(), Modifier.weight(1f))
                                }
                            }
                            item {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MetricCard("مشتریان", customers.size.toString(), Modifier.weight(1f))
                                    MetricCard("موجودی کل", products.sumOf { it.stock }.toString() + " عدد", Modifier.weight(1f))
                                }
                            }
                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF3F7FC)), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text("خلاصه عملکرد مالی", fontWeight = FontWeight.Bold, color = Color(0xFF1F2937))
                                        Spacer(Modifier.height(10.dp))
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("سود ناخالص", color = papMuted, fontSize = 12.sp)
                                            Text(grossProfit.toString() + " تومان", color = Color(0xFF16845B), fontWeight = FontWeight.Bold)
                                        }
                                        Divider(Modifier.padding(vertical = 8.dp), color = Color(0xFFDCE6F2))
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("هزینه‌های ثبت‌شده", color = papMuted, fontSize = 12.sp)
                                            Text(totalExpenses.toString() + " تومان", color = Color(0xFFB45309), fontWeight = FontWeight.Bold)
                                        }
                                        Divider(Modifier.padding(vertical = 8.dp), color = Color(0xFFDCE6F2))
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("سود پس از هزینه‌ها", color = Color(0xFF1F2937), fontWeight = FontWeight.SemiBold)
                                            Text((grossProfit - totalExpenses).toString() + " تومان", color = papGold, fontWeight = FontWeight.ExtraBold)
                                        }
                                    }
                                }
                            }
                            item {
                                Text("دسترسی سریع", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text("کارهای پرکاربرد فروشگاه", color = papMuted, fontSize = 11.sp)
                            }
                            item {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    QuickActionCard("صدور فاکتور", Icons.Default.ReceiptLong, Modifier.weight(1f)) { page = "فاکتور" }
                                    QuickActionCard("مدیریت کالا", Icons.Default.Inventory2, Modifier.weight(1f)) { page = "انبار" }
                                }
                            }
                            item {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    QuickActionCard("مشتریان", Icons.Default.People, Modifier.weight(1f)) { page = "مشتریان" }
                                    QuickActionCard("گزارش مالی", Icons.Default.BarChart, Modifier.weight(1f)) { page = "گزارش" }
                                }
                            }
                            item {
                                Card(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text("پشتیبان اطلاعات فروشگاه", fontWeight = FontWeight.Bold)
                                        Text("برای حفظ اطلاعات، به‌صورت منظم نسخه پشتیبان تهیه کنید.", color = papMuted, fontSize = 11.sp)
                                        Spacer(Modifier.height(10.dp))
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = { backupLauncher.launch("PAP-backup-" + System.currentTimeMillis() + ".json") }, modifier = Modifier.weight(1f)) { Text("پشتیبان‌گیری") }
                                            OutlinedButton(onClick = { restoreLauncher.launch(arrayOf("application/json", "text/*", "*/*")) }, modifier = Modifier.weight(1f)) { Text("بازیابی اطلاعات") }
                                        }
                                    }
                                }
                            }
                        }

                        "انبار" -> ProductScreen(
                            products = products,
                            onDelete = { id -> scope.launch { runCatching { repository.deleteProduct(id) }.onSuccess { message = "کالا حذف شد." }.onFailure { message = it.message ?: "حذف کالا انجام نشد." } } },
                            onSave = { product ->
                                scope.launch {
                                    runCatching { if (product.id > 0) repository.updateProduct(product) else repository.addProduct(product) }
                                        .onSuccess { message = if (product.id > 0) "کالا ویرایش شد." else "کالا با موفقیت ذخیره شد." }
                                        .onFailure { message = it.message ?: "ذخیره کالا انجام نشد." }
                                }
                            }
                        )

                        "مشتریان" -> CustomerScreen(
                            customers = customers,
                            invoices = invoices,
                            onDelete = { id -> scope.launch { runCatching { repository.deleteCustomer(id) }.onSuccess { message = "مشتری حذف شد." }.onFailure { message = it.message ?: "حذف مشتری انجام نشد." } } },
                            onSave = { customer ->
                                scope.launch {
                                    runCatching { if (customer.id > 0) repository.updateCustomer(customer) else repository.addCustomer(customer) }
                                        .onSuccess { message = if (customer.id > 0) "اطلاعات مشتری ویرایش شد." else "مشتری با موفقیت ذخیره شد." }
                                        .onFailure { message = it.message ?: "ذخیره مشتری انجام نشد." }
                                }
                            }
                        )

                        "فاکتور" -> InvoiceScreen(
                            products = products,
                            customers = customers,
                            onSave = { customerId, quantities ->
                                scope.launch {
                                    val number = "PAP-${System.currentTimeMillis()}"
                                    val selectedCustomer = customers.firstOrNull { it.id == customerId }
                                    val invoiceTotal = quantities.entries.sumOf { entry -> (products.firstOrNull { it.id == entry.key }?.salePrice ?: 0L) * entry.value.toLong() }
                                    val invoiceLinesText = quantities.entries.mapNotNull { (productId, quantity) ->
                                        products.firstOrNull { it.id == productId }?.let { product ->
                                            "${product.name} × ${quantity} = ${product.salePrice * quantity} تومان"
                                        }
                                    }
                                    val shareContent = buildString {
                                        appendLine("پوشاک پاپ | PAP CLOTHING")
                                        appendLine("فاکتور فروش: $number")
                                        appendLine("تاریخ: ${java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale("fa")).format(java.util.Date())}")
                                        appendLine("مشتری: ${selectedCustomer?.name ?: "مشتری گرامی"}")
                                        appendLine("--------------------------------")
                                        invoiceLinesText.forEach { appendLine(it) }
                                        appendLine("--------------------------------")
                                        appendLine("مبلغ نهایی: $invoiceTotal تومان")
                                        appendLine("با تشکر از خرید شما")
                                    }
                                    runCatching {
                                        repository.recordSale(
                                            invoiceNumber = number,
                                            customerId = customerId,
                                            lines = quantities.map { SaleLineRequest(it.key, it.value) }
                                        )
                                    }.onSuccess {
                                        invoiceShareText = shareContent
                                        message = "فاکتور ثبت شد و موجودی انبار به‌روزرسانی شد. می‌توانی آن را در هر برنامه‌ای به اشتراک بگذاری."
                                        page = "خانه"
                                    }.onFailure {
                                        message = it.message ?: "ثبت فاکتور ناموفق بود."
                                    }
                                }
                            }
                        )

                        "سوابق" -> InvoiceHistoryScreen(
                            invoices = invoices, customers = customers, products = products,
                            invoiceLines = { repository.invoiceLines(it) },
                            onUpdate = { invoiceId, customerId, quantities ->
                                scope.launch {
                                    runCatching { repository.updateSale(invoiceId, customerId, quantities.map { SaleLineRequest(it.key, it.value) }) }
                                        .onSuccess { message = "فاکتور ویرایش شد و موجودی انبار به‌روزرسانی شد." }
                                        .onFailure { message = it.message ?: "ویرایش فاکتور انجام نشد." }
                                }
                            },
                            onDelete = { invoiceId ->
                                scope.launch {
                                    runCatching { repository.deleteSale(invoiceId) }
                                        .onSuccess { message = "فاکتور حذف شد و کالاها به موجودی انبار برگشتند." }
                                        .onFailure { message = it.message ?: "حذف فاکتور انجام نشد." }
                                }
                            }
                        )
                        
                        "گزارش" -> ExpenseReportScreen(
                            expenses = expenses,
                            invoices = invoices,
                            invoiceLines = allInvoiceLines,
                            totalSales = totalSales,
                            grossProfit = grossProfit,
                            totalExpenses = totalExpenses,
                            onAddExpense = { title, amount, note ->
                                scope.launch {
                                    runCatching { repository.addExpense(ExpenseEntity(title = title, amount = amount, createdAt = System.currentTimeMillis(), note = note)) }
                                        .onSuccess { message = "هزینه ذخیره شد." }
                                        .onFailure { message = it.message ?: "ذخیره هزینه انجام نشد." }
                                }
                            }
                        )
                    }
                }
            }


            if (showRestoreConfirmation) {
                AlertDialog(
                    onDismissRequest = { showRestoreConfirmation = false; restoreJsonPending = null },
                    title = { Text("تأیید بازیابی اطلاعات") },
                    text = { Text("با بازیابی این فایل، اطلاعات فعلی کالاها، مشتریان، فاکتورها و هزینه‌ها جایگزین می‌شود. قبل از ادامه، از اطلاعات فعلی نسخه پشتیبان بگیر. ادامه می‌دهی؟") },
                    confirmButton = {
                        TextButton(onClick = {
                            val backup = restoreJsonPending
                            showRestoreConfirmation = false
                            restoreJsonPending = null
                            if (backup != null) scope.launch {
                                runCatching { repository.restoreBackupJson(backup) }
                                    .onSuccess { message = "اطلاعات با موفقیت بازیابی شد." }
                                    .onFailure { message = "بازیابی انجام نشد: ${it.message ?: "فایل نامعتبر است."}" }
                            }
                        }) { Text("بله، بازیابی کن") }
                    },
                    dismissButton = { TextButton(onClick = { showRestoreConfirmation = false; restoreJsonPending = null }) { Text("انصراف") } }
                )
            }

            message?.let { text ->
                AlertDialog(
                    onDismissRequest = { message = null },
                    confirmButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (invoiceShareText != null) {
                                TextButton(onClick = {
                                    runCatching { shareInvoicePdf(context, "PAP-invoice", invoiceShareText.orEmpty()) }
                                        .onFailure { message = "ساخت PDF انجام نشد: ${it.message ?: "خطای نامشخص"}" }
                                    invoiceShareText = null
                                    message = null
                                }) { Text("اشتراک‌گذاری") }
                            }
                            TextButton(onClick = { message = null; invoiceShareText = null }) { Text("باشه") }
                        }
                    },
                    title = { Text("پوشاک پاپ") },
                    text = { Text(text) }
                )
            }
        }
    }
}

@Composable
private fun QuickActionCard(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(modifier.clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = Color(0xFFF3F7FC))) {
        Column(Modifier.fillMaxWidth().padding(vertical = 18.dp, horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = papGold, modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(8.dp))
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
    }
}

@Composable
private fun MetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(15.dp)) {
            Text(title, color = papMuted, fontSize = 12.sp)
            Text(value, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MenuAction(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = papGold)
            Spacer(Modifier.width(12.dp))
            Text(title, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Default.ChevronLeft, contentDescription = null)
        }
    }
}

@Composable
private fun ProductScreen(products: List<ProductEntity>, onSave: (ProductEntity) -> Unit, onDelete: (Long) -> Unit) {
    var name by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var color by remember { mutableStateOf("") }
    var size by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var stock by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf(0L) }
    var showBranches by remember { mutableStateOf(true) }
    var deleteTarget by remember { mutableStateOf<ProductEntity?>(null) }
    var expandedBrands by remember { mutableStateOf(setOf<String>()) }
    var expandedModels by remember { mutableStateOf(setOf<String>()) }
    val filteredProducts = products.filter { product -> listOf(product.name, product.model, product.color, product.size, product.brand, product.barcode.orEmpty()).any { it.contains(searchQuery.trim(), ignoreCase = true) } }

    if (showBranches) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Text("انبار کالا", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), label = { Text("جست‌وجوی کالا، مدل، رنگ، برند یا بارکد") }, singleLine = true)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(filteredProducts.size.toString() + " کالا", color = papMuted)
                Button(onClick = { showBranches = false }, colors = ButtonDefaults.buttonColors(containerColor = papGold, contentColor = Color.White)) { Text("مدیریت کالا") }
            }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 16.dp)) {
                filteredProducts.groupBy { it.brand.ifBlank { "بدون برند" } }.toSortedMap().forEach { (brandName, brandItems) ->
                    item(key = "branch_" + brandName) {
                        val brandOpen = expandedBrands.contains(brandName)
                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Column {
                                Row(Modifier.fillMaxWidth().clickable { expandedBrands = if (brandOpen) expandedBrands - brandName else expandedBrands + brandName }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (brandOpen) Icons.Default.FolderOpen else Icons.Default.Folder, contentDescription = null, tint = papGold)
                                    Spacer(Modifier.width(8.dp))
                                    Text(brandName, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                                    Text(brandItems.size.toString() + " کالا", color = papMuted, fontSize = 11.sp)
                                    Icon(if (brandOpen) Icons.Default.ExpandMore else Icons.Default.ChevronRight, contentDescription = null)
                                }
                                if (brandOpen) brandItems.groupBy { it.model.ifBlank { "بدون مدل" } }.toSortedMap().forEach { (modelName, modelItems) ->
                                    val modelKey = brandName + "/" + modelName
                                    val modelOpen = expandedModels.contains(modelKey)
                                    Row(Modifier.fillMaxWidth().clickable { expandedModels = if (modelOpen) expandedModels - modelKey else expandedModels + modelKey }.padding(start = 32.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Folder, contentDescription = null, tint = papMuted)
                                        Spacer(Modifier.width(8.dp))
                                        Text(modelName, Modifier.weight(1f))
                                        Text(modelItems.size.toString(), color = papMuted)
                                        Icon(if (modelOpen) Icons.Default.ExpandMore else Icons.Default.ChevronRight, contentDescription = null)
                                    }
                                    if (modelOpen) modelItems.sortedBy { it.name }.forEach { p ->
                                        Row(Modifier.fillMaxWidth().padding(start = 58.dp, end = 12.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Inventory2, contentDescription = null, tint = papGold)
                                            Spacer(Modifier.width(8.dp))
                                            Column { Text(p.name, fontWeight = FontWeight.Medium); Text(p.color + " • " + p.size + " • موجودی: " + p.stock, color = papMuted, fontSize = 11.sp) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("مدیریت کالا", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = { showBranches = true }) { Text("بازگشت به انبار") }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
                OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), label = { Text("جست‌وجوی کالا، مدل، رنگ، برند یا بارکد") }, singleLine = true, leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) })
                Text("ثبت کالای جدید", fontWeight = FontWeight.Bold)
                FormField(name, { name = it }, "نام کالا")
                FormField(model, { model = it }, "مدل")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormField(color, { color = it }, "رنگ", Modifier.weight(1f))
                    FormField(size, { size = it }, "سایز", Modifier.weight(1f))
                }
                FormField(brand, { brand = it }, "برند")
                FormField(barcode, { barcode = it }, "بارکد (اختیاری)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormField(cost, { cost = it }, "قیمت خرید", Modifier.weight(1f), true)
                    FormField(price, { price = it }, "قیمت فروش", Modifier.weight(1f), true)
                }
                FormField(stock, { stock = it }, "تعداد موجودی", keyboard = true)
                Button(
                    onClick = {
                        onSave(ProductEntity(
                            id = editingId,
                            name = name.trim(), model = model.trim(), color = color.trim(),
                            size = size.trim(), brand = brand.trim(), barcode = barcode.trim().ifBlank { null },
                            purchasePrice = cost.toLong(), salePrice = price.toLong(), stock = stock.toInt()
                        ))
                        editingId = 0L; name = ""; model = ""; color = ""; size = ""; brand = ""; barcode = ""; cost = ""; price = ""; stock = ""
                    },
                    enabled = name.isNotBlank() && cost.toLongOrNull() != null && price.toLongOrNull() != null && stock.toIntOrNull() != null && (cost.toLongOrNull() ?: -1) >= 0 && (price.toLongOrNull() ?: -1) >= 0 && (stock.toIntOrNull() ?: -1) >= 0,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = papGold, contentColor = Color.White)
                ) { Text(if (editingId > 0) "ذخیره تغییرات کالا" else "ذخیره کالا") }
                if (editingId > 0) TextButton(onClick = { editingId = 0L; name = ""; model = ""; color = ""; size = ""; brand = ""; barcode = ""; cost = ""; price = ""; stock = "" }) { Text("لغو ویرایش") }
                Spacer(Modifier.height(16.dp))
                Text("نتایج جست‌وجو (${filteredProducts.size} از ${products.size})", fontWeight = FontWeight.Bold)
            }
            items(filteredProducts, key = { it.id }) { p ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(p.name, fontWeight = FontWeight.Bold)
                        Text(listOf(p.brand, p.model, p.color, p.size).filter { it.isNotBlank() }.joinToString(" • "), color = papMuted, fontSize = 12.sp)
                        Text("خرید: ${p.purchasePrice} | فروش: ${p.salePrice} تومان", fontSize = 12.sp)
                        Text("موجودی: ${p.stock} عدد", color = papGold, fontWeight = FontWeight.Bold)
                        Row {
                            TextButton(onClick = { editingId = p.id; name = p.name; model = p.model; color = p.color; size = p.size; brand = p.brand; barcode = p.barcode.orEmpty(); cost = p.purchasePrice.toString(); price = p.salePrice.toString(); stock = p.stock.toString() }) { Text("ویرایش") }
                            TextButton(onClick = { deleteTarget = p }) { Text("حذف", color = Color(0xFFB3261E)) }
                        }
                    }
                }
            }
        }
    }
    }
    deleteTarget?.let { product ->
        AlertDialog(onDismissRequest = { deleteTarget = null }, title = { Text("حذف کالا") },
            text = { Text("آیا از حذف «" + product.name + "» مطمئن هستید؟") },
            confirmButton = { TextButton(onClick = { onDelete(product.id); deleteTarget = null }) { Text("بله، حذف شود", color = Color(0xFFB3261E)) } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("انصراف") } })
    }
}

@Composable
private fun CustomerScreen(customers: List<CustomerEntity>, invoices: List<InvoiceEntity>, onSave: (CustomerEntity) -> Unit, onDelete: (Long) -> Unit) {
    var expandedHistoryId by remember { mutableStateOf<Long?>(null) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var identity by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf(0L) }
    val filteredCustomers = customers.filter { customer -> listOf(customer.name, customer.phone, customer.address, customer.identity).any { it.contains(searchQuery.trim(), ignoreCase = true) } }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("مدیریت مشتریان", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        LazyColumn {
            item {
                OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), label = { Text("جست‌وجوی نام، موبایل یا شناسه مشتری") }, singleLine = true, leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) })
                Text("ثبت مشتری جدید", fontWeight = FontWeight.Bold)
                FormField(name, { name = it }, "نام و نام خانوادگی")
                FormField(phone, { phone = it }, "شماره موبایل", keyboard = true)
                FormField(address, { address = it }, "آدرس")
                FormField(identity, { identity = it }, "کد ملی / شناسه (اختیاری)")
                FormField(note, { note = it }, "توضیحات (اختیاری)")
                Button(
                    onClick = {
                        onSave(CustomerEntity(id = editingId, name = name.trim(), phone = phone.trim(), address = address.trim(), identity = identity.trim(), note = note.trim()))
                        editingId = 0L; name = ""; phone = ""; address = ""; identity = ""; note = ""
                    },
                    enabled = name.isNotBlank() && phone.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = papGold, contentColor = Color.White)
                ) { Text(if (editingId > 0) "ذخیره تغییرات مشتری" else "ذخیره مشتری") }
                if (editingId > 0) TextButton(onClick = { editingId = 0L; name = ""; phone = ""; address = ""; identity = ""; note = "" }) { Text("لغو ویرایش") }
                Spacer(Modifier.height(14.dp))
                Text("نتایج جست‌وجو (${filteredCustomers.size} از ${customers.size})", fontWeight = FontWeight.Bold)
            }
            items(filteredCustomers, key = { it.id }) { c ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(c.name, fontWeight = FontWeight.Bold)
                        Text(c.phone, color = papGold)
                        if (c.address.isNotBlank()) Text(c.address, color = papMuted, fontSize = 12.sp)
                        if (c.identity.isNotBlank()) Text("شناسه: ${c.identity}", color = papMuted, fontSize = 11.sp)
                        if (c.note.isNotBlank()) Text(c.note, color = papMuted, fontSize = 11.sp)
                        val customerInvoices = invoices.filter { it.customerId == c.id }.sortedByDescending { it.createdAt }
                        val customerTotal = customerInvoices.sumOf { it.total }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { expandedHistoryId = if (expandedHistoryId == c.id) null else c.id }) {
                                Text(if (expandedHistoryId == c.id) "بستن سوابق" else "سوابق خرید (${customerInvoices.size})")
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { editingId = c.id; name = c.name; phone = c.phone; address = c.address; identity = c.identity; note = c.note }) { Text("ویرایش") }
                            TextButton(onClick = { onDelete(c.id) }) { Text("حذف مشتری", color = Color(0xFFB3261E)) }
                        }
                        if (expandedHistoryId == c.id) {
                            Divider()
                            Text("مجموع خرید: ${customerTotal} تومان", color = papGold, fontWeight = FontWeight.Bold)
                            if (customerInvoices.isEmpty()) {
                                Text("هنوز فاکتوری برای این مشتری ثبت نشده است.", color = papMuted, fontSize = 12.sp)
                            } else {
                                customerInvoices.forEach { invoice ->
                                    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                                        Text("فاکتور ${invoice.invoiceNumber}", fontWeight = FontWeight.Medium)
                                        Text("تاریخ: ${java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT, java.util.Locale("fa", "IR")).format(java.util.Date(invoice.createdAt))}", color = papMuted, fontSize = 11.sp)
                                        Text("مبلغ: ${invoice.total} تومان", color = papGold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InvoiceScreen(
    products: List<ProductEntity>,
    customers: List<CustomerEntity>,
    onSave: (Long?, Map<Long, Int>) -> Unit
) {
    val quantities = remember { mutableStateMapOf<Long, Int>() }
    var customerId by remember { mutableStateOf<Long?>(null) }
    var customerMenu by remember { mutableStateOf(false) }
    val total = products.sumOf { it.salePrice * (quantities[it.id] ?: 0).toLong() }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = papBlack)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("PAP", color = papGold, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                    Text("CLOTHING", color = Color(0xFF1F2937), fontSize = 9.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("پوشاک پاپ", color = Color(0xFF1F2937), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("استایل خاص، انتخاب خاص", color = papGold, fontSize = 11.sp)
                }
            }
        }
        Text("فاکتور فروش", Modifier.padding(vertical = 10.dp), fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Box {
            OutlinedButton(onClick = { customerMenu = true }, modifier = Modifier.fillMaxWidth()) {
                Text(customers.firstOrNull { it.id == customerId }?.let { "${it.name} - ${it.phone}" } ?: "انتخاب مشتری (اختیاری)")
            }
            DropdownMenu(expanded = customerMenu, onDismissRequest = { customerMenu = false }) {
                DropdownMenuItem(text = { Text("بدون مشتری") }, onClick = { customerId = null; customerMenu = false })
                customers.forEach { customer ->
                    DropdownMenuItem(text = { Text("${customer.name} - ${customer.phone}") }, onClick = { customerId = customer.id; customerMenu = false })
                }
            }
        }
        if (products.isEmpty()) {
            Text("برای صدور فاکتور ابتدا کالا در بخش انبار ثبت کن.", Modifier.padding(16.dp), color = papMuted)
        }
        LazyColumn(Modifier.weight(1f)) {
            items(products, key = { it.id }) { p ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, fontWeight = FontWeight.Bold)
                            Text("${p.salePrice} تومان • موجودی ${p.stock}", color = papMuted, fontSize = 11.sp)
                        }
                        IconButton(onClick = { val n = (quantities[p.id] ?: 0) - 1; if (n <= 0) quantities.remove(p.id) else quantities[p.id] = n }) { Icon(Icons.Default.Remove, null) }
                        Text((quantities[p.id] ?: 0).toString())
                        IconButton(onClick = { val n = (quantities[p.id] ?: 0) + 1; if (n <= p.stock) quantities[p.id] = n }) { Icon(Icons.Default.Add, null) }
                    }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = papBlack)) {
            Column(Modifier.padding(14.dp)) {
                Text("مبلغ نهایی: $total تومان", color = papGold, fontWeight = FontWeight.Bold)
                Button(
                    onClick = { onSave(customerId, quantities.toMap()) },
                    enabled = quantities.isNotEmpty() && total > 0,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = papGold, contentColor = papBlack)
                ) { Text("ثبت فاکتور و کسر از انبار") }
            }
        }
    }
}

@Composable
private fun InvoiceHistoryScreen(
    invoices: List<InvoiceEntity>,
    customers: List<CustomerEntity>,
    products: List<ProductEntity>,
    invoiceLines: (Long) -> kotlinx.coroutines.flow.Flow<List<InvoiceLineEntity>>,
    onUpdate: (Long, Long?, Map<Long, Int>) -> Unit,
    onDelete: (Long) -> Unit
) {
    val context = LocalContext.current
    var editingInvoice by remember { mutableStateOf<InvoiceEntity?>(null) }
    var deletingInvoice by remember { mutableStateOf<InvoiceEntity?>(null) }
    val editQuantities = remember { mutableStateMapOf<Long, Int>() }
    val originalQuantities = remember { mutableStateMapOf<Long, Int>() }
    var editCustomerId by remember { mutableStateOf<Long?>(null) }
    var customerMenu by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("سوابق فاکتورها", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("فاکتورهای ثبت‌شده روی همین دستگاه", color = papMuted, fontSize = 12.sp)
        }
        if (invoices.isEmpty()) item { Text("هنوز فاکتوری ثبت نشده است.", color = papMuted) }
        items(invoices, key = { it.id }) { invoice ->
            val customer = customers.firstOrNull { it.id == invoice.customerId }
            val lines by invoiceLines(invoice.id).collectAsState(initial = emptyList())
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(invoice.invoiceNumber, fontWeight = FontWeight.Bold)
                    Text(customer?.name ?: "مشتری ثبت‌نشده", color = papMuted, fontSize = 12.sp)
                    Text("${invoice.total} تومان", color = papGold, fontWeight = FontWeight.Bold)
                    Text(java.text.SimpleDateFormat("yyyy/MM/dd  HH:mm", java.util.Locale("fa")).format(java.util.Date(invoice.createdAt)), color = papMuted, fontSize = 11.sp)
                    var detailsExpanded by remember(invoice.id) { mutableStateOf(false) }
                    TextButton(onClick = { detailsExpanded = !detailsExpanded }) {
                        Text(if (detailsExpanded) "بستن جزئیات فاکتور" else "مشاهده ریز کالاهای فاکتور (${lines.size})")
                    }
                    if (detailsExpanded) {
                        Divider()
                        if (lines.isEmpty()) Text("برای این فاکتور ردیف کالایی ثبت نشده است.", color = papMuted, fontSize = 12.sp)
                        else {
                            lines.forEach { line ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text(line.productName, fontWeight = FontWeight.Medium)
                                        Text("${line.quantity} عدد × ${line.unitPrice} تومان", color = papMuted, fontSize = 11.sp)
                                    }
                                    Text("${line.quantity.toLong() * line.unitPrice} تومان", color = papGold, fontSize = 12.sp)
                                }
                            }
                            Divider()
                            Text("جمع فاکتور: ${invoice.total} تومان", fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            editQuantities.clear()
                            originalQuantities.clear()
                            lines.forEach { editQuantities[it.productId] = it.quantity; originalQuantities[it.productId] = it.quantity }
                            editCustomerId = invoice.customerId
                            editingInvoice = invoice
                        }) { Text("ویرایش") }
                        TextButton(onClick = { deletingInvoice = invoice }) { Text("حذف", color = Color(0xFFB3261E)) }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = {
                            val receipt = buildString {
                                appendLine("پوشاک پاپ | PAP CLOTHING")
                                appendLine("فاکتور فروش: ${invoice.invoiceNumber}")
                                appendLine("تاریخ: ${java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale("fa")).format(java.util.Date(invoice.createdAt))}")
                                appendLine("مشتری: ${customer?.name ?: "مشتری گرامی"}")
                                appendLine("--------------------------------")
                                lines.forEach { appendLine("${it.productName} × ${it.quantity} = ${it.unitPrice * it.quantity} تومان") }
                                appendLine("--------------------------------")
                                appendLine("مبلغ نهایی: ${invoice.total} تومان")
                                appendLine("با تشکر از خرید شما")
                            }
                            runCatching { shareInvoicePdf(context, invoice.invoiceNumber, receipt) }
                        }) { Text("اشتراک‌گذاری") }
                    }
                }
            }
        }
    }

    editingInvoice?.let { invoice ->
        AlertDialog(
            onDismissRequest = { editingInvoice = null },
            title = { Text("ویرایش فاکتور ${invoice.invoiceNumber}") },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    Box {
                        OutlinedButton(onClick = { customerMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(customers.firstOrNull { it.id == editCustomerId }?.name ?: "بدون مشتری")
                        }
                        DropdownMenu(expanded = customerMenu, onDismissRequest = { customerMenu = false }) {
                            DropdownMenuItem(text = { Text("بدون مشتری") }, onClick = { editCustomerId = null; customerMenu = false })
                            customers.forEach { customer ->
                                DropdownMenuItem(text = { Text(customer.name) }, onClick = { editCustomerId = customer.id; customerMenu = false })
                            }
                        }
                    }
                    Text("تعداد کالاها را تغییر بده:", Modifier.padding(top = 10.dp), fontWeight = FontWeight.SemiBold)
                    LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        items(products, key = { it.id }) { product ->
                            val quantity = editQuantities[product.id] ?: 0
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(product.name, fontWeight = FontWeight.Medium)
                                    Text("${product.salePrice} تومان • موجودی فعلی: ${product.stock}", color = papMuted, fontSize = 10.sp)
                                }
                                IconButton(onClick = { if (quantity <= 1) editQuantities.remove(product.id) else editQuantities[product.id] = quantity - 1 }) { Icon(Icons.Default.Remove, contentDescription = "کاهش") }
                                Text(quantity.toString())
                                IconButton(onClick = {
                                    val maxAllowed = product.stock + (originalQuantities[product.id] ?: 0)
                                    if (quantity < maxAllowed) editQuantities[product.id] = quantity + 1
                                }) { Icon(Icons.Default.Add, contentDescription = "افزایش") }
                            }
                        }
                    }
                    Text("مبلغ جدید: ${products.sumOf { it.salePrice * (editQuantities[it.id] ?: 0).toLong() }} تومان", color = papGold, fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                TextButton(enabled = editQuantities.values.any { it > 0 }, onClick = {
                    onUpdate(invoice.id, editCustomerId, editQuantities.filterValues { it > 0 }.toMap())
                    editingInvoice = null
                }) { Text("ذخیره تغییرات") }
            },
            dismissButton = { TextButton(onClick = { editingInvoice = null }) { Text("انصراف") } }
        )
    }

    deletingInvoice?.let { invoice ->
        AlertDialog(
            onDismissRequest = { deletingInvoice = null },
            title = { Text("حذف فاکتور") },
            text = { Text("فاکتور ${invoice.invoiceNumber} حذف شود؟ کالاهای این فاکتور، در صورت وجود در انبار، به موجودی برمی‌گردند.") },
            confirmButton = { TextButton(onClick = { onDelete(invoice.id); deletingInvoice = null }) { Text("بله، حذف شود", color = Color(0xFFB3261E)) } },
            dismissButton = { TextButton(onClick = { deletingInvoice = null }) { Text("انصراف") } }
        )
    }
}

@Composable
private fun ExpenseReportScreen(
    expenses: List<ExpenseEntity>,
    invoices: List<InvoiceEntity>,
    invoiceLines: List<InvoiceLineEntity>,
    totalSales: Long,
    grossProfit: Long,
    totalExpenses: Long,
    onAddExpense: (String, Long, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var selectedRange by remember { mutableStateOf("همه") }
    val now = System.currentTimeMillis()
    val calendar = java.util.Calendar.getInstance().apply {
        timeInMillis = now
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }
    val todayStart = calendar.timeInMillis
    val tomorrowStart = (calendar.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_MONTH, 1) }.timeInMillis
    val monthStart = (calendar.clone() as java.util.Calendar).apply { set(java.util.Calendar.DAY_OF_MONTH, 1) }.timeInMillis
    val nextMonthStart = (calendar.clone() as java.util.Calendar).apply {
        set(java.util.Calendar.DAY_OF_MONTH, 1)
        add(java.util.Calendar.MONTH, 1)
    }.timeInMillis
    val sevenDaysStart = (calendar.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_MONTH, -6) }.timeInMillis
    fun isInSelectedRange(timestamp: Long): Boolean = when (selectedRange) {
        "امروز" -> timestamp >= todayStart && timestamp < tomorrowStart
        "۷ روز" -> timestamp >= sevenDaysStart && timestamp < tomorrowStart
        "ماه جاری" -> timestamp >= monthStart && timestamp < nextMonthStart
        else -> true
    }
    val filteredInvoices = invoices.filter { isInSelectedRange(it.createdAt) }
    val selectedSales = filteredInvoices.sumOf { it.total }
    val selectedInvoiceIds = filteredInvoices.mapTo(hashSetOf()) { it.id }
    val selectedGrossProfit = invoiceLines.asSequence().filter { it.invoiceId in selectedInvoiceIds }
        .sumOf { Math.multiplyExact(it.unitPrice - it.unitCost, it.quantity.toLong()) }
    val filteredExpenses = expenses.filter { isInSelectedRange(it.createdAt) }
    val selectedExpenseTotal = filteredExpenses.sumOf { it.amount }
    val selectedNetProfit = selectedGrossProfit - selectedExpenseTotal
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item {
            Text("گزارش مالی", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("گزارش فروش بر اساس بازه زمانی", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("همه", "امروز", "۷ روز", "ماه جاری").forEach { range ->
                    FilterChip(selected = selectedRange == range, onClick = { selectedRange = range }, label = { Text(range, fontSize = 11.sp) })
                }
            }
            MetricCard("فروش در بازه انتخابی", "$selectedSales تومان", Modifier.fillMaxWidth())
            Text("تعداد فاکتور: ${filteredInvoices.size}", color = papMuted, fontSize = 12.sp)
            MetricCard("مجموع فروش تاکنون", "$totalSales تومان", Modifier.fillMaxWidth())
            MetricCard("سود ناخالص در بازه", "$selectedGrossProfit تومان", Modifier.fillMaxWidth())
            MetricCard("هزینه‌های بازه", "$selectedExpenseTotal تومان", Modifier.fillMaxWidth())
            MetricCard("سود پس از هزینه‌ها در بازه", "$selectedNetProfit تومان", Modifier.fillMaxWidth())
            Text("مجموع فروش کل: $totalSales تومان", color = papMuted, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            Text("ثبت هزینه جدید", fontWeight = FontWeight.Bold)
            FormField(title, { title = it }, "عنوان هزینه")
            FormField(amount, { amount = it }, "مبلغ به تومان", numeric = true)
            FormField(note, { note = it }, "توضیحات (اختیاری)")
            Button(
                onClick = {
                    onAddExpense(title.trim(), amount.toLong(), note.trim())
                    title = ""; amount = ""; note = ""
                },
                enabled = title.isNotBlank() && (amount.toLongOrNull() ?: 0) > 0,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = papGold, contentColor = Color.White)
            ) { Text("ثبت هزینه") }
            Spacer(Modifier.height(8.dp))
            Text("هزینه‌های ثبت‌شده", fontWeight = FontWeight.Bold)
        }
        items(filteredExpenses, key = { it.id }) { expense ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(expense.title, fontWeight = FontWeight.Bold)
                    Text("${expense.amount} تومان", color = papGold)
                    if (expense.note.isNotBlank()) Text(expense.note, color = papMuted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    numeric: Boolean = false,
    keyboard: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().padding(vertical = 3.dp),
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = if (numeric || keyboard) KeyboardOptions(keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text) else KeyboardOptions.Default
    )
}
