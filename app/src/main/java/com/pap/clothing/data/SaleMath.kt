package com.pap.clothing.data

/**
 * Calculates invoice totals with checked arithmetic so extreme values
 * cannot silently wrap around and produce an incorrect amount.
 */
internal fun calculateSaleTotal(items: List<Pair<Long, Int>>): Long {
    require(items.isNotEmpty()) { "فاکتور باید حداقل یک کالا داشته باشد." }
    return items.fold(0L) { total, (unitPrice, quantity) ->
        require(unitPrice >= 0) { "قیمت کالا نمی‌تواند منفی باشد." }
        require(quantity > 0) { "تعداد کالا باید بیشتر از صفر باشد." }
        Math.addExact(total, Math.multiplyExact(unitPrice, quantity.toLong()))
    }
}
