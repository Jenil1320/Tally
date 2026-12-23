package com.tally.fakes

import com.tally.domain.model.Account
import com.tally.domain.model.AutoDebit
import com.tally.domain.repo.AccountRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [AccountRepository]. */
class FakeAccountRepository(
    accounts: List<Account> = emptyList(),
    autoDebits: List<AutoDebit> = emptyList(),
) : AccountRepository {
    val accounts = MutableStateFlow(accounts)
    val autoDebits = MutableStateFlow(autoDebits)

    override fun observeAccounts() = accounts

    override suspend fun addAccount(name: String): String {
        val id = "account${accounts.value.size}"
        accounts.value += Account(id, name)
        return id
    }

    override suspend fun renameAccount(
        id: String,
        name: String,
    ) {
        accounts.value = accounts.value.map { if (it.id == id) it.copy(name = name) else it }
    }

    override suspend fun deleteAccount(id: String) {
        accounts.value = accounts.value.filterNot { it.id == id }
    }

    override fun observeAutoDebits() = autoDebits

    override suspend fun saveAutoDebit(debit: AutoDebit) {
        val id = debit.id.ifBlank { "debit${autoDebits.value.size}" }
        autoDebits.value = autoDebits.value.filterNot { it.id == id } + debit.copy(id = id)
    }

    override suspend fun deleteAutoDebit(id: String) {
        autoDebits.value = autoDebits.value.filterNot { it.id == id }
    }
}
