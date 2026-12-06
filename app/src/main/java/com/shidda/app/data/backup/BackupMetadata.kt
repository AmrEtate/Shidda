package com.shidda.app.data.backup

import com.shidda.app.data.db.ShiddaDatabase
import org.json.JSONObject

/**
 * Phase 8 modification (approved 2026-12-06, data model defined in
 * Phase 1 so the database version it records is the real one).
 *
 * Every backup ZIP contains `metadata.json` at its root:
 * {
 *   "app": "Shidda",
 *   "app_version": "1.0.0",
 *   "db_version": 1,
 *   "created_at": 1764970000000,
 *   "format_version": 1
 * }
 *
 * Restore rule (Phase 8): read metadata.json FIRST. If `db_version`
 * is newer than the installed app's [ShiddaDatabase.VERSION], refuse
 * the restore with a clear message instead of opening a database the
 * app cannot read. If it is older, apply the matching Room Migration.
 * If metadata.json is missing, refuse — the file is not a Shidda backup.
 */
data class BackupMetadata(
    val app: String = "Shidda",
    val appVersion: String,
    val dbVersion: Int = ShiddaDatabase.VERSION,
    val createdAt: Long = System.currentTimeMillis(),
    val formatVersion: Int = 1,
) {
    fun toJson(): String = JSONObject().apply {
        put("app", app)
        put("app_version", appVersion)
        put("db_version", dbVersion)
        put("created_at", createdAt)
        put("format_version", formatVersion)
    }.toString()

    companion object {
        const val FILE_NAME = "metadata.json"

        fun fromJson(json: String): BackupMetadata? = runCatching {
            val o = JSONObject(json)
            BackupMetadata(
                app = o.optString("app", "Shidda"),
                appVersion = o.optString("app_version", "unknown"),
                dbVersion = o.optInt("db_version", -1),
                createdAt = o.optLong("created_at", 0L),
                formatVersion = o.optInt("format_version", 1),
            )
        }.getOrNull()

        /** Restore gate: true only if this backup can be opened safely. */
        fun isRestoreAllowed(metadata: BackupMetadata): Boolean =
            metadata.app == "Shidda" && metadata.dbVersion in 1..ShiddaDatabase.VERSION
    }
}
