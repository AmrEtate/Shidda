package com.shidda.app

import com.shidda.app.data.backup.BackupMetadata
import com.shidda.app.domain.BackupValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 8 unit tests: backup integrity checks before touching data. */
class Phase8LogicTest {

    @Test fun `valid metadata passes`() {
        val check = BackupValidation.checkMetadata(
            BackupMetadata(appVersion = "0.1.0", dbVersion = 1), currentDbVersion = 1,
        )
        assertTrue(check is BackupValidation.MetadataCheck.Valid)
    }

    @Test fun `missing metadata is refused`() {
        val check = BackupValidation.checkMetadata(null, 1)
        assertTrue(check is BackupValidation.MetadataCheck.Invalid)
    }

    @Test fun `newer db version is refused`() {
        val check = BackupValidation.checkMetadata(
            BackupMetadata(appVersion = "9.9", dbVersion = 5), currentDbVersion = 1,
        )
        assertTrue(check is BackupValidation.MetadataCheck.Invalid)
    }

    @Test fun `wrong app is refused`() {
        val check = BackupValidation.checkMetadata(
            BackupMetadata(app = "Other", appVersion = "1.0", dbVersion = 1), 1,
        )
        assertTrue(check is BackupValidation.MetadataCheck.Invalid)
    }

    @Test fun `sqlite header is recognized`() {
        val header = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
        assertTrue(BackupValidation.hasSqliteHeader(header + byteArrayOf(1, 2, 3)))
        assertFalse(BackupValidation.hasSqliteHeader("not a database".toByteArray()))
        assertFalse(BackupValidation.hasSqliteHeader(byteArrayOf()))
    }

    @Test fun `missing tables are listed`() {
        val missing = BackupValidation.missingTables(setOf("exercises", "sets"))
        assertTrue(missing.contains("sessions"))
        assertFalse(missing.contains("exercises"))
        assertEquals(16 - 2, missing.size)
    }

    @Test fun `all 16 tables present means nothing missing`() {
        assertTrue(BackupValidation.missingTables(BackupValidation.REQUIRED_TABLES.toSet()).isEmpty())
    }
}
