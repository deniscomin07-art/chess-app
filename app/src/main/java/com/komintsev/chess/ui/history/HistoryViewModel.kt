package com.komintsev.chess.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.komintsev.chess.domain.model.ResultFilter
import com.komintsev.chess.domain.model.SavedGame
import com.komintsev.chess.domain.model.Session
import com.komintsev.chess.domain.model.SortOrder
import com.komintsev.chess.domain.repository.GameRepository
import com.komintsev.chess.domain.repository.SessionRepository
import com.komintsev.chess.domain.usecase.FilterGamesUseCase
import com.komintsev.chess.ui.common.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HistoryUiState(
    val games: List<SavedGame> = emptyList(),
    val totalCount: Int = 0,
    val query: String = "",
    val filter: ResultFilter = ResultFilter.ALL,
    val sort: SortOrder = SortOrder.DATE_DESC,
    val isLoading: Boolean = true
) {
    /** Пустое состояние: партий нет совсем или ничего не нашлось. */
    val isEmpty: Boolean get() = !isLoading && games.isEmpty()
}

/** История партий: поиск, фильтр по результату, сортировка. Список берётся из Room как Flow. */
class HistoryViewModel(
    gameRepository: GameRepository,
    sessionRepository: SessionRepository,
    private val filterGames: FilterGamesUseCase
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(ResultFilter.ALL)
    private val sort = MutableStateFlow(SortOrder.DATE_DESC)

    private val ownerId = sessionRepository.currentSession()?.userId ?: Session.GUEST_USER_ID

    /** combine: при изменении списка в БД, строки поиска, фильтра или сортировки — пересчитываем результат. */
    val state: StateFlow<HistoryUiState> =
        combine(gameRepository.observeGames(ownerId), query, filter, sort) { games, q, f, s ->
            HistoryUiState(
                games = filterGames(games, q, f, s),
                totalCount = games.size,
                query = q,
                filter = f,
                sort = s,
                isLoading = false
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun setQuery(value: String) {
        query.value = value
    }

    fun setFilter(value: ResultFilter) {
        filter.value = value
    }

    /** Сортировка по дате или по числу ходов. */
    fun setSortByMoves(byMoves: Boolean) {
        val desc = sort.value == SortOrder.DATE_DESC || sort.value == SortOrder.MOVES_DESC
        sort.value = when {
            byMoves && desc -> SortOrder.MOVES_DESC
            byMoves -> SortOrder.MOVES_ASC
            desc -> SortOrder.DATE_DESC
            else -> SortOrder.DATE_ASC
        }
    }

    /** Переключение направления сортировки (по возрастанию / по убыванию). */
    fun toggleSortDirection() {
        sort.value = when (sort.value) {
            SortOrder.DATE_DESC -> SortOrder.DATE_ASC
            SortOrder.DATE_ASC -> SortOrder.DATE_DESC
            SortOrder.MOVES_DESC -> SortOrder.MOVES_ASC
            SortOrder.MOVES_ASC -> SortOrder.MOVES_DESC
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                HistoryViewModel(c.gameRepository, c.sessionRepository, c.filterGamesUseCase())
            }
        }
    }
}
