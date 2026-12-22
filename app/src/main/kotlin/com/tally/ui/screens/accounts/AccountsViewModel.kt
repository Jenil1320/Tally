package com.tally.ui.screens.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.core.money.Pence
import com.tally.core.time.Clock
import com.tally.domain.insight.DatedTransaction
import com.tally.domain.insight.firstOfMonth
import com.tally.domain.insight.inMonth
import com.tally.domain.insight.total
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource
import com.tally.domain.notify.NotificationIngestPreferences
import com.tally.domain.repo.TransactionRepository
import com.tally.ui.model.monthName
import com.tally.ui.model.paymentCount
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject

/**
 * State for the Accounts tab. The app holds no bank account and no balance yet,
 * so the tab shows the one source it does have, Google Pay, and says plainly that
 * no bank is connected.
 */
data class AccountsUiState(
    val googlePayTotal: Pence = Pence.ZERO,
    val sentence: String = "",
    val captureEnabled: Boolean = false,
    val loaded: Boolean = false,
)

/** Builds [AccountsUiState] for the month of [today]. Pure, so it is unit-tested directly. */
internal fun accountsState(
    transactions: List<Transaction>,
    captureEnabled: Boolean,
    today: LocalDate,
    timeZone: TimeZone,
): AccountsUiState {
    val googlePay =
        transactions
            .filter { it.source == TransactionSource.NOTIFICATION }
            .map { DatedTransaction(it, it.occurredAt.toLocalDateTime(timeZone).date) }
            .inMonth(today.firstOfMonth())
    val month = monthName(today)
    return AccountsUiState(
        googlePayTotal = googlePay.total(),
        sentence =
            if (googlePay.isEmpty()) {
                "Nothing paid with Google Pay in $month yet."
            } else {
                "Paid with Google Pay in $month, in ${paymentCount(googlePay.size)}."
            },
        captureEnabled = captureEnabled,
        loaded = true,
    )
}

/** Observes the ledger and the capture switch. [onResume] re-reads the date after midnight. */
@HiltViewModel
class AccountsViewModel
    @Inject
    constructor(
        transactionRepository: TransactionRepository,
        notificationIngestPreferences: NotificationIngestPreferences,
        private val clock: Clock,
    ) : ViewModel() {
        private val timeZone = TimeZone.currentSystemDefault()
        private val today = MutableStateFlow(clock.now().toLocalDateTime(timeZone).date)

        fun onResume() {
            today.value = clock.now().toLocalDateTime(timeZone).date
        }

        val uiState: StateFlow<AccountsUiState> =
            combine(
                transactionRepository.observeAll(),
                notificationIngestPreferences.enabled,
                today,
            ) { transactions, captureEnabled, date ->
                accountsState(transactions, captureEnabled, date, timeZone)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountsUiState())
    }
