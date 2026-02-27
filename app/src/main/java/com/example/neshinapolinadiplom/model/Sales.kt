package com.example.neshinapolinadiplom.model


import java.math.BigDecimal
import java.util.Date

data class Sales(
    val id: Int,
    val orderId: Int?,
    val soldBy: Int,
    val soldByName: String,
    val saleDate: Date,
    val totalAmount: BigDecimal,
    val paymentMethod: String?,
    val orderNumber: String? = null,
    val customerName: String? = null,
    val itemsCount: Int = 0
)