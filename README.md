# RupeePulse

Local-first ledger for Sri Lankan bank SMS. Package `lk.rupeepulse.app`. Amounts are `Long` cents. The only network call is the daily NTB buying-rate fetch.

<p>
  <img alt="Kotlin 2.1" src="https://img.shields.io/badge/Kotlin-2.1-000000?style=flat-square&logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack_Compose-000000?style=flat-square&logo=jetpackcompose&logoColor=white">
  <img alt="SQLCipher AES-256" src="https://img.shields.io/badge/SQLCipher-AES--256-000000?style=flat-square">
  <img alt="NTB rates only" src="https://img.shields.io/badge/Network-NTB_rates_only-000000?style=flat-square">
  <img alt="Min SDK 26" src="https://img.shields.io/badge/Min_SDK-26-000000?style=flat-square&logo=android&logoColor=white">
</p>

Compile SDK 35, target SDK 35, Java 17 bytecode. Kotlin 2.1.20. Room 2.7.1 on SQLCipher 4.6.1.

## Zero-trust security

The ledger stays on the device. Four controls enforce that.

- **Android Keystore.** A 32-byte SQLCipher passphrase is wrapped with an AES-256-GCM key. The key is created in StrongBox when the device has it, and in the TEE otherwise. The wrapped passphrase is stored in encrypted DataStore and in a security-crypto `EncryptedFile`. It is not logged or hardcoded.
- **SQLCipher.** `rupee_pulse.db` is AES-256. A plaintext database is migrated once, then the plain file is deleted.
- **`FLAG_SECURE`.** `MainActivity` sets it for the whole session, so screenshots, screen recording, and Recents thumbnails stay blocked.
- **NTB rates only.** The manifest grants `android.permission.INTERNET` so the app can read Nations Trust Bank buying rates from LankaRates at 10:00 Asia/Colombo. `ACCESS_NETWORK_STATE` stays stripped. `READ_SMS` and `RECEIVE_SMS` are not requested. Alerts arrive through `NotificationListenerService`.

Biometric lock prompts on launch and locks again on `ON_STOP`. A shake hides balances. A pasted bank alert is cleared from the clipboard 30 seconds after it is read. Cloud backup is off (`allowBackup="false"`).

## Banks and payment rails

| Institution | Code | Alerts the parser accepts |
| --- | --- | --- |
| Commercial Bank | `COMBANK` | POS debits, online card authorizations, CEFT in and out, ATM withdrawals, standing orders (`LKR` and `Rs.`) |
| Sampath Bank | `SAMPATH` | Vishwa transfers, SampathCard purchases, LankaQR payments, credit-card bill settlements |
| Hatton National Bank | `HNB` | Debits and credits, missing available balance, `Avail Limit` |
| Bank of Ceylon | `BOC` | Debits, credits, ATM withdrawals |
| Seylan Bank | `SEYLAN` | Debits, credits, QR payments |
| Nations Trust Bank | `NTB` | POS debits, credits, card available limit |
| FriMi | `FRIMI` | Wallet debits and credits |
| DFCC Bank | `DFCC` | Account debits and credits, card alerts, outbound transfers |
| National Development Bank | `NDB` | Account alerts, card debits, card payments |
| Peoples Bank | `PEOPLES` | Account debits and credits, fund transfers, card payments |
| National Savings Bank | `NSB` | Account debits and credits |
| Standard Chartered | `STANCHART` | Credit-card payments |
| Pan Asia Bank | `PANASIA` | Standard debit and credit alerts |
| LankaQR | rail | QR merchant payments |
| CEFT | rail | Interbank transfers |

Foreign-currency card spend (USD, EUR, SGD, and the other parsed ISO codes) keeps the original currency cents. OTP, declined, and promotional messages are ignored. The golden set is `app/src/test/resources/sl_bank_sms_corpus.json`.

## Layout

`core/parser` and `core/domain/search` are pure Kotlin. Android imports stay outside those trees.

```text
lk.rupeepulse.app
├── core
│   ├── parser          SMS rules, MoneyParser, prefilter
│   ├── security        Keystore, biometrics, clipboard, network-scope probe
│   ├── database        Room entities, DAOs, SQLCipher open helper
│   ├── domain          ingestion, FX, categories, search, budgets
│   └── fx              LankaRates NTB buying-rate parser
├── service             notification listener, bill reminder, 10:00 rate worker
└── ui                  Compose shell, ledger, dashboard, widget
```

## Build

JDK 21 and Android SDK 35.

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

On Windows the wrapper is `gradlew.bat` with the same tasks. `scripts/audit.sh` and `scripts/audit.ps1` re-check the manifest (`INTERNET` granted, `ACCESS_NETWORK_STATE` stripped), the pure-Kotlin boundary, monetary `Double`/`Float`, and leftover `TODO` / `FIXME` comments.
