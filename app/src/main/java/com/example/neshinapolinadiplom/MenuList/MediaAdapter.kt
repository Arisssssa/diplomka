package com.example.neshinapolinadiplom.MenuList

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.VideoView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.neshinapolinadiplom.R

class MediaAdapter(
    private val onRemoveClick: (Int) -> Unit
) : RecyclerView.Adapter<MediaAdapter.MediaViewHolder>() {

    private val mediaUris = mutableListOf<Uri>()
    private val mediaTypes = mutableListOf<String>()

    fun updateMedia(newUris: List<Uri>, newTypes: List<String>) {
        mediaUris.clear()
        mediaTypes.clear()
        mediaUris.addAll(newUris)
        mediaTypes.addAll(newTypes)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MediaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_media_preview, parent, false)
        return MediaViewHolder(view)
    }

    override fun onBindViewHolder(holder: MediaViewHolder, position: Int) {
        holder.bind(mediaUris[position], mediaTypes[position])
    }

    override fun getItemCount() = mediaUris.size

    inner class MediaViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imagePreview: ImageView = itemView.findViewById(R.id.imagePreview)
        private val videoPreview: VideoView = itemView.findViewById(R.id.videoPreview)
        private val btnRemove: ImageButton = itemView.findViewById(R.id.btnRemove)

        fun bind(uri: Uri, type: String) {
            when (type) {
                "photo" -> {
                    imagePreview.visibility = View.VISIBLE
                    videoPreview.visibility = View.GONE
                    Glide.with(itemView.context)
                        .load(uri)
                        .centerCrop()
                        .into(imagePreview)
                }
                "video" -> {
                    imagePreview.visibility = View.GONE
                    videoPreview.visibility = View.VISIBLE
                    videoPreview.setVideoURI(uri)
                    // Устанавлием первый кадр видео как превью
                    videoPreview.seekTo(1000)
                    videoPreview.pause()
                }
            }

            btnRemove.setOnClickListener {
                onRemoveClick(adapterPosition)
            }
        }
    }
}