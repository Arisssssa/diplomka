package com.example.neshinapolinadiplom.MenuList

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.request.RequestOptions
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.model.Product
import java.text.NumberFormat
import java.util.Locale

class ProductAdapter(private var products: List<Product>) :
    RecyclerView.Adapter<ProductAdapter.ProductViewHolder>() {

    inner class ProductViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivImage: ImageView = itemView.findViewById(R.id.ivProductImage)
        val tvName: TextView = itemView.findViewById(R.id.tvProductName)
        val tvArticle: TextView = itemView.findViewById(R.id.tvArticle)
        val tvPrice: TextView = itemView.findViewById(R.id.tvPrice)
        val tvCategory: TextView = itemView.findViewById(R.id.tvCategory)
        val tvStock: TextView = itemView.findViewById(R.id.tvStock)
        val btnAction: com.google.android.material.button.MaterialButton = itemView.findViewById(R.id.btnAction)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_product, parent, false)
        return ProductViewHolder(view)
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        val product = products[position]
        val context = holder.itemView.context

        // Название товара
        holder.tvName.text = product.name

        // Артикул
        val articleText = product.article?.let {
            context.getString(R.string.article_template, it)
        } ?: context.getString(R.string.article_template, "—")
        holder.tvArticle.text = articleText

        // Категория
        holder.tvCategory.text = product.categoryName ?: context.getString(R.string.no_category)

        // Остаток и цвет статуса
        val stockText = when {
            product.stockQuantity <= 0 -> context.getString(R.string.out_of_stock)
            product.stockQuantity < 10 -> context.getString(R.string.low_stock, product.stockQuantity)
            else -> context.getString(R.string.in_stock)
        }
        holder.tvStock.text = stockText

        val stockColor = when {
            product.stockQuantity <= 0 -> R.color.error_red
            product.stockQuantity < 10 -> R.color.warning_orange
            else -> R.color.success_green
        }
        holder.tvStock.setTextColor(ContextCompat.getColor(context, stockColor))

        // Цена с форматированием
        val formatter = NumberFormat.getNumberInstance(Locale("ru", "RU"))
        formatter.minimumFractionDigits = 0
        formatter.maximumFractionDigits = 2

        val formattedPrice = if (product.salePrice % 1 == 0.0) {
            formatter.format(product.salePrice.toLong())
        } else {
            formatter.format(product.salePrice)
        }

        holder.tvPrice.text = context.getString(R.string.price_template, formattedPrice)

        // Изображение товара
        loadProductImage(holder.ivImage, product.imageUrl)

        // Настраиваем кнопку в зависимости от наличия
        if (product.stockQuantity <= 0) {
            holder.btnAction.text = "Нет в наличии"
            holder.btnAction.isEnabled = false
            holder.btnAction.backgroundTintList = ContextCompat.getColorStateList(context, R.color.placeholder_gray)
        } else {
            holder.btnAction.text = "В корзину"
            holder.btnAction.isEnabled = true
            holder.btnAction.backgroundTintList = ContextCompat.getColorStateList(context, R.color.accent_orange)

            holder.btnAction.setOnClickListener {
                // TODO: Добавить логику добавления в корзину
            }
        }
    }

    private fun loadProductImage(imageView: ImageView, imageUrl: String?) {
        val context = imageView.context

        val requestOptions = RequestOptions()
            .transform(RoundedCorners(20))
            .placeholder(R.drawable.placeholder_product)
            .error(R.drawable.placeholder_product)

        when {
            imageUrl?.startsWith("http") == true -> {
                Glide.with(context)
                    .load(imageUrl)
                    .apply(requestOptions)
                    .into(imageView)
            }

            !imageUrl.isNullOrEmpty() -> {
                Glide.with(context)
                    .load(imageUrl)
                    .apply(requestOptions)
                    .into(imageView)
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