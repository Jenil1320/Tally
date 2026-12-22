package com.tally.ui.screens.add

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.tally.domain.model.Category
import com.tally.domain.model.TransactionSource
import com.tally.ui.components.TSheetBody
import com.tally.ui.screens.Frame
import org.junit.Rule
import org.junit.Test

/**
 * Goldens for the payment screen in its main states: a new payment, an Eating out one
 * with a share being typed, and a saved payment. They use a real phone height, because
 * the keypad and Save must stay on it.
 */
class PaymentScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6)

    private val categories =
        listOf(
            Category("gro", "Groceries", 0, true, 0),
            Category("eat", "Eating out", 1, true, 1),
            Category("trn", "Transport", 2, true, 2),
            Category("shp", "Shopping", 3, true, 3),
            Category("bil", "Bills", 4, true, 4),
            Category("hea", "Health", 5, true, 5),
            Category("ent", "Entertainment", 6, true, 6),
            Category("hom", "Home", 7, true, 7),
            Category("oth", "Other", 8, true, 8),
            Category("ren", "Rent", 9, true, 9),
            Category("sub", "Subscriptions", 10, true, 10),
        )

    private val newPayment =
        AddUiState(
            amountPence = 1265,
            merchant = "Sainsbury's Local",
            categories = categories,
            selectedCategoryId = "gro",
            occurredAtLabel = "Today, 21:08",
        )

    private val savedPayment =
        AddUiState(
            amountPence = 3840,
            merchant = "Dishoom Shoreditch",
            categories = categories,
            selectedCategoryId = "eat",
            shareChoice = ShareChoice.Half,
            occurredAtLabel = "Today, 21:08",
            editingId = "t1",
            source = TransactionSource.NOTIFICATION,
        )

    private fun inBothThemes(content: @Composable () -> Unit) {
        paparazzi.snapshot(name = "light") { Frame(selected = null, dark = false) { content() } }
        paparazzi.snapshot(name = "dark") { Frame(selected = null, dark = true) { content() } }
    }

    private fun inLight(state: AddUiState) =
        paparazzi.snapshot { Frame(selected = null) { PaymentContent(state = state, actions = PaymentActions()) } }

    @Test
    fun newEmpty() = inLight(AddUiState(categories = categories, selectedCategoryId = "gro", occurredAtLabel = "Today, 21:08"))

    @Test
    fun newPayment() = inBothThemes { PaymentContent(state = newPayment, actions = PaymentActions()) }

    @Test
    fun newPaymentLargestText() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_6.copy(fontScale = 2f))
        inLight(newPayment)
    }

    @Test
    fun shareBeingTyped() =
        inLight(
            newPayment.copy(
                amountPence = 6000,
                merchant = "Pizza Pilgrims",
                selectedCategoryId = "eat",
                shareChoice = ShareChoice.Custom,
                customSharePence = 1725,
                activeField = AmountField.Share,
            ),
        )

    @Test
    fun savedPayment() = inBothThemes { PaymentContent(state = savedPayment, actions = PaymentActions()) }

    @Test
    fun savedPaymentLargestText() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_6.copy(fontScale = 2f))
        inLight(savedPayment)
    }

    @Test
    fun savedPaymentChanged() = inLight(savedPayment.copy(saved = savedPayment.toDraft(), note = "Birthday"))

    @Test
    fun savedPaymentWithNoCategory() = inLight(savedPayment.copy(selectedCategoryId = null))

    @Test
    fun categorySheet() =
        inBothThemes { TSheetBody(title = "Category") { CategoryList(categories = categories, selectedId = "eat", onPick = {}) } }
}
