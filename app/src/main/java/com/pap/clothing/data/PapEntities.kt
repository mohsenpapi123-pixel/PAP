package com.pap.clothing.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "products", indices = [Index(value = ["barcode"], unique = true)])
data class ProductEntity(
 @PrimaryKey(autoGenerate = true) val id: Long = 0,
 val name: String, val model: String = "", val color: String = "", val size: String = "",
 val brand: String = "", val barcode: String? = null,
 val purchasePrice: Long, val salePrice: Long, val stock: Int
)
@Entity(tableName = "customers", indices = [Index(value = ["phone"])])
data class CustomerEntity(
 @PrimaryKey(autoGenerate = true) val id: Long = 0,
 val name: String, val phone: String, val address: String = "",
 val identity: String = "", val note: String = ""
)
@Entity(tableName = "invoices", indices = [Index(value = ["invoiceNumber"], unique = true), Index(value = ["customerId"]), Index(value = ["createdAt"])])
data class InvoiceEntity(
 @PrimaryKey(autoGenerate = true) val id: Long = 0,
 val invoiceNumber: String, val customerId: Long? = null, val createdAt: Long, val total: Long
)
@Entity(tableName = "invoice_lines", indices = [Index(value = ["invoiceId"]), Index(value = ["productId"])])
data class InvoiceLineEntity(
 @PrimaryKey(autoGenerate = true) val id: Long = 0,
 val invoiceId: Long, val productId: Long, val productName: String,
 val quantity: Int, val unitPrice: Long, val unitCost: Long
)
@Entity(tableName = "expenses", indices = [Index(value = ["createdAt"])])
data class ExpenseEntity(
 @PrimaryKey(autoGenerate = true) val id: Long = 0,
 val title: String, val amount: Long, val createdAt: Long, val note: String = ""
)
