package com.tally.ui.screens.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.core.money.Pence
import com.tally.core.time.Clock
import com.tally.domain.insight.DatedTransaction
import com.tally.domain.insight.firstOfMonth
import com.tally.domain.insight.inMonth
import com.tally.domain.model.Account
import com.tally.domain.model.AutoDebit
import com.tally.domain.model.Category
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource.NOTIFICATION
import com.tally.domain.notify.NotificationIngestPreferences
import com.tally.domain.repo.AccountRepository
import com.tally.domain.repo.CategoryRepository
import com.tally.domain.repo.TransactionRepository
import com.tally.ui.model.SourceSpend
import com.tally.ui.model.dayLabel
import com.tally.ui.model.inWords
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

/** An account the user typed in. [note] says what leaves it each month. */
data class AccountRow(
    val id: String,
    val name: String,
    val note: String,
)

data class AutoDebitRow(
    val id: String,
    val name: String,
    val amount: Pence,
    val colorIndex: Int?,
    val paysCard: Boolean,
    val note: String,
)

/**
 * State for the Accounts tab: the accounts the user typed in, what leaves them by
 * itself, and what was paid each way. The app knows no balance, so it shows none.
 *
 * @property autoDebits the soonest first.
 * @property recording the app's own switch for Google Pay payments. The screen
 *   checks the phone's permission separately.
 */
data class AccountsUiState(
    val monthName: String = "",
    val accounts: List<AccountRow> = emptyList(),
    val autoDebits: List<AutoDebitRow> = emptyList(),
    val sources: List<SourceSpend> = emptyList(),
    val recording: Boolean = false,
    val loaded: Boolean = false,
)

/** Builds [AccountsUiState] for the month of [today]. Pure, so it is unit-tested directly. */
internal fun accountsState(
    transactions: List<Transaction>,
    accounts: List<Account>,
    autoDebits: List<AutoDebit>,
    categories: List<Category>,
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
        accounts =
            accounts.map {
                    account ->
                AccountRow(account.id, account.name, leaving(autoDebits.filter { it.accountId == account.id }))
            },
        autoDebits =
            autoDebits.sortedBy { it.nextDate(today) }.map { debit ->
                AutoDebitRow(
                    id = debit.id,
                    name = debit.name,
                    amount = debit.amount,
                    colorIndex = categories.find { it.id == debit.categoryId }?.colorIndex,
                    paysCard = debit.paysCard,
                    note =
                        listOfNotNull(
                            dayLabel(debit.nextDate(today), today),
                            accounts.find { it.id == debit.accountId }?.name,
                        ).joinToString(", "),
                )
            },
        // Google Pay is always there, because it is the one the app can record from.
        sources = listOf(googlePay) + used.filter { it.source != NOTIFICATION },
        recording = recording,
        loaded = true,
    )
}

/** "2 auto debits, £1,480 a month". */
private fun leaving(autoDebits: List<AutoDebit>): String {
    if (autoDebits.isEmpty()) return "No auto debits"
    val total = Pence(autoDebits.sumOf { it.amount.value }).inWords()
    return "${autoDebits.size} auto ${if (autoDebits.size == 1) "debit" else "debits"}, $total a month"
}

/** Observes the ledger and the capture switch. [onResume] re-reads the date after midnight. */
@HiltViewModel
class AccountsViewModel
    @Inject
    constructor(
        transactionRepository: TransactionRepository,
        categoryRepository: CategoryRepository,
        private val accountRepository: AccountRepository,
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

        /** Adds an account, or renames the one with this [id]. */
        fun saveAccount(
            id: String?,
            name: String,
        ) {
            viewModelScope.launch {
                if (id == null) accountRepository.addAccount(name) else accountRepository.renameAccount(id, name)
            }
        }

        fun deleteAccount(id: String) {
            viewModelScope.launch { accountRepository.deleteAccount(id) }
        }

        private val typedIn =
            combine(
                accountRepository.observeAccounts(),
                accountRepository.observeAutoDebits(),
                categoryRepository.observeAll(),
                ::Triple,
            )

        val uiState: StateFlow<AccountsUiState> =
            combine(
                transactionRepository.observeAll(),
                typedIn,
                notificationIngestPreferences.enabled,
                today,
            ) { transactions, (accounts, autoDebits, categories), recording, date ->
                accountsState(transactions, accounts, autoDebits, categories, recording, date, timeZone)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountsUiState())
    }
