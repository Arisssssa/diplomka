package com.example.neshinapolinadiplom.model

import java.io.Serializable

data class Order(
    val id: Int,
    val orderNumber: String,
    val customerName: String?,
    val customerPhone: String?,
    val customerEmail: String?,
    val status: String,
    val createdBy: Int,
    val createdByName: String,
    val assignedTo: Int?,
    val assignedToName: String?,
    val totalAmount: Double,
    val createdAt: String,
    val updatedAt: String?,
    val items: List<OrderItem> = listOf()
) : Serializable

data class OrderItem(
    val id: Int,
    val orderId: Int,
    val productId: Int,
    val productName: String,
    val quantity: Int,
    val pricePerUnit: Double,
    val totalPrice: Double
) : Serializable