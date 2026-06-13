package com.example.neshinapolinadiplom.MenuList

import java.io.Serializable
import java.sql.Timestamp

data class NewsItem(
    val id: Int,
    val userId: Int,
    val authorName: String,
    val authorEmail: String,
    val title: String,
    val content: String,
    val mediaUrl: String?,
    val mediaType: String,
    val createdAt: Timestamp,
    val likesCount: Int,
    val commentsCount: Int,
    val isLiked: Boolean
) : Serializable