package com.royorange.foodpiration.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

enum class FoodType(val label: String) {
    SNACK("零食"), DRINK("饮料"), DESSERT("甜品"), FRUIT("水果"),
    VEGETABLE("蔬菜"), MEAT("肉类"), FROZEN("冻货"), NOODLES("粉面")
}

enum class FoodLocation(val label: String) {
    FRIDGE("冰箱"), OUTSIDE("外面"), CABINET("柜子"), OTHER("其他")
}

enum class ShelfLifeUnit(val label: String) { DAYS("天"), MONTHS("月"), YEARS("年") }
enum class FoodStatus { ACTIVE, CONSUMED }
enum class ReminderStage { DAY, WEEK, MONTH, TWO_MONTHS, THREE_MONTHS }

@Entity(tableName = "foods", indices = [Index("expiryDate"), Index("status")])
data class FoodItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: FoodType? = null,
    val productionDate: LocalDate? = null,
    val shelfLifeValue: Int? = null,
    val shelfLifeUnit: ShelfLifeUnit? = null,
    val expiryDate: LocalDate,
    val location: FoodLocation? = null,
    val remindDay: Boolean = true,
    val remindWeek: Boolean = true,
    val remindMonth: Boolean = false,
    val remindTwoMonths: Boolean = false,
    val remindThreeMonths: Boolean = false,
    val status: FoodStatus = FoodStatus.ACTIVE,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val consumedAt: Long? = null,
)

@Entity(
    tableName = "reminder_deliveries",
    primaryKeys = ["foodId", "stage"],
    foreignKeys = [ForeignKey(
        entity = FoodItem::class,
        parentColumns = ["id"],
        childColumns = ["foodId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("foodId")],
)
data class ReminderDelivery(
    val foodId: Long,
    val stage: ReminderStage,
    val deliveredAt: Long = System.currentTimeMillis(),
)

class DbConverters {
    @TypeConverter fun dateToString(value: LocalDate?): String? = value?.toString()
    @TypeConverter fun stringToDate(value: String?): LocalDate? = value?.let(LocalDate::parse)
    @TypeConverter fun typeToString(value: FoodType?): String? = value?.name
    @TypeConverter fun stringToType(value: String?): FoodType? = value?.let(FoodType::valueOf)
    @TypeConverter fun locationToString(value: FoodLocation?): String? = value?.name
    @TypeConverter fun stringToLocation(value: String?): FoodLocation? = value?.let(FoodLocation::valueOf)
    @TypeConverter fun unitToString(value: ShelfLifeUnit?): String? = value?.name
    @TypeConverter fun stringToUnit(value: String?): ShelfLifeUnit? = value?.let(ShelfLifeUnit::valueOf)
    @TypeConverter fun statusToString(value: FoodStatus): String = value.name
    @TypeConverter fun stringToStatus(value: String): FoodStatus = FoodStatus.valueOf(value)
    @TypeConverter fun stageToString(value: ReminderStage): String = value.name
    @TypeConverter fun stringToStage(value: String): ReminderStage = ReminderStage.valueOf(value)
}

@Dao
interface FoodDao {
    @Query("SELECT * FROM foods WHERE status = 'ACTIVE'")
    fun observeActive(): Flow<List<FoodItem>>

    @Query("SELECT * FROM foods WHERE status = 'ACTIVE'")
    suspend fun getActive(): List<FoodItem>

    @Query("SELECT * FROM foods WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): FoodItem?

    @Insert suspend fun insert(item: FoodItem): Long
    @Update suspend fun update(item: FoodItem)
    @Delete suspend fun delete(item: FoodItem)

    @Query("UPDATE foods SET status = 'CONSUMED', consumedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun markConsumed(id: Long, now: Long = System.currentTimeMillis())
}

@Dao
interface ReminderDeliveryDao {
    @Query("SELECT * FROM reminder_deliveries WHERE foodId = :foodId")
    suspend fun forFood(foodId: Long): List<ReminderDelivery>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(deliveries: List<ReminderDelivery>)

    @Query("DELETE FROM reminder_deliveries WHERE foodId = :foodId")
    suspend fun clearForFood(foodId: Long)
}

@Database(entities = [FoodItem::class, ReminderDelivery::class], version = 1, exportSchema = false)
@TypeConverters(DbConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao
    abstract fun reminderDeliveryDao(): ReminderDeliveryDao

    companion object {
        fun create(context: Context): AppDatabase = Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "foodpiration.db",
        ).build()
    }
}
