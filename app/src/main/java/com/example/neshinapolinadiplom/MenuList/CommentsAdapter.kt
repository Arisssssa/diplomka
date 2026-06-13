package com.example.neshinapolinadiplom.MenuList

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.databinding.ItemCommentBinding
import java.text.SimpleDateFormat
import java.util.*
import java.sql.Timestamp

class CommentsAdapter : RecyclerView.Adapter<CommentsAdapter.CommentViewHolder>() {

    private val comments = mutableListOf<CommentItem>()
    private val samaraTimeZone = TimeZone.getTimeZone("Europe/Samara")
    private val fullDateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault()).apply {
        timeZone = samaraTimeZone
    }
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).apply {
        timeZone = samaraTimeZone
    }
    private val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply {
        timeZone = samaraTimeZone
    }

    fun updateComments(newComments: List<CommentItem>) {
        comments.clear()
        comments.addAll(newComments)
        notifyDataSetChanged()
    }

    fun addComment(comment: CommentItem) {
        comments.add(comment)
        notifyItemInserted(comments.size - 1)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CommentViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_comment, parent, false)
        return CommentViewHolder(view)
    }

    override fun onBindViewHolder(holder: CommentViewHolder, position: Int) {
        holder.bind(comments[position])
    }

    override fun getItemCount() = comments.size

    inner class CommentViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val binding = ItemCommentBinding.bind(itemView)

        fun bind(comment: CommentItem) {
            binding.textAuthor.text = comment.authorName
            binding.textContent.text = comment.content
            binding.textTime.text = formatTime(comment.createdAt)
        }

        private fun formatTime(timestamp: Timestamp): String {
            val calendar = Calendar.getInstance(samaraTimeZone)
            calendar.timeInMillis = timestamp.time

            val now = Calendar.getInstance(samaraTimeZone)
            val today = now.get(Calendar.DAY_OF_YEAR)
            val currentYear = now.get(Calendar.YEAR)

            val commentDay = calendar.get(Calendar.DAY_OF_YEAR)
            val commentYear = calendar.get(Calendar.YEAR)

            return when {
                commentYear == currentYear && commentDay == today -> {
                    // Сегодня - показываем только время
                    "сегодня в ${timeFormat.format(timestamp)}"
                }
                commentYear == currentYear && commentDay == today - 1 -> {
                    // Вчера
                    "вчера в ${timeFormat.format(timestamp)}"
                }
                commentYear == currentYear -> {
                    // В этом году, но не сегодня/вчера
                    "${dateFormat.format(timestamp)} в ${timeFormat.format(timestamp)}"
                }
                else -> {
                    // Другие годы
                    fullDateFormat.format(timestamp)
                }
            }
        }
    }
}