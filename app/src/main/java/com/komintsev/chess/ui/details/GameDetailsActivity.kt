package com.komintsev.chess.ui.details

import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.komintsev.chess.R
import com.komintsev.chess.databinding.ActivityGameDetailsBinding
import com.komintsev.chess.ui.common.BoardHighlights
import com.komintsev.chess.ui.common.ChessBoardBinder
import com.komintsev.chess.ui.common.collectOnStarted
import com.komintsev.chess.ui.common.formatDateTime
import com.komintsev.chess.ui.common.reasonText
import com.komintsev.chess.ui.common.resultBadgeBackground
import com.komintsev.chess.ui.common.resultBadgeTextColor
import com.komintsev.chess.ui.common.resultText

/** Детали партии: информация, реплей на маленькой доске, заметка, удаление. */
class GameDetailsActivity : AppCompatActivity() {

    // [Требование 1] ViewBinding через backing property
    private var _binding: ActivityGameDetailsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: GameDetailsViewModel by viewModels { GameDetailsViewModel.Factory }

    private lateinit var board: ChessBoardBinder
    private val movesAdapter = MovesAdapter { ply -> viewModel.goTo(ply) }

    /** Поля заметки заполняем один раз, чтобы не затирать ввод пользователя. */
    private var noteFilled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _binding = ActivityGameDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        noteFilled = savedInstanceState != null

        board = ChessBoardBinder(binding.layoutBoard, onSquareClick = null) // доска только для просмотра
        binding.recyclerMoves.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.recyclerMoves.adapter = movesAdapter

        binding.buttonBack.setOnClickListener { finish() }
        binding.buttonFirst.setOnClickListener { viewModel.first() }
        binding.buttonPrev.setOnClickListener { viewModel.previous() }
        binding.buttonNext.setOnClickListener { viewModel.next() }
        binding.buttonLast.setOnClickListener { viewModel.last() }
        binding.buttonSaveNote.setOnClickListener {
            viewModel.saveNote(
                binding.editTitle.text?.toString().orEmpty(),
                binding.editNote.text?.toString().orEmpty()
            )
        }
        binding.buttonDelete.setOnClickListener { confirmDelete() }

        collectOnStarted(viewModel.state) { render(it) }
        collectOnStarted(viewModel.events) { event ->
            when (event) {
                DetailsEvent.SAVED -> Toast.makeText(this, R.string.details_note_saved, Toast.LENGTH_SHORT).show()
                DetailsEvent.DELETED -> {
                    Toast.makeText(this, R.string.details_deleted, Toast.LENGTH_SHORT).show()
                    finish()
                }
                DetailsEvent.NOT_FOUND -> {
                    Toast.makeText(this, R.string.details_not_found, Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
        }
    }

    /** Диалог подтверждения удаления. */
    private fun confirmDelete() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.details_delete_title)
            .setMessage(R.string.details_delete_message)
            .setNegativeButton(R.string.button_cancel, null)
            .setPositiveButton(R.string.button_delete) { _, _ -> viewModel.delete() }
            .show()
    }

    private fun render(state: GameDetailsUiState) {
        binding.progressDetails.isVisible = state.isLoading
        binding.layoutContent.isVisible = state.game != null
        val game = state.game ?: return
        val replay = state.replay ?: return

        binding.textPlayers.text = getString(R.string.players_vs_format, game.whitePlayer, game.blackPlayer)
        binding.textResult.text = resultText(game.result)
        binding.textResult.setBackgroundResource(resultBadgeBackground(game.result))
        binding.textResult.setTextColor(ContextCompat.getColor(this, resultBadgeTextColor(game.result)))
        binding.textInfo.text = getString(
            R.string.details_info_format, formatDateTime(game.playedAt), reasonText(game.endReason), game.moveCount
        )

        board.render(state.position, BoardHighlights(lastMove = state.lastMove))
        binding.textPly.text = getString(R.string.details_ply_format, state.ply, state.maxPly)
        binding.buttonPrev.isEnabled = state.ply > 0
        binding.buttonFirst.isEnabled = state.ply > 0
        binding.buttonNext.isEnabled = state.ply < state.maxPly
        binding.buttonLast.isEnabled = state.ply < state.maxPly

        movesAdapter.submit(replay.san, state.ply)
        if (state.ply > 0) binding.recyclerMoves.scrollToPosition(state.ply - 1)
        binding.textNoMoves.isVisible = replay.san.isEmpty()

        if (!noteFilled) {
            binding.editTitle.setText(game.title)
            binding.editNote.setText(game.note)
            noteFilled = true
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }

    companion object {
        const val EXTRA_GAME_ID = "game_id"
    }
}
