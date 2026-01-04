package com.example.neshinapolinadiplom

import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.neshinapolinadiplom.databinding.ActivityVideoPlayerBinding

class VideoPlayerActivity : AppCompatActivity() {
    private lateinit var binding: ActivityVideoPlayerBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityVideoPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val videoUri = Uri.parse(intent.getStringExtra("video_uri"))

        binding.videoView.setVideoURI(videoUri)
        binding.videoView.start()

        binding.btnBack.setOnClickListener {
            finish()
        }
    }
}