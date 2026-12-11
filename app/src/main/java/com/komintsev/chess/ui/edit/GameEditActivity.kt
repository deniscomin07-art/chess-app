package com.komintsev.chess.ui.edit

import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.komintsev.chess.R
import com.komintsev.chess.databinding.ActivityGameEditBinding
import com.komintsev.chess.domain.model.EndReason
import com.komintsev.chess.domain.model.GameResult
import com.komintsev.chess.domain.usecase.GameFormError
import com.komintsev.chess.domain.usecase.ValidateGameFormUseCase
import com.komintsev.chess.ui.common.collectOnStarted

/** Экран добавления / редактирования партии. */
class GameEditActivity : AppCompatActivity() {

    // [Требование 1] ViewBinding через backing property
    private var _binding: ActivityGameEditBinding? = null
    private val binding get() = _binding!!

    private val viewModel: GameEditViewModel by viewModels { GameEditViewModel.Factory }

    /** Поля заполняются один раз (после поворота экрана EditText сам восстанавливает ввод). */
    private var filled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _binding = ActivityGameEditBinding.inflate(layoutInflater)
        setContentView(binding.root)
        filled = savedInstanceState != null

        binding.buttonBack.setOnClickListener { finish() }
        binding.buttonSave.setOnClickListener {
            viewModel.save(
                white = binding.editWhite.text?.toString().orEmpty(),
                black = binding.editBlack.text?.toString().orEmpty(),
                result = selectedResult(),
                reason = selectedReason(),
                title = binding.editTitle.text?.toString().orEmpty(),
                note = binding.editNote.text?.toString().orEmpty(),
                movesText = binding.editMoves.text?.toString().orEmpty()
            )
        }

        collectOnStarted(viewModel.state) { render(it) }
        collectOnStarted(viewModel.events) { event ->
            Toast.makeText(
                this,
                if (event == GameEditEvent.ADDED) R.string.edit_added else R.string.details_note_saved,
                Toast.LENGTH_SHORT
            ).show()
            finish()
        }
    }

    private fun selectedResult(): GameResult = when (binding.chipGroupResult.checkedChipId) {
        R.id.chipResultBlack -> GameResult.BLACK_WIN
        R.id.chipResultDraw -> GameResult.DRAW
        else -> GameResult.WHITE_WIN
    }

    private fun selectedReason(): EndReason = when (binding.chipGroupReason.checkedChipId) {
        R.id.chipReasonResignation -> EndReason.RESIGNATION
        R.id.chipReasonStalemate -> EndReason.STALEMATE
        R.id.chipReasonAgreement -> EndReason.AGREEMENT
        R.id.chipReasonOther -> EndReason.FIFTY_MOVES
        else -> EndReason.CHECKMATE
    }

    private fun render(state: GameEditUiState) {
        // [Требование 3] Текст заголовка и видимость поля «Ходы» зависят от режима
        binding.textScreenTitle.setText(if (state.isEdit) R.string.edit_title_edit else R.string.edit_title_add)
        binding.layoutMoves.isVisible = !state.isEdit
        binding.textMovesHelp.isVisible = !state.isEdit
        binding.progressEdit.isVisible = state.isLoading
        binding.layoutForm.isVisible = !state.isLoading

        val initial = state.initial
        if (!filled && initial != null) {
            binding.editWhite.setText(initial.whitePlayer)
            binding.editBlack.setText(initial.blackPlayer)
            binding.editTitle.setText(initial.title)
            binding.editNote.setText(initial.note)
            binding.chipGroupResult.check(
                when (initial.result) {
                    GameResult.WHITE_WIN -> R.id.chipResultWhite
                    GameResult.BLACK_WIN -> R.id.chipResultBlack
                    GameResult.DRAW -> R.id.chipResultDraw
                }
            )
            binding.chipGroupReason.check(
                when (initial.endReason) {
                    EndReason.CHECKMATE -> R.id.chipReasonCheckmate
                    EndReason.RESIGNATION -> R.id.chipReasonResignation
                    EndReason.STALEMATE -> R.id.chipReasonStalemate
                    EndReason.AGREEMENT -> R.id.chipReasonAgreement
                    EndReason.INSUFFICIENT_MATERIAL, EndReason.FIFTY_MOVES -> R.id.chipReasonOther
                }
            )
            filled = true
        }

        val v = state.validation
        binding.layoutWhite.error = v.whiteError?.let(::errorText)
        binding.layoutBlack.error = v.blackError?.let(::errorText)
        binding.textReasonError.isVisible = v.reasonError != null
        binding.layoutMoves.error = v.movesError?.let { getString(R.string.edit_error_move, it.index, it.san) }
    }

    private fun errorText(error: GameFormError): String = when (error) {
        GameFormError.EMPTY -> getString(R.string.error_empty)
        GameFormError.TOO_LONG -> getString(R.string.edit_error_name_long, ValidateGameFormUseCase.MAX_NAME)
        GameFormError.REASON_MISMATCH -> getString(R.string.edit_error_reason)
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }

    companion object {
        const val EXTRA_GAME_ID = "edit_game_id"
    }
}
