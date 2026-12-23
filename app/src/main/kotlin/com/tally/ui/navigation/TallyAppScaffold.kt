package com.tally.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.tally.ui.components.TBarItem
import com.tally.ui.components.TBottomBar
import com.tally.ui.components.TUndoBar
import com.tally.ui.model.label
import com.tally.ui.screens.accounts.AccountsScreen
import com.tally.ui.screens.accounts.AutoDebitScreen
import com.tally.ui.screens.add.DeletedPayment
import com.tally.ui.screens.add.PaymentScreen
import com.tally.ui.screens.home.HomeScreen
import com.tally.ui.screens.insights.InsightsScreen
import com.tally.ui.screens.settings.SettingsScreen
import com.tally.ui.screens.transactions.TransactionsScreen
import com.tally.ui.theme.LocalReduceMotion
import com.tally.ui.theme.TallyMotion
import com.tally.ui.theme.TallyTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map

/**
 * The app shell: a bottom bar of the four [topLevelDestinations], the type-safe
 * [NavHost], and the undo message. Tab clicks single-top and restore state, so
 * going back to a tab returns to where the user was.
 */
@Composable
fun TallyAppScaffold(
    navController: NavHostController = rememberNavController(),
    openEditTransactionId: String? = null,
    onEditConsumed: () -> Unit = {},
    undoViewModel: UndoViewModel = hiltViewModel(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val deleted by undoViewModel.deleted.collectAsStateWithLifecycle()

    fun openTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // A tap on a capture notification opens that payment.
    LaunchedEffect(openEditTransactionId) {
        if (openEditTransactionId != null) {
            navController.navigate(Payment(openEditTransactionId))
            onEditConsumed()
        }
    }

    val selectedIndex =
        topLevelDestinations.indexOfFirst { destination ->
            currentDestination?.hierarchy?.any { it.hasRoute(destination.route::class) } == true
        }
    Scaffold(
        containerColor = TallyTheme.colors.ground,
        bottomBar = {
            if (selectedIndex >= 0) {
                TBottomBar(
                    items = topLevelDestinations.map { TBarItem(it.label, it.icon) },
                    selectedIndex = selectedIndex,
                    onSelect = { openTab(topLevelDestinations[it].route) },
                )
            }
        },
        // Screens without the bar make their own space at the bottom.
        contentWindowInsets = WindowInsets.statusBars,
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
            Destinations(navController = navController, onOpenTab = ::openTab, onDeleted = undoViewModel::onDeleted)
            UndoMessage(
                deleted = deleted,
                onUndo = undoViewModel::undo,
                onTimeout = undoViewModel::dismiss,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun Destinations(
    navController: NavHostController,
    onOpenTab: (Any) -> Unit,
    onDeleted: (DeletedPayment) -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current

    fun openPayment(id: String?) = navController.navigate(Payment(id)) { launchSingleTop = true }

    fun openSettings() = navController.navigate(Settings) { launchSingleTop = true }

    NavHost(
        navController = navController,
        startDestination = Home,
        // Screens cross-fade: the old one leaves quickly, the new one eases in.
        enterTransition = { if (reduceMotion) EnterTransition.None else fadeIn(TallyMotion.standard()) },
        exitTransition = { if (reduceMotion) ExitTransition.None else fadeOut(tween(90)) },
    ) {
        composable<Home> {
            HomeScreen(
                onTransactionClick = ::openPayment,
                onOpenActivity = { onOpenTab(Transactions) },
                onOpenSettings = ::openSettings,
                onAdd = { openPayment(null) },
            )
        }
        composable<Transactions> {
            TransactionsScreen(
                onTransactionClick = ::openPayment,
                onAddClick = { openPayment(null) },
            )
        }
        composable<Accounts> { AccountsScreen(onOpenAutoDebit = { navController.navigate(AutoDebitForm(it)) { launchSingleTop = true } }) }
        composable<Insights> {
            InsightsScreen(onTransactionClick = ::openPayment)
        }
        composable<Settings> { SettingsScreen(onBack = { navController.popBackStack() }) }
        composable<AutoDebitForm> { entry ->
            AutoDebitScreen(
                editingId = entry.toRoute<AutoDebitForm>().id,
                onClose = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
            )
        }
        // A payment rises a little as it opens, because it sits on top of the list.
        composable<Payment>(
            enterTransition = {
                if (reduceMotion) {
                    EnterTransition.None
                } else {
                    fadeIn(TallyMotion.standard()) + slideInVertically(TallyMotion.standard()) { it / 12 }
                }
            },
            popExitTransition = {
                if (reduceMotion) ExitTransition.None else fadeOut(tween(90))
            },
        ) { entry ->
            PaymentScreen(
                editingId = entry.toRoute<Payment>().id,
                // Only while this screen is on top, so a double tap never closes the one below too.
                onClose = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                onDeleted = onDeleted,
            )
        }
    }
}

private const val UNDO_MS = 8_000L

/** Offers to put a deleted payment back, for a few seconds (longer if the user set that on the phone). */
@Composable
private fun UndoMessage(
    deleted: DeletedPayment?,
    onUndo: () -> Unit,
    onTimeout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accessibility = LocalAccessibilityManager.current
    // Keeps the words on screen while the message fades away.
    var last by remember { mutableStateOf(deleted) }
    LaunchedEffect(deleted) {
        if (deleted == null) return@LaunchedEffect
        last = deleted
        delay(accessibility?.calculateRecommendedTimeoutMillis(UNDO_MS, containsText = true, containsControls = true) ?: UNDO_MS)
        onTimeout()
    }
    AnimatedVisibility(
        visible = deleted != null,
        enter = fadeIn(TallyMotion.standard()),
        exit = fadeOut(TallyMotion.standard()),
        modifier = modifier,
    ) {
        (deleted ?: last)?.let {
            TUndoBar(message = it.message, onUndo = onUndo, modifier = Modifier.padding(TallyTheme.spacing.screen))
        }
    }
}
