package com.komintsev.chess.ui.puzzle

import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.komintsev.chess.R
import com.komintsev.chess.databinding.ActivityPuzzleBinding
import com.komintsev.chess.engine.Side
import com.komintsev.chess.ui.common.BoardHighlights
import com.komintsev.chess.ui.common.ChessBoardBinder
import com.komintsev.chess.ui.common.collectOnStarted

/** Экран «Задача дня» (Lichess API). */
class PuzzleActivity : AppCompatActivity() {

    // [Требование 1] ViewBinding через backing property
    private var _binding: ActivityPuzzleBinding? = null
    private val binding get() = _binding!!

    private val viewModel: PuzzleViewModel by viewModels { PuzzleViewModel.Factory }

    private lateinit var board: ChessBoardBinder

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _binding = ActivityPuzzleBinding.inflate(layoutInflater)
        setContentView(binding.root)

        board = ChessBoardBinder(binding.layoutBoard) { square -> viewModel.onSquareClicked(square) }

        binding.buttonBack.setOnClickListener { finish() }
        binding.buttonRetry.setOnClickListener { viewModel.load() }
        binding.buttonHintPuzzle.setOnClickListener { viewModel.showHint() }
        binding.buttonRestartPuzzle.setOnClickListener { viewModel.restart() }

        collectOnStarted(viewModel.state) { render(it) }
    }

    private fun render(state: PuzzleUiState) {
        // [Требование 3] Состояния загрузки / ошибки / содержимого через isVisible
        binding.progressPuzzle.isVisible = state.isLoading
        binding.panelError.isVisible = state.isError
        binding.layoutPuzzleContent.isVisible = state.hasContent
        val puzzle = state.puzzle ?: return

        binding.textPuzzleInfo.text = getString(R.string.puzzle_info_format, puzzle.rating, puzzle.plays)
        binding.textPuzzleThemes.text = getString(R.string.puzzle_themes_format, puzzle.themes.joinToString(", "))
        binding.textOffline.isVisible = state.fromCache
        binding.textSolvedBefore.isVisible = puzzle.solved && state.feedback != PuzzleFeedback.SOLVED

        // Играем за чёрных — переворачиваем доску
        board.flipped = state.playerSide == Side.BLACK
        board.render(
            state.position,
            BoardHighlights(
                selected = state.selected,
                targets = state.legalTargets,
                lastMove = state.lastMove,
                hintSquare = state.hintSquare
            )
        )

        val (textRes, colorRes, bgRes) = when (state.feedback) {
            PuzzleFeedback.NONE -> Triple(
                if (state.playerSide == Side.WHITE) R.string.puzzle_task_white else R.string.puzzle_task_black,
                R.color.chess_status_normal, R.drawable.shape_status_normal
            )
            PuzzleFeedback.CORRECT -> Triple(R.string.puzzle_correct, R.color.chess_status_gameover, R.drawable.shape_status_gameover)
            PuzzleFeedback.WRONG -> Triple(R.string.puzzle_wrong, R.color.chess_status_check, R.drawable.shape_status_check)
            PuzzleFeedback.SOLVED -> Triple(R.string.puzzle_solved, R.color.chess_status_gameover, R.drawable.shape_status_gameover)
        }
        binding.textFeedback.setText(textRes)
        binding.textFeedback.setTextColor(ContextCompat.getColor(this, colorRes))
        binding.panelFeedback.setBackgroundResource(bgRes)
        binding.buttonHintPuzzle.isVisible = state.feedback != PuzzleFeedback.SOLVED
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}
