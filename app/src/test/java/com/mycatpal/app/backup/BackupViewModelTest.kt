package com.mycatpal.app.backup

import com.mycatpal.app.MainDispatcherRule
import com.mycatpal.app.backup.BackupIssue.Kind
import com.mycatpal.app.data.CatProfileEntity
import com.mycatpal.app.data.DatabaseSnapshot
import com.mycatpal.app.data.FakeBackupStore
import com.mycatpal.app.data.FoodEntity
import com.mycatpal.app.data.MealEntryEntity
import java.io.IOException
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private class FakeDocuments : TextDocuments {
    val files = mutableMapOf<String, String>()
    var failReads = false
    var failWrites = false

    override suspend fun read(uri: String): String {
        if (failReads) throw IOException("read failed")
        return files[uri] ?: throw IOException("no file $uri")
    }

    override suspend fun write(uri: String, text: String) {
        if (failWrites) throw IOException("write failed")
        files[uri] = text
    }
}

class BackupViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 16)
    private val documents = FakeDocuments()

    private val data = DatabaseSnapshot(
        profile = CatProfileEntity(
            name = "Mia",
            birthDate = null,
            weightKg = null,
            neutered = null,
            activityLevel = null,
            notes = null,
            dailyTargetKcal = 200.0,
            targetSource = "MANUAL",
            updatedAt = 1L
        ),
        foods = listOf(FoodEntity(1, "Wet food", null, "G", 85.0, null, null, false, createdAt = 1, updatedAt = 1)),
        entries = listOf(
            MealEntryEntity(1, "2026-12-15", 1, "Wet food", 85.0, "G", 50.0, 42.5, createdAt = 2, updatedAt = 2),
            MealEntryEntity(2, "2026-12-16", null, "Gone", 2.5, "PIECE", 2.0, 5.0, createdAt = 3, updatedAt = 3)
        )
    )
    private val other = DatabaseSnapshot(
        profile = null,
        foods = listOf(FoodEntity(4, "Other", null, "ML", 70.0, null, null, true, createdAt = 9, updatedAt = 9)),
        entries = emptyList()
    )

    private var afterImportRuns = 0

    private fun viewModel(store: FakeBackupStore) =
        BackupViewModel(store, documents, clock = { 777L }, today = { today }, afterImport = { afterImportRuns++ })

    @Test
    fun `suggests a dated file name`() {
        assertEquals("mycatpal-backup-2026-12-16.json", viewModel(FakeBackupStore()).uiState.value.suggestedFileName)
    }

    @Test
    fun `export writes every row to the chosen file`() {
        val viewModel = viewModel(FakeBackupStore(data))

        viewModel.onExport("content://backup")

        assertEquals(BackupStatus.Exported(foodCount = 1, entryCount = 2), viewModel.uiState.value.status)
        val decoded = decodeBackup(documents.files.getValue("content://backup"), today) as BackupDecodeResult.Valid
        assertEquals(data, backupToSnapshot(decoded.backup))
        assertEquals(777L, decoded.backup.exportedAt)
    }

    @Test
    fun `a failed write is reported`() {
        documents.failWrites = true
        val viewModel = viewModel(FakeBackupStore(data))

        viewModel.onExport("content://backup")

        assertEquals(BackupStatus.WriteFailed, viewModel.uiState.value.status)
        assertFalse(viewModel.uiState.value.isWorking)
    }

    @Test
    fun `a valid file is previewed and nothing changes before confirmation`() {
        documents.files["content://file"] = encodeBackup(snapshotToBackup(data, exportedAt = 555L))
        val store = FakeBackupStore(other)
        val viewModel = viewModel(store)

        viewModel.onImportFile("content://file")

        assertEquals(
            ImportPreview(555L, foodCount = 1, entryCount = 2, hasProfile = true),
            viewModel.uiState.value.pendingImport
        )
        assertEquals(other, store.stored)
        assertEquals(0, store.replaceCount)
        assertEquals(0, afterImportRuns)
    }

    @Test
    fun `confirming replaces all data with the file`() {
        documents.files["content://file"] = encodeBackup(snapshotToBackup(data, exportedAt = 555L))
        val store = FakeBackupStore(other)
        val viewModel = viewModel(store)
        viewModel.onImportFile("content://file")

        viewModel.onConfirmImport()

        assertEquals(data, store.stored)
        assertEquals(1, afterImportRuns)
        assertNull(viewModel.uiState.value.pendingImport)
        assertEquals(BackupStatus.Imported(foodCount = 1, entryCount = 2), viewModel.uiState.value.status)
    }

    @Test
    fun `cancelling the confirmation keeps the current data`() {
        documents.files["content://file"] = encodeBackup(snapshotToBackup(data, exportedAt = 555L))
        val store = FakeBackupStore(other)
        val viewModel = viewModel(store)
        viewModel.onImportFile("content://file")

        viewModel.onDismissImport()
        viewModel.onConfirmImport()

        assertNull(viewModel.uiState.value.pendingImport)
        assertEquals(other, store.stored)
        assertEquals(0, store.replaceCount)
        assertEquals(0, afterImportRuns)
    }

    @Test
    fun `an invalid file is refused and nothing changes`() {
        val broken = snapshotToBackup(data, exportedAt = 1L).let {
            it.copy(entries = it.entries.map { e -> e.copy(amount = 0.0) })
        }
        documents.files["content://bad"] = encodeBackup(broken)
        documents.files["content://text"] = "not a backup"
        val store = FakeBackupStore(other)
        val viewModel = viewModel(store)

        viewModel.onImportFile("content://bad")
        assertEquals(
            BackupStatus.Invalid(BackupIssue(Kind.INVALID_ENTRY, position = 1)),
            viewModel.uiState.value.status
        )

        viewModel.onImportFile("content://text")
        assertEquals(BackupStatus.Invalid(BackupIssue(Kind.NOT_A_BACKUP)), viewModel.uiState.value.status)

        assertNull(viewModel.uiState.value.pendingImport)
        assertEquals(other, store.stored)
        assertEquals(0, store.replaceCount)
        assertEquals(0, afterImportRuns)
    }

    @Test
    fun `a file that cannot be read is reported and nothing changes`() {
        documents.failReads = true
        val store = FakeBackupStore(other)
        val viewModel = viewModel(store)

        viewModel.onImportFile("content://file")

        assertEquals(BackupStatus.ReadFailed, viewModel.uiState.value.status)
        assertEquals(other, store.stored)
    }

    @Test
    fun `export then import restores the exported data`() {
        val store = FakeBackupStore(data)
        val viewModel = viewModel(store)
        viewModel.onExport("content://backup")
        store.stored = other

        viewModel.onImportFile("content://backup")
        viewModel.onConfirmImport()

        assertEquals(data, store.stored)
        assertTrue(viewModel.uiState.value.status is BackupStatus.Imported)
    }
}
