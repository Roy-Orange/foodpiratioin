package com.royorange.foodpiration.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

class FoodRepository(private val database: AppDatabase) {
    private val foodDao = database.foodDao()
    private val deliveryDao = database.reminderDeliveryDao()
    val foods: Flow<List<FoodItem>> = foodDao.observeAll()

    suspend fun save(item: FoodItem): Long = database.withTransaction {
        if (item.id == 0L) return@withTransaction foodDao.insert(item)
        val existing = foodDao.getById(item.id) ?: error("Food ${item.id} no longer exists")
        val updated = foodDao.update(item.copy(updatedAt = System.currentTimeMillis()))
        check(updated == 1) { "Food ${item.id} no longer exists" }
        if (existing.expiryDate != item.expiryDate) deliveryDao.clearForFood(item.id)
        item.id
    }
    suspend fun get(id: Long) = foodDao.getById(id)
    suspend fun getAll() = foodDao.getAll()
    suspend fun getActive() = foodDao.getActive()
    suspend fun delete(item: FoodItem) = foodDao.delete(item)
    suspend fun consume(id: Long) = foodDao.markConsumed(id)
    suspend fun discard(id: Long) = foodDao.markDiscarded(id)
    suspend fun restore(id: Long) = foodDao.restore(id)

    suspend fun markAll(ids: Set<Long>, status: FoodStatus): Int = database.withTransaction {
        if (ids.isEmpty()) return@withTransaction 0
        require(status != FoodStatus.ACTIVE) { "Batch terminal status must be consumed or discarded" }
        foodDao.markAll(ids.toList(), status, System.currentTimeMillis())
    }

    suspend fun moveAll(ids: Set<Long>, location: String?): Int = database.withTransaction {
        if (ids.isEmpty()) return@withTransaction 0
        foodDao.moveAll(ids.toList(), location?.trim()?.ifBlank { null }, System.currentTimeMillis())
    }

    suspend fun claimReminderDeliveries(foodId: Long, stages: List<ReminderStage>): List<ReminderStage> =
        database.withTransaction {
            stages.filter { stage -> deliveryDao.insert(ReminderDelivery(foodId, stage)) != -1L }
        }

    suspend fun releaseReminderDeliveries(foodId: Long, stages: List<ReminderStage>) {
        if (stages.isNotEmpty()) deliveryDao.delete(foodId, stages)
    }

    suspend fun replaceAll(items: List<FoodItem>) = database.withTransaction {
        deliveryDao.clearAll(); foodDao.deleteAll(); foodDao.insertAll(items.map { it.copy(id = 0) })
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
