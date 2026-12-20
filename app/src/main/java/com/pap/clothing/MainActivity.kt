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
    val filteredProducts = products.filter { product ->
        listOf(product.name, product.model, product.color, product.size, product.brand, product.barcode.orEmpty()).any { it.contains(searchQuery.trim(), ignoreCase = true) }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("انبار پوشاک", fontSize = 22.sp, fontWeight = FontWeight.Bold)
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
                    colors = ButtonDefaults.buttonColors(containerColor = papBlack)
                ) { Text(if (editingId > 0) "ذخیره تغییرات کالا" else "ذخیره کالا", color = papGold) }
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
                            TextButton(onClick = { onDelete(p.id) }) { Text("حذف کالا", color = Color(0xFFB3261E)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerScreen(customers: List<CustomerEntity>, onSave: (CustomerEntity) -> Unit, onDelete: (Long) -> Unit) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var identity by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf(0L) }
    val filteredCustomers = customers.filter { customer ->
        listOf(customer.name, customer.phone, customer.address, customer.identity).any { it.contains(searchQuery.trim(), ignoreCase = true) }
    }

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
                    colors = ButtonDefaults.buttonColors(containerColor = papBlack)
                ) { Text(if (editingId > 0) "ذخیره تغییرات مشتری" else "ذخیره مشتری", color = papGold) }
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
                        Row {
                            TextButton(onClick = { editingId = c.id; name = c.name; phone = c.phone; address = c.address; identity = c.identity; note = c.note }) { Text("ویرایش") }
                            TextButton(onClick = { onDelete(c.id) }) { Text("حذف مشتری", color = Color(0xFFB3261E)) }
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
private fun InvoiceHistoryScreen(invoices: List<InvoiceEntity>, customers: List<CustomerEntity>, invoiceLines: (Long) -> kotlinx.coroutines.flow.Flow<List<InvoiceLineEntity>>) {
    val context = LocalContext.current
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
                    TextButton(
                        onClick = {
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
                                .onFailure { /* Keep the invoice in history if sharing is unavailable. */ }
                        }
                    ) { Text("اشتراک‌گذاری فاکتور") }
                }
            }
        }
    }
}

@Composable
private fun ExpenseReportScreen(
    expenses: List<ExpenseEntity>,
    totalSales: Long,
    grossProfit: Long,
    totalExpenses: Long,
    onAddExpense: (String, Long, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item {
            Text("گزارش مالی", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            MetricCard("مجموع فروش", "$totalSales تومان", Modifier.fillMaxWidth())
            MetricCard("سود ناخالص", "$grossProfit تومان", Modifier.fillMaxWidth())
            MetricCard("هزینه‌ها", "$totalExpenses تومان", Modifier.fillMaxWidth())
            MetricCard("سود پس از هزینه‌ها", "${grossProfit - totalExpenses} تومان", Modifier.fillMaxWidth())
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
                colors = ButtonDefaults.buttonColors(containerColor = papBlack)
            ) { Text("ثبت هزینه", color = papGold) }
            Spacer(Modifier.height(8.dp))
            Text("هزینه‌های ثبت‌شده", fontWeight = FontWeight.Bold)
        }
        items(expenses, key = { it.id }) { expense ->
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
