package com.pap.clothing.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction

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
