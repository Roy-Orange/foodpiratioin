package com.royorange.foodpiration

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.royorange.foodpiration.data.PhotoStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PhotoStoreTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun pendingPhotoIsPromotedAndReferencedPhotoSurvivesCleanup() = runBlocking {
        val dir = File(context.filesDir, "food_photos").apply { mkdirs() }
        val pending = File(dir, "pending-test-${System.nanoTime()}.jpg").apply { writeText("photo") }
        val store = PhotoStore(context)
        val promoted = store.promote(pending.absolutePath, "test-uuid")!!
        assertFalse(pending.exists())
        assertTrue(File(promoted).exists())

        val orphan = File(dir, "orphan-${System.nanoTime()}.jpg").apply { writeText("old"); setLastModified(System.currentTimeMillis() - PhotoStore.ORPHAN_GRACE_MS - 1) }
        assertTrue(store.cleanupOrphans(setOf(promoted)) >= 1)
        assertTrue(File(promoted).exists())
        assertFalse(orphan.exists())
        File(promoted).delete()
        Unit
    }
}
