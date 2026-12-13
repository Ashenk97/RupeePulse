package lk.rupeepulse.app.core.database

import android.content.Context
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File
import android.database.sqlite.SQLiteDatabase as FrameworkDatabase

internal object PlaintextDatabaseMigrator {
    fun encryptIfNeeded(
        context: Context,
        name: String,
        passphrase: ByteArray,
    ) {
        val file = context.getDatabasePath(name)
        if (!file.exists() || file.length() == 0L) return
        val header = ByteArray(16)
        file.inputStream().use { input ->
            if (input.read(header) < header.size) return
        }
        if (!header.toString(Charsets.US_ASCII).startsWith("SQLite format 3")) return
        checkpoint(file)
        val plain = File(file.parentFile, "$name.plain")
        if (!file.renameTo(plain)) return
        try {
            export(plain, file, passphrase)
            plain.delete()
            File(file.parentFile, "$name-wal").delete()
            File(file.parentFile, "$name-shm").delete()
            File(file.parentFile, "$name.plain-wal").delete()
            File(file.parentFile, "$name.plain-shm").delete()
        } catch (error: Exception) {
            if (file.exists()) file.delete()
            plain.renameTo(file)
            throw error
        }
    }

    private fun checkpoint(file: File) {
        val db =
            FrameworkDatabase.openDatabase(
                file.absolutePath,
                null,
                FrameworkDatabase.OPEN_READWRITE,
            )
        db.rawQuery("PRAGMA wal_checkpoint(FULL)", null).use { cursor -> cursor.moveToFirst() }
        db.close()
    }

    private fun export(
        plain: File,
        encrypted: File,
        passphrase: ByteArray,
    ) {
        val db =
            SQLiteDatabase.openDatabase(
                plain.absolutePath,
                ByteArray(0),
                null,
                SQLiteDatabase.OPEN_READWRITE,
                null,
            )
        try {
            val hex = passphrase.joinToString(separator = "") { byte -> "%02x".format(byte) }
            val path = encrypted.absolutePath.replace("'", "''")
            db.rawExecSQL("ATTACH DATABASE '$path' AS encrypted KEY \"x'$hex'\"")
            db.rawExecSQL("SELECT sqlcipher_export('encrypted')")
            db.rawExecSQL("DETACH DATABASE encrypted")
        } finally {
            db.close()
        }
    }
}
