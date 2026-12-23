package com.tally.ui.screens.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.core.money.Pence
import com.tally.core.time.Clock
import com.tally.domain.insight.DatedTransaction
import com.tally.domain.insight.firstOfMonth
import com.tally.domain.insight.inMonth
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource.NOTIFICATION
import com.tally.domain.notify.NotificationIngestPreferences
import com.tally.domain.repo.TransactionRepository
import com.tally.ui.model.SourceSpend
import com.tally.ui.model.monthAndYear
import com.tally.ui.model.sourceSpend
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject

/**
 * State for the Accounts tab. The app holds no bank account and no balance yet, so
 * the tab shows what was paid each way it does know, and says that no bank is connected.
 *
 * @property recording the app's own switch for Google Pay payments. The screen
 *   checks the phone's permission separately.
 */
data class AccountsUiState(
    val monthName: String = "",
    val sources: List<SourceSpend> = emptyList(),
    val recording: Boolean = false,
    val loaded: Boolean = false,
)

/** Builds [AccountsUiState] for the month of [today]. Pure, so it is unit-tested directly. */
internal fun accountsState(
    transactions: List<Transaction>,
    recording: Boolean,
    today: LocalDate,
    timeZone: TimeZone,
): AccountsUiState {
    val month =
        transactions
            .map { DatedTransaction(it, it.occurredAt.toLocalDateTime(timeZone).date) }
            .inMonth(today.firstOfMonth())
    val used = sourceSpend(month)
    val googlePay = used.find { it.source == NOTIFICATION } ?: SourceSpend(NOTIFICATION, 0, Pence.ZERO)
    return AccountsUiState(
        monthName = monthAndYear(today),
        // Google Pay is always there, because it is the one the app can record from.
        sources = listOf(googlePay) + used.filter { it.source != NOTIFICATION },
        recording = recording,
        loaded = true,
    )
}

/** Observes the ledger and the capture switch. [onResume] re-reads the date after midnight. */
@HiltViewModel
class AccountsViewModel
    @Inject
    constructor(
        transactionRepository: TransactionRepository,
        private val notificationIngestPreferences: NotificationIngestPreferences,
        private val clock: Clock,
    ) : ViewModel() {
        private val timeZone = TimeZone.currentSystemDefault()
        private val today = MutableStateFlow(clock.now().toLocalDateTime(timeZone).date)

        fun onResume() {
            today.value = clock.now().toLocalDateTime(timeZone).date
        }

        fun setRecording(enabled: Boolean) {
            viewModelScope.launch { notificationIngestPreferences.setEnabled(enabled) }
        }

        val uiState: StateFlow<AccountsUiState> =
            combine(
                transactionRepository.observeAll(),
                notificationIngestPreferences.enabled,
                today,
            ) { transactions, recording, date ->
                accountsState(transactions, recording, date, timeZone)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountsUiState())
    }
