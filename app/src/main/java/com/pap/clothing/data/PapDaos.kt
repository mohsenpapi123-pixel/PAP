package com.pap.clothing.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
 @Query("SELECT * FROM products ORDER BY name COLLATE NOCASE") fun observeAll(): Flow<List<ProductEntity>>
 @Query("SELECT * FROM products WHERE id = :id LIMIT 1") suspend fun findById(id: Long): ProductEntity?
 @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insert(product: ProductEntity): Long
 @Query("UPDATE products SET name=:name, model=:model, color=:color, size=:size, brand=:brand, barcode=:barcode, purchasePrice=:purchasePrice, salePrice=:salePrice, stock=:stock WHERE id=:id")
 suspend fun update(id: Long, name: String, model: String, color: String, size: String, brand: String, barcode: String?, purchasePrice: Long, salePrice: Long, stock: Int): Int
 @Query("UPDATE products SET stock = stock - :quantity WHERE id = :productId AND stock >= :quantity")
 suspend fun decreaseStock(productId: Long, quantity: Int): Int
 @Query("UPDATE products SET stock = stock + :quantity WHERE id = :productId")
 suspend fun increaseStock(productId: Long, quantity: Int): Int
 @Query("SELECT * FROM products ORDER BY id") suspend fun getAll(): List<ProductEntity>
 @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertAll(items: List<ProductEntity>)
 @Query("DELETE FROM products") suspend fun clearAll()
 @Query("DELETE FROM products WHERE id = :id") suspend fun deleteById(id: Long): Int
}
@Dao
interface CustomerDao {
 @Query("SELECT * FROM customers ORDER BY name COLLATE NOCASE") fun observeAll(): Flow<List<CustomerEntity>>
 @Query("SELECT * FROM customers WHERE id = :id LIMIT 1") suspend fun findById(id: Long): CustomerEntity?
 @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insert(customer: CustomerEntity): Long
 @Query("UPDATE customers SET name=:name, phone=:phone, address=:address, identity=:identity, note=:note WHERE id=:id")
 suspend fun update(id: Long, name: String, phone: String, address: String, identity: String, note: String): Int
 @Query("SELECT * FROM customers ORDER BY id") suspend fun getAll(): List<CustomerEntity>
 @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertAll(items: List<CustomerEntity>)
 @Query("DELETE FROM customers") suspend fun clearAll()
 @Query("DELETE FROM customers WHERE id = :id") suspend fun deleteById(id: Long): Int
}
@Dao
interface InvoiceDao {
 @Query("SELECT * FROM invoices ORDER BY createdAt DESC") fun observeAll(): Flow<List<InvoiceEntity>>
 @Query("SELECT * FROM invoice_lines WHERE invoiceId = :invoiceId ORDER BY id") fun observeLines(invoiceId: Long): Flow<List<InvoiceLineEntity>>
 @Query("SELECT * FROM invoice_lines WHERE invoiceId = :invoiceId ORDER BY id") suspend fun getLines(invoiceId: Long): List<InvoiceLineEntity>
 @Query("UPDATE invoices SET customerId = :customerId, total = :total WHERE id = :invoiceId") suspend fun updateInvoice(invoiceId: Long, customerId: Long?, total: Long): Int
 @Query("DELETE FROM invoice_lines WHERE invoiceId = :invoiceId") suspend fun deleteLines(invoiceId: Long)
 @Query("DELETE FROM invoices WHERE id = :invoiceId") suspend fun deleteInvoice(invoiceId: Long): Int
 @Query("SELECT COALESCE(SUM(total), 0) FROM invoices") fun observeTotalSales(): Flow<Long>
 @Query("SELECT COALESCE(SUM((unitPrice - unitCost) * quantity), 0) FROM invoice_lines") fun observeGrossProfit(): Flow<Long>
 @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertInvoice(invoice: InvoiceEntity): Long
 @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertLines(lines: List<InvoiceLineEntity>)
 @Query("SELECT * FROM invoices ORDER BY id") suspend fun getAllInvoices(): List<InvoiceEntity>
 @Query("SELECT * FROM invoice_lines ORDER BY id") suspend fun getAllLines(): List<InvoiceLineEntity>
 @Query("SELECT * FROM invoice_lines ORDER BY id") fun observeAllLines(): Flow<List<InvoiceLineEntity>>
 @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertInvoices(items: List<InvoiceEntity>)
 @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertAllLines(items: List<InvoiceLineEntity>)
 @Query("DELETE FROM invoice_lines") suspend fun clearLines()
 @Query("DELETE FROM invoices") suspend fun clearInvoices()
}
@Dao
interface ExpenseDao {
 @Query("SELECT * FROM expenses ORDER BY createdAt DESC") fun observeAll(): Flow<List<ExpenseEntity>>
 @Query("SELECT COALESCE(SUM(amount), 0) FROM expenses") fun observeTotalExpenses(): Flow<Long>
 @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insert(expense: ExpenseEntity): Long
 @Query("SELECT * FROM expenses ORDER BY id") suspend fun getAll(): List<ExpenseEntity>
 @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertAll(items: List<ExpenseEntity>)
 @Query("DELETE FROM expenses") suspend fun clearAll()
 @Query("DELETE FROM expenses WHERE id = :id") suspend fun deleteById(id: Long): Int
}
