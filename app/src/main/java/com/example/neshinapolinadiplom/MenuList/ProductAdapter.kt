package com.example.neshinapolinadiplom.MenuList

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.Animation
import android.view.animation.AnimationUtils
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.request.RequestOptions
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.model.Product
import java.io.File
import java.text.NumberFormat
import java.util.Locale

class ProductAdapter(
    private var products: List<Product>,
    private val onItemClick: (Product) -> Unit,
    private val onEditClick: ((Product) -> Unit)? = null,
    private val onDeleteClick: ((Product) -> Unit)? = null
) : RecyclerView.Adapter<ProductAdapter.ProductViewHolder>() {

    private var isShaking = false
    private var isEditMode = false
    private var selectedPosition = -1

    inner class ProductViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivImage: ImageView = itemView.findViewById(R.id.ivProductImage)
        val tvName: TextView = itemView.findViewById(R.id.tvProductName)
        val tvCategory: TextView = itemView.findViewById(R.id.tvCategory)
        val tvPrice: TextView = itemView.findViewById(R.id.tvPrice)
        val tvStock: TextView = itemView.findViewById(R.id.tvStock)
        val btnAction: ImageView = itemView.findViewById(R.id.btnAction)
        val rootView: View = itemView

        init {
            itemView.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    val product = products[position]

                    when {
                        isEditMode && onEditClick != null -> {
                            onEditClick?.let { it1 -> it1(product) }
                        }
                        isShaking && onDeleteClick != null -> {
                            animateSelection(position, product)
                        }
                        else -> {
                            onItemClick(product)
                        }
                    }
                }
            }
        }

        private fun animateSelection(position: Int, product: Product) {
            if (selectedPosition != -1 && selectedPosition != position) {
                notifyItemChanged(selectedPosition)
            }

            selectedPosition = position

            val pulseAnimation = AnimationUtils.loadAnimation(itemView.context, R.anim.pulse)
            pulseAnimation.setAnimationListener(object : Animation.AnimationListener {
                override fun onAnimationStart(animation: Animation) {}
                override fun onAnimationEnd(animation: Animation) {
                    onDeleteClick?.invoke(product)
                }
                override fun onAnimationRepeat(animation: Animation) {}
            })
            itemView.startAnimation(pulseAnimation)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_product, parent, false)
        return ProductViewHolder(view)
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        val product = products[position]
        val context = holder.itemView.context

        holder.tvName.text = product.name
        holder.tvCategory.text = product.categoryName ?: "Без категории"

        val stockText = when {
            product.stockQuantity <= 0 -> "Нет в наличии"
            product.stockQuantity < 10 -> "Осталось: ${product.stockQuantity}"
            else -> "В наличии"
        }
        holder.tvStock.text = stockText

        val stockColor = when {
            product.stockQuantity <= 0 -> R.color.error_red
            product.stockQuantity < 10 -> R.color.warning_orange
            else -> R.color.success_green
        }
        holder.tvStock.setTextColor(ContextCompat.getColor(context, stockColor))

        val formatter = NumberFormat.getNumberInstance(Locale("ru", "RU"))
        val formattedPrice = formatter.format(product.salePrice.toLong())
        holder.tvPrice.text = "$formattedPrice ₽"

        loadProductImage(holder.ivImage, product)

        if (isShaking) {
            startShakeAnimation(holder.rootView)
        } else {
            holder.rootView.clearAnimation()
        }

        if (isShaking && position == selectedPosition) {
            holder.rootView.alpha = 0.7f
            holder.rootView.scaleX = 0.95f
            holder.rootView.scaleY = 0.95f
        } else {
            holder.rootView.alpha = 1.0f
            holder.rootView.scaleX = 1.0f
            holder.rootView.scaleY = 1.0f
        }

        holder.btnAction.setOnClickListener {
            if (product.stockQuantity > 0) {
                Toast.makeText(context, "Добавлено в корзину: ${product.name}", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Товара нет в наличии", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun startShakeAnimation(view: View) {
        val shakeAnimation = AnimationUtils.loadAnimation(view.context, R.anim.shake)
        view.startAnimation(shakeAnimation)
    }

    fun startShakeAnimation() {
        isShaking = true
        isEditMode = false
        selectedPosition = -1
        notifyDataSetChanged()
    }

    fun stopShakeAnimation() {
        isShaking = false
        selectedPosition = -1
        notifyDataSetChanged()
    }

    fun enterEditMode() {
        isEditMode = true
        isShaking = false
        selectedPosition = -1
        notifyDataSetChanged()
    }

    fun exitEditMode() {
        isEditMode = false
        isShaking = false
        selectedPosition = -1
        notifyDataSetChanged()
    }

    fun isInEditMode(): Boolean = isEditMode
    fun isInDeleteMode(): Boolean = isShaking

    private fun loadProductImage(imageView: ImageView, product: Product) {
        val context = imageView.context
        val requestOptions = RequestOptions()
            .transform(RoundedCorners(12))
            .placeholder(R.drawable.placeholder_product)
            .error(R.drawable.placeholder_product)
            .centerCrop()

        when {
            !product.imageUrl.isNullOrEmpty() -> {
                val imageFile = File(product.imageUrl)
                if (imageFile.exists()) {
                    Glide.with(context).load(imageFile).apply(requestOptions).into(imageView)
                } else {
                    Glide.with(context).load(product.imageUrl).apply(requestOptions).into(imageView)
                }
            }
            else -> {
                imageView.setImageResource(R.drawable.placeholder_product)
            }
        }
    }

    fun updateProducts(newProducts: List<Product>) {
        this.products = newProducts
        notifyDataSetChanged()
    }

    override fun getItemCount() = products.size
}