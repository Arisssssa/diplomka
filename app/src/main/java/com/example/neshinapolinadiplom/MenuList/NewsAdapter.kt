package com.example.neshinapolinadiplom.MenuList

import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.databinding.ItemNewsBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

data class NewsItem(
    val id: Int,
    val userId: Int,
    val authorName: String,
    val authorEmail: String,
    val title: String,
    val content: String,
    val mediaUrl: String?,
    val mediaType: String,
    val createdAt: java.sql.Timestamp,
    val likesCount: Int,
    val commentsCount: Int,
    val isLiked: Boolean
)

class NewsAdapter(
    private var newsList: List<NewsItem>,
    private val onLikeClick: (Int, Boolean) -> Unit,
    private val onCommentClick: (Int) -> Unit,
    private val onVideoClick: (String, String) -> Unit,
    private val onImageClick: (String) -> Unit,
    private val onDeleteClick: ((Int) -> Unit)? = null,
    private val currentUserId: Int = -1
) : RecyclerView.Adapter<NewsAdapter.NewsViewHolder>() {

    fun updateList(list: List<NewsItem>) {
        newsList = list
        notifyDataSetChanged()
    }

    fun updateNewsItem(position: Int, newsItem: NewsItem) {
        if (position in 0 until newsList.size) {
            val updatedList = newsList.toMutableList()
            updatedList[position] = newsItem
            newsList = updatedList
            notifyItemChanged(position)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NewsViewHolder {
        val binding = ItemNewsBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return NewsViewHolder(binding, onLikeClick, onCommentClick, onVideoClick, onImageClick, onDeleteClick, currentUserId)
    }

    override fun onBindViewHolder(holder: NewsViewHolder, position: Int) {
        holder.bind(newsList[position], position)
    }

    override fun getItemCount(): Int = newsList.size

    class NewsViewHolder(
        private val binding: ItemNewsBinding,
        private val onLikeClick: (Int, Boolean) -> Unit,
        private val onCommentClick: (Int) -> Unit,
        private val onVideoClick: (String, String) -> Unit,
        private val onImageClick: (String) -> Unit,
        private val onDeleteClick: ((Int) -> Unit)? = null,
        private val currentUserId: Int
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(news: NewsItem, position: Int) {
            binding.textAuthor.text = news.authorName
            binding.textTime.text = formatDateTime(news.createdAt)
            binding.textTitle.text = news.title
            binding.textContent.text = news.content

            // Лайки и комментарии
            binding.textLikesCount.text = news.likesCount.toString()
            binding.textCommentsCount.text = news.commentsCount.toString()

            // === КНОПКА УДАЛЕНИЯ - показываем только если это новость текущего пользователя ===
            if (onDeleteClick != null && news.userId == currentUserId && currentUserId != -1) {
                binding.buttonDelete.visibility = android.view.View.VISIBLE
                binding.buttonDelete.setOnClickListener {
                    onDeleteClick?.let { it1 -> it1(news.id) }
                }
            } else {
                binding.buttonDelete.visibility = android.view.View.GONE
            }

            // Кнопка лайка
            if (news.isLiked) {
                binding.buttonLike.setIconResource(R.drawable.ic_like_filled)
                binding.buttonLike.iconTint = ContextCompat.getColorStateList(binding.root.context, R.color.red)
            } else {
                binding.buttonLike.setIconResource(R.drawable.ic_like_outline)
                binding.buttonLike.iconTint = ContextCompat.getColorStateList(binding.root.context, R.color.gray)
            }

            binding.buttonLike.setOnClickListener {
                onLikeClick(news.id, news.isLiked)
            }

            // Кнопка комментариев
            binding.buttonComment.setOnClickListener {
                onCommentClick(news.id)
            }

            // ОТОБРАЖЕНИЕ МЕДИА
            if (!news.mediaUrl.isNullOrEmpty()) {
                binding.cardMedia.visibility = android.view.View.VISIBLE

                val isVideo = news.mediaType == "video" ||
                        news.mediaUrl?.contains(".mp4") == true ||
                        news.mediaUrl?.contains(".avi") == true ||
                        news.mediaUrl?.contains(".mov") == true

                if (isVideo) {
                    // Видео
                    binding.imagePlayIcon.visibility = android.view.View.VISIBLE
                    binding.btnPlayVideo.visibility = android.view.View.VISIBLE

                    createVideoThumbnail(news.mediaUrl)

                    binding.cardMedia.setOnClickListener {
                        onVideoClick(news.mediaUrl!!, news.title)
                    }
                    binding.btnPlayVideo.setOnClickListener {
                        onVideoClick(news.mediaUrl!!, news.title)
                    }
                } else {
                    // Изображение
                    binding.imagePlayIcon.visibility = android.view.View.GONE
                    binding.btnPlayVideo.visibility = android.view.View.GONE

                    val imageUri = if (news.mediaUrl?.startsWith("/") == true) {
                        Uri.fromFile(File(news.mediaUrl))
                    } else if (news.mediaUrl?.startsWith("content://") == true) {
                        Uri.parse(news.mediaUrl)
                    } else {
                        Uri.parse(news.mediaUrl)
                    }

                    Glide.with(binding.root.context)
                        .load(imageUri)
                        .placeholder(R.drawable.placeholder_image)
                        .error(R.drawable.placeholder_image)
                        .into(binding.imageNews)

                    binding.cardMedia.setOnClickListener {
                        onImageClick(news.mediaUrl!!)
                    }
                }
            } else {
                binding.cardMedia.visibility = android.view.View.GONE
            }

            // Кнопка поделиться
            binding.buttonShare.setOnClickListener {
                val shareIntent = Intent(Intent.ACTION_SEND)
                shareIntent.type = "text/plain"
                shareIntent.putExtra(Intent.EXTRA_TEXT, "${news.title}\n\n${news.content}")
                binding.root.context.startActivity(
                    Intent.createChooser(shareIntent, "Поделиться новостью")
                )
            }
        }

        private fun createVideoThumbnail(videoUrl: String?) {
            if (videoUrl.isNullOrEmpty()) return

            GlobalScope.launch(Dispatchers.IO) {
                try {
                    val retriever = android.media.MediaMetadataRetriever()
                    if (videoUrl.startsWith("/")) {
                        retriever.setDataSource(videoUrl)
                    } else {
                        retriever.setDataSource(binding.root.context, Uri.parse(videoUrl))
                    }
                    val bitmap = retriever.getFrameAtTime(0, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    retriever.release()

                    withContext(Dispatchers.Main) {
                        if (bitmap != null) {
                            Glide.with(binding.root.context)
                                .load(bitmap)
                                .placeholder(R.drawable.placeholder_image)
                                .centerCrop()
                                .into(binding.imageNews)
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        private fun formatDateTime(timestamp: java.sql.Timestamp): String {
            val date = Date(timestamp.time)
            val now = Date()
            val diff = now.time - date.time
            return when {
                diff < 60000 -> "только что"
                diff < 3600000 -> "${(diff / 60000).toInt()} мин назад"
                diff < 86400000 -> "${(diff / 3600000).toInt()} ч назад"
                else -> {
                    SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(date)
                }
            }
        }
    }
}