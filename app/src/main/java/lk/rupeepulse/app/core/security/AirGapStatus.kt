package lk.rupeepulse.app.core.security

enum class KeystoreBacking {
    STRONGBOX,
    TEE,
    SOFTWARE,
    MISSING,
}

data class AirGapCheck(
    val label: String,
    val detail: String,
    val ok: Boolean,
)

private val SQLITE_PLAINTEXT = "SQLite format 3".encodeToByteArray()

fun databaseIsSqlCipher(header: ByteArray?): Boolean {
    if (header == null || header.size < SQLITE_PLAINTEXT.size) return false
    return !header.copyOf(SQLITE_PLAINTEXT.size).contentEquals(SQLITE_PLAINTEXT)
}

private const val INTERNET_PERMISSION = "android.permission.INTERNET"
private const val NETWORK_STATE_PERMISSION = "android.permission.ACCESS_NETWORK_STATE"

fun internetGranted(requestedPermissions: Array<String>?): Boolean =
    requestedPermissions?.contains(INTERNET_PERMISSION) == true

fun networkStateAbsent(requestedPermissions: Array<String>?): Boolean =
    requestedPermissions?.none { it == NETWORK_STATE_PERMISSION } ?: true

fun airGapChecks(
    databaseHeader: ByteArray?,
    backing: KeystoreBacking,
    requestedPermissions: Array<String>?,
    flagSecure: Boolean,
    listenerEnabled: Boolean,
): List<AirGapCheck> {
    val cipher = databaseIsSqlCipher(databaseHeader)
    val keystoreOk = backing == KeystoreBacking.STRONGBOX || backing == KeystoreBacking.TEE
    val internet = internetGranted(requestedPermissions)
    val noNetworkState = networkStateAbsent(requestedPermissions)
    val networkOk = internet && noNetworkState
    val shield = flagSecure && listenerEnabled
    return listOf(
        AirGapCheck(
            label = "SQLCipher AES-256",
            detail = if (cipher) "Database file is encrypted" else "Database is not an encrypted SQLCipher file",
            ok = cipher,
        ),
        AirGapCheck(
            label = "Android Keystore",
            detail =
                when (backing) {
                    KeystoreBacking.STRONGBOX -> "StrongBox"
                    KeystoreBacking.TEE -> "Trusted Execution Environment"
                    KeystoreBacking.SOFTWARE -> "Key is not hardware-backed"
                    KeystoreBacking.MISSING -> "Wrapping key is not in the keystore yet"
                },
            ok = keystoreOk,
        ),
        AirGapCheck(
            label = "NTB rate network scope",
            detail =
                when {
                    networkOk -> "INTERNET granted for daily NTB rates; ACCESS_NETWORK_STATE absent"
                    !internet -> "INTERNET is missing, so NTB rates cannot update"
                    else -> "ACCESS_NETWORK_STATE is declared"
                },
            ok = networkOk,
        ),
        AirGapCheck(
            label = "Screen shield and listener",
            detail =
                buildString {
                    append(if (flagSecure) "FLAG_SECURE on" else "FLAG_SECURE off")
                    append(" · ")
                    append(if (listenerEnabled) "Notification listener enabled" else "Notification listener off")
                },
            ok = shield,
        ),
    )
}
