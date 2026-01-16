package com.example.neshinapolinadiplom.MenuList

import android.content.Intent
import android.media.MediaMetadataRetriever
import android.view.View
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
import kotlin.math.roundToInt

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
        binding.textCommentsCount.text = "${news.commentsCount}"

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
                // Для видео
                showVideoContent(news)
            } else {
                // Для изображений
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
        binding.btnPlayVideo.visibility = View.VISIBLE

        // Создаем превью из первого кадра видео
        news.mediaUrl?.let { createVideoThumbnail(it) }

        // Фиксированная высота для видео превью
        val layoutParams = binding.cardMedia.layoutParams
        layoutParams.height = dpToPx(280)
        binding.cardMedia.layoutParams = layoutParams

        // Обработчики кликов
        binding.cardMedia.setOnClickListener {
            news.mediaUrl?.let { it1 -> onVideoClick(it1, news.title) }
        }

        binding.btnPlayVideo.setOnClickListener {
            news.mediaUrl?.let { it1 -> onVideoClick(it1, news.title) }
        }

        binding.imagePlayIcon.setOnClickListener {
            news.mediaUrl?.let { it1 -> onVideoClick(it1, news.title) }
        }
    }

    private fun showImageContent(news: NewsItem) {
        binding.imagePlayIcon.visibility = View.GONE
        binding.btnPlayVideo.visibility = View.GONE
        binding.imageNews.visibility = View.VISIBLE

        // Загружаем изображение с автоматической высотой
        Glide.with(binding.root.context)
            .load(news.mediaUrl)
            .placeholder(R.drawable.placeholder_image)
            .error(R.drawable.placeholder_image)
            .override(binding.root.width, binding.root.width) // Максимальная ширина
            .into(binding.imageNews)

        // Автоматическая высота (ImageViews adjustViewBounds=true в XML)
        // Не нужно вручную менять высоту, adjustViewBounds сделает это автоматически

        binding.cardMedia.setOnClickListener {
            news.mediaUrl?.let { it1 -> onImageClick(it1) }
        }
    }

    private fun createVideoThumbnail(videoUrl: String) {
        GlobalScope.launch(Dispatchers.IO) {
            try {
                val retriever = MediaMetadataRetriever()

                // Пробуем разные способы загрузки
                if (videoUrl.startsWith("content://") || videoUrl.startsWith("file://")) {
                    retriever.setDataSource(binding.root.context, android.net.Uri.parse(videoUrl))
                } else if (videoUrl.startsWith("/")) {
                    retriever.setDataSource(videoUrl)
                } else {
                    retriever.setDataSource(videoUrl, HashMap())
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