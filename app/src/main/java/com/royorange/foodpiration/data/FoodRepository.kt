package com.royorange.foodpiration.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

class FoodRepository(private val database: AppDatabase) {
    private val foodDao = database.foodDao()
    val deliveryDao = database.reminderDeliveryDao()
    val foods: Flow<List<FoodItem>> = foodDao.observeAll()

    suspend fun save(item: FoodItem): Long = if (item.id == 0L) foodDao.insert(item) else {
        deliveryDao.clearForFood(item.id)
        foodDao.update(item.copy(updatedAt = System.currentTimeMillis()))
        item.id
    }
    suspend fun get(id: Long) = foodDao.getById(id)
    suspend fun getAll() = foodDao.getAll()
    suspend fun getActive() = foodDao.getActive()
    suspend fun delete(item: FoodItem) = foodDao.delete(item)
    suspend fun consume(id: Long) = foodDao.markConsumed(id)
    suspend fun restore(id: Long) = foodDao.restore(id)

    suspend fun replaceAll(items: List<FoodItem>) = database.withTransaction {
        deliveryDao.clearAll(); foodDao.deleteAll(); foodDao.insertAll(items.map { it.copy(id = 0) })
    }

    suspend fun merge(items: List<FoodItem>) = database.withTransaction {
        items.forEach { incoming ->
            val existing = foodDao.getByUuid(incoming.uuid)
            when {
                existing == null -> foodDao.insert(incoming.copy(id = 0))
                incoming.updatedAt > existing.updatedAt -> foodDao.update(incoming.copy(id = existing.id))
            }
        }
    }
}
