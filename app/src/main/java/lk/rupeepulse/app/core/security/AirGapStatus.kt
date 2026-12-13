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

private val BLOCKED_NETWORK_PERMISSIONS =
    setOf(
        "android.permission.INTERNET",
        "android.permission.ACCESS_NETWORK_STATE",
    )

fun networkPermissionsAbsent(requestedPermissions: Array<String>?): Boolean =
    requestedPermissions?.none { it in BLOCKED_NETWORK_PERMISSIONS } ?: true

fun airGapChecks(
    databaseHeader: ByteArray?,
    backing: KeystoreBacking,
    requestedPermissions: Array<String>?,
    flagSecure: Boolean,
    listenerEnabled: Boolean,
): List<AirGapCheck> {
    val cipher = databaseIsSqlCipher(databaseHeader)
    val keystoreOk = backing == KeystoreBacking.STRONGBOX || backing == KeystoreBacking.TEE
    val airGap = networkPermissionsAbsent(requestedPermissions)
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
            label = "Zero-Internet air-gap",
            detail =
                if (airGap) {
                    "INTERNET and ACCESS_NETWORK_STATE absent"
                } else {
                    "A network permission is declared"
                },
            ok = airGap,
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
