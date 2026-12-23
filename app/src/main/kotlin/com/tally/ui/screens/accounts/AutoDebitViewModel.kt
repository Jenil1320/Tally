package com.tally.ui.screens.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.core.money.Pence
import com.tally.core.time.Clock
import com.tally.domain.autodebit.RecordAutoDebits
import com.tally.domain.category.MerchantRuleStore
import com.tally.domain.category.suggestCategory
import com.tally.domain.model.Account
import com.tally.domain.model.AutoDebit
import com.tally.domain.model.Category
import com.tally.domain.repo.AccountRepository
import com.tally.domain.repo.CategoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject

private const val MAX_PENCE = 9_999_999_99L // £9,999,999.99 cap

/**
 * State for the auto debit form. [saved] is the auto debit as it was loaded, or null for a new one.
 *
 * @property categoryChosen true once the user picks a category. Until then it follows the name.
 */
data class AutoDebitUiState(
    val amountPence: Long = 0,
    val name: String = "",
    val day: Int? = null,
    val accountId: String? = null,
    val categoryId: String? = null,
    val categoryChosen: Boolean = false,
    val paysCard: Boolean = false,
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val saved: AutoDebit? = null,
    val saving: Boolean = false,
) {
    val isEditing: Boolean get() = saved != null
    val account: Account? get() = accounts.find { it.id == accountId }
    val category: Category? get() = categories.find { it.id == categoryId }

    val hasChanges: Boolean
        get() =
            saved != null &&
                (
                    amountPence != saved.amount.value || name.trim() != saved.name || day != saved.day ||
                        accountId != saved.accountId || paysCard != saved.paysCard || categoryToSave != saved.categoryId
                )

    /** A card bill is not spending, so it has no category. */
    val categoryToSave: String? get() = categoryId.takeUnless { paysCard }

    val canSave: Boolean get() = amountPence > 0 && name.isNotBlank() && day != null && !saving
}

/** Drives the form that adds, changes or deletes one auto debit. */
@HiltViewModel
class AutoDebitViewModel
    @Inject
    constructor(
        private val accountRepository: AccountRepository,
        categoryRepository: CategoryRepository,
        private val merchantRuleStore: MerchantRuleStore,
        private val recordAutoDebits: RecordAutoDebits,
        private val clock: Clock,
    ) : ViewModel() {
        private val state = MutableStateFlow(AutoDebitUiState())
        val uiState = state.asStateFlow()

        private var learnedRules: Map<String, String> = emptyMap()
        private var started = false

        init {
            viewModelScope.launch { accountRepository.observeAccounts().collect { rows -> state.update { it.copy(accounts = rows) } } }
            viewModelScope.launch { categoryRepository.observeAll().collect { rows -> state.update { it.copy(categories = rows) } } }
            viewModelScope.launch { merchantRuleStore.rules.collect { learnedRules = it } }
        }

        /** Loads the auto debit [editingId], or leaves the form empty. Only the first call counts. */
        fun start(
            editingId: String?,
            onMissing: () -> Unit = {},
        ) {
            if (started) return
            started = true
            if (editingId == null) return
            viewModelScope.launch {
                val debit = accountRepository.observeAutoDebits().first().find { it.id == editingId } ?: return@launch onMissing()
                state.update {
                    it.copy(
                        amountPence = debit.amount.value,
                        name = debit.name,
                        day = debit.day,
                        accountId = debit.accountId,
                        categoryId = debit.categoryId,
                        categoryChosen = true,
                        paysCard = debit.paysCard,
                        saved = debit,
                    )
                }
            }
        }

        /** Applies one key of the keypad to the amount. */
        fun onAmount(edit: (Long) -> Long) = state.update { it.copy(amountPence = edit(it.amountPence).coerceAtMost(MAX_PENCE)) }

        fun onName(name: String) =
            state.update {
                val category = if (it.categoryChosen) it.categoryId else suggestCategory(name, it.categories, learnedRules)
                it.copy(name = name, categoryId = category)
            }

        fun onDay(day: Int) = state.update { it.copy(day = day) }

        fun onAccount(id: String) = state.update { it.copy(accountId = id) }

        fun onNewAccount(name: String) {
            viewModelScope.launch { onAccount(accountRepository.addAccount(name)) }
        }

        fun onCategory(id: String) = state.update { it.copy(categoryId = id, categoryChosen = true) }

        fun onPaysCard(paysCard: Boolean) = state.update { it.copy(paysCard = paysCard) }

        fun save(onSaved: () -> Unit) {
            val form = state.value
            val day = form.day
            if (!form.canSave || day == null) return
            state.update { it.copy(saving = true) }
            viewModelScope.launch {
                accountRepository.saveAutoDebit(
                    AutoDebit(
                        id = form.saved?.id.orEmpty(),
                        name = form.name.trim(),
                        amount = Pence(form.amountPence),
                        day = day,
                        accountId = form.accountId,
                        categoryId = form.categoryToSave,
                        paysCard = form.paysCard,
                        startsOn = form.saved?.startsOn ?: clock.now().toLocalDateTime(TimeZone.currentSystemDefault()).date,
                    ),
                )
                // It can be due today.
                recordAutoDebits()
                onSaved()
            }
        }

        fun delete(onDone: () -> Unit) {
            val id = state.value.saved?.id ?: return
            if (state.value.saving) return
            state.update { it.copy(saving = true) }
            viewModelScope.launch {
                accountRepository.deleteAutoDebit(id)
                onDone()
            }
        }
    }
