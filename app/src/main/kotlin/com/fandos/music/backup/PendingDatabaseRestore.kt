/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.fandos.music.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import com.fandos.music.R
import com.fandos.music.db.InternalDatabase
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

internal object PendingDatabaseRestore {
    private const val PENDING_DATABASE_NAME = "${InternalDatabase.DB_NAME}.restore"

    fun prepare(context: Context, directory: File, currentVersion: Int) {
        val databaseFile = directory.resolve(InternalDatabase.DB_NAME)
        check(databaseFile.isFile) { context.getString(R.string.restore_missing_content) }
        SQLiteDatabase.openDatabase(
            databaseFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
        ).use { database ->
            check(database.version in 1..currentVersion) { context.getString(R.string.restore_invalid_file) }
            database.rawQuery("PRAGMA quick_check", null).use { cursor ->
                check(cursor.moveToFirst() && cursor.getString(0) == "ok" && !cursor.moveToNext()) {
                    context.getString(R.string.restore_corrupted)
                }
            }
            database.rawQuery("PRAGMA journal_mode = DELETE", null).use { cursor ->
                check(cursor.moveToFirst() && cursor.getString(0).equals("delete", ignoreCase = true)) {
                    context.getString(R.string.restore_failed)
                }
            }
        }
        FileOutputStream(databaseFile, true).use { it.fd.sync() }
    }

    fun commit(context: Context, directory: File) {
        moveReplace(
            source = directory.resolve(InternalDatabase.DB_NAME),
            target = context.getDatabasePath(PENDING_DATABASE_NAME),
        )
    }

    fun install(context: Context) {
        val pendingFile = context.getDatabasePath(PENDING_DATABASE_NAME)
        if (!pendingFile.exists()) return

        listOf("-wal", "-shm", "-journal").forEach { suffix ->
            val sidecar = context.getDatabasePath("${InternalDatabase.DB_NAME}$suffix")
            check(!sidecar.exists() || sidecar.delete()) { "Failed to clear database sidecar" }
        }
        moveReplace(
            source = pendingFile,
            target = context.getDatabasePath(InternalDatabase.DB_NAME),
        )
    }

    private fun moveReplace(source: File, target: File) {
        target.parentFile?.mkdirs()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Files.move(
                source.toPath(),
                target.toPath(),
                ATOMIC_MOVE,
                REPLACE_EXISTING,
            )
        } else {
            if (target.exists() && !target.delete()) {
                throw IllegalStateException("Failed to replace ${target.name}")
            }
            if (!source.renameTo(target)) {
                source.copyTo(target, overwrite = true)
                source.delete()
            }
        }
    }
}
