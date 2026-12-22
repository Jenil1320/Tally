package com.tally.ui.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import com.tally.ui.components.TIcons
import kotlinx.serialization.Serializable

/**
 * Type-safe navigation routes (ARCHITECTURE §2). Each destination is a
 * `@Serializable` object so `navigate(...)` and `composable<...>` are checked by
 * the compiler: no string routes.
 *
 * The four [topLevelDestinations] are the bottom-bar tabs. [Settings] opens over
 * a tab, with a back button. A payment opens in a `ModalBottomSheet` (see
 * `TallyAppScaffold`), not in a nav destination.
 */
@Serializable object Home

/** The tab the user sees as "Activity". */
@Serializable object Transactions

@Serializable object Accounts

@Serializable object Report

@Serializable object Settings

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
        TopLevelDestination(Accounts, "Accounts", TIcons.Accounts),
        TopLevelDestination(Report, "Report", TIcons.Report),
    )
