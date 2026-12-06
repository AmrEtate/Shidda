package com.shidda.app.domain

import com.shidda.app.data.backup.BackupMetadata

/**
 * Phase 8 (point 3) — backup integrity checks, pure and unit-testable.
 * These run BEFORE the current data is touched: a bad file must be
 * refused while the user's data is still intact.
 */
object BackupValidation {

    private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    /** Tables a valid Shidda database must contain (Room v1, 16 tables). */
    val REQUIRED_TABLES = listOf(
        "muscle_regions", "muscle_groups", "muscle_subgroups", "equipment",
        "exercises", "exercise_primary_muscles", "exercise_secondary_muscles",
        "exercise_equipment", "routines", "routine_days", "routine_day_exercises",
        "sessions", "session_exercises", "sets", "personal_records", "reminder_phrases",
    )

    sealed class MetadataCheck {
        data object Valid : MetadataCheck()
        data class Invalid(val reasonAr: String) : MetadataCheck()
    }

    /** metadata.json must exist, belong to Shidda, and have a usable db_version. */
    fun checkMetadata(metadata: BackupMetadata?, currentDbVersion: Int): MetadataCheck = when {
        metadata == null -> MetadataCheck.Invalid("ملف metadata.json غير موجود — هذا ليس ملف نسخة احتياطية من شدّة")
        metadata.app != "Shidda" -> MetadataCheck.Invalid("هذا الملف ليس نسخة احتياطية من تطبيق شدّة")
        metadata.formatVersion != 1 -> MetadataCheck.Invalid("صيغة النسخة الاحتياطية غير مدعومة (format_version = ${metadata.formatVersion})")
        metadata.dbVersion < 1 -> MetadataCheck.Invalid("إصدار قاعدة البيانات في النسخة غير صالح")
        metadata.dbVersion > currentDbVersion -> MetadataCheck.Invalid(
            "النسخة من إصدار أحدث (db_version = ${metadata.dbVersion}) ولا يمكن فتحها بهذا الإصدار من التطبيق — حدّث التطبيق أولًا",
        )
        else -> MetadataCheck.Valid
    }

    /** First 16 bytes of a SQLite file are always "SQLite format 3\0". */
    fun hasSqliteHeader(firstBytes: ByteArray): Boolean {
        if (firstBytes.size < SQLITE_HEADER.size) return false
        return firstBytes.take(SQLITE_HEADER.size).toByteArray().contentEquals(SQLITE_HEADER)
    }

    /** All required tables must be present in sqlite_master. */
    fun missingTables(foundTables: Set<String>): List<String> =
        REQUIRED_TABLES.filter { it !in foundTables }
}
