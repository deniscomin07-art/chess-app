package com.komintsev.chess.ui.details

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.komintsev.chess.R
import com.komintsev.chess.databinding.ItemMoveBinding

/**
 * Горизонтальный список ходов в SAN («1. e4», «e5», «2. Nf3» …).
 * Текущий ход подсвечивается своим ShapeDrawable; нажатие переходит к позиции после хода.
 */
class MovesAdapter(private val onMoveClick: (ply: Int) -> Unit) :
    RecyclerView.Adapter<MovesAdapter.MoveViewHolder>() {

    private var san: List<String> = emptyList()
    private var currentPly: Int = 0

    fun submit(newSan: List<String>, ply: Int) {
        val old = currentPly
        if (newSan != san) {
            san = newSan
            currentPly = ply
            notifyDataSetChanged()
        } else if (old != ply) {
            currentPly = ply
            if (old > 0) notifyItemChanged(old - 1)
            if (ply > 0) notifyItemChanged(ply - 1)
        }
    }

    override fun getItemCount() = san.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        MoveViewHolder(ItemMoveBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: MoveViewHolder, position: Int) = holder.bind(position)

    inner class MoveViewHolder(private val binding: ItemMoveBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(index: Int) {
            val context = binding.root.context
            val text = san[index]
            // У хода белых добавляем номер: «1. e4»
            binding.textMove.text = if (index % 2 == 0) {
                context.getString(R.string.move_numbered_format, index / 2 + 1, text)
            } else text
            val isCurrent = index == currentPly - 1
            binding.textMove.setBackgroundResource(
                if (isCurrent) R.drawable.shape_move_current else R.drawable.shape_move_normal
            )
            binding.textMove.setTextColor(
                ContextCompat.getColor(context, if (isCurrent) R.color.chess_move_current_text else R.color.chess_text)
            )
            binding.root.setOnClickListener { onMoveClick(index + 1) }
        }
    }
}
