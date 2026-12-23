package com.tally

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import com.tally.ui.navigation.TallyAppScaffold
import com.tally.ui.theme.ChosenTheme
import com.tally.ui.theme.TallyTheme
import com.tally.ui.theme.ThemePreferences
import com.tally.work.CaptureNotifier
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Launcher activity. Owns the Compose root and applies privacy/UX guarantees
 * required by the constitution:
 *
 *  - `FLAG_SECURE` — task-switcher previews never expose balances (§12).
 *  - Edge-to-edge: the app draws its own status and navigation bar backgrounds.
 *  - Light and dark themes: the user's choice, or the same as the phone.
 *
 * Also honours the deep link from a capture notification: tapping one carries
 * [CaptureNotifier.EXTRA_EDIT_TRANSACTION_ID], which opens that transaction in
 * the payment screen (works on cold start and via [onNewIntent] when already open —
 * the activity is `singleTop`).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var themePreferences: ThemePreferences

    private val editTransactionId = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )
        editTransactionId.value = intent.editTransactionId()
        enableEdgeToEdge()
        setContent {
            val editId by editTransactionId
            ChosenTheme(preferences = themePreferences) {
                val dark = TallyTheme.colors.isDark
                LaunchedEffect(dark) { matchSystemBars(dark) }
                TallyAppScaffold(
                    openEditTransactionId = editId,
                    onEditConsumed = { editTransactionId.value = null },
                )
            }
        }
    }

    /** Dark icons on the light theme and light icons on the dark one, whatever the phone itself uses. */
    private fun matchSystemBars(dark: Boolean) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        editTransactionId.value = intent.editTransactionId()
    }

    private fun Intent.editTransactionId(): String? = getStringExtra(CaptureNotifier.EXTRA_EDIT_TRANSACTION_ID)
}
