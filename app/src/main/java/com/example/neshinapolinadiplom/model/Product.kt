package com.example.neshinapolinadiplom.model

import java.io.Serializable

data class Product(
    val id: Int,
    val name: String,
    val article: String?,
    val description: String?,
    val unit: String?,
    val costPrice: Double?,
    val salePrice: Double,
    val stockQuantity: Int,
    val imageUrl: String?,
    val categoryId: Int?,
    val categoryName: String?, // Будем заполнять JOIN запросом
    val createdAt: String?
) : Serializable