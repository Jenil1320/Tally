package com.tally.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.domain.repo.TransactionRepository
import com.tally.ui.screens.add.DeletedPayment
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Holds the payment that was just deleted, so the app can offer to put it back on any screen. */
@HiltViewModel
class UndoViewModel
    @Inject
    constructor(
        private val transactionRepository: TransactionRepository,
    ) : ViewModel() {
        private val _deleted = MutableStateFlow<DeletedPayment?>(null)
        val deleted = _deleted.asStateFlow()

        fun onDeleted(payment: DeletedPayment) {
            _deleted.value = payment
        }

        fun undo() {
            val payment = _deleted.value ?: return
            _deleted.value = null
            viewModelScope.launch { transactionRepository.restore(payment.id) }
        }

        fun dismiss() {
            _deleted.value = null
        }
    }
