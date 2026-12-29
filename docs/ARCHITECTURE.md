# Tally — Architecture

> **Status:** living document. Each milestone ends with an update to this file when an architectural choice is made or revised. ADRs in `DECISIONS/` capture the *why*; this file captures the *what is*.

## 1 · Shape

```
┌────────────────────────────────────────────────────────────────────────────┐
│  ui/        (Compose: theme tokens, atoms with the T-prefix, screens)      │
│   ↑   StateFlow<UiState>                                                   │
│  domain/    (pure Kotlin: model + use cases. No Android imports.)          │
│   ↑   suspend fun invoke(...)                                              │
│  data/      (Room, repositories, SMS parser, CSV importer, categoriser)    │
└────────────────────────────────────────────────────────────────────────────┘
                    ↓                                          ↓
                Room DB                              Android Keystore + Tink
              (per-table indices,                    (DEK wraps smsRaw and
               soft delete, ULIDs)                    biometric prefs)
```

One Gradle module (`app`) for v1.0. Multi-module split is on the table for M6 only if cold start measurement demands it; until then the single-module rule keeps refactors cheap.

## 2 · UDF flow

- **Source of truth:** Repositories in `data/repo/`. Every screen subscribes via `Flow` and never holds derived state in the ViewModel that the repo couldn't recompute.
- **State:** `data class XyzUiState` per screen, exposed as `StateFlow<XyzUiState>`. Marked with a single sealed `LoadState` member (`Idle | Loading | Ready | Error`).
- **Events:** ViewModels receive intents as ordinary `suspend fun onFoo()` methods. No `Channel<Intent>` indirection in v1 — KISS.
- **Navigation:** type-safe Compose Navigation (landed PR3). Routes live in `ui/navigation/Routes.kt` as `@Serializable` objects; `TallyAppScaffold` hosts the four bottom-bar tabs (Home, Activity, Recurring, Insights). Settings and a payment open over a tab, without the bar. The shell also shows the undo message after a delete (`UndoViewModel`). See [ADR-0013](DECISIONS/0013-new-design.md).

## 3 · Modules of note

- **`core/money/`** — `Pence` value class (`@JvmInline value class Pence(val value: Long)`), plus `MoneyFormat` (GBP-only format/parse). Landed in PR2 with arithmetic operators (`+`, `-`, unary `-`, scalar `*`) but no division — splitting goes through `splitEvenly` so remainder pennies reconcile ([ADR-0002](DECISIONS/0002-pence-arithmetic.md)). Every digit on the wire and on screen passes through here. Float arithmetic in this package is a compile-time-detectable detekt violation (rule added M2).
- **`ui/theme/`**: the light and dark `TallyColors`, and `TallyTypography`/`TallyShapes`/`TallySpacing`, read through `TallyTheme`. `ThemePreferences` keeps the user's choice (same as phone, light or dark); `MainActivity` applies it. `window_ground` in `colors.xml` equals `ground`, so the first frame matches the splash. Atoms (`T`-prefixed) live in `ui/components/`. See [ADR-0013](DECISIONS/0013-new-design.md).
- **`core/time/`** — `Clock` interface (landed PR3). `SystemClock` is the only production implementation; tests inject `FakeClock`.
- **`core/id/`** — `UlidGenerator` (Crockford base32, monotonic within a millisecond, 26 chars), landed PR3. Used as PK on every table.
- **`data/`** — landed PR3: Room `TallyDatabase` v1 with `transactions` + `categories` (primitive columns, indices, soft delete, FK `SET_NULL`); `TransactionDao`/`CategoryDao`; `data/repo/` repositories that map entities to `domain/model` (thin mapping per §7); `data/seed/` first-run seeder (system categories + one example transaction).
- **`domain/autodebit/` + `work/AutoDebitWorker`**: recurring payments that the user types in, monthly or yearly. `RecordAutoDebits` adds a payment for each due date, at app start and once a day. The payment id is made from the auto debit id and the month, so it is safe to run again, and an edited or deleted payment stays as it is. A card bill is never recorded as spending. See [ADR-0015](DECISIONS/0015-recurring-payments.md).
- **`domain/insight/`** — pure analytics: `categoryBreakdown`, `eatingOutSummary` and `monthEndEstimate` (rent, bills, subscriptions and recurring payments count once; only daily spending is projected). `Period` is a week, a month, a year or any dates. `ui/screens/insights/` turns them into the dashboard (`TChart.kt`, Compose Canvas; no chart library). See [ADR-0014](DECISIONS/0014-insights-dashboard.md).
- **`domain/category/`** — landed M4 PR1: `suggestCategory` (deterministic, learned-then-bundled) + `BundledMerchantRules`; learned rules persist via `MerchantRuleStore` (DataStore JSON). See [ADR-0007](DECISIONS/0007-categorisation.md).
- **`domain/notify/` + `data/notify/` + `work/CaptureNotifier`** — landed M4 PR2: auto-capture from payment notifications. `parsePayment` (pure, no Android — extracts a debit's amount, currency and merchant, rejects credits/refunds/requests/promos) is driven by `TallyNotificationListenerService` (a `NotificationListenerService`, `@AndroidEntryPoint`, allow-listed to Google Pay/Wallet packages). Captured rows flow through the normal `TransactionRepository.add` + `suggestCategory`, tagged `TransactionSource.NOTIFICATION`. After logging, `CaptureNotifier` posts a confirmation; when the category is unknown it adds up to three one-tap category buttons (`categoryCandidates` = most-used-first, pure) handled by `CategorySelectionReceiver` (a plain `BroadcastReceiver` using a Hilt `EntryPoint`) which sets the category and learns the rule without opening the app. Tapping the body deep-links (via a `MainActivity` intent extra → `TallyAppScaffold`) into the edit sheet. Opt-in via `NotificationIngestPreferences` (DataStore, off by default) plus the OS "Notification access" grant. Best-effort; raw text is not persisted. See [ADR-0009](DECISIONS/0009-notification-ingestion.md).
- **`domain/fx/` + `data/fx/` + `work/ConversionWorker`** — foreign payments. A captured payment in another currency is stored with what was charged (`Transaction.original`, a `Money`) and a zero GBP amount. `ConvertPendingPayments` then fills in the GBP amount from `ExchangeRates` (Frankfurter), at once or when the phone is next online. Safe to run more than once. The only network call in the app. See [ADR-0011](DECISIONS/0011-foreign-currency-capture.md).
- **`data/backup/`**: export and import. `DataBackup` turns the stored data into one versioned JSON file (`BackupFile`) and adds such a file back. The import only inserts rows that are missing, in one Room transaction (`BackupDao.addMissing`). `BackupDocuments` reads and writes the document from the system file picker. See [ADR-0012](DECISIONS/0012-export-and-import.md). `AutoBackup` saves the same export each night, encrypted by `SealedBackup.kt`, over one document that the user picked. `AutoBackupWorker` runs it. See [ADR-0016](DECISIONS/0016-automatic-backup.md).
- **`core/crypto/`** — (M4, later PR) `SmsRawEncryptor` wraps Tink's `Aead` with a Keystore-backed DEK. The cipher is `AES-256-GCM`. The associated data is the transaction ULID, so a smsRaw payload that's been moved between rows fails to decrypt.

## 4 · DI graph (Hilt)

- `@Singleton`: `Database`, every DAO, every Repository, `SmsRawEncryptor`, `Clock`, `UlidGenerator`.
- `@ViewModelScoped`: nothing in v1. ViewModels get their dependencies directly.
- `@HiltAndroidApp` on `TallyApp` so `WorkManager` picks up Hilt-injected workers via the in-app `Configuration.Provider`.

## 5 · Threading

Coroutines + Flow only. Two app-scoped dispatchers exposed via Hilt qualifiers:

- `@IoDispatcher` — DB and parsing.
- `@DefaultDispatcher` — CPU work (analytics formulas).

UI flows are collected on `Dispatchers.Main.immediate` by default via Compose.

## 6 · Migrations

Schema export is on (`exportSchema = true`, `room.schemaLocation = /schemas`); the v1 schema is committed. Future versions add a `Migration` plus a case in the instrumented `TallyDatabaseMigrationTest` that walks `1 → currentVersion`. Room migrations live in `data/db/migrations/`. CI fails the release build if a `destructiveMigrationFallback` reaches `release` (asserted by a test in M6). Amount sign convention is fixed by [ADR-0005](DECISIONS/0005-transaction-amount-sign.md).

## 7 · Open architectural questions

- ~~Whether to expose Room entities directly to the domain layer or map through a separate `domain/model` set.~~ **Resolved in PR3:** thin mapping in `data/repo/Mappers.kt`; the domain never sees a Room type. Full DTO separation only if a Room column ever leaks an Android dependency upward.
- ~~Whether `Pence` deserves arithmetic operators or only explicit `add`/`subtract`.~~ **Resolved in PR2:** operators yes, division no — see [ADR-0002](DECISIONS/0002-pence-arithmetic.md).

— Last updated: M4 PR2.
