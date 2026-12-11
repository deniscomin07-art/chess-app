package com.komintsev.chess.ui.common

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.CreationExtras
import com.komintsev.chess.ChessApp
import com.komintsev.chess.R
import com.komintsev.chess.di.AppContainer
import com.komintsev.chess.domain.model.EndReason
import com.komintsev.chess.domain.model.GameResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Достаём DI-контейнер внутри фабрики ViewModel (CreationExtras содержит Application). */
fun CreationExtras.appContainer(): AppContainer =
    (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChessApp).container

/** Подписка на Flow только пока экран виден (STARTED), чтобы не обновлять скрытый UI. */
fun <T> LifecycleOwner.collectOnStarted(flow: Flow<T>, action: suspend (T) -> Unit) {
    lifecycleScope.launch {
        repeatOnLifecycle(Lifecycle.State.STARTED) {
            flow.collect { action(it) }
        }
    }
}

fun Context.resultText(result: GameResult): String = getString(
    when (result) {
        GameResult.WHITE_WIN -> R.string.result_white_win
        GameResult.BLACK_WIN -> R.string.result_black_win
        GameResult.DRAW -> R.string.result_draw
    }
)

fun Context.reasonText(reason: EndReason): String = getString(
    when (reason) {
        EndReason.CHECKMATE -> R.string.reason_checkmate
        EndReason.STALEMATE -> R.string.reason_stalemate
        EndReason.INSUFFICIENT_MATERIAL -> R.string.reason_insufficient
        EndReason.FIFTY_MOVES -> R.string.reason_fifty
        EndReason.RESIGNATION -> R.string.reason_resignation
        EndReason.AGREEMENT -> R.string.reason_agreement
    }
)

/** Фон «бейджа» результата (свой ShapeDrawable для каждого результата). */
fun resultBadgeBackground(result: GameResult): Int = when (result) {
    GameResult.WHITE_WIN -> R.drawable.shape_badge_white
    GameResult.BLACK_WIN -> R.drawable.shape_badge_black
    GameResult.DRAW -> R.drawable.shape_badge_draw
}

fun resultBadgeTextColor(result: GameResult): Int = when (result) {
    GameResult.WHITE_WIN -> R.color.chess_badge_white_text
    GameResult.BLACK_WIN -> R.color.chess_badge_black_text
    GameResult.DRAW -> R.color.chess_badge_draw_text
}

fun formatDateTime(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))
