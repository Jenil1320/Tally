package com.tally.data.backup

import com.tally.domain.model.TransactionSource
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import java.util.Currency

/**
 * The export file (ADR-0012). Files that users have already saved use these
 * names, so a change to a field needs a new [BackupFile.version].
 *
 * @property limits categoryId to the monthly limit in pence.
 * @property merchantRules normalised merchant to categoryId.
 * @property accounts and [autoDebits] are new in version 2; [BackupAutoDebit.month] in version 3.
 */
@Serializable
data class BackupFile(
    val format: String = FORMAT,
    val version: Int = VERSION,
    val exportedAt: Long,
    val categories: List<BackupCategory>,
    val transactions: List<BackupTransaction>,
    val limits: Map<String, Long>,
    val merchantRules: Map<String, String>,
    val accounts: List<BackupAccount> = emptyList(),
    val autoDebits: List<BackupAutoDebit> = emptyList(),
) {
    companion object {
        const val FORMAT = "spendwise-export"
        const val VERSION = 3
    }
}

@Serializable
data class BackupCategory(
    val id: String,
    val name: String,
    val colorIndex: Int,
    val isSystem: Boolean,
    val sortOrder: Int,
)

/** One stored row, deleted ones included. Amounts are in pence, times in epoch milliseconds. */
@Serializable
data class BackupTransaction(
    val id: String,
    val amount: Long,
    val merchant: String,
    val note: String? = null,
    val categoryId: String? = null,
    val occurredAt: Long,
    val createdAt: Long,
    val source: String,
    val deletedAt: Long? = null,
    val myShare: Long? = null,
    val originalAmount: Long? = null,
    val originalCurrency: String? = null,
    val gbpRate: String? = null,
    val accountId: String? = null,
)

@Serializable
data class BackupAccount(
    val id: String,
    val name: String,
    val createdAt: Long,
)

/** One stored auto debit, deleted ones included. `startsOn` is a day count from 1970. */
@Serializable
data class BackupAutoDebit(
    val id: String,
    val name: String,
    val amount: Long,
    val day: Int,
    val accountId: String? = null,
    val categoryId: String? = null,
    val paysCard: Boolean,
    val startsOn: Long,
    val createdAt: Long,
    val deletedAt: Long? = null,
    val month: Int? = null,
)

/** What reading an export file gave. */
sealed interface BackupReadResult {
    data class Ok(val file: BackupFile) : BackupReadResult

    /** Not an export file, or a damaged one. */
    data object Invalid : BackupReadResult

    /** Written by a later version of the app than this one. */
    data object TooNew : BackupReadResult
}

@Serializable
private data class BackupHeader(val format: String, val version: Int)

@OptIn(ExperimentalSerializationApi::class)
private val backupJson =
    Json {
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = true
    }

internal fun BackupFile.toJson(): String = backupJson.encodeToString(this)

/** Reads and checks a whole export file, so that a bad one is refused before anything is written. */
internal fun readBackup(text: String): BackupReadResult =
    try {
        val root = backupJson.parseToJsonElement(text)
        val header = backupJson.decodeFromJsonElement<BackupHeader>(root)
        when {
            header.format != BackupFile.FORMAT -> BackupReadResult.Invalid
            header.version > BackupFile.VERSION -> BackupReadResult.TooNew
            else -> {
                val file = backupJson.decodeFromJsonElement<BackupFile>(root)
                if (file.isConsistent()) BackupReadResult.Ok(file) else BackupReadResult.Invalid
            }
        }
    } catch (_: IllegalArgumentException) {
        // Every kotlinx-serialization decoding error is one of these.
        BackupReadResult.Invalid
    }

private fun BackupFile.isConsistent(): Boolean {
    val categoryIds = categories.map { it.id }.toSet()
    val accountIds = accounts.map { it.id }.toSet()
    return categoryIds.size == categories.size &&
        accountIds.size == accounts.size &&
        autoDebits.distinctBy { it.id }.size == autoDebits.size &&
        autoDebits.all { it.isValid(categoryIds, accountIds) } &&
        transactions.distinctBy { it.id }.size == transactions.size &&
        transactions.all { it.isValid(categoryIds, accountIds) }
}

private fun BackupTransaction.isValid(
    categoryIds: Set<String>,
    accountIds: Set<String>,
): Boolean =
    id.isNotBlank() &&
        (categoryId == null || categoryId in categoryIds) &&
        (accountId == null || accountId in accountIds) &&
        TransactionSource.entries.any { it.name == source } &&
        (originalAmount == null) == (originalCurrency == null) &&
        (originalCurrency == null || isCurrency(originalCurrency)) &&
        (gbpRate == null || gbpRate.toBigDecimalOrNull() != null)

private fun BackupAutoDebit.isValid(
    categoryIds: Set<String>,
    accountIds: Set<String>,
): Boolean =
    id.isNotBlank() &&
        day in 1..31 &&
        (month == null || month in 1..12) &&
        amount > 0 &&
        startsOn in 0..MAX_DAY &&
        (categoryId == null || categoryId in categoryIds) &&
        (accountId == null || accountId in accountIds)

/** The last day of 2199. A damaged date must not reach the calendar arithmetic. */
private const val MAX_DAY = 84_005L

private fun isCurrency(code: String): Boolean = Currency.getAvailableCurrencies().any { it.currencyCode == code }
