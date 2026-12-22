package com.tally.data.notify

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telephony.TelephonyManager
import android.util.Log
import com.tally.core.money.HOME_CURRENCY
import com.tally.core.money.Pence
import com.tally.di.IoDispatcher
import com.tally.domain.category.MerchantRuleStore
import com.tally.domain.category.suggestCategory
import com.tally.domain.fx.ConvertPendingPayments
import com.tally.domain.model.NewTransaction
import com.tally.domain.model.TransactionSource
import com.tally.domain.notify.NotificationIngestPreferences
import com.tally.domain.notify.RawNotification
import com.tally.domain.notify.parsePayment
import com.tally.domain.repo.CategoryRepository
import com.tally.domain.repo.TransactionRepository
import com.tally.work.CaptureConfirmation
import com.tally.work.ConversionWorker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Reads notifications posted by the allow-listed payment apps (Google Pay /
 * Wallet) and auto-logs clear debits, in any currency, as
 * [TransactionSource.NOTIFICATION] transactions.
 *
 * A payment in another currency is stored at once with what was charged. Its GBP
 * amount is filled in straight after, or by [ConversionWorker] when the phone is
 * next online, so no payment is lost abroad with no data (ADR-0011).
 *
 * Bound by the system once the user grants "Notification access" in Settings;
 * gated additionally by [NotificationIngestPreferences] so the user can pause
 * capture in-app. Parsing is delegated to the pure [parsePayment]; DB writes
 * happen off the main thread.
 *
 * Captures both live posts ([onNotificationPosted]) **and** whatever is already
 * in the shade when the listener (re)connects ([onListenerConnected] scans
 * [getActiveNotifications]) — so a payment that arrived before the service was
 * bound/armed still gets picked up. De-duplication is durable: a payment already
 * stored (same amount/merchant/time) is skipped, so rescans never double-log.
 * Raw notification text is not persisted (see PRIVACY.md / ADR-0009).
 */
@AndroidEntryPoint
class TallyNotificationListenerService : NotificationListenerService() {
    @Inject lateinit var transactionRepository: TransactionRepository

    @Inject lateinit var categoryRepository: CategoryRepository

    @Inject lateinit var merchantRuleStore: MerchantRuleStore

    @Inject lateinit var ingestPreferences: NotificationIngestPreferences

    @Inject lateinit var convertPendingPayments: ConvertPendingPayments

    @Inject lateinit var captureConfirmation: CaptureConfirmation

    @Inject @IoDispatcher
    lateinit var ioDispatcher: CoroutineDispatcher

    private lateinit var scope: CoroutineScope

    /** Bounded set of recently-handled notification keys, to drop rapid re-posts cheaply. */
    private val recentKeys =
        object : LinkedHashMap<String, Boolean>(RECENT_CAPACITY, LOAD_FACTOR, false) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>) = size > RECENT_CAPACITY
        }

    override fun onCreate() {
        super.onCreate()
        scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        val active =
            try {
                activeNotifications
            } catch (e: SecurityException) {
                Log.w(TAG, "getActiveNotifications failed", e)
                null
            } ?: return
        Log.i(TAG, "connected; scanning ${active.size} active notifications")
        active.forEach { handle(it) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn)

    private fun handle(sbn: StatusBarNotification) {
        if (sbn.packageName !in PAYMENT_PACKAGES) return
        val notification = sbn.notification ?: return
        // Skip the group-summary parent — its children carry the real amount/merchant.
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val extras = notification.extras ?: return
        val raw =
            RawNotification(
                packageName = sbn.packageName,
                title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
                text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
                bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
                postedAtMillis = sbn.postTime,
                countryIso = getSystemService(TelephonyManager::class.java)?.networkCountryIso,
            )
        if (recentKeys.put(sbn.key + "|" + raw.text, true) != null) return

        scope.launch {
            if (!ingestPreferences.enabled.first()) {
                Log.i(TAG, "capture off; ignoring ${sbn.packageName}")
                return@launch
            }
            val parsed = parsePayment(raw)
            if (parsed == null) {
                Log.i(TAG, "not a payment from ${sbn.packageName}: title='${raw.title}'")
                return@launch
            }
            if (transactionRepository.notificationTransactionExists(parsed.amount, parsed.merchant, parsed.occurredAt)) {
                Log.i(TAG, "duplicate; skipping ${parsed.merchant} ${parsed.amount.format()}")
                return@launch
            }
            val categories = categoryRepository.observeAll().first()
            val learned = merchantRuleStore.rules.first()
            val categoryId = suggestCategory(parsed.merchant, categories, learned)
            val isForeign = parsed.amount.currency != HOME_CURRENCY
            val newId =
                transactionRepository.add(
                    NewTransaction(
                        amount = if (isForeign) Pence.ZERO else Pence(parsed.amount.minorUnits),
                        merchant = parsed.merchant,
                        occurredAt = parsed.occurredAt,
                        categoryId = categoryId,
                        source = TransactionSource.NOTIFICATION,
                        original = parsed.amount.takeIf { isForeign },
                    ),
                )
            Log.i(TAG, "logged ${parsed.merchant} ${parsed.amount.format()} id=$newId")
            val converted = if (isForeign) convertNow() else emptyList()
            (converted + newId).distinct().forEach { captureConfirmation.post(it) }
        }
    }

    /** Converts what it can now, and leaves the rest to [ConversionWorker]. Returns the converted ids. */
    private suspend fun convertNow(): List<String> {
        val outcome = convertPendingPayments()
        if (outcome.tryAgain) ConversionWorker.schedule(applicationContext)
        return outcome.convertedIds
    }

    override fun onDestroy() {
        if (::scope.isInitialized) scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "TallyCapture"
        private const val RECENT_CAPACITY = 200
        private const val LOAD_FACTOR = 0.75f

        /**
         * Packages whose notifications we read. Google Wallet is the UK/global
         * app; the India UPI package and Play services are included because UK
         * tap-to-pay purchase notifications have historically been posted by
         * `com.google.android.gms` rather than Wallet (see ADR-0009). The strict
         * [parsePayment] gating keeps non-payment Play-services noise out.
         */
        val PAYMENT_PACKAGES =
            setOf(
                "com.google.android.apps.walletnfcrel",
                "com.google.android.apps.nbu.paisa.user",
                "com.google.android.gms",
            )
    }
}
