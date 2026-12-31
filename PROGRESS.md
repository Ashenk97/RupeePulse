# RupeePulse progress

Local-first Android app `lk.rupeepulse.app`. Money is `Long` cents. `core/parser/` has no Android imports. SMS capture uses `NotificationListenerService` only (no `READ_SMS` / `RECEIVE_SMS`).

Stack that currently builds: AGP 8.9.2, Kotlin 2.1.20, JDK 17, compile/target SDK 35, min SDK 26, Room 2.7.1 (schema v2), Hilt 2.56.2, Compose BOM 2025.04.01, Glance 1.2.0, Vico 2.1.3.

Latest check, 12 Dec 2026: `gradlew testDebugUnitTest assembleRelease` — **BUILD SUCCESSFUL**. Release minify and resource shrinking are on.

`README.md` documents the NTB rate fetch, the bank and rail table, the package layout, and `testDebugUnitTest` / `assembleDebug`.

`scripts/audit.sh` and `scripts/audit.ps1` check the manifest (`INTERNET` granted for NTB rates, `ACCESS_NETWORK_STATE` stripped, no `READ_SMS` or `RECEIVE_SMS`, `allowBackup="false"`), Android imports under `core/parser/` and `core/domain/search/`, monetary `Double`/`Float` under `core/`, and `TODO`/`FIXME` comments under `app/src/`. A failing check exits non-zero.

GitHub Actions (`.github/workflows/android-ci.yml`) runs on `push` and `pull_request` to `main`. A shell guardrail requires `INTERNET` for the daily NTB rate fetch, rejects `READ_SMS`, Android imports under `core/parser/`, and `toDouble()` / `toFloat()` money conversions under `core/parser/` and `core/domain/`. The job then runs `testDebugUnitTest lintDebug assembleDebug` and uploads the debug APK and the JUnit HTML report.

The manifest grants `INTERNET` for the 10:00 Asia/Colombo NTB buying-rate fetch and strips `ACCESS_NETWORK_STATE`. Cloud backup stays off through `allowBackup="false"` plus extraction rules that exclude every domain (`fullBackupContent` is an XML reference, not the literal `false`). `ClipboardGuard` lives in `core/security/`. Budget pace from 75% through 95% uses `#FBBF24`. NDB, DFCC, Peoples Bank, NSB, and Standard Chartered have live-alert rules, and the generic template still covers leftover standard account SMS. Receipt capture stays in the app. Bill reminders stay on a Hilt entry point. Add Account accepts an optional nickname, and Accounts & Cards can delete an account after confirmation.

## Phase 1 — Project, Room ledger, OLED shell

Created the Gradle project, Hilt app, pitch-black theme, Room database (accounts, categories, merchant rules, transactions), seeder, and schema export under `app/schemas`.

- `gradle/libs.versions.toml`, `app/build.gradle.kts`, `settings.gradle.kts`
- `app/src/main/java/lk/rupeepulse/app/RupeePulseApp.kt`, `MainActivity.kt`, `ShellViewModel.kt`
- `core/theme/Color.kt`, `Type.kt`, `Theme.kt` (tabular `tnum` on money styles)
- `core/database/` entities, DAOs, `FinanceConverters.kt`, `DatabaseSeeder.kt`, `RupeePulseDatabase.kt`, `di/DatabaseModule.kt`
- `app/src/test/.../DatabaseSeederTest.kt`, `ShellViewModelTest.kt`

Verified: Room KSP and `testDebugUnitTest`.

## Phase 2 — Sri Lankan bank SMS parser

Pure Kotlin parser. OTP, spam, and failed-payment text is dropped before regex. Hash is SHA-256 of bank, suffix, type, amount cents, and a 5-minute bucket.

- `core/parser/model/ParseResult.kt`, `ParsedTransaction.kt`
- `core/parser/util/MoneyParser.kt`, `SmsHasher.kt`, `SmsPreFilter.kt`
- `core/parser/rules/` for ComBank, Sampath, HNB, BOC, Seylan, NTB, FriMi, Peoples, NSB, NDB, DFCC, StanChart, plus generic SL templates
- `app/src/test/resources/sl_bank_sms_corpus.json` and `SmsCorpusFixtures.kt` lock 54 golden alerts, including FX, reversals, `Avail Limit`, and OTP or declined traps
- `app/src/test/.../SriLankanBankParserTest.kt`

Verified: `testDebugUnitTest` (JVM only; no Android imports in `core/parser/`).

## Phase 3 — Ingestion and reconciliation

FX uses `BigDecimal` (HALF_UP) and stores `Long` LKR cents. Saved rates sit in DataStore as Keystore ciphertext, with defaults USD 300, EUR 325, GBP 385, SGD 225, and AUD 195. A reported available balance overwrites the account; otherwise the amount is applied. Merchant rules strip `POS PURCHASE`, `LANKAQR`, `CEFT`, and `VISHWA`, and a user override wins. A credit on a credit card is stored as a transfer. Writes run in one Room transaction.

- `core/domain/CurrencyConverter.kt`, `MerchantCategorizer.kt`, `TransactionIngestionRepository.kt`, `AmountCents.kt`, `di/DomainModule.kt`
- `core/time/AppClock.kt`
- `app/src/test/.../TransactionIngestionRepositoryTest.kt`

Verified: `testDebugUnitTest`.

## Phase 4 — Notification listener and paste

Bank alerts are read from notifications, not the SMS inbox. A logged row posts “RupeePulse Logged” and opens the transaction sheet at `rupeepulse://ledger/{id}`. The category editor stays on `rupeepulse://transaction/{id}`. A pasted bank SMS is cleared from the clipboard after 30 seconds, and a resume check offers a one-tap import when the clipboard holds an alert that is not already hashed.

- `service/PulseNotificationListener.kt`, `NotificationAccessHelper.kt`, `TransactionDeepLink.kt`, `EditCategoryScreen.kt`
- `core/domain/PasteSmsUseCase.kt`
- `res/drawable/ic_stat_pulse.xml`
- `app/src/test/.../LoggedNotificationTextTest.kt`, `PasteSmsUseCaseTest.kt`

Verified: `testDebugUnitTest`. Manifest has `BIND_NOTIFICATION_LISTENER_SERVICE` and `POST_NOTIFICATIONS` only.

## Phase 5 — Navigation shell and dashboard

Type-safe routes and a four-tab OLED shell. Dashboard liquid balance excludes credit cards. The eye toggle is wired in a later phase.

- `ui/navigation/RupeePulseDestination.kt`, `RupeePulseNavHost.kt`
- `ui/dashboard/DashboardScreen.kt`, `DashboardViewModel.kt`
- `ui/accounts/AddAccountScreen.kt`, `ui/entry/QuickEntryScreen.kt`, `ui/paste/PasteSmsScreen.kt`
- `app/src/test/.../DashboardViewModelTest.kt`

Verified: `testDebugUnitTest`.

## Phase 6 — Transactions, manual entry, category learning

Schema v2 adds `rawBody` and `counterAccountId` via `MIGRATION_1_2` (no destructive migration). Search, chips, month and account filters, swipe delete with undo, detail sheet, learn-merchant toggle, manual keypad, and paste preview.

- `ui/transactions/TransactionsScreen.kt`, `TransactionsViewModel.kt`, `TransactionDetailSheet.kt`, `ManualTransactionSheet.kt`, `PasteSmsDialog.kt`
- `core/domain/LedgerEditor.kt`
- `core/database/entity/TransactionEntity.kt` (v2 columns)
- `app/src/test/.../TransactionsLedgerTest.kt`, `LedgerEditorTest.kt`

Verified: `testDebugUnitTest`.

## Phase 7 — Budgets and analytics

Monthly budget summary, per-category caps, daily spend chart (Vico 2.1.3; 3.x needs compile SDK 37), and top merchants. Expense categories only are summed into the budget. Transfers are excluded from spend.

- `ui/budgets/BudgetsScreen.kt`, `BudgetsViewModel.kt`
- `core/database/model/FinanceSummaries.kt` (`MonthlyDebit`)
- `app/src/test/.../BudgetsMathTest.kt`

Verified: `testDebugUnitTest` after pinning `com.patrykandpatrick.vico:compose-m3:2.1.3`.

## Phase 8 — Biometric lock, privacy, export

Optional biometric or device-credential lock after a cold start or 60 seconds in the background. Hide balances masks ledger amounts as `LKR ••••••`. CSV export and versioned JSON backup/restore (version 1) cover accounts, categories, rules, and transactions.

- `core/security/PrivacyPreferences.kt`, `BiometricLockManager.kt`, `BackupExportManager.kt`
- `ui/security/BiometricGate.kt`, `DocumentFiles.kt`
- `ui/format/PrivacyMoney.kt`, `MoneyFormat.kt` (`HIDDEN_LKR`)
- `ui/settings/SettingsScreen.kt`, `SettingsViewModel.kt`
- `app/src/test/.../SecurityBackupTest.kt`

Verified: `testDebugUnitTest`. Dependency `androidx.biometric:biometric:1.1.0`. `MainActivity` is a `FragmentActivity`.

## Phase 9 — Home-screen widget

Pitch-black Glance widget: liquid balance with the shared hide-balances toggle, today’s spend, monthly budget left, and deep links `rupeepulse://expense` and `rupeepulse://paste`. A recorded SMS calls `RupeePulseWidget().updateAll`.

- `ui/widget/RupeePulseWidget.kt`, `RupeePulseWidgetReceiver.kt`, `WidgetSnapshot.kt`, `WidgetLinks.kt`, `WidgetEntryPoint.kt`
- `res/xml/rupee_pulse_widget_info.xml`, `res/drawable/widget_oled_background.xml`, `res/layout/widget_loading.xml`
- `app/src/test/.../WidgetSnapshotTest.kt`

Verified: `testDebugUnitTest`. Glance `1.2.0` (`glance-appwidget`, `glance-material3`).

## Phase 10 — Instrumented tests and release hardening

Debug builds show Simulate Bank SMS (ComBank debit, Sampath card, HNB salary, USD card). Settings shows a live Security & Air-Gap Status card for SQLCipher, Keystore backing, the missing INTERNET permission, FLAG_SECURE, and the notification listener. Release minify and resource shrinking are enabled. ProGuard drops `Log.v` and `Log.d`. Keep rules cover Room, Kotlinx Serialization, Hilt, Vico, and the Glance callback.

- `app/src/androidTest/.../RupeePulseTestRunner.kt`, `InMemoryDatabaseModule.kt`, `LedgerTestSupport.kt`, `SmsIngestionTest.kt`, `DashboardScreenTest.kt`
- `debug/BankSmsPreset.kt`
- `app/proguard-rules.pro`
- `app/build.gradle.kts` (`isMinifyEnabled`, `isShrinkResources`, `buildConfig`, instrumentation runner)

Verified: `testDebugUnitTest`, `compileDebugAndroidTestKotlin`, and `assembleRelease` (R8 + resource shrink) succeeded. `SmsIngestionTest` and `DashboardScreenTest` were not run on a device.

## Phase 11 — Recurring bills

Schema v3 adds `recurring_items` through `MIGRATION_2_3`. A debit merchant that repeats every 25–35 days (or 6–8 days) within 15% of the amount becomes a bill. The next charge of that merchant moves the paid and due dates. Subscriptions is opened from Budgets and Settings. Budgets lists upcoming bills under the daily chart. A daily WorkManager job reminds 48 hours before `nextDueTimestamp`.

- `core/database/entity/RecurringItemEntity.kt`, `dao/RecurringItemDao.kt`
- `core/database/di/DatabaseModule.kt` (`MIGRATION_2_3`)
- `core/domain/RecurringDetector.kt`
- `ui/subscriptions/SubscriptionsScreen.kt`
- `service/BillReminderWorker.kt`
- `app/schemas/.../3.json`
- `app/src/test/.../RecurringDetectorTest.kt`

Verified: `testDebugUnitTest`.

## Phase 12 — Split expenses

Schema v4 adds `split_entries` through `MIGRATION_3_4`. A debit can be split equally or by custom LKR amounts. Friend shares are IOUs. Your share is the bill minus those shares, and leftover cents stay with you. Linking a credit in the transaction sheet settles open shares. Settled amounts leave that month’s expense total, and the credit is not counted as income. The dashboard hero shows an Owed to Me pill.

- `core/database/entity/SplitEntryEntity.kt`, `dao/SplitDao.kt`
- `core/database/di/DatabaseModule.kt` (`MIGRATION_3_4`)
- `core/domain/SplitManager.kt`
- `ui/transactions/SplitExpenseSheet.kt`, `TransactionDetailSheet.kt`
- `app/schemas/.../4.json`
- `app/src/test/.../SplitManagerTest.kt`

Verified: `testDebugUnitTest`.

## Phase 13 — Credit card cycles

Schema v5 adds nullable `statementDayOfMonth` and `dueDayOfMonth` (1–28) on accounts through `MIGRATION_4_5`. A card’s open cycle is the net spend from the last statement day to the next cut-off. The previous cycle is the statement balance. Utilization is `(used cents * 100) / credit limit`, drawn emerald under 30%, `#FBBF24` from 30% through 70%, and coral above 70%. A credit on a card, including `Card **8812 credited with LKR 45,000.00`, is stored as a transfer named Card Settlement, so it is not income. Dashboard credit cards show a utilization bar, a closing countdown, and Log Card Payment. Statement and due days are edited with the card in Settings.

- `core/database/entity/AccountEntity.kt`
- `core/database/dao/TransactionDao.kt` (`observeNetSpendCents`)
- `core/database/di/DatabaseModule.kt` (`MIGRATION_4_5`)
- `core/domain/CreditCardCycleCalculator.kt`
- `ui/dashboard/CreditCardDetailCard.kt`
- `app/schemas/.../5.json`
- `app/src/test/.../CreditCardCycleCalculatorTest.kt`

Verified: `testDebugUnitTest`.

## Phase 14 — Offline smart query

Search text is parsed on device into a `TransactionFilter`. Phrases cover today through last month and month names, over/above and under/less-than amounts (including `10k` and thousands separators), known category names and merchant keywords, and spent/expenses versus received/income. The transactions search bar applies that filter, shows a pill for each matched part, and a Filtered Total of the visible rows. A query with no timeframe still uses the month pager. Plain words such as `keells` stay a text match.

- `core/domain/search/NaturalQueryParser.kt`
- `ui/transactions/TransactionsScreen.kt`, `TransactionsViewModel.kt`
- `app/src/test/.../NaturalQueryParserTest.kt`

Verified: `testDebugUnitTest`.

## Phase 15 — Receipt photos and on-device OCR

Schema v6 adds nullable `receiptImagePath` on transactions through `MIGRATION_5_6`. Photos are compressed into `filesDir/receipts/` and the relative path is stored on the row and in the backup JSON. ML Kit reads the image on the device. `GRAND TOTAL`, `NET TOTAL`, `TOTAL`, `LKR`, and `Rs.` lines become cent amounts, and the first header line is the suggested merchant. Add Expense has Scan Receipt, which can use the camera or the gallery and fills the amount and merchant. A transaction can attach that photo and open it full screen on a black background, with pinch to zoom.

- `core/database/entity/TransactionEntity.kt`
- `core/database/di/DatabaseModule.kt` (`MIGRATION_5_6`)
- `core/storage/ReceiptStorageManager.kt`
- `core/ocr/ReceiptOcrExtractor.kt`
- `ui/transactions/ManualTransactionSheet.kt`, `TransactionDetailSheet.kt`, `ReceiptCapture.kt`
- `app/schemas/.../6.json`
- `app/src/test/.../ReceiptOcrExtractorTest.kt`

Verified: `testDebugUnitTest`.

## Phase 16 — Savings goals

Schema v7 adds `savings_goals` through `MIGRATION_6_7`. Each jar stores a target and a saved amount in cents, an optional date, and an optional linked account. A credit above LKR 50,000, or one whose merchant contains SALARY or PAYROLL, is a payday. Ingesting that SMS shows a dismissible dashboard banner: Payday detected! Allocate LKR X to your Savings Goals? Dashboard and Budgets show the jars with an animated ring, the monthly amount still required, and + Add Funds.

- `core/database/entity/SavingsGoalEntity.kt`, `dao/SavingsGoalDao.kt`
- `core/database/di/DatabaseModule.kt` (`MIGRATION_6_7`)
- `core/domain/PaydayRuleEngine.kt`, `PaydayPromptStore.kt`
- `ui/goals/SavingsGoalsSection.kt`, `SavingsGoalsViewModel.kt`
- `app/schemas/.../7.json`
- `app/src/test/.../PaydayRuleEngineTest.kt`

Verified: `testDebugUnitTest`.

## Launcher, notification, and empty states

The adaptive icon is a black field with a dark emerald glow and hairline rings, and an emerald rupee-pillar that becomes a pulse. Android 13 themed icons use the white monochrome mark. Status alerts use `ic_notification_pulse`. Empty dashboard, transactions, budgets, subscriptions, and savings goals use `OledEmptyState` with Canvas illustrations. A search with no hits uses the magnifying-glass illustration.

- `res/drawable/ic_launcher_background.xml`, `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`
- `res/drawable/ic_notification_pulse.xml`
- `res/mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml`
- `ui/components/EmptyStateIllustrations.kt`, `OledEmptyState.kt`

Verified: `compileDebugKotlin`.

## Zero-trust security and kinetic dashboard

The merged manifest strips `INTERNET`. Auto Backup is off, and the backup rules exclude the whole app. SQLCipher opens the ledger with a 32-byte passphrase wrapped by Android Keystore (StrongBox, then TEE) and stored in DataStore plus a security-crypto file. The passphrase bytes are wiped with `Arrays.fill` as soon as the database is open. `FLAG_SECURE` stays on. Biometric lock, when enabled, prompts on launch and locks on leave. A shake hides balances. A pasted bank alert clears the clipboard after 30 seconds. The hero balance rolls per digit, the 30-day pulse is draggable, and accounts render as a bank-colored card deck. A clipboard bank SMS offers a one-tap import.

- `core/security/DatabaseKeyManager.kt`, `ShakeDetector.kt`, `AndroidClipboardScrubber.kt`
- `core/database/PlaintextDatabaseMigrator.kt`, `di/DatabaseModule.kt`
- `ui/components/AnimatedRupeeText.kt`, `CashflowPulseChart.kt`, `ClipboardImportBanner.kt`
- `ui/components/BankCardDeck.kt`
- `.cursorrules`, `proguard-rules.pro`

Verified: `testDebugUnitTest`.

## Static analysis

ktlint 13.1.0 (plugin) formats Kotlin and Compose (`android = true`, 120 columns, trailing commas, composable names). Detekt 1.23.8 builds on the default config and fails the build on `kotlin.text.toDouble` / `toFloat` in `src/main`, on `android` / `androidx` imports under `core/parser` and `core/domain/search`, on `Log.d` / `Log.v` / `println`, on wildcard imports, and on `Double` / `Float` money names in `core.database.entity`, `core.parser.model`, and `core.domain` (`:detekt-rules`). `./gradlew check` runs `ktlintCheck` and `detekt`. Existing complexity and magic-number findings are recorded in `config/detekt/baseline.xml`; a new finding still fails the build. Detekt 1.23.8 cannot skip a whole function for `@Composable`, so current long Compose signatures are in that baseline.

- `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`, `settings.gradle.kts`
- `.editorconfig`, `config/detekt/detekt.yml`, `config/detekt/baseline.xml`
- `detekt-rules/`

Verified: `ktlintCheck detekt`.

## ATM cash wallet, radial hub, and expression keypad

ATM and CDM debits stay `DEBIT` in the parser. Ingestion stores them as `TRANSFER` into the seeded Cash Wallet (`CASH` / `WALLET` / `AccountType.WALLET`), so they do not add to monthly expenses. The wallet row is inserted on first create and again when an existing database opens. Schema stays at version 7.

The dashboard hub is an OLED donut with orbiting category nodes. Tapping a node opens the expression keypad (`1250 + 450 * 2` → `215000` cents) on that category and the active account. The same account scope (`All Accounts`, `Liquid Cash Only`, or one account) filters the hub, the cashflow ribbon, and the transaction feed. Settings can create or edit a category from the Material icon grid and neon swatches.

- `core/domain/AtmCashBridge.kt`, `AmountExpression.kt`, `AccountScope.kt`
- `core/domain/TransactionIngestionRepository.kt`, `core/database/DatabaseSeeder.kt`, `core/database/di/DatabaseModule.kt`
- `ui/components/RadialCategoryHub.kt`, `RadialHubGeometry.kt`, `AccountScopeMenu.kt`
- `ui/transactions/QuickCalculatorSheet.kt`, `ManualTransactionSheet.kt`
- `ui/dashboard/DashboardScreen.kt`, `DashboardViewModel.kt`
- `ui/transactions/TransactionsScreen.kt`, `TransactionsViewModel.kt`
- `ui/settings/CategoryEditorSheet.kt`, `SettingsScreen.kt`, `SettingsViewModel.kt`, `ui/format/CategoryIcons.kt`

Verified: `ktlintCheck detekt testDebugUnitTest`.

## Timeframe switcher and salary-cycle budgets

Parsing, categorization, search, and bill detection stay deterministic Kotlin and SQLite. `.cursorrules` bans AI, ML Kit, Firebase, cloud APIs, and HTTP clients. `app/build.gradle.kts` rejects those groups at resolution, and ML Kit is no longer a dependency. Receipt photos stay on device; the keypad still enters the amount.

Dashboard and the transaction ledger share one `TimeframeRange` (`DAY`, `WEEK`, `MONTH`, `YEAR`, `ALL_TIME`, `CUSTOM_RANGE`). The OLED bar steps with `<` `>` or a horizontal swipe, and `Range` opens a Material 3 date-range dialog. Category arcs, income, expenses, and the ledger use that window together.

`budgetCycleStartDay` (1–28, default 1) is sealed in encrypted DataStore. A start day of 25 runs 25 Nov–24 Dec. Category bars draw a vertical pace marker at `(elapsedDays * 100) / totalCycleDays`. Schema stays at version 7.

- `.cursorrules`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `.github/workflows/android-ci.yml`
- `core/domain/TimeframeRange.kt`, `core/domain/BudgetCycle.kt`, `core/security/SettingsPreferences.kt`
- `ui/components/TimeframeSelectorBar.kt`
- `ui/dashboard/DashboardScreen.kt`, `DashboardViewModel.kt`
- `ui/transactions/TransactionsScreen.kt`, `TransactionsViewModel.kt`
- `ui/budgets/BudgetsScreen.kt`, `BudgetsViewModel.kt`
- `ui/settings/BudgetCycleSection.kt`, `BudgetCycleViewModel.kt`, `SettingsScreen.kt`

Verified: `ktlintCheck detekt testDebugUnitTest`.

## Fuzzy merchant match and Quick Settings tile

Merchant text is normalized in pure Kotlin before categorization. Branch numbers, city suffixes, POS prefixes, and card masks drop off, so `KEELLS SUPER KURUNEGALA 02` becomes `KEELLS SUPER`. `MerchantCategorizer` still prefers an exact keyword (user override, then the longer keyword). A miss falls back to normalized token similarity at 0.82 (stored as 820 thousandths, so `core/` stays free of `Double`). `PICKME COLOMBO 03` and `PICKME KANDY` share PickMe; `CARGILLS FOOD CITY 14` and `CARGILLS FOOD CITY 88` share Cargills. A one-character typo (`PIKME`) still matches.

The Quick Settings tile `Log Expense` is `QuickExpenseTileService`, bound with `BIND_QUICK_SETTINGS_TILE` and `@drawable/ic_notification_pulse`. The tap starts `MainActivity` with `EXTRA_OPEN_QUICK_CALCULATOR`. The calculator sheet opens only after the biometric gate is `Open`.

`gradle/libs.versions.toml` has no ML Kit, Firebase, or HTTP client. The manifest still strips `INTERNET` and `ACCESS_NETWORK_STATE`. Schema stays at version 7.

- `core/domain/MerchantFuzzyMatcher.kt`, `MerchantCategorizer.kt`
- `core/domain/MerchantFuzzyMatcherTest.kt`
- `service/QuickExpenseTileService.kt`, `AndroidManifest.xml`
- `MainActivity.kt`, `ui/widget/WidgetLinks.kt`, `ui/navigation/RupeePulseNavHost.kt`

Verified: `ktlintCheck detekt testDebugUnitTest`, `scripts/audit.sh`, and `scripts/audit.ps1` (4 passed).

## Encrypted folder backup and production polish

Backups are AES-256-GCM on the phone. The key is PBKDF2-HMAC-SHA256 (310,000 iterations, 16-byte salt, 12-byte IV) from a recovery passphrase kept in EncryptedSharedPreferences. The `.rpbak` envelope is `RPBAK1`, salt, IV, then ciphertext with the GCM tag. Android's folder picker can point at Google Drive → RupeePulse Backups or a local folder; Drive sync stays in the system provider. A weekly worker writes `rupeepulse_backup_YYYYMMDD.rpbak`, keeps the latest 4, and records the last status. Settings has Backup Now and restore via OpenDocument.

A credit and a debit of the same cent amount on different accounts, within 5 minutes, both become `TRANSFER` and store `linkedTransferId`. Schema 8 adds that column, `tagsCsv`, and `remainingInstallments`. Tags filter the ledger and show a spend total. An installment plan counts down on each debit and deactivates at 0. Merge Duplicate Account moves transactions and bills in one Room transaction, adds the balances, and deletes the extra account.

Settings shows listener connect time, last bank alert, and whether battery optimization is blocking capture, with a one-tap request to ignore optimizations. The dashboard shows the same banner. The manifest still strips `INTERNET` and `ACCESS_NETWORK_STATE`. No ML Kit, Firebase, or HTTP client.

- `core/security/BackupEnvelope.kt`, `BackupCryptoManager.kt`, `ListenerHealthGuard.kt`, `SettingsPreferences.kt`
- `service/AutoBackupWorker.kt`, `BackupFolder.kt`, `PulseNotificationListener.kt`
- `core/domain/TransferPairing.kt`, `TransactionTags.kt`, `AccountMaintenanceUseCase.kt`
- `core/database` migration 7→8, schema `8.json`
- `ui/settings/EncryptedBackupSection.kt`, `ListenerHealthSection.kt`, `MergeAccountSection.kt`

Verified: `ktlintCheck detekt testDebugUnitTest`, `scripts/audit.sh`, and `scripts/audit.ps1` (4 passed).

## Budgets crash fix, lock grace, denser Settings

Budgets no longer feeds an empty series into the Vico chart (that crashed the tab). Cycle bars and the daily chart are shorter for tablet use. Biometric lock keeps a 5-minute grace after you leave the app (Immediate / 5 / 15 in Privacy). Settings is accordion panels so the tab paints fast; Security & Air-Gap is last and only probes when opened.

- `ui/budgets/BudgetsScreen.kt`
- `core/security/BiometricLockManager.kt`, `PrivacyPreferences.kt`
- `ui/settings/SettingsScreen.kt`, `SettingsPanel.kt`, `BudgetCycleSection.kt`
- `ui/settings/EncryptedBackupSection.kt`, `ListenerHealthSection.kt`, `MergeAccountSection.kt`

Verified: `ktlintCheck detekt testDebugUnitTest`.

## Obsidian & Aurora Fintech theme

Canvas and cards use layered Obsidian luminance with rim-lit borders (`Modifier.fintechCard`). Accents are mint, indigo, teal, rose, and sky. The dashboard hero has a soft ambient mesh; the cashflow ribbon uses an indigo→mint stroke and scrub pill. Bank cards use satin brand gradients. Navigation is a floating pill dock with a raised quick-add orb. Category seed colors are jewel-tone. Business logic, Long cents, and the INTERNET strip are unchanged.

- `core/theme/Color.kt`, `Theme.kt`, `.cursorrules`
- `ui/components/FintechModifiers.kt`, `BankCardDeck.kt`, `CashflowPulseChart.kt`
- `ui/dashboard/DashboardScreen.kt`, `ui/navigation/FloatingNavDock.kt`, `RupeePulseNavHost.kt`
- `core/database/DatabaseSeeder.kt`

Verified: `ktlintCheck detekt testDebugUnitTest`.

## Progressive disclosure IA across four tabs

Top-level screens stay glanceable; dense controls move into sheets and focused sub-screens.

- **Dashboard:** Scope pill + privacy eye + Paste SMS; hero liquid + In/Out + credit chip; `BankCardDeck` + 5 recent with See all. Charts leave the home scroll.
- **Transactions:** Search (`NaturalQueryParser`) + Filter badge + month stepper; Account / Type / #Tag live in `TransactionFilterBottomSheet`; 64.dp rows.
- **Budgets:** Segmented Budgets | Insights | Bills. Insights hosts `RadialCategoryHub`, `CashflowPulseChart`, and top merchants; Bills uses upcoming renewals.
- **Settings:** Four hub rows → `AccountsSettingsScreen`, `CategoriesRulesScreen`, `SecuritySettingsScreen`, `BackupSettingsScreen` on type-safe routes; DEBUG SMS simulator stays at the bottom.

- `ui/dashboard/DashboardScreen.kt`, `DashboardViewModel.kt` (recent limit 5)
- `ui/transactions/TransactionsScreen.kt`, `TransactionFilterBottomSheet.kt`
- `ui/budgets/BudgetsScreen.kt`
- `ui/settings/` hub + four sub-screens, `ui/navigation/RupeePulseDestination.kt`, `RupeePulseNavHost.kt`

Verified: `ktlintCheck detekt testDebugUnitTest`.

