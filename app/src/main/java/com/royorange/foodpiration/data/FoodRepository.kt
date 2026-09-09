package com.royorange.foodpiration.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

class FoodRepository(private val database: AppDatabase) {
    private val foodDao = database.foodDao()
    private val deliveryDao = database.reminderDeliveryDao()
    private val eventDao = database.foodEventDao()
    private val barcodeDao = database.barcodeCatalogDao()
    val foods: Flow<List<FoodItem>> = foodDao.observeAll()

    suspend fun save(item: FoodItem): Long = database.withTransaction {
        if (item.id == 0L) {
            val id = foodDao.insert(item)
            eventDao.insert(FoodEvent(foodId = id, type = FoodEventType.CREATED))
            return@withTransaction id
        }
        val existing = foodDao.getById(item.id) ?: error("Food ${item.id} no longer exists")
        val updated = foodDao.update(item.copy(updatedAt = System.currentTimeMillis()))
        check(updated == 1) { "Food ${item.id} no longer exists" }
        if (existing.expiryDate != item.expiryDate) deliveryDao.clearForFood(item.id)
        eventDao.insert(FoodEvent(foodId = item.id, type = FoodEventType.UPDATED))
        item.id
    }
    suspend fun get(id: Long) = foodDao.getById(id)
    suspend fun getAll() = foodDao.getAll()
    suspend fun getActive() = foodDao.getActive()
    suspend fun getBarcodeEntry(barcode: String) = barcodeDao.get(barcode)
    suspend fun getBarcodeEntries() = barcodeDao.getAll()
    suspend fun saveBarcodeEntry(entry: BarcodeCatalogEntry) = barcodeDao.upsert(entry)
    suspend fun delete(item: FoodItem) = foodDao.delete(item)
    fun events(foodId: Long): Flow<List<FoodEvent>> = eventDao.observeForFood(foodId)

    suspend fun consume(id: Long): List<Long> = markOne(id, FoodStatus.CONSUMED)
    suspend fun discard(id: Long): List<Long> = markOne(id, FoodStatus.DISCARDED)
    suspend fun restore(id: Long): List<Long> = database.withTransaction {
        val before = foodDao.getById(id) ?: return@withTransaction emptyList()
        foodDao.restore(id)
        listOf(eventDao.insert(FoodEvent(foodId=id, type=FoodEventType.RESTORED, previousStatus=before.status.name, previousQuantity=before.quantity, previousLocation=before.location, previousConsumedAt=before.consumedAt, newStatus=FoodStatus.ACTIVE.name)))
    }

    private suspend fun markOne(id: Long, status: FoodStatus): List<Long> = database.withTransaction {
        val before = foodDao.getById(id) ?: return@withTransaction emptyList()
        if (status == FoodStatus.CONSUMED) foodDao.markConsumed(id) else foodDao.markDiscarded(id)
        val type = if (status == FoodStatus.CONSUMED) FoodEventType.CONSUMED else FoodEventType.DISCARDED
        listOf(eventDao.insert(FoodEvent(foodId=id, type=type, previousStatus=before.status.name, previousQuantity=before.quantity, previousLocation=before.location, previousConsumedAt=before.consumedAt, newStatus=status.name)))
    }

    suspend fun markAll(ids: Set<Long>, status: FoodStatus): List<Long> = database.withTransaction {
        if (ids.isEmpty()) return@withTransaction emptyList()
        require(status != FoodStatus.ACTIVE) { "Batch terminal status must be consumed or discarded" }
        val before = ids.mapNotNull { foodDao.getById(it) }
        foodDao.markAll(ids.toList(), status, System.currentTimeMillis())
        val type = if (status == FoodStatus.CONSUMED) FoodEventType.CONSUMED else FoodEventType.DISCARDED
        before.map { eventDao.insert(FoodEvent(foodId=it.id, type=type, previousStatus=it.status.name, previousQuantity=it.quantity, previousLocation=it.location, previousConsumedAt=it.consumedAt, newStatus=status.name)) }
    }

    suspend fun moveAll(ids: Set<Long>, location: String?): List<Long> = database.withTransaction {
        if (ids.isEmpty()) return@withTransaction emptyList()
        val target = location?.trim()?.ifBlank { null }
        val before = ids.mapNotNull { foodDao.getById(it) }
        foodDao.moveAll(ids.toList(), target, System.currentTimeMillis())
        before.map { eventDao.insert(FoodEvent(foodId=it.id, type=FoodEventType.MOVED, previousStatus=it.status.name, previousQuantity=it.quantity, previousLocation=it.location, newLocation=target)) }
    }

    suspend fun undo(eventIds: List<Long>): Int = database.withTransaction {
        if (eventIds.isEmpty()) return@withTransaction 0
        val events = eventDao.getByIds(eventIds)
        val undone = mutableListOf<Long>()
        events.forEach { event ->
            val current = foodDao.getById(event.foodId) ?: return@forEach
            val stillMatchesAction = when (event.type) {
                FoodEventType.CONSUMED, FoodEventType.DISCARDED, FoodEventType.RESTORED ->
                    event.newStatus?.let(FoodStatus::valueOf) == current.status
                FoodEventType.MOVED -> event.newLocation == current.location
                else -> false
            }
            // Do not silently overwrite an edit or a later action performed after
            // the snackbar was shown.
            if (!stillMatchesAction) return@forEach
            val restored = when (event.type) {
                FoodEventType.CONSUMED, FoodEventType.DISCARDED, FoodEventType.RESTORED -> current.copy(
                    status = event.previousStatus?.let(FoodStatus::valueOf) ?: current.status,
                    quantity = event.previousQuantity,
                    consumedAt = event.previousConsumedAt,
                    updatedAt = System.currentTimeMillis(),
                )
                FoodEventType.MOVED -> current.copy(location = event.previousLocation, updatedAt = System.currentTimeMillis())
                else -> current
            }
            foodDao.update(restored)
            undone += event.id
        }
        if (undone.isNotEmpty()) eventDao.deleteByIds(undone)
        undone.size
    }

    suspend fun claimReminderDeliveries(foodId: Long, stages: List<ReminderStage>): List<ReminderStage> =
        database.withTransaction {
            stages.filter { stage -> deliveryDao.insert(ReminderDelivery(foodId, stage)) != -1L }
        }

    suspend fun releaseReminderDeliveries(foodId: Long, stages: List<ReminderStage>) {
        if (stages.isNotEmpty()) deliveryDao.delete(foodId, stages)
    }

    suspend fun restoreBackup(items: List<FoodItem>, catalog: List<BarcodeCatalogEntry>, mode: RestoreMode) =
        database.withTransaction {
            if (mode == RestoreMode.REPLACE) {
                replaceAll(items)
                replaceBarcodeEntries(catalog)
            } else {
                merge(items)
                mergeBarcodeEntries(catalog)
            }
        }

    suspend fun replaceAll(items: List<FoodItem>) = database.withTransaction {
        deliveryDao.clearAll(); eventDao.clearAll(); foodDao.deleteAll(); foodDao.insertAll(items.map { it.copy(id = 0) })
    }

    suspend fun replaceBarcodeEntries(entries: List<BarcodeCatalogEntry>) = database.withTransaction {
        barcodeDao.deleteAll()
        barcodeDao.upsertAll(entries)
    }

    suspend fun mergeBarcodeEntries(entries: List<BarcodeCatalogEntry>) = database.withTransaction {
        entries.forEach { incoming ->
            val existing = barcodeDao.get(incoming.barcode)
            val winner = when {
                existing == null -> incoming
                existing.source == BarcodeNameSource.LOCAL && incoming.source != BarcodeNameSource.LOCAL -> existing
                incoming.source == BarcodeNameSource.LOCAL && existing.source != BarcodeNameSource.LOCAL -> incoming
                incoming.updatedAt > existing.updatedAt -> incoming
                else -> existing
            }
            if (winner != existing) barcodeDao.upsert(winner)
        }
    }

    suspend fun merge(items: List<FoodItem>) = database.withTransaction {
        items.forEach { incoming ->
            val existing = foodDao.getByUuid(incoming.uuid)
            when {
                existing == null -> foodDao.insert(incoming.copy(id = 0))
                incoming.updatedAt > existing.updatedAt -> {
                    check(foodDao.update(incoming.copy(id = existing.id)) == 1)
                    deliveryDao.clearForFood(existing.id)
                }
            }
        }
    }
}
