package com.example.neshinapolinadiplom

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.MediaController
import android.widget.VideoView
import androidx.appcompat.app.AppCompatActivity

class VideoPlayerActivity : AppCompatActivity() {

    private lateinit var videoView: VideoView

    companion object {
        private const val EXTRA_VIDEO_PATH = "video_path"

        fun newIntent(context: Context, videoPath: Uri?): Intent {
            return Intent(context, VideoPlayerActivity::class.java).apply {
                putExtra(EXTRA_VIDEO_PATH, videoPath)
                // Добавляем флаги для корректной передачи данных
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_video_player)

        videoView = findViewById(R.id.videoView)

        // Безопасное получение данных из Intent
        val videoPath = when {
            intent?.hasExtra(EXTRA_VIDEO_PATH) == true -> {
                val value = intent.extras?.get(EXTRA_VIDEO_PATH)
                when (value) {
                    is String -> value
                    is android.os.Parcelable -> value.toString()
                    else -> null
                }
            }
            intent?.data != null -> intent.data.toString()
            else -> null
        }

        if (videoPath != null) {
            playVideo(videoPath)
        } else {
            // Попробуем получить данные из других источников
            val alternativePath = intent?.getStringExtra("videoPath") ?:
            intent?.getStringExtra("VIDEO_PATH") ?:
            intent?.getStringExtra("path")

            if (alternativePath != null) {
                playVideo(alternativePath)
            } else {
                finish()
            }
        }
    }

    private fun playVideo(videoPath: String) {
        try {
            val mediaController = MediaController(this)
            mediaController.setAnchorView(videoView)

            videoView.setMediaController(mediaController)

            // Пытаемся создать URI разными способами
            val uri = try {
                Uri.parse(videoPath)
            } catch (e: Exception) {
                // Если это путь к файлу
                if (videoPath.startsWith("/")) {
                    Uri.parse("file://$videoPath")
                } else {
                    Uri.parse(videoPath)
                }
            }

            videoView.setVideoURI(uri)
            videoView.requestFocus()

            videoView.setOnPreparedListener { mp ->
                videoView.start()
            }

            videoView.setOnCompletionListener {
                finish()
            }

            videoView.setOnErrorListener { mp, what, extra ->
                // Если возникла ошибка, попробуем другой способ воспроизведения
                trySystemPlayer(videoPath)
                true
            }

        } catch (e: Exception) {
            e.printStackTrace()
            trySystemPlayer(videoPath)
        }
    }

    private fun trySystemPlayer(videoPath: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW)

            // Пытаемся создать URI
            val uri = if (videoPath.startsWith("content://") ||
                videoPath.startsWith("file://") ||
                videoPath.startsWith("http://") ||
                videoPath.startsWith("https://")) {
                Uri.parse(videoPath)
            } else if (videoPath.startsWith("/")) {
                Uri.parse("file://$videoPath")
            } else {
                null
            }

            if (uri != null) {
                intent.setDataAndType(uri, "video/*")
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

                if (intent.resolveActivity(packageManager) != null) {
                    startActivity(intent)
                    finish()
                } else {
                    // Нет приложения для воспроизведения видео
                    finish()
                }
            } else {
                finish()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            finish()
        }
    }

    override fun onPause() {
        super.onPause()
        videoView.pause()
    }

    override fun onResume() {
        super.onResume()
        videoView.start()
    }

    override fun onDestroy() {
        super.onDestroy()
        videoView.stopPlayback()
    }
}