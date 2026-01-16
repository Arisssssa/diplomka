// CommentItem.kt в папке MenuList
package com.example.neshinapolinadiplom.MenuList

import java.sql.Timestamp

data class CommentItem(
    val id: Int,
    val newsId: Int,
    val userId: Int,
    val authorName: String,
    val content: String,
    val createdAt: Timestamp
)