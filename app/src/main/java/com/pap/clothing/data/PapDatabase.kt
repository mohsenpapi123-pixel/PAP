package com.pap.clothing.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject

@Database(
 entities = [ProductEntity::class, CustomerEntity::class, InvoiceEntity::class, InvoiceLineEntity::class, ExpenseEntity::class],
 version = 1,
 exportSchema = true
)
abstract class PapDatabase : RoomDatabase() {
 abstract fun productDao(): ProductDao
 abstract fun customerDao(): CustomerDao
 abstract fun invoiceDao(): InvoiceDao
 abstract fun expenseDao(): ExpenseDao

 companion object {
  @Volatile private var INSTANCE: PapDatabase? = null
  fun getInstance(context: Context): PapDatabase = INSTANCE ?: synchronized(this) {
   INSTANCE ?: Room.databaseBuilder(context.applicationContext, PapDatabase::class.java, "pap_store.db")
    .build().also { INSTANCE = it }
  }
 }
}

data class SaleLineRequest(val productId: Long, val quantity: Int)

class PapRepository(private val database: PapDatabase) {
 val products = database.productDao().observeAll()
 val customers = database.customerDao().observeAll()
 val invoices = database.invoiceDao().observeAll()
 val invoiceLines = database.invoiceDao().observeAllLines()
 val expenses = database.expenseDao().observeAll()
 val totalSales = database.invoiceDao().observeTotalSales()
 val grossProfit = database.invoiceDao().observeGrossProfit()
 val totalExpenses = database.expenseDao().observeTotalExpenses()
 fun invoiceLines(invoiceId: Long) = database.invoiceDao().observeLines(invoiceId)

 suspend fun recordSale(invoiceNumber: String, customerId: Long?, lines: List<SaleLineRequest>, createdAt: Long = System.currentTimeMillis()): Long {
  require(invoiceNumber.isNotBlank()) { "شماره فاکتور الزامی است." }
  require(lines.isNotEmpty()) { "فاکتور باید حداقل یک کالا داشته باشد." }
  require(lines.all { it.quantity > 0 }) { "تعداد کالا باید بیشتر از صفر باشد." }
  require(lines.map { it.productId }.distinct().size == lines.size) { "هر کالا باید فقط یک ردیف در فاکتور داشته باشد." }

  return database.withTransaction {
   val productDao = database.productDao()
   val customerDao = database.customerDao()
   val invoiceDao = database.invoiceDao()
   if (customerId != null && customerDao.findById(customerId) == null) error("مشتری انتخاب‌شده پیدا نشد.")

   val snapshots = lines.map { request ->
    val product = productDao.findById(request.productId) ?: error("یکی از کالاهای فاکتور پیدا نشد.")
    check(product.stock >= request.quantity) { "موجودی ${product.name} کافی نیست." }
    product to request.quantity
   }
   val total = snapshots.sumOf { (product, quantity) -> Math.multiplyExact(product.salePrice, quantity.toLong()) }
   val invoiceId = invoiceDao.insertInvoice(InvoiceEntity(invoiceNumber=invoiceNumber, customerId=customerId, createdAt=createdAt, total=total))
   val invoiceLines = snapshots.map { (product, quantity) ->
    check(productDao.decreaseStock(product.id, quantity) == 1) { "موجودی ${product.name} هنگام ثبت فاکتور تغییر کرده است." }
    InvoiceLineEntity(invoiceId=invoiceId, productId=product.id, productName=product.name, quantity=quantity, unitPrice=product.salePrice, unitCost=product.purchasePrice)
   }
   invoiceDao.insertLines(invoiceLines)
   invoiceId
  }
 }


 suspend fun updateSale(invoiceId: Long, customerId: Long?, lines: List<SaleLineRequest>) {
  require(lines.isNotEmpty()) { "فاکتور باید حداقل یک کالا داشته باشد." }
  require(lines.all { it.quantity > 0 }) { "تعداد کالا باید بیشتر از صفر باشد." }
  require(lines.map { it.productId }.distinct().size == lines.size) { "هر کالا باید فقط یک ردیف در فاکتور داشته باشد." }
  database.withTransaction {
   val productDao = database.productDao()
   val invoiceDao = database.invoiceDao()
   check(invoiceDao.getAllInvoices().any { it.id == invoiceId }) { "فاکتور پیدا نشد." }
   if (customerId != null) check(database.customerDao().findById(customerId) != null) { "مشتری انتخاب‌شده پیدا نشد." }
   val oldLines = invoiceDao.getLines(invoiceId)
   oldLines.forEach { old -> productDao.increaseStock(old.productId, old.quantity) }
   val snapshots = lines.map { request ->
    val product = productDao.findById(request.productId) ?: error("یکی از کالاهای فاکتور پیدا نشد؛ ابتدا کالا را به انبار برگردان.")
    check(product.stock >= request.quantity) { "موجودی ${product.name} کافی نیست." }
    product to request.quantity
   }
   val total = snapshots.sumOf { (product, quantity) -> Math.multiplyExact(product.salePrice, quantity.toLong()) }
   snapshots.forEach { (product, quantity) ->
    check(productDao.decreaseStock(product.id, quantity) == 1) { "موجودی ${product.name} هنگام ویرایش تغییر کرده است." }
   }
   invoiceDao.deleteLines(invoiceId)
   invoiceDao.insertLines(snapshots.map { (product, quantity) ->
    InvoiceLineEntity(invoiceId=invoiceId, productId=product.id, productName=product.name, quantity=quantity, unitPrice=product.salePrice, unitCost=product.purchasePrice)
   })
   check(invoiceDao.updateInvoice(invoiceId, customerId, total) == 1) { "به‌روزرسانی فاکتور انجام نشد." }
  }
 }

 suspend fun deleteSale(invoiceId: Long) {
  database.withTransaction {
   val invoiceDao = database.invoiceDao()
   check(invoiceDao.getAllInvoices().any { it.id == invoiceId }) { "فاکتور پیدا نشد." }
   invoiceDao.getLines(invoiceId).forEach { line ->
    database.productDao().increaseStock(line.productId, line.quantity)
   }
   invoiceDao.deleteLines(invoiceId)
   check(invoiceDao.deleteInvoice(invoiceId) == 1) { "حذف فاکتور انجام نشد." }
  }
 }

 suspend fun createBackupJson(): String = database.withTransaction {
  val root = JSONObject().put("format", "PAP_BACKUP").put("version", 1)
  root.put("products", JSONArray().also { a -> database.productDao().getAll().forEach { p ->
   a.put(JSONObject().put("id",p.id).put("name",p.name).put("model",p.model).put("color",p.color).put("size",p.size).put("brand",p.brand).put("barcode",p.barcode).put("purchasePrice",p.purchasePrice).put("salePrice",p.salePrice).put("stock",p.stock))
  }})
  root.put("customers", JSONArray().also { a -> database.customerDao().getAll().forEach { c ->
   a.put(JSONObject().put("id",c.id).put("name",c.name).put("phone",c.phone).put("address",c.address).put("identity",c.identity).put("note",c.note))
  }})
  root.put("invoices", JSONArray().also { a -> database.invoiceDao().getAllInvoices().forEach { i ->
   a.put(JSONObject().put("id",i.id).put("invoiceNumber",i.invoiceNumber).put("customerId",i.customerId).put("createdAt",i.createdAt).put("total",i.total))
  }})
  root.put("invoiceLines", JSONArray().also { a -> database.invoiceDao().getAllLines().forEach { l ->
   a.put(JSONObject().put("id",l.id).put("invoiceId",l.invoiceId).put("productId",l.productId).put("productName",l.productName).put("quantity",l.quantity).put("unitPrice",l.unitPrice).put("unitCost",l.unitCost))
  }})
  root.put("expenses", JSONArray().also { a -> database.expenseDao().getAll().forEach { e ->
   a.put(JSONObject().put("id",e.id).put("title",e.title).put("amount",e.amount).put("createdAt",e.createdAt).put("note",e.note))
  }})
  root.toString(2)
 }

 suspend fun restoreBackupJson(json: String) {
  val root = JSONObject(json)
  require(root.getString("format") == "PAP_BACKUP" && root.getInt("version") == 1) { "فایل پشتیبان معتبر یا سازگار نیست." }
  fun array(key: String) = root.getJSONArray(key)
  val products = (0 until array("products").length()).map { n -> array("products").getJSONObject(n).let { o ->
   ProductEntity(id=o.getLong("id"),name=o.getString("name"),model=o.optString("model"),color=o.optString("color"),size=o.optString("size"),brand=o.optString("brand"),barcode=if(o.isNull("barcode")) null else o.getString("barcode"),purchasePrice=o.getLong("purchasePrice"),salePrice=o.getLong("salePrice"),stock=o.getInt("stock"))
  }}
  val customers = (0 until array("customers").length()).map { n -> array("customers").getJSONObject(n).let { o ->
   CustomerEntity(id=o.getLong("id"),name=o.getString("name"),phone=o.getString("phone"),address=o.optString("address"),identity=o.optString("identity"),note=o.optString("note"))
  }}
  val invoices = (0 until array("invoices").length()).map { n -> array("invoices").getJSONObject(n).let { o ->
   InvoiceEntity(id=o.getLong("id"),invoiceNumber=o.getString("invoiceNumber"),customerId=if(o.isNull("customerId")) null else o.getLong("customerId"),createdAt=o.getLong("createdAt"),total=o.getLong("total"))
  }}
  val lines = (0 until array("invoiceLines").length()).map { n -> array("invoiceLines").getJSONObject(n).let { o ->
   InvoiceLineEntity(id=o.getLong("id"),invoiceId=o.getLong("invoiceId"),productId=o.getLong("productId"),productName=o.getString("productName"),quantity=o.getInt("quantity"),unitPrice=o.getLong("unitPrice"),unitCost=o.getLong("unitCost"))
  }}
  val expenses = (0 until array("expenses").length()).map { n -> array("expenses").getJSONObject(n).let { o ->
   ExpenseEntity(id=o.getLong("id"),title=o.getString("title"),amount=o.getLong("amount"),createdAt=o.getLong("createdAt"),note=o.optString("note"))
  }}
  require(products.all { it.id > 0 && it.name.isNotBlank() && it.stock >= 0 && it.purchasePrice >= 0 && it.salePrice >= 0 }) { "اطلاعات کالاها در فایل پشتیبان معتبر نیست." }
  require(customers.all { it.id > 0 && it.name.isNotBlank() && it.phone.isNotBlank() }) { "اطلاعات مشتریان در فایل پشتیبان معتبر نیست." }
  require(invoices.all { it.id > 0 && it.invoiceNumber.isNotBlank() && it.total >= 0 }) { "اطلاعات فاکتورها معتبر نیست." }
  require(lines.all { it.id > 0 && it.quantity > 0 && it.unitPrice >= 0 && it.unitCost >= 0 && invoices.any { invoice -> invoice.id == it.invoiceId } }) { "ردیف‌های فاکتور معتبر نیستند." }
  require(expenses.all { it.id > 0 && it.title.isNotBlank() && it.amount > 0 }) { "اطلاعات هزینه‌ها معتبر نیست." }
  require(products.map { it.id }.distinct().size == products.size) { "شناسه کالاها تکراری است." }
  require(customers.map { it.id }.distinct().size == customers.size) { "شناسه مشتریان تکراری است." }
  require(invoices.map { it.id }.distinct().size == invoices.size) { "شناسه فاکتورها تکراری است." }
  require(lines.map { it.id }.distinct().size == lines.size) { "شناسه ردیف‌های فاکتور تکراری است." }
  require(expenses.map { it.id }.distinct().size == expenses.size) { "شناسه هزینه‌ها تکراری است." }
  require(invoices.map { it.invoiceNumber }.distinct().size == invoices.size) { "شماره فاکتورها تکراری است." }
  val barcodes = products.mapNotNull { it.barcode?.takeIf(String::isNotBlank) }
  require(barcodes.distinct().size == barcodes.size) { "بارکد کالاها تکراری است." }
  database.withTransaction {
   database.invoiceDao().clearLines()
   database.invoiceDao().clearInvoices()
   database.expenseDao().clearAll()
   database.customerDao().clearAll()
   database.productDao().clearAll()
   if (products.isNotEmpty()) database.productDao().insertAll(products)
   if (customers.isNotEmpty()) database.customerDao().insertAll(customers)
   if (invoices.isNotEmpty()) database.invoiceDao().insertInvoices(invoices)
   if (lines.isNotEmpty()) database.invoiceDao().insertAllLines(lines)
   if (expenses.isNotEmpty()) database.expenseDao().insertAll(expenses)
  }
 }


 suspend fun updateProduct(product: ProductEntity) {
  require(product.id > 0 && product.name.isNotBlank()) { "اطلاعات کالا معتبر نیست." }
  require(product.purchasePrice >= 0 && product.salePrice >= 0 && product.stock >= 0) { "قیمت و موجودی نمی‌توانند منفی باشند." }
  check(database.productDao().update(product.id, product.name, product.model, product.color, product.size, product.brand, product.barcode, product.purchasePrice, product.salePrice, product.stock) == 1) { "کالا پیدا نشد." }
 }
 suspend fun updateCustomer(customer: CustomerEntity) {
  require(customer.id > 0 && customer.name.isNotBlank() && customer.phone.isNotBlank()) { "نام و موبایل مشتری الزامی است." }
  check(database.customerDao().update(customer.id, customer.name, customer.phone, customer.address, customer.identity, customer.note) == 1) { "مشتری پیدا نشد." }
 }

 suspend fun deleteProduct(id: Long) { database.productDao().deleteById(id) }
 suspend fun deleteCustomer(id: Long) { database.customerDao().deleteById(id) }
 suspend fun deleteExpense(id: Long) { database.expenseDao().deleteById(id) }

 suspend fun addProduct(product: ProductEntity): Long {
  require(product.name.isNotBlank()) { "نام کالا الزامی است." }
  require(product.purchasePrice >= 0 && product.salePrice >= 0) { "قیمت نمی‌تواند منفی باشد." }
  require(product.stock >= 0) { "موجودی نمی‌تواند منفی باشد." }
  return database.productDao().insert(product)
 }
 suspend fun addCustomer(customer: CustomerEntity): Long {
  require(customer.name.isNotBlank()) { "نام مشتری الزامی است." }
  require(customer.phone.isNotBlank()) { "شماره موبایل الزامی است." }
  return database.customerDao().insert(customer)
 }
 suspend fun addExpense(expense: ExpenseEntity): Long {
  require(expense.title.isNotBlank()) { "عنوان هزینه الزامی است." }
  require(expense.amount > 0) { "مبلغ هزینه باید بیشتر از صفر باشد." }
  return database.expenseDao().insert(expense)
 }
}
