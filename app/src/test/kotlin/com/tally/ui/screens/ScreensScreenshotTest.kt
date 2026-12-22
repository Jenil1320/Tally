package com.tally.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.tally.core.money.Pence
import com.tally.domain.model.Category
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource
import com.tally.ui.components.TBarItem
import com.tally.ui.components.TBottomBar
import com.tally.ui.navigation.topLevelDestinations
import com.tally.ui.screens.accounts.AccountsContent
import com.tally.ui.screens.accounts.accountsState
import com.tally.ui.screens.home.HomeContent
import com.tally.ui.screens.home.homeState
import com.tally.ui.screens.report.CategoryPick
import com.tally.ui.screens.report.ReportContent
import com.tally.ui.screens.report.ReportView
import com.tally.ui.screens.report.reportState
import com.tally.ui.screens.settings.CategoryLimitRow
import com.tally.ui.screens.settings.SettingsActions
import com.tally.ui.screens.settings.SettingsContent
import com.tally.ui.screens.settings.SettingsUiState
import com.tally.ui.screens.transactions.ActivityActions
import com.tally.ui.screens.transactions.TransactionDay
import com.tally.ui.screens.transactions.TransactionsContent
import com.tally.ui.screens.transactions.TransactionsUiState
import com.tally.ui.theme.TallyTheme
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.Rule
import org.junit.Test

/**
 * Whole-screen goldens, with the bottom bar so the layout reads as the user sees
 * it. The states come from the real state builders over one sample month, so a
 * wording or arithmetic change shows here too. Look at the PNGs when the design
 * changes; a diff here is a visible change to a screen.
 */
class ScreensScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6)

    private fun homeOf(transactions: List<Transaction> = sampleLedger) =
        homeState(
            transactions,
            sampleCategories,
            sampleToday,
            TimeZone.UTC,
        )

    private fun reportOf(pick: CategoryPick? = null) =
        reportState(
            sampleLedger,
            sampleCategories,
            limits = mapOf("eat" to Pence(12_000), "gro" to Pence(25_000)),
            view = ReportView(LocalDate(2026, 10, 1), sampleToday, pick),
            timeZone = TimeZone.UTC,
        )

    @Test
    fun home() = paparazzi.snapshot { Frame(selected = 0) { HomeContent(homeOf(), {}, {}, {}) } }

    @Test
    fun homeEmpty() = paparazzi.snapshot { Frame(selected = 0) { HomeContent(homeOf(emptyList()), {}, {}, {}) } }

    @Test
    fun homeLargeFont() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_4A.copy(fontScale = 1.5f))
        paparazzi.snapshot { Frame(selected = 0) { HomeContent(homeOf(), {}, {}, {}) } }
    }

    @Test
    fun activity() = paparazzi.snapshot { Frame(selected = 1) { TransactionsContent(sampleActivity, ActivityActions()) } }

    @Test
    fun activitySearchWithNoMatch() =
        paparazzi.snapshot {
            Frame(selected = 1) { TransactionsContent(TransactionsUiState(query = "Tesco", loaded = true), ActivityActions()) }
        }

    @Test
    fun accounts() =
        paparazzi.snapshot {
            Frame(selected = 2) {
                AccountsContent(accountsState(sampleLedger, true, sampleToday, TimeZone.UTC), accessGranted = true, onOpenSettings = {})
            }
        }

    @Test
    fun accountsNeedsAccess() =
        paparazzi.snapshot {
            Frame(selected = 2) {
                AccountsContent(accountsState(sampleLedger, true, sampleToday, TimeZone.UTC), accessGranted = false, onOpenSettings = {})
            }
        }

    @Test
    fun report() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_6.copy(screenHeight = 3000))
        paparazzi.snapshot { Frame(selected = 3) { ReportContent(reportOf(), {}, {}, {}) } }
    }

    @Test
    fun reportOneCategory() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_6.copy(screenHeight = 3000))
        paparazzi.snapshot { Frame(selected = 3) { ReportContent(reportOf(CategoryPick("eat")), {}, {}, {}) } }
    }

    @Test
    fun settings() {
        val state =
            SettingsUiState(
                captureEnabled = true,
                limitRows =
                    sampleCategories.map {
                        CategoryLimitRow(it.id, it.name, it.colorIndex, if (it.id == "eat") "120" else "")
                    },
                loaded = true,
            )
        paparazzi.snapshot { Frame(selected = null) { SettingsContent(state, accessGranted = false, actions = SettingsActions()) } }
    }
}

/** [selected] is null for a screen without the bottom bar. */
@Composable
internal fun Frame(
    selected: Int?,
    content: @Composable () -> Unit,
) {
    TallyTheme(reduceMotion = true) {
        Column(modifier = Modifier.fillMaxSize().background(TallyTheme.colors.bg0).statusBarsPadding()) {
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

private val sampleToday = LocalDate(2026, 10, 21)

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

private val sampleLedger: List<Transaction> =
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

private val sampleActivity =
    homeState(sampleLedger, sampleCategories, sampleToday, TimeZone.UTC).recent.map {
        // Activity shows the time, because the day is in the group title.
        it.copy(subtitle = it.subtitle.replaceAfter(", ", "18:42"))
    }.let { rows ->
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
                            rows[4].copy(original = "EUR 4.80"),
                            rows[4].copy(id = "w", merchant = "Paul", original = "EUR 12.50", awaitingRate = true),
                        ),
                    ),
                ),
            loaded = true,
        )
    }
