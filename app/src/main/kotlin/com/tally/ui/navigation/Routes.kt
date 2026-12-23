package com.tally.ui.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import com.tally.ui.components.TIcons
import kotlinx.serialization.Serializable

/**
 * Type-safe navigation routes (ARCHITECTURE §2). Each destination is a
 * `@Serializable` object so `navigate(...)` and `composable<...>` are checked by
 * the compiler: no string routes.
 *
 * The four [topLevelDestinations] are the bottom-bar tabs. [Settings], [Payment]
 * and [AutoDebitForm] open over a tab, without the bottom bar.
 */
@Serializable object Home

/** The tab the user sees as "Activity". */
@Serializable object Transactions

@Serializable object Recurring

@Serializable object Insights

@Serializable object Settings

/** One payment. With no [id] it adds a new one. */
@Serializable data class Payment(val id: String? = null)

/** One recurring payment. With no [id] it adds a new one. */
@Serializable data class AutoDebitForm(val id: String? = null)

/** A bottom-bar tab: its route, label, and icon. */
data class TopLevelDestination(
    val route: Any,
    val label: String,
    val icon: ImageVector,
)

val topLevelDestinations: List<TopLevelDestination> =
    listOf(
        TopLevelDestination(Home, "Home", TIcons.Home),
        TopLevelDestination(Transactions, "Activity", TIcons.Activity),
        TopLevelDestination(Recurring, "Recurring", TIcons.Repeat),
        TopLevelDestination(Insights, "Insights", TIcons.Insights),
    )
