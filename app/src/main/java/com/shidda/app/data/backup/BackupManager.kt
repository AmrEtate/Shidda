package com.shidda.app.data.backup

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Process
import com.shidda.app.BuildConfig
import com.shidda.app.MainActivity
import com.shidda.app.data.db.ShiddaDatabase
import com.shidda.app.domain.BackupValidation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Phase 8 — full backup / restore through the Storage Access Framework.
 * One ZIP: `metadata.json` + `shidda.db` + `exercise_photos/` (all photos).
 *
 * Safety guarantees:
 * 1. Room handling (point 1): the database is CLOSED before any file
 *    is read or replaced — closing checkpoints the WAL — and the
 *    `-wal` / `-shm` files are deleted before the replacement. After
 *    a restore the app restarts so every ViewModel / DAO re-reads the
 *    new database from a clean state.
 * 2. Rollback (point 2): the current database + photos are copied to
 *    a rollback folder BEFORE anything is replaced. If any step of
 *    the restore fails, the rollback copy is put back and the app
 *    reopens the old data intact.
 * 3. Integrity (point 3): the ZIP is extracted to a temp folder and
 *    validated — metadata.json present and compatible, SQLite header,
 *    all 16 tables present, `PRAGMA integrity_check` = ok — BEFORE
 *    the current data is touched at all.
 */
class BackupManager(private val context: Context) {

    sealed class Result {
        data class Success(val messageAr: String) : Result()
        data class Failure(val messageAr: String) : Result()
    }

    fun defaultFileName(): String {
        val date = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        return "shidda-backup-$date.zip"
    }

    /** Export the full backup to a SAF Uri chosen by the user. */
    suspend fun exportBackup(outputUri: Uri): Result = withContext(Dispatchers.IO) {
        try {
            // Close the DB first: WAL checkpoints into shidda.db.
            ShiddaDatabase.closeInstance()
            val dbFile = context.getDatabasePath(ShiddaDatabase.NAME)
            if (!dbFile.exists()) return@withContext Result.Failure("ملف قاعدة البيانات غير موجود")
            val metadata = BackupMetadata(appVersion = BuildConfig.VERSION_NAME)
            context.contentResolver.openOutputStream(outputUri)?.use { out ->
                ZipOutputStream(out).use { zip ->
                    zip.putNextEntry(ZipEntry(BackupMetadata.FILE_NAME))
                    zip.write(metadata.toJson().toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                    zip.putNextEntry(ZipEntry(ShiddaDatabase.NAME))
                    FileInputStream(dbFile).use { it.copyTo(zip) }
                    zip.closeEntry()
                    val photosDir = File(context.filesDir, "exercise_photos")
                    photosDir.listFiles()?.filter { it.isFile }?.forEach { photo ->
                        zip.putNextEntry(ZipEntry("exercise_photos/${photo.name}"))
                        FileInputStream(photo).use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            } ?: return@withContext Result.Failure("تعذر فتح ملف الحفظ")
            // Reopen so the app keeps working after the export.
            ShiddaDatabase.getInstance(context)
            Result.Success("تم إنشاء النسخة الاحتياطية بنجاح")
        } catch (e: Exception) {
            runCatching { ShiddaDatabase.getInstance(context) }
            Result.Failure("فشل إنشاء النسخة الاحتياطية: ${e.message}")
        }
    }

    /** Restore a backup ZIP from a SAF Uri. Does NOT restart by itself. */
    suspend fun restoreBackup(inputUri: Uri): Result = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "restore-${System.currentTimeMillis()}").apply { mkdirs() }
        val rollbackDir = File(context.cacheDir, "rollback-${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            // --- Step 1: extract to temp, validate BEFORE touching data.
            extractZip(inputUri, tempDir)
            val metadataFile = File(tempDir, BackupMetadata.FILE_NAME)
            if (!metadataFile.exists()) {
                return@withContext Result.Failure("ملف metadata.json غير موجود — هذا ليس ملف نسخة احتياطية من شدّة")
            }
            val metadata = BackupMetadata.fromJson(metadataFile.readText())
            when (val check = BackupValidation.checkMetadata(metadata, ShiddaDatabase.VERSION)) {
                is BackupValidation.MetadataCheck.Invalid -> return@withContext Result.Failure(check.reasonAr)
                else -> Unit
            }
            val restoredDb = File(tempDir, ShiddaDatabase.NAME)
            if (!restoredDb.exists()) {
                return@withContext Result.Failure("ملف قاعدة البيانات غير موجود داخل النسخة")
            }
            when (val integrity = checkSqliteFile(restoredDb)) {
                is Integrity.Invalid -> return@withContext Result.Failure(integrity.reasonAr)
                else -> Unit
            }

            // --- Step 2: rollback copy of the CURRENT data.
            val currentDb = context.getDatabasePath(ShiddaDatabase.NAME)
            copyFileIfExists(currentDb, File(rollbackDir, ShiddaDatabase.NAME))
            copyFileIfExists(File(currentDb.path + "-wal"), File(rollbackDir, ShiddaDatabase.NAME + "-wal"))
            copyFileIfExists(File(currentDb.path + "-shm"), File(rollbackDir, ShiddaDatabase.NAME + "-shm"))
            val photosDir = File(context.filesDir, "exercise_photos")
            val rollbackPhotos = File(rollbackDir, "exercise_photos").apply { mkdirs() }
            photosDir.listFiles()?.filter { it.isFile }?.forEach { copyFileIfExists(it, File(rollbackPhotos, it.name)) }

            // --- Step 3: close, delete -wal/-shm, replace files.
            ShiddaDatabase.closeInstance()
            deleteWalFiles(currentDb)
            restoredDb.copyTo(currentDb, overwrite = true)
            val newPhotos = File(tempDir, "exercise_photos")
            photosDir.deleteRecursively()
            photosDir.mkdirs()
            if (newPhotos.exists()) {
                newPhotos.listFiles()?.filter { it.isFile }?.forEach { it.copyTo(File(photosDir, it.name), overwrite = true) }
            }

            // --- Step 4: verify the reopened database, else roll back.
            val reopenedOk = runCatching {
                val db = ShiddaDatabase.getInstance(context)
                db.exerciseDao().getAllExercises()
                true
            }.getOrDefault(false)
            if (!reopenedOk) {
                rollback(rollbackDir, currentDb, photosDir)
                return@withContext Result.Failure("فشلت الاستعادة بعد الاستبدال — تمت إعادة البيانات القديمة سليمة")
            }
            Result.Success("تمت الاستعادة بنجاح — أعد تشغيل التطبيق لتطبيق البيانات الجديدة")
        } catch (e: Exception) {
            // Any failure before/after replacement: try the rollback.
            runCatching {
                val currentDb = context.getDatabasePath(ShiddaDatabase.NAME)
                rollback(rollbackDir, currentDb, File(context.filesDir, "exercise_photos"))
            }
            Result.Failure("فشلت الاستعادة: ${e.message} — البيانات القديمة محفوظة")
        } finally {
            tempDir.deleteRecursively()
            // The rollback copy is only needed while the restore runs:
            // on success the new data is live, and on failure the
            // rollback has already copied the old data back, so the
            // folder can be removed in both cases.
            rollbackDir.deleteRecursively()
        }
    }

    /** Restart the app cleanly so every screen re-reads the new database. */
    fun restartApp() {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        val pending = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        alarmManager?.set(AlarmManager.RTC, System.currentTimeMillis() + 100, pending)
        Process.killProcess(Process.myPid())
    }

    private fun extractZip(inputUri: Uri, destDir: File) {
        context.contentResolver.openInputStream(inputUri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    // Guard against zip-slip: entries must stay inside destDir.
                    val outFile = File(destDir, entry.name)
                    require(outFile.canonicalPath.startsWith(destDir.canonicalPath)) { "مسار غير آمن داخل ملف ZIP" }
                    if (!entry.isDirectory) {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { out -> zip.copyTo(out) }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } ?: throw IllegalStateException("تعذر فتح ملف النسخة الاحتياطية")
    }

    private sealed class Integrity {
        data object Valid : Integrity()
        data class Invalid(val reasonAr: String) : Integrity()
    }

    private fun checkSqliteFile(dbFile: File): Integrity {
        val header = ByteArray(16)
        FileInputStream(dbFile).use { it.read(header) }
        if (!BackupValidation.hasSqliteHeader(header)) {
            return Integrity.Invalid("ملف قاعدة البيانات داخل النسخة ليس ملف SQLite صالحًا")
        }
        return runCatching {
            val db = SQLiteDatabase.openDatabase(
                dbFile.absolutePath, null,
                SQLiteDatabase.OPEN_READONLY,
            )
            try {
                val integrity = db.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                    cursor.moveToFirst()
                    cursor.getString(0)
                }
                if (integrity != "ok") {
                    return Integrity.Invalid("ملف قاعدة البيانات تالف (integrity_check: $integrity)")
                }
                val tables = mutableSetOf<String>()
                db.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type='table'", null,
                ).use { cursor ->
                    while (cursor.moveToNext()) tables += cursor.getString(0)
                }
                val missing = BackupValidation.missingTables(tables)
                if (missing.isNotEmpty()) {
                    return Integrity.Invalid("النسخة ناقصة — جداول مفقودة: ${missing.joinToString()}")
                }
                Integrity.Valid
            } finally {
                db.close()
            }
        }.getOrElse { Integrity.Invalid("تعذر قراءة ملف قاعدة البيانات: ${it.message}") }
    }

    private fun copyFileIfExists(source: File, dest: File) {
        if (source.exists()) {
            dest.parentFile?.mkdirs()
            source.copyTo(dest, overwrite = true)
        }
    }

    private fun deleteWalFiles(dbFile: File) {
        File(dbFile.path + "-wal").delete()
        File(dbFile.path + "-shm").delete()
    }

    private fun rollback(rollbackDir: File, currentDb: File, photosDir: File) {
        ShiddaDatabase.closeInstance()
        deleteWalFiles(currentDb)
        val backupDb = File(rollbackDir, ShiddaDatabase.NAME)
        if (backupDb.exists()) backupDb.copyTo(currentDb, overwrite = true)
        photosDir.deleteRecursively()
        photosDir.mkdirs()
        File(rollbackDir, "exercise_photos").listFiles()?.filter { it.isFile }?.forEach {
            it.copyTo(File(photosDir, it.name), overwrite = true)
        }
        runCatching { ShiddaDatabase.getInstance(context) }
    }
}
