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
 @Query("DELETE FROM products WHERE id = :id") suspend fun deleteById(id: Long): Int
}
@Dao
interface CustomerDao {
 @Query("SELECT * FROM customers ORDER BY name COLLATE NOCASE") fun observeAll(): Flow<List<CustomerEntity>>
 @Query("SELECT * FROM customers WHERE id = :id LIMIT 1") suspend fun findById(id: Long): CustomerEntity?
 @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insert(customer: CustomerEntity): Long
 @Query("UPDATE customers SET name=:name, phone=:phone, address=:address, identity=:identity, note=:note WHERE id=:id")
 suspend fun update(id: Long, name: String, phone: String, address: String, identity: String, note: String): Int
 @Query("DELETE FROM customers WHERE id = :id") suspend fun deleteById(id: Long): Int
}
@Dao
interface InvoiceDao {
 @Query("SELECT * FROM invoices ORDER BY createdAt DESC") fun observeAll(): Flow<List<InvoiceEntity>>
 @Query("SELECT * FROM invoice_lines WHERE invoiceId = :invoiceId ORDER BY id") fun observeLines(invoiceId: Long): Flow<List<InvoiceLineEntity>>
 @Query("SELECT COALESCE(SUM(total), 0) FROM invoices") fun observeTotalSales(): Flow<Long>
 @Query("SELECT COALESCE(SUM((unitPrice - unitCost) * quantity), 0) FROM invoice_lines") fun observeGrossProfit(): Flow<Long>
 @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertInvoice(invoice: InvoiceEntity): Long
 @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertLines(lines: List<InvoiceLineEntity>)
}
@Dao
interface ExpenseDao {
 @Query("SELECT * FROM expenses ORDER BY createdAt DESC") fun observeAll(): Flow<List<ExpenseEntity>>
 @Query("SELECT COALESCE(SUM(amount), 0) FROM expenses") fun observeTotalExpenses(): Flow<Long>
 @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insert(expense: ExpenseEntity): Long
 @Query("DELETE FROM expenses WHERE id = :id") suspend fun deleteById(id: Long): Int
}
