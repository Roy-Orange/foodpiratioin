package com.royorange.foodpiration.data

import kotlinx.coroutines.flow.Flow

class FoodRepository(
    private val foodDao: FoodDao,
    val deliveryDao: ReminderDeliveryDao,
) {
    val activeFoods: Flow<List<FoodItem>> = foodDao.observeActive()

    suspend fun save(item: FoodItem): Long {
        return if (item.id == 0L) {
            foodDao.insert(item)
        } else {
            deliveryDao.clearForFood(item.id)
            foodDao.update(item.copy(updatedAt = System.currentTimeMillis()))
            item.id
        }
    }

    suspend fun get(id: Long) = foodDao.getById(id)
    suspend fun getActive() = foodDao.getActive()
    suspend fun delete(item: FoodItem) = foodDao.delete(item)
    suspend fun consume(id: Long) = foodDao.markConsumed(id)
}
