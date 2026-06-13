package com.example.neshinapolinadiplom.MenuList

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.bumptech.glide.Glide
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.databinding.FragmentNewsDetailBinding
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class NewsDetailFragment : Fragment() {

    private var _binding: FragmentNewsDetailBinding? = null
    private val binding get() = _binding!!
    private lateinit var news: NewsItem

    companion object {
        private const val ARG_NEWS = "news"

        fun newInstance(news: NewsItem): NewsDetailFragment {
            val fragment = NewsDetailFragment()
            val args = Bundle()
            args.putSerializable(ARG_NEWS, news)
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        news = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            arguments?.getSerializable(ARG_NEWS, NewsItem::class.java)!!
        } else {
            @Suppress("DEPRECATION")
            arguments?.getSerializable(ARG_NEWS) as NewsItem
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentNewsDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupUI()
        setupClickListeners()
    }

    private fun setupUI() {
        // Автор и время
        binding.textAuthor.text = news.authorName
        binding.textTime.text = formatDateTime(news.createdAt)

        // Заголовок
        binding.textTitle.text = news.title

        // Текст новости (полный, без обрезания)
        binding.textContent.text = news.content

        // Лайки и комментарии
        binding.textLikesCount.text = news.likesCount.toString()
        binding.textCommentsCount.text = news.commentsCount.toString()

        // Настройка иконки лайка
        if (news.isLiked) {
            binding.buttonLike.setIconResource(R.drawable.ic_like_filled)
            binding.buttonLike.iconTint = ContextCompat.getColorStateList(requireContext(), R.color.red)
        } else {
            binding.buttonLike.setIconResource(R.drawable.ic_like_outline)
            binding.buttonLike.iconTint = ContextCompat.getColorStateList(requireContext(), R.color.gray)
        }

        // Отображение медиа
        if (!news.mediaUrl.isNullOrEmpty()) {
            binding.cardMedia.visibility = View.VISIBLE

            val isVideo = news.mediaType == "video" ||
                    news.mediaUrl!!.contains(".mp4") ||
                    news.mediaUrl!!.contains(".avi") ||
                    news.mediaUrl!!.contains(".mov") ||
                    news.mediaUrl!!.contains(".3gp") ||
                    news.mediaUrl!!.contains(".webm")

            if (isVideo) {
                showVideoContent()
            } else {
                showImageContent()
            }
        } else {
            binding.cardMedia.visibility = View.GONE
        }
    }

    private fun showVideoContent() {
        binding.imagePlayIcon.visibility = View.VISIBLE

        // Загружаем превью видео
        loadVideoThumbnail()

        // Обработчики кликов
        binding.cardMedia.setOnClickListener {
            playVideo()
        }

        binding.imagePlayIcon.setOnClickListener {
            playVideo()
        }

        binding.btnPlayVideo.setOnClickListener {
            playVideo()
        }
    }

    private fun showImageContent() {
        binding.imagePlayIcon.visibility = View.GONE
        binding.btnPlayVideo.visibility = View.GONE

        val imageUri = when {
            news.mediaUrl?.startsWith("/") == true -> Uri.fromFile(File(news.mediaUrl))
            news.mediaUrl?.startsWith("content://") == true -> Uri.parse(news.mediaUrl)
            else -> Uri.parse(news.mediaUrl)
        }

        Glide.with(this)
            .load(imageUri)
            .placeholder(R.drawable.placeholder_image)
            .error(R.drawable.placeholder_image)
            .into(binding.imageNews)

        binding.imageNews.setOnClickListener {
            // Можно открыть полноэкранное изображение
            showFullScreenImage()
        }
    }

    private fun loadVideoThumbnail() {
        // Здесь можно загрузить превью видео
        // Для простоты ставим плейсхолдер
        binding.imageNews.setImageResource(R.drawable.placeholder_image)
    }

    private fun playVideo() {
        try {
            val videoUri = if (news.mediaUrl?.startsWith("/") == true) {
                Uri.fromFile(File(news.mediaUrl))
            } else if (news.mediaUrl?.startsWith("content://") == true) {
                Uri.parse(news.mediaUrl)
            } else {
                Uri.parse(news.mediaUrl)
            }

            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                setDataAndType(videoUri, "video/*")
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Не удалось воспроизвести видео", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showFullScreenImage() {
        val dialog = android.app.AlertDialog.Builder(requireContext())
            .setView(LayoutInflater.from(requireContext()).inflate(R.layout.dialog_fullscreen_image, null))
            .create()

        dialog.show()

        val imageView = dialog.findViewById<androidx.appcompat.widget.AppCompatImageView>(R.id.fullscreenImageView)
        val imageUri = when {
            news.mediaUrl?.startsWith("/") == true -> Uri.fromFile(File(news.mediaUrl))
            news.mediaUrl?.startsWith("content://") == true -> Uri.parse(news.mediaUrl)
            else -> Uri.parse(news.mediaUrl)
        }

        Glide.with(this)
            .load(imageUri)
            .into(imageView!!)

        imageView.setOnClickListener {
            dialog.dismiss()
        }
    }

    private fun setupClickListeners() {
        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.buttonLike.setOnClickListener {
            // Передаем лайк обратно в HomeFragment
            (parentFragment as? HomeFragment)?.toggleLike(news.id, news.isLiked)
            updateLikeUI(!news.isLiked)
        }

        binding.buttonComment.setOnClickListener {
            openCommentFragment()
        }

        binding.buttonShare.setOnClickListener {
            shareNews()
        }
    }

    private fun updateLikeUI(isLiked: Boolean) {
        news = news.copy(
            likesCount = if (isLiked) news.likesCount + 1 else news.likesCount - 1,
            isLiked = isLiked
        )

        binding.textLikesCount.text = news.likesCount.toString()

        if (isLiked) {
            binding.buttonLike.setIconResource(R.drawable.ic_like_filled)
            binding.buttonLike.iconTint = ContextCompat.getColorStateList(requireContext(), R.color.red)
        } else {
            binding.buttonLike.setIconResource(R.drawable.ic_like_outline)
            binding.buttonLike.iconTint = ContextCompat.getColorStateList(requireContext(), R.color.gray)
        }
    }

    private fun openCommentFragment() {
        val commentFragment = CommentFragment.newInstance(news.id)
        parentFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, commentFragment)
            .addToBackStack("comments")
            .commit()
    }

    private fun shareNews() {
        val shareText = buildString {
            append(news.title)
            if (news.content.isNotEmpty()) {
                append("\n\n${news.content}")
            }
            if (!news.mediaUrl.isNullOrEmpty()) {
                append("\n\n${news.mediaUrl}")
            }
        }

        val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_TEXT, shareText)
        }
        startActivity(android.content.Intent.createChooser(shareIntent, "Поделиться новостью"))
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

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}