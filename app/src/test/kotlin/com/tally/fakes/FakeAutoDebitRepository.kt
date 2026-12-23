package com.tally.fakes

import com.tally.domain.model.AutoDebit
import com.tally.domain.repo.AutoDebitRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [AutoDebitRepository]. */
class FakeAutoDebitRepository(
    autoDebits: List<AutoDebit> = emptyList(),
) : AutoDebitRepository {
    val autoDebits = MutableStateFlow(autoDebits)

    override fun observeAutoDebits() = autoDebits

    override suspend fun saveAutoDebit(debit: AutoDebit) {
        val id = debit.id.ifBlank { "debit${autoDebits.value.size}" }
        autoDebits.value = autoDebits.value.filterNot { it.id == id } + debit.copy(id = id)
    }

    override suspend fun deleteAutoDebit(id: String) {
        autoDebits.value = autoDebits.value.filterNot { it.id == id }
    }
}
