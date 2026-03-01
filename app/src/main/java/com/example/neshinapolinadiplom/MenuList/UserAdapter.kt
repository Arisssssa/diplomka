package com.example.neshinapolinadiplom.MenuList

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.model.User
import de.hdodenhof.circleimageview.CircleImageView
import java.text.SimpleDateFormat
import java.util.*

class UserAdapter(
    private val users: List<User>,
    private val currentRoleId: Int,
    private val onUserClick: (User) -> Unit,
    private val onToggleStatus: (User) -> Unit,
    private val onDeleteClick: (User) -> Unit
) : RecyclerView.Adapter<UserAdapter.ViewHolder>() {

    private val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_user, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(users[position])
    }

    override fun getItemCount() = users.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imageAvatar: CircleImageView = itemView.findViewById(R.id.imageAvatar)
        private val textFullName: TextView = itemView.findViewById(R.id.textFullName)
        private val textLogin: TextView = itemView.findViewById(R.id.textLogin)
        private val textEmail: TextView = itemView.findViewById(R.id.textEmail)
        private val textPhone: TextView = itemView.findViewById(R.id.textPhone)
        private val textRole: TextView = itemView.findViewById(R.id.textRole)
        private val textCreatedAt: TextView = itemView.findViewById(R.id.textCreatedAt)
        private val imageStatus: ImageView = itemView.findViewById(R.id.imageStatus)
        private val layoutActions: LinearLayout = itemView.findViewById(R.id.layoutActions)
        private val buttonToggleStatus: Button = itemView.findViewById(R.id.buttonToggleStatus)
        private val buttonDelete: Button = itemView.findViewById(R.id.buttonDelete)

        fun bind(user: User) {
            textFullName.text = user.fullName
            textLogin.text = "@${user.login}"
            textEmail.text = user.email
            textPhone.text = user.phone ?: "Не указан"
            textRole.text = getRoleName(user.roleId)
            textCreatedAt.text = dateFormat.format(user.createdAt)

            // Статус пользователя
            if (user.isActive) {
                imageStatus.setImageResource(R.drawable.ic_activate)
                imageStatus.contentDescription = "Активен"
            } else {
                imageStatus.setImageResource(R.drawable.ic_block)
                imageStatus.contentDescription = "Заблокирован"
            }

            // Аватар
            if (!user.avatarUrl.isNullOrEmpty()) {
                Glide.with(itemView.context)
                    .load(user.avatarUrl)
                    .placeholder(R.drawable.ic_user)
                    .error(R.drawable.ic_user)
                    .into(imageAvatar)
            } else {
                imageAvatar.setImageResource(R.drawable.ic_user)
            }

            // Показываем кнопки только для администратора
            if (currentRoleId == 1) {
                layoutActions.visibility = View.VISIBLE

                // Настройка кнопки в зависимости от статуса
                if (user.isActive) {
                    buttonToggleStatus.text = "Заблокировать"
                    buttonToggleStatus.setBackgroundColor(android.graphics.Color.parseColor("#FF4444"))
                } else {
                    buttonToggleStatus.text = "Активировать"
                    buttonToggleStatus.setBackgroundColor(android.graphics.Color.parseColor("#4CAF50"))
                }

                buttonToggleStatus.setOnClickListener {
                    onToggleStatus(user)
                }

                buttonDelete.setOnClickListener {
                    onDeleteClick(user)
                }
            } else {
                layoutActions.visibility = View.GONE
            }

            itemView.setOnClickListener {
                onUserClick(user)
            }
        }

        private fun getRoleName(roleId: Int): String {
            return when (roleId) {
                1 -> "Администратор"
                2 -> "Сотрудник"
                3 -> "Менеджер"
                4 -> "Гость"
                else -> "Пользователь"
            }
        }
    }
}