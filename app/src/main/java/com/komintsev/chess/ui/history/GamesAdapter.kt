package com.komintsev.chess.ui.history

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.komintsev.chess.R
import com.komintsev.chess.databinding.ItemGameBinding
import com.komintsev.chess.domain.model.SavedGame
import com.komintsev.chess.ui.common.formatDateTime
import com.komintsev.chess.ui.common.reasonText
import com.komintsev.chess.ui.common.resultBadgeBackground
import com.komintsev.chess.ui.common.resultBadgeTextColor
import com.komintsev.chess.ui.common.resultText

/** Адаптер списка партий. ListAdapter + DiffUtil обновляют только изменившиеся элементы. */
class GamesAdapter(
    private val onClick: (SavedGame) -> Unit
) : ListAdapter<SavedGame, GamesAdapter.GameViewHolder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GameViewHolder {
        val binding = ItemGameBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return GameViewHolder(binding)
    }

    override fun onBindViewHolder(holder: GameViewHolder, position: Int) = holder.bind(getItem(position))

    inner class GameViewHolder(private val binding: ItemGameBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(game: SavedGame) {
            val context = binding.root.context
            binding.textPlayers.text = context.getString(R.string.players_vs_format, game.whitePlayer, game.blackPlayer)
            binding.textTitle.isVisible = game.title.isNotBlank()
            binding.textTitle.text = game.title
            binding.textResult.text = context.resultText(game.result)
            binding.textResult.setBackgroundResource(resultBadgeBackground(game.result))
            binding.textResult.setTextColor(ContextCompat.getColor(context, resultBadgeTextColor(game.result)))
            binding.textDate.text = formatDateTime(game.playedAt)
            binding.textMoves.text = context.getString(R.string.moves_count_format, game.moveCount)
            binding.textReason.text = context.reasonText(game.endReason)
            binding.root.setOnClickListener { onClick(game) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<SavedGame>() {
        override fun areItemsTheSame(oldItem: SavedGame, newItem: SavedGame) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: SavedGame, newItem: SavedGame) = oldItem == newItem
    }
}
