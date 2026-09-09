package com.royorange.foodpiration

import android.content.Intent
import android.net.Uri
import androidx.room.Room
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.royorange.foodpiration.data.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject

@RunWith(AndroidJUnit4::class)
class BackupSharingTest {
    @Test fun sharedBackupUsesContentUriAndCanBeInspected() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = FoodRepository(database)
            repository.save(FoodItem(name="分享测试",customLabel="家人的",expiryDate=LocalDate.now().plusDays(3)))
            val manager = BackupManager(context, repository)

            val uri = manager.createShareUri()
            assertEquals("content", uri.scheme)
            assertEquals("application/zip", context.contentResolver.getType(uri))
            val summary = manager.inspect(uri)
            assertEquals(1, summary.foodCount)
            context.contentResolver.openInputStream(uri).use { assertNotNull(it) }
        } finally {
            database.close()
        }
    }

    @Test fun sendAndViewIntentsExposeIncomingBackupUri() {
        val uri = Uri.parse("content://example/backup.zip")
        assertEquals(uri, backupUriFrom(Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uri)))
        assertEquals(uri, backupUriFrom(Intent(Intent.ACTION_VIEW, uri)))
        assertEquals(null, backupUriFrom(Intent(Intent.ACTION_MAIN)))
    }

    @Test fun invalidManifestCountDoesNotTouchDatabase() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = FoodRepository(database)
            repository.save(FoodItem(name="local", expiryDate=LocalDate.now().plusDays(1)))
            val uuid = UUID.randomUUID().toString()
            val uri = backupUri(context, manifestFoodCount = 2, foods = JSONArray().put(foodJson(uuid, 1)))

            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { BackupManager(context, repository).restore(uri, RestoreMode.REPLACE) }
            }
            assertEquals(listOf("local"), repository.getAll().map { it.name })
        } finally { database.close() }
    }

    @Test fun duplicateFoodUuidIsRejectedBeforeRestore() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = FoodRepository(database)
            val uuid = UUID.randomUUID().toString()
            val foods = JSONArray().put(foodJson(uuid, 1)).put(foodJson(uuid, 2))
            val uri = backupUri(context, manifestFoodCount = 2, foods = foods)

            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { BackupManager(context, repository).restore(uri, RestoreMode.REPLACE) }
            }
            assertEquals(0, repository.getAll().size)
        } finally { database.close() }
    }

    @Test fun mergeOlderBackupPreservesNewerLocalPhoto() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val localPhoto = File(context.cacheDir, "local-${UUID.randomUUID()}.jpg").apply { writeText("new") }
        try {
            val repository = FoodRepository(database)
            val uuid = UUID.randomUUID().toString()
            repository.save(FoodItem(uuid=uuid, name="newer", expiryDate=LocalDate.now().plusDays(1), photoPath=localPhoto.absolutePath, updatedAt=200))
            val uri = backupUri(context, 1, JSONArray().put(foodJson(uuid, 100)), mapOf("photos/$uuid.jpg" to "old".toByteArray()))

            BackupManager(context, repository).restore(uri, RestoreMode.MERGE)

            val restored = repository.getAll().single()
            assertEquals("newer", restored.name)
            assertEquals(localPhoto.absolutePath, restored.photoPath)
            assertEquals("new", localPhoto.readText())
        } finally { database.close(); localPhoto.delete() }
    }

    @Test fun catalogFailureRollsBackFoodsAndKeepsOriginalPhotos() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        for (mode in RestoreMode.entries) {
            val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
            val uuid = UUID.randomUUID().toString()
            val localPhoto = File(context.cacheDir, "original-$uuid.jpg").apply { writeText("original") }
            try {
                val repository = FoodRepository(database)
                repository.save(FoodItem(uuid = uuid, name = "original", expiryDate = LocalDate.now(), photoPath = localPhoto.absolutePath, updatedAt = 1))
                repository.saveBarcodeEntry(BarcodeCatalogEntry("12345670", "original catalog", BarcodeNameSource.LOCAL))
                val before = repository.getAll()
                val catalogBefore = repository.getBarcodeEntries()
                database.openHelper.writableDatabase.execSQL("""
                    CREATE TRIGGER fail_catalog BEFORE INSERT ON barcode_catalog
                    WHEN NEW.barcode = '4006381333931'
                    BEGIN SELECT RAISE(ABORT, 'simulated catalog write failure'); END
                """.trimIndent())
                val catalog = JSONArray().put(JSONObject().apply {
                    put("barcode", "4006381333931"); put("preferredName", "incoming")
                    put("source", "LOCAL"); put("updatedAt", 2)
                })
                val uri = backupUri(context, 1, JSONArray().put(foodJson(uuid, 2)), mapOf(
                    "photos/$uuid.jpg" to "incoming photo".toByteArray(),
                    "barcode_catalog.json" to catalog.toString().toByteArray(),
                ))
                val failure = runCatching { BackupManager(context, repository).restore(uri, mode) }.exceptionOrNull()
                assertNotNull(failure)
                assertTrue(failure.toString().contains("simulated catalog write failure"))
                assertEquals(before, repository.getAll())
                assertEquals(catalogBefore, repository.getBarcodeEntries())
                assertEquals("original", localPhoto.readText())
                assertFalse(File(context.filesDir, "food_photos").listFiles().orEmpty().any { it.name.startsWith("$uuid-restore-") })
            } finally { database.close(); localPhoto.delete() }
        }
    }

    @Test fun successfulRestoreCommitsCatalogAndPhotoTogether() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        var restoredPhoto: File? = null
        try {
            val repository = FoodRepository(database)
            val uuid = UUID.randomUUID().toString()
            val catalog = JSONArray().put(JSONObject().apply {
                put("barcode", "4006381333931"); put("preferredName", "incoming")
                put("source", "LOCAL"); put("updatedAt", 2)
            })
            val uri = backupUri(context, 1, JSONArray().put(foodJson(uuid, 2)), mapOf(
                "photos/$uuid.jpg" to "photo".toByteArray(),
                "barcode_catalog.json" to catalog.toString().toByteArray(),
            ))
            assertEquals(1, BackupManager(context, repository).restore(uri, RestoreMode.REPLACE))
            restoredPhoto = File(repository.getAll().single().photoPath!!)
            assertEquals("photo", restoredPhoto.readText())
            assertEquals("incoming", repository.getBarcodeEntry("4006381333931")?.preferredName)
        } finally { database.close(); restoredPhoto?.delete() }
    }

    private fun foodJson(uuid: String, updatedAt: Long) = JSONObject().apply {
        put("uuid", uuid); put("name", "incoming"); put("expiryDate", "2026-08-01"); put("updatedAt", updatedAt)
    }

    private fun backupUri(context: android.content.Context, manifestFoodCount: Int, foods: JSONArray, extras: Map<String, ByteArray> = emptyMap()): Uri {
        val target = File(context.cacheDir, "test-${UUID.randomUUID()}.zip")
        ZipOutputStream(target.outputStream()).use { zip ->
            val manifest = JSONObject().apply {
                put("formatVersion", BackupManager.FORMAT_VERSION); put("exportedAt", "2026-07-18T00:00:00")
                put("foodCount", manifestFoodCount); put("photoCount", extras.keys.count { it.startsWith("photos/") })
                put("catalogCount", extras["barcode_catalog.json"]?.let { JSONArray(String(it)).length() } ?: 0)
            }
            mapOf("manifest.json" to manifest.toString().toByteArray(), "foods.json" to foods.toString().toByteArray()).plus(extras).forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name)); zip.write(bytes); zip.closeEntry()
            }
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.files", target)
    }
}
