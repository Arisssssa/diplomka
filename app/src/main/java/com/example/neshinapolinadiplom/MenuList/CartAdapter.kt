package com.example.neshinapolinadiplom.MenuList

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.model.CartItem
import java.text.NumberFormat
import java.util.Locale

class CartAdapter(
    private var items: MutableList<CartItem>,
    private val onQuantityChanged: (CartItem, Int) -> Unit,
    private val onItemRemoved: (CartItem) -> Unit
) : RecyclerView.Adapter<CartAdapter.CartViewHolder>() {

    inner class CartViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvProductName: TextView = itemView.findViewById(R.id.tvCartProductName)
        val tvProductPrice: TextView = itemView.findViewById(R.id.tvCartProductPrice)
        val tvQuantity: TextView = itemView.findViewById(R.id.tvCartQuantity)
        val btnDecrease: Button = itemView.findViewById(R.id.btnDecreaseQuantity)
        val btnIncrease: Button = itemView.findViewById(R.id.btnIncreaseQuantity)
        val btnRemove: Button = itemView.findViewById(R.id.btnRemoveFromCart)

        init {
            btnDecrease.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    val item = items[position]
                    if (item.quantity > 1) {
                        onQuantityChanged(item, -1)
                    }
                }
            }

            btnIncrease.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    onQuantityChanged(items[position], 1)
                }
            }

            btnRemove.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    onItemRemoved(items[position])
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CartViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_cart, parent, false)
        return CartViewHolder(view)
    }

    override fun onBindViewHolder(holder: CartViewHolder, position: Int) {
        val item = items[position]
        val formatter = NumberFormat.getNumberInstance(Locale("ru", "RU"))

        holder.tvProductName.text = item.productName
        holder.tvProductPrice.text = "${formatter.format(item.price)} ₽"
        holder.tvQuantity.text = item.quantity.toString()
    }

    fun updateItems(newItems: MutableList<CartItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun getItemCount() = items.size
}