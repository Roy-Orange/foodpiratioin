package com.royorange.foodpiration

import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.royorange.foodpiration.data.*
import com.royorange.foodpiration.ui.MainViewModel
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class BarcodeFormRegressionTest {
    private suspend fun awaitState(condition: () -> Boolean) {
        withTimeout(5_000) { while (!condition()) delay(20) }
    }

    @Test fun rescanningWhileEditingUpdatesOriginalRecord() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FoodpirationApplication
        val database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        val store = ViewModelStore()
        try {
            val repository = FoodRepository(database)
            val id = repository.save(FoodItem(name = "旧名称", barcode = "12345670", expiryDate = LocalDate.now().plusDays(3), quantity = "2"))
            repository.saveBarcodeEntry(BarcodeCatalogEntry("4006381333931", "新名称", BarcodeNameSource.LOCAL))
            val vm = withContext(Dispatchers.Main) {
                MainViewModel(app, repository).also { store.put("test", it) }
            }
            val original = repository.get(id)!!
            withContext(Dispatchers.Main) {
                vm.edit(original)
                vm.rescanBarcode()
                vm.acceptScannedBarcode("4006381333931")
            }
            awaitState { !vm.state.value.form.lookupInProgress }
            assertEquals(id, vm.state.value.form.editingId)
            assertEquals(original, repository.get(id))
            assertEquals("新名称", vm.state.value.form.name)
            withContext(Dispatchers.Main) { vm.save() }
            awaitState { !vm.state.value.isSaving }
            val saved = repository.getAll().single()
            assertEquals(id, saved.id)
            assertEquals(original.uuid, saved.uuid)
            assertEquals("4006381333931", saved.barcode)
            assertEquals("新名称", saved.name)
            assertEquals("2", saved.quantity)
        } finally {
            withContext(Dispatchers.Main) { store.clear() }
            database.close()
        }
    }

    @Test fun delayedLookupDoesNotEraseUnsavedDateAndQuantityChanges() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FoodpirationApplication
        val database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        val store = ViewModelStore()
        val response = CompletableDeferred<ProductLookupResult>()
        try {
            val lookup = object : ProductLookupService {
                override suspend fun lookup(barcode: String) = response.await()
            }
            val vm = withContext(Dispatchers.Main) {
                MainViewModel(app, FoodRepository(database), lookup).also { store.put("test", it) }
            }
            val expiry = LocalDate.now().plusDays(7)
            withContext(Dispatchers.Main) {
                vm.openScanner()
                vm.acceptScannedBarcode("4006381333931")
                vm.setExpiry(expiry)
                vm.updateForm { it.copy(quantity = "3") }
            }
            response.complete(ProductLookupResult("牛奶"))
            awaitState { !vm.state.value.form.lookupInProgress }
            assertEquals("牛奶", vm.state.value.form.name)
            assertEquals(expiry, vm.state.value.form.expiryDate)
            assertEquals("3", vm.state.value.form.quantity)
            assertNull(vm.state.value.formBaseline.expiryDate)
            assertEquals("", vm.state.value.formBaseline.quantity)
            assertNotEquals(vm.state.value.formBaseline, vm.state.value.form)
        } finally {
            withContext(Dispatchers.Main) { store.clear() }
            database.close()
        }
    }
}
