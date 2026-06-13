package com.example.neshinapolinadiplom.MenuList

import android.content.Intent
import android.media.MediaMetadataRetriever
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
import java.text.SimpleDateFormat
import java.util.*

class NewsViewHolder(
    private val binding: ItemNewsBinding,
    private val onLikeClick: (Int, Boolean) -> Unit,
    private val onCommentClick: (Int) -> Unit,
    private val onVideoClick: (String, String) -> Unit,
    private val onImageClick: (String) -> Unit
) : RecyclerView.ViewHolder(binding.root) {

    fun bind(news: NewsItem) {
        binding.textAuthor.text = news.authorName
        binding.textTime.text = formatDateTime(news.createdAt)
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

        binding.buttonLike.setOnClickListener {
            onLikeClick(news.id, news.isLiked)
        }

        // Отображение медиа
        if (!news.mediaUrl.isNullOrEmpty()) {
            binding.cardMedia.visibility = View.VISIBLE

            // Определяем тип медиа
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

        // Комментарии
        binding.buttonComment.setOnClickListener {
            onCommentClick(news.id)
        }

        // Поделиться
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

            val shareIntent = Intent(Intent.ACTION_SEND)
            shareIntent.type = "text/plain"
            shareIntent.putExtra(Intent.EXTRA_TEXT, shareText)
            binding.root.context.startActivity(
                Intent.createChooser(shareIntent, "Поделиться новостью")
            )
        }
    }

    private fun showVideoContent(news: NewsItem) {
        binding.imageNews.visibility = View.VISIBLE
        binding.imagePlayIcon.visibility = View.VISIBLE

        // Скрываем btnPlayVideo если он существует (через try-catch)
        try {
            binding.btnPlayVideo.visibility = View.GONE
        } catch (e: Exception) {
            // Кнопки нет, игнорируем
        }

        // Создаем превью из первого кадра видео
        news.mediaUrl?.let { createVideoThumbnail(it) }

        // Фиксированная высота для видео превью
        val layoutParams = binding.cardMedia.layoutParams
        layoutParams.height = dpToPx(280)
        binding.cardMedia.layoutParams = layoutParams

        // Обработчики кликов - весь cardMedia кликабельный
        binding.cardMedia.setOnClickListener {
            news.mediaUrl?.let { it1 -> onVideoClick(it1, news.title) }
        }

        // Иконка play также кликабельна
        binding.imagePlayIcon.setOnClickListener {
            news.mediaUrl?.let { it1 -> onVideoClick(it1, news.title) }
        }
    }

    private fun showImageContent(news: NewsItem) {
        binding.imagePlayIcon.visibility = View.GONE

        // Скрываем btnPlayVideo если он существует
        try {
            binding.btnPlayVideo.visibility = View.GONE
        } catch (e: Exception) {
            // Кнопки нет, игнорируем
        }

        binding.imageNews.visibility = View.VISIBLE

        // Сбрасываем высоту cardMedia на wrap_content для изображений
        val layoutParams = binding.cardMedia.layoutParams
        layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
        binding.cardMedia.layoutParams = layoutParams

        // Загружаем изображение
        Glide.with(binding.root.context)
            .load(news.mediaUrl)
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

                // Пробуем разные способы загрузки
                when {
                    videoUrl.startsWith("content://") || videoUrl.startsWith("file://") -> {
                        retriever.setDataSource(binding.root.context, android.net.Uri.parse(videoUrl))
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
                    } else {
                        binding.imageNews.setImageResource(R.drawable.placeholder_image)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                GlobalScope.launch(Dispatchers.Main) {
                    binding.imageNews.setImageResource(R.drawable.placeholder_image)
                }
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