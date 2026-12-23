package com.tally.ui.screens.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.core.time.Clock
import com.tally.di.DefaultDispatcher
import com.tally.domain.insight.CategoryLimitStore
import com.tally.domain.insight.Period
import com.tally.domain.insight.PeriodUnit
import com.tally.domain.repo.CategoryRepository
import com.tally.domain.repo.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject

/** Backs the Insights tab. [onResume] re-reads the date, so the next month opens once it has started. */
@HiltViewModel
class InsightsViewModel
    @Inject
    constructor(
        transactionRepository: TransactionRepository,
        categoryRepository: CategoryRepository,
        categoryLimitStore: CategoryLimitStore,
        private val clock: Clock,
        @DefaultDispatcher defaultDispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        private val timeZone = TimeZone.currentSystemDefault()
        private val view = MutableStateFlow(today().let { InsightsView(Period.of(PeriodUnit.Month, it), it) })

        val uiState: StateFlow<InsightsUiState> =
            combine(
                transactionRepository.observeAll(),
                categoryRepository.observeAll(),
                categoryLimitStore.limits,
                view,
            ) { transactions, categories, limits, current ->
                insightsState(transactions, categories, limits, current, timeZone)
            }.flowOn(defaultDispatcher)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState())

        fun previous() = view.update { it.copy(period = it.period.previous()) }

        fun next() = view.update { if (it.period.to < it.today) it.copy(period = it.period.next()) else it }

        /** Shows the week, month or year that holds the end of the period on screen, but never one that is still to come. */
        fun showUnit(unit: PeriodUnit) = view.update { it.copy(period = Period.of(unit, minOf(it.period.to, it.today))) }

        fun showPeriod(period: Period) = view.update { it.copy(period = period) }

        fun showBy(by: SpendBy) = view.update { it.copy(by = by) }

        fun showOnly(filter: SpendFilter) = view.update { it.copy(filter = filter) }

        fun onResume() = view.update { it.copy(today = today()) }

        private fun today(): LocalDate = clock.now().toLocalDateTime(timeZone).date
    }
