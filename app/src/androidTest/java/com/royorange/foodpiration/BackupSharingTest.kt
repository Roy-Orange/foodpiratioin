package com.royorange.foodpiration

import android.content.Intent
import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.royorange.foodpiration.data.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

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
}
