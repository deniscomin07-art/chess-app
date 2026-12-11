package com.komintsev.chess.ui.history

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import com.komintsev.chess.R
import com.komintsev.chess.databinding.ActivityHistoryBinding
import com.komintsev.chess.domain.model.ResultFilter
import com.komintsev.chess.domain.model.SortOrder
import com.komintsev.chess.ui.common.collectOnStarted
import com.komintsev.chess.ui.details.GameDetailsActivity
import com.komintsev.chess.ui.edit.GameEditActivity

/** История партий текущего пользователя. */
class HistoryActivity : AppCompatActivity() {

    // [Требование 1] ViewBinding через backing property
    private var _binding: ActivityHistoryBinding? = null
    private val binding get() = _binding!!

    private val viewModel: HistoryViewModel by viewModels { HistoryViewModel.Factory }

    private val adapter = GamesAdapter { game ->
        startActivity(
            Intent(this, GameDetailsActivity::class.java)
                .putExtra(GameDetailsActivity.EXTRA_GAME_ID, game.id)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _binding = ActivityHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.recyclerGames.layoutManager = LinearLayoutManager(this)
        binding.recyclerGames.adapter = adapter

        binding.buttonBack.setOnClickListener { finish() }
        // Create: ручное добавление партии (явный Intent без id — режим добавления)
        binding.fabAdd.setOnClickListener { startActivity(Intent(this, GameEditActivity::class.java)) }
        binding.editSearch.doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }

        // Чипы фильтра по результату
        binding.chipGroupResult.setOnCheckedStateChangeListener { _, checkedIds ->
            val filter = when (checkedIds.firstOrNull()) {
                R.id.chipWhite -> ResultFilter.WHITE
                R.id.chipBlack -> ResultFilter.BLACK
                R.id.chipDraw -> ResultFilter.DRAW
                else -> ResultFilter.ALL
            }
            viewModel.setFilter(filter)
        }
        // Сортировка: по дате / по ходам и направление
        binding.chipGroupSort.setOnCheckedStateChangeListener { _, checkedIds ->
            viewModel.setSortByMoves(checkedIds.firstOrNull() == R.id.chipSortMoves)
        }
        binding.buttonSortDirection.setOnClickListener { viewModel.toggleSortDirection() }

        collectOnStarted(viewModel.state) { render(it) }
    }

    private fun render(state: HistoryUiState) {
        adapter.submitList(state.games)
        binding.progressHistory.isVisible = state.isLoading
        // [Требование 3] Пустое состояние через isVisible
        binding.layoutEmpty.isVisible = state.isEmpty
        binding.recyclerGames.isVisible = !state.isEmpty
        binding.textEmpty.setText(
            if (state.totalCount == 0) R.string.history_empty else R.string.history_nothing_found
        )
        binding.textCount.text = getString(R.string.history_count_format, state.games.size, state.totalCount)

        val ascending = state.sort == SortOrder.DATE_ASC || state.sort == SortOrder.MOVES_ASC
        // Стрелка поворачивается: вверх — по возрастанию, вниз — по убыванию
        binding.buttonSortDirection.rotation = if (ascending) 0f else 180f
        binding.buttonSortDirection.contentDescription =
            getString(if (ascending) R.string.cd_sort_ascending else R.string.cd_sort_descending)
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}
