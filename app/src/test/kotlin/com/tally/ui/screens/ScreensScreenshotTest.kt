package com.tally.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.tally.core.money.Pence
import com.tally.domain.insight.Period
import com.tally.domain.insight.PeriodUnit
import com.tally.domain.model.AutoDebit
import com.tally.domain.model.Category
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource
import com.tally.ui.components.TBarItem
import com.tally.ui.components.TBottomBar
import com.tally.ui.components.TScreen
import com.tally.ui.components.TSheetBody
import com.tally.ui.components.TUndoBar
import com.tally.ui.model.AmountPart
import com.tally.ui.model.AmountTyping
import com.tally.ui.model.toRowUi
import com.tally.ui.navigation.topLevelDestinations
import com.tally.ui.screens.add.AddUiState
import com.tally.ui.screens.add.PaymentActions
import com.tally.ui.screens.add.PaymentContent
import com.tally.ui.screens.home.HomeActions
import com.tally.ui.screens.home.HomeContent
import com.tally.ui.screens.home.homeState
import com.tally.ui.screens.insights.DatesPicker
import com.tally.ui.screens.insights.InsightsActions
import com.tally.ui.screens.insights.InsightsContent
import com.tally.ui.screens.insights.InsightsView
import com.tally.ui.screens.insights.NumbersList
import com.tally.ui.screens.insights.RunningChart
import com.tally.ui.screens.insights.SpendBy
import com.tally.ui.screens.insights.SpendFilter
import com.tally.ui.screens.insights.insightsState
import com.tally.ui.screens.recurring.AutoDebitActions
import com.tally.ui.screens.recurring.AutoDebitContent
import com.tally.ui.screens.recurring.AutoDebitUiState
import com.tally.ui.screens.recurring.DayGrid
import com.tally.ui.screens.recurring.RecurringContent
import com.tally.ui.screens.recurring.YearDate
import com.tally.ui.screens.recurring.recurringState
import com.tally.ui.screens.settings.AutoBackupActions
import com.tally.ui.screens.settings.AutoBackupContent
import com.tally.ui.screens.settings.AutoBackupUiState
import com.tally.ui.screens.settings.BackupContent
import com.tally.ui.screens.settings.BackupUiState
import com.tally.ui.screens.settings.CategoryLimitRow
import com.tally.ui.screens.settings.LimitEditor
import com.tally.ui.screens.settings.SettingsActions
import com.tally.ui.screens.settings.SettingsContent
import com.tally.ui.screens.settings.SettingsUiState
import com.tally.ui.screens.settings.ThemeList
import com.tally.ui.screens.transactions.ActivityActions
import com.tally.ui.screens.transactions.TransactionDay
import com.tally.ui.screens.transactions.TransactionsContent
import com.tally.ui.screens.transactions.TransactionsUiState
import com.tally.ui.theme.TallyTheme
import com.tally.ui.theme.ThemeChoice
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.Rule
import org.junit.Test

/**
 * Whole-screen goldens in the light and the dark theme, with the bottom bar, so the
 * layout reads as the user sees it. The states come from the real state builders over
 * one sample month, so a change in wording or arithmetic shows here too. Look at the
 * PNGs when the design changes; a diff here is a visible change to a screen.
 */
class ScreensScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6)

    private val limits = mapOf("gro" to Pence(25_000), "eat" to Pence(12_000), "trn" to Pence(15_000))

    private fun homeOf(
        transactions: List<Transaction> = sampleLedger,
        limits: Map<String, Pence> = this.limits,
    ) = homeState(transactions, sampleCategories, limits, sampleToday, TimeZone.UTC)

    private fun insightsOf(
        by: SpendBy = SpendBy.Categories,
        filter: SpendFilter = SpendFilter.All,
        unit: PeriodUnit = PeriodUnit.Month,
    ) = insightsState(
        sampleLedger,
        sampleCategories,
        limits,
        InsightsView(Period.of(unit, sampleToday), sampleToday, filter, by),
        TimeZone.UTC,
    )

    /** Tall enough to show the whole tab without a scroll. */
    private fun tallScreen(fontScale: Float = 1f) =
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_6.copy(screenHeight = if (fontScale > 1f) 9_000 else 6_800, fontScale = fontScale))

    /** [selected] is null for a screen without the bottom bar. */
    private fun inBothThemes(
        selected: Int?,
        content: @Composable BoxScope.() -> Unit,
    ) {
        paparazzi.snapshot(name = "light") { Frame(selected, dark = false, content = content) }
        paparazzi.snapshot(name = "dark") { Frame(selected, dark = true, content = content) }
    }

    /** The size and text of the owner's phone. */
    private fun onItsSide() =
        paparazzi.unsafeUpdateConfig(
            DeviceConfig.PIXEL_6.copy(
                orientation = ScreenOrientation.LANDSCAPE,
                density = Density.create(356),
                fontScale = 1.15f,
            ),
        )

    private fun largestText() = paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_6.copy(fontScale = 2f))

    @Test
    fun home() = inBothThemes(selected = 0) { HomeContent(homeOf(), accessGranted = true, actions = HomeActions()) }

    @Test
    fun homeFirstUse() = inBothThemes(selected = 0) { HomeContent(homeOf(emptyList()), accessGranted = false, actions = HomeActions()) }

    @Test
    fun homeWithNoLimits() =
        paparazzi.snapshot {
            Frame(selected = 0) { HomeContent(homeOf(limits = emptyMap()), accessGranted = true, actions = HomeActions()) }
        }

    @Test
    fun homeLargestText() {
        largestText()
        paparazzi.snapshot { Frame(selected = 0) { HomeContent(homeOf(), accessGranted = true, actions = HomeActions()) } }
    }

    @Test
    fun activity() = inBothThemes(selected = 1) { TransactionsContent(sampleActivity, ActivityActions()) }

    @Test
    fun activityAfterDelete() =
        inBothThemes(selected = 1) {
            TransactionsContent(sampleActivity.copy(days = sampleActivity.days.filter { it.label != "Yesterday" }), ActivityActions())
            TUndoBar(
                message = "Fabric, £27.50 deleted",
                onUndo = {},
                modifier = Modifier.align(Alignment.BottomCenter).padding(TallyTheme.spacing.screen),
            )
        }

    @Test
    fun activitySearchWithNoMatch() =
        paparazzi.snapshot {
            Frame(selected = 1) { TransactionsContent(TransactionsUiState(query = "Tesco", loaded = true), ActivityActions()) }
        }

    @Test
    fun activityLargestText() {
        largestText()
        paparazzi.snapshot { Frame(selected = 1) { TransactionsContent(sampleActivity, ActivityActions()) } }
    }

    @Test
    fun recurring() = inBothThemes(selected = 2) { RecurringContent(sampleRecurring, onOpen = {}) }

    @Test
    fun recurringFirstUse() = inBothThemes(selected = 2) { RecurringContent(sampleRecurring.copy(groups = emptyList()), onOpen = {}) }

    @Test
    fun recurringLargestText() {
        largestText()
        paparazzi.snapshot { Frame(selected = 2) { RecurringContent(sampleRecurring, onOpen = {}) } }
    }

    @Test
    fun autoDebitNew() =
        inBothThemes(selected = null) {
            AutoDebitContent(AutoDebitUiState(categories = sampleCategories), AutoDebitActions())
        }

    @Test
    fun autoDebitPence() =
        inBothThemes(selected = null) {
            val typing = AmountTyping(AmountPart.Pence, typed = 1)
            AutoDebitContent(AutoDebitUiState(amountPence = 1_250, typing = typing, name = "Gym", day = 5), AutoDebitActions())
        }

    /** The keypad must leave the amount and the name in view. */
    @Test
    fun autoDebitOnItsSide() {
        onItsSide()
        paparazzi.snapshot {
            Frame(selected = null) {
                AutoDebitContent(AutoDebitUiState(categories = sampleCategories), AutoDebitActions())
            }
        }
    }

    @Test
    fun paymentOnItsSide() {
        onItsSide()
        paparazzi.snapshot { Frame(selected = null) { PaymentContent(AddUiState(categories = sampleCategories), PaymentActions()) } }
    }

    @Test
    fun autoDebitSaved() = inBothThemes(selected = null) { AutoDebitContent(formOf(sampleAutoDebits.first()), AutoDebitActions()) }

    @Test
    fun autoDebitYearly() =
        inBothThemes(selected = null) { AutoDebitContent(formOf(sampleAutoDebits[2]).copy(name = "Google Cloud 1"), AutoDebitActions()) }

    @Test
    fun autoDebitCardBill() = inBothThemes(selected = null) { AutoDebitContent(formOf(sampleAutoDebits.last()), AutoDebitActions()) }

    @Test
    fun autoDebitDay() =
        inBothThemes(selected = null) {
            TSheetBody(title = "Day of the month") { DayGrid(selected = 1, days = 31, onPick = {}) }
        }

    @Test
    fun autoDebitDate() =
        inBothThemes(selected = null) {
            TSheetBody(title = "Date each year") { YearDate(month = 12, day = 20, onMonth = {}, onDay = {}, onDone = {}) }
        }

    private fun formOf(debit: AutoDebit) =
        AutoDebitUiState(
            amountPence = debit.amount.value,
            name = debit.name,
            day = debit.day,
            month = debit.month,
            yearly = debit.month != null,
            categoryId = debit.categoryId,
            paysCard = debit.paysCard,
            categories = sampleCategories,
            saved = debit,
        )

    @Test
    fun homeNotRecording() {
        paparazzi.snapshot { Frame(selected = 0) { HomeContent(homeOf(), accessGranted = false, actions = HomeActions()) } }
    }

    @Test
    fun insights() = inBothThemes(selected = 3) { InsightsContent(insightsOf(), InsightsActions()) }

    @Test
    fun insightsWhole() {
        tallScreen()
        inBothThemes(selected = 3) { InsightsContent(insightsOf(filter = SpendFilter.WithoutBills), InsightsActions()) }
    }

    @Test
    fun insightsOneCategory() =
        inBothThemes(selected = 3) { InsightsContent(insightsOf(SpendBy.Shops, SpendFilter.Of("eat")), InsightsActions()) }

    @Test
    fun insightsCustom() {
        val period = Period(PeriodUnit.Custom, LocalDate(2026, 10, 5), LocalDate(2026, 10, 21))
        val view = InsightsView(period, sampleToday, SpendFilter.Of(sampleCategories.take(2).map { it.id }.toSet()))
        val state = insightsState(sampleLedger, sampleCategories, limits, view, TimeZone.UTC)
        inBothThemes(selected = 3) { InsightsContent(state, InsightsActions()) }
    }

    @Test
    fun insightsYear() {
        tallScreen()
        paparazzi.snapshot { Frame(selected = 3) { InsightsContent(insightsOf(SpendBy.Shops, unit = PeriodUnit.Year), InsightsActions()) } }
    }

    @Test
    fun insightsLargestText() {
        tallScreen(fontScale = 2f)
        paparazzi.snapshot { Frame(selected = 3) { InsightsContent(insightsOf(), InsightsActions()) } }
    }

    @Test
    fun insightsRunningTotal() =
        inBothThemes(selected = null) {
            val state = insightsOf(filter = SpendFilter.WithoutBills)
            TScreen { RunningChart(checkNotNull(state.chart), selected = 11, onSelect = {}) }
        }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun insightsDates() =
        inBothThemes(selected = null) {
            val state =
                rememberDateRangePickerState(
                    initialSelectedStartDateMillis = Instant.parse("2026-10-05T00:00:00Z").toEpochMilliseconds(),
                    initialSelectedEndDateMillis = Instant.parse("2026-10-21T00:00:00Z").toEpochMilliseconds(),
                )
            DatesPicker(state = state)
        }

    @Test
    fun insightsNumbers() =
        paparazzi.snapshot {
            Frame(selected = null) { TSheetBody(title = "Spending over time") { NumbersList(checkNotNull(insightsOf().chart)) } }
        }

    @Test
    fun settings() {
        val state =
            SettingsUiState(
                captureEnabled = true,
                limitRows = sampleCategories.map { CategoryLimitRow(it.id, it.name, it.colorIndex, limits[it.id]) },
                loaded = true,
            )
        inBothThemes(selected = null) { SettingsContent(state, accessGranted = true, actions = SettingsActions()) }
    }

    @Test
    fun limitSheet() =
        inBothThemes(selected = null) {
            TSheetBody(title = "Groceries limit") { LimitEditor(limit = Pence(25_000), onDone = {}) }
        }

    @Test
    fun backupSheet() =
        inBothThemes(selected = null) {
            TSheetBody(title = "Export or import data") {
                BackupContent(state = BackupUiState(message = "Saved 39 payments."), onExport = {}, onImport = {})
            }
        }

    @Test
    fun autoBackupOff() =
        inBothThemes(selected = null) {
            TSheetBody(title = "Automatic backup") { AutoBackupContent(AutoBackupUiState(loaded = true), AutoBackupActions()) }
        }

    @Test
    fun autoBackupOn() =
        inBothThemes(selected = null) {
            val state = AutoBackupUiState(loaded = true, lastBackup = "Today, 03:00")
            TSheetBody(title = "Automatic backup") { AutoBackupContent(state, AutoBackupActions()) }
        }

    @Test
    fun backupSheetLocked() =
        inBothThemes(selected = null) {
            val state = BackupUiState(message = "Type the password of this backup.", locked = "file")
            TSheetBody(title = "Export or import data") { BackupContent(state = state, onExport = {}, onImport = {}) }
        }

    @Test
    fun themeSheet() =
        paparazzi.snapshot {
            Frame(selected = null) { TSheetBody(title = "Theme") { ThemeList(selected = ThemeChoice.Phone, onPick = {}) } }
        }
}

/** A phone screen in one theme. [selected] is null for a screen without the bottom bar. */
@Composable
internal fun Frame(
    selected: Int?,
    dark: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    TallyTheme(dark = dark, reduceMotion = true) {
        Column(modifier = Modifier.fillMaxSize().background(TallyTheme.colors.ground).statusBarsPadding()) {
            Box(modifier = Modifier.weight(1f)) { content() }
            if (selected != null) {
                TBottomBar(
                    items = topLevelDestinations.map { TBarItem(it.label, it.icon) },
                    selectedIndex = selected,
                    onSelect = {},
                )
            }
        }
    }
}

internal val sampleCategories =
    listOf(
        Category("gro", "Groceries", 0, true, 0),
        Category("eat", "Eating out", 1, true, 1),
        Category("trn", "Transport", 2, true, 2),
        Category("ent", "Entertainment", 6, true, 3),
        Category("rent", "Rent", 9, true, 4),
    )

internal val sampleToday = LocalDate(2026, 10, 21)

private fun sample(
    day: Int,
    merchant: String,
    amount: Long,
    categoryId: String,
    source: TransactionSource = TransactionSource.NOTIFICATION,
    myShare: Long? = null,
    month: Int = 10,
): Transaction {
    val at = Instant.parse("2026-%02d-%02dT18:42:00Z".format(month, day))
    return Transaction("$month-$day-$merchant", Pence(amount), merchant, null, categoryId, at, at, source, myShare?.let(::Pence))
}

internal val sampleLedger: List<Transaction> =
    buildList {
        add(sample(21, "Dishoom Shoreditch", 3_840, "eat", myShare = 1_920))
        add(sample(21, "Sainsbury's Local", 1_265, "gro"))
        add(sample(21, "TfL contactless", 640, "trn"))
        add(sample(20, "Fabric", 2_750, "ent"))
        add(sample(19, "Pastelaria Aloma", 412, "eat"))
        for (day in 18 downTo 2) {
            add(sample(day, "TfL contactless", 580, "trn"))
            if (day % 2 == 0) add(sample(day, "Sainsbury's Local", 1_430, "gro"))
            if (day % 3 == 0) add(sample(day, "Pizza Pilgrims", 1_790, "eat"))
        }
        add(sample(1, "Rent", 145_000, "rent", TransactionSource.MANUAL))
        add(sample(1, "Market", 1_200, "gro", TransactionSource.MANUAL))
        add(sample(12, "Rent", 145_000, "rent", TransactionSource.MANUAL, month = 9))
        add(sample(9, "Sainsbury's Local", 40_000, "gro", month = 9))
    }

private val sampleAutoDebits =
    listOf(
        AutoDebit("d1", "Rent", Pence(145_000), 1, null, "rent", paysCard = false, startsOn = sampleToday),
        AutoDebit("d2", "Netflix", Pence(1_299), 28, null, "ent", paysCard = false, startsOn = sampleToday),
        AutoDebit("d3", "Google Cloud", Pence(9_600), 20, null, "ent", paysCard = false, startsOn = sampleToday, month = 12),
        AutoDebit("d4", "Amex bill", Pence(32_000), 31, null, null, paysCard = true, startsOn = sampleToday),
    )

private val sampleRecurring = recurringState(sampleAutoDebits, sampleCategories, sampleToday)

private val sampleActivity =
    sampleLedger.map { payment -> payment.toRowUi(sampleCategories.find { it.id == payment.categoryId }) }.let { rows ->
        TransactionsUiState(
            days =
                listOf(
                    TransactionDay("2026-10-21", "Today", Pence(5_745), rows.take(3)),
                    TransactionDay("2026-10-20", "Yesterday", Pence(2_750), rows.subList(3, 4)),
                    TransactionDay(
                        "2026-10-19",
                        "Monday 19 October",
                        Pence(412),
                        listOf(
                            rows[4],
                            rows[4].copy(id = "w", merchant = "Paul", colorIndex = null, unconverted = "EUR 12.50"),
                        ),
                    ),
                ),
            loaded = true,
        )
    }
