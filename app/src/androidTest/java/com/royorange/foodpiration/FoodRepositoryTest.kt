package com.royorange.foodpiration

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.royorange.foodpiration.data.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class FoodRepositoryTest {
    private lateinit var database: AppDatabase
    private lateinit var repository: FoodRepository

    @Before fun setup() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repository = FoodRepository(database)
    }

    @After fun close() = database.close()

    @Test fun ordinaryEditKeepsDeliveryButExpiryEditResetsIt() = runBlocking {
        val id = repository.save(FoodItem(name = "牛奶", expiryDate = LocalDate.of(2026, 7, 20)))
        val original = repository.get(id)!!
        assertEquals(listOf(ReminderStage.DAY), repository.claimReminderDeliveries(id, listOf(ReminderStage.DAY)))

        repository.save(original.copy(name = "鲜牛奶"))
        assertEquals(emptyList<ReminderStage>(), repository.claimReminderDeliveries(id, listOf(ReminderStage.DAY)))

        repository.save(repository.get(id)!!.copy(expiryDate = LocalDate.of(2026, 7, 25)))
        assertEquals(listOf(ReminderStage.DAY), repository.claimReminderDeliveries(id, listOf(ReminderStage.DAY)))
    }

    @Test fun batchStatusAndLocationUpdatesAreAppliedTogether() = runBlocking {
        val first = repository.save(FoodItem(name = "牛奶", expiryDate = LocalDate.now().plusDays(2)))
        val second = repository.save(FoodItem(name = "酸奶", expiryDate = LocalDate.now().plusDays(3)))
        val ids = setOf(first, second)

        assertEquals(2, repository.moveAll(ids, "冰箱上层").size)
        assertEquals(setOf("冰箱上层"), repository.getAll().map { it.location }.toSet())
        assertEquals(2, repository.markAll(ids, FoodStatus.DISCARDED).size)
        assertEquals(setOf(FoodStatus.DISCARDED), repository.getAll().map { it.status }.toSet())
    }

    @Test fun terminalActionCanRestorePreviousStatusAndQuantity() = runBlocking {
        val id = repository.save(FoodItem(name="牛奶",quantity="2",quantityUnit="盒",expiryDate=LocalDate.now().plusDays(2)))
        val events = repository.discard(id)
        assertEquals(FoodStatus.DISCARDED, repository.get(id)?.status)

        assertEquals(1, repository.undo(events))
        assertEquals(FoodStatus.ACTIVE, repository.get(id)?.status)
        assertEquals("2", repository.get(id)?.quantity)
    }

    @Test fun localBarcodeNameWinsOverRemoteCatalogEntry() = runBlocking {
        val barcode = "4006381333931"
        repository.saveBarcodeEntry(BarcodeCatalogEntry(barcode, "本机名称", BarcodeNameSource.LOCAL, 10))
        repository.mergeBarcodeEntries(listOf(BarcodeCatalogEntry(barcode, "远程名称", BarcodeNameSource.OPEN_FOOD_FACTS, 20)))
        assertEquals("本机名称", repository.getBarcodeEntry(barcode)?.preferredName)

        repository.mergeBarcodeEntries(listOf(BarcodeCatalogEntry(barcode, "更新后的本机名称", BarcodeNameSource.LOCAL, 30)))
        assertEquals("更新后的本机名称", repository.getBarcodeEntry(barcode)?.preferredName)
    }
}
