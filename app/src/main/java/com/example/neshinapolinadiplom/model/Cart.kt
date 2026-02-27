package com.example.neshinapolinadiplom.model

import java.io.Serializable

data class CartItem(
    val productId: Int,
    val productName: String,
    val price: Double,
    var quantity: Int,
    val unit: String = "шт"
) : Serializable

data class DeliveryInfo(
    var customerName: String = "",
    var customerPhone: String = "",
    var customerEmail: String = "",
    var deliveryDate: String = "",
    var comment: String = ""
) : Serializable