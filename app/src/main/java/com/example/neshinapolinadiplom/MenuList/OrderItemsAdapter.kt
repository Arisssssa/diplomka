package com.example.neshinapolinadiplom.MenuList

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.model.OrderItem
import java.text.NumberFormat
import java.util.Locale

class OrderItemsAdapter(
    private var items: List<OrderItem>
) : RecyclerView.Adapter<OrderItemsAdapter.OrderItemViewHolder>() {

    inner class OrderItemViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvProductName: TextView = itemView.findViewById(R.id.tvProductName)
        val tvQuantity: TextView = itemView.findViewById(R.id.tvQuantity)
        val tvPricePerUnit: TextView = itemView.findViewById(R.id.tvPricePerUnit)
        val tvTotalPrice: TextView = itemView.findViewById(R.id.tvTotalPrice)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OrderItemViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_order_detail, parent, false)
        return OrderItemViewHolder(view)
    }

    override fun onBindViewHolder(holder: OrderItemViewHolder, position: Int) {
        val item = items[position]
        val formatter = NumberFormat.getNumberInstance(Locale("ru", "RU"))

        holder.tvProductName.text = item.productName
        holder.tvQuantity.text = "Кол-во: ${item.quantity}"
        holder.tvPricePerUnit.text = "${formatter.format(item.pricePerUnit)} ₽"
        holder.tvTotalPrice.text = "${formatter.format(item.totalPrice)} ₽"
    }

    fun updateItems(newItems: List<OrderItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun getItemCount() = items.size
}