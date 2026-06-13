package com.example.neshinapolinadiplom.MenuList

import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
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
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class NewsAdapter(
    private var newsList: List<NewsItem>,
    private val onLikeClick: (Int, Boolean) -> Unit,
    private val onCommentClick: (Int) -> Unit,
    private val onVideoClick: (String, String) -> Unit,
    private val onImageClick: (String) -> Unit,
    private val onDeleteClick: ((Int) -> Unit)? = null,
    private val onItemClick: ((NewsItem) -> Unit)? = null,
    private val currentUserId: Int = -1
) : RecyclerView.Adapter<NewsAdapter.NewsViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NewsViewHolder {
        val binding = ItemNewsBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return NewsViewHolder(binding)
    }

    override fun onBindViewHolder(holder: NewsViewHolder, position: Int) {
        holder.bind(newsList[position])
    }

    override fun getItemCount(): Int = newsList.size

    fun updateList(list: List<NewsItem>) {
        newsList = list
        notifyDataSetChanged()
    }

    fun updateNewsItem(position: Int, newsItem: NewsItem) {
        if (position in 0 until newsList.size) {
            (newsList as MutableList)[position] = newsItem
            notifyItemChanged(position)
        }
    }

    inner class NewsViewHolder(
        private val binding: ItemNewsBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(news: NewsItem) {
            // Автор и время
            binding.textAuthor.text = news.authorName
            binding.textTime.text = formatDateTime(news.createdAt)

            // Заголовок и текст
            binding.textTitle.text = news.title
            binding.textContent.text = news.content

            // Лайки
            binding.textLikesCount.text = news.likesCount.toString()
            binding.textCommentsCount.text = news.commentsCount.toString()

            // Настройка иконки лайка
            if (news.isLiked) {
                binding.buttonLike.setIconResource(R.drawable.ic_like_filled)
                binding.buttonLike.iconTint = ContextCompat.getColorStateList(binding.root.context, R.color.red)
            } else {
                binding.buttonLike.setIconResource(R.drawable.ic_like_outline)
                binding.buttonLike.iconTint = ContextCompat.getColorStateList(binding.root.context, R.color.gray)
            }

            // Обработчик лайка
            binding.buttonLike.setOnClickListener {
                onLikeClick(news.id, news.isLiked)
            }

            // Обработчик комментариев
            binding.buttonComment.setOnClickListener {
                onCommentClick(news.id)
            }

            // Обработчик удаления (только для своих новостей)
            if (onDeleteClick != null && news.userId == currentUserId && currentUserId != -1) {
                binding.buttonDelete.visibility = View.VISIBLE
                binding.buttonDelete.setOnClickListener {
                    onDeleteClick?.let { it1 -> it1(news.id) }
                }
            } else {
                binding.buttonDelete.visibility = View.GONE
            }

            // Отображение медиа
            if (!news.mediaUrl.isNullOrEmpty()) {
                binding.cardMedia.visibility = View.VISIBLE

                val isVideo = news.mediaType == "video" ||
                        news.mediaUrl.contains(".mp4") ||
                        news.mediaUrl.contains(".avi") ||
                        news.mediaUrl.contains(".mov") ||
                        news.mediaUrl.contains(".3gp") ||
                        news.mediaUrl.contains(".webm")

                if (isVideo) {
                    showVideoContent(news)
                } else {
                    showImageContent(news)
                }
            } else {
                binding.cardMedia.visibility = View.GONE
            }

            // Обработчик поделиться
            binding.buttonShare.setOnClickListener {
                val shareText = buildString {
                    append(news.title)
                    if (news.content.isNotEmpty()) {
                        append("\n\n${news.content}")
                    }
                    if (!news.mediaUrl.isNullOrEmpty()) {
                        append("\n\n${news.mediaUrl}")
                    }
                }

                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                binding.root.context.startActivity(
                    Intent.createChooser(shareIntent, "Поделиться новостью")
                )
            }

            // Клик по всей карточке - открываем детальную страницу
            binding.root.setOnClickListener {
                onItemClick?.invoke(news)
            }
        }

        private fun showVideoContent(news: NewsItem) {
            binding.imageNews.visibility = View.VISIBLE
            binding.imagePlayIcon.visibility = View.VISIBLE

            try {
                binding.btnPlayVideo.visibility = View.GONE
            } catch (e: Exception) {
                // Игнорируем, если кнопки нет
            }

            // Создаем превью из первого кадра видео
            news.mediaUrl?.let { createVideoThumbnail(it) }

            // Фиксированная высота для видео превью
            val layoutParams = binding.cardMedia.layoutParams
            layoutParams.height = dpToPx(280)
            binding.cardMedia.layoutParams = layoutParams

            // Обработчики кликов для видео
            binding.cardMedia.setOnClickListener {
                news.mediaUrl?.let { it1 -> onVideoClick(it1, news.title) }
            }

            binding.imagePlayIcon.setOnClickListener {
                news.mediaUrl?.let { it1 -> onVideoClick(it1, news.title) }
            }
        }

        private fun showImageContent(news: NewsItem) {
            binding.imagePlayIcon.visibility = View.GONE

            try {
                binding.btnPlayVideo.visibility = View.GONE
            } catch (e: Exception) {
                // Игнорируем, если кнопки нет
            }

            binding.imageNews.visibility = View.VISIBLE

            // Сбрасываем высоту cardMedia на wrap_content для изображений
            val layoutParams = binding.cardMedia.layoutParams
            layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
            binding.cardMedia.layoutParams = layoutParams

            // Загружаем изображение
            val imageUri = when {
                news.mediaUrl?.startsWith("/") == true -> Uri.fromFile(File(news.mediaUrl))
                news.mediaUrl?.startsWith("content://") == true -> Uri.parse(news.mediaUrl)
                else -> Uri.parse(news.mediaUrl)
            }

            Glide.with(binding.root.context)
                .load(imageUri)
                .placeholder(R.drawable.placeholder_image)
                .error(R.drawable.placeholder_image)
                .into(binding.imageNews)

            binding.cardMedia.setOnClickListener {
                news.mediaUrl?.let { it1 -> onImageClick(it1) }
            }
        }

        private fun createVideoThumbnail(videoUrl: String) {
            GlobalScope.launch(Dispatchers.IO) {
                try {
                    val retriever = MediaMetadataRetriever()

                    when {
                        videoUrl.startsWith("content://") || videoUrl.startsWith("file://") -> {
                            retriever.setDataSource(binding.root.context, Uri.parse(videoUrl))
                        }
                        videoUrl.startsWith("/") -> {
                            retriever.setDataSource(videoUrl)
                        }
                        else -> {
                            retriever.setDataSource(videoUrl, HashMap())
                        }
                    }

                    val bitmap = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    retriever.release()

                    GlobalScope.launch(Dispatchers.Main) {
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

        private fun dpToPx(dp: Int): Int {
            return (dp * binding.root.context.resources.displayMetrics.density).toInt()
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
                    val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                    sdf.format(date)
                }
            }
        }
    }
}