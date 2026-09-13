package com.royorange.foodpiration.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.UUID

val DefaultFoodTags = listOf("零食", "饮料", "甜品", "水果", "蔬菜", "乳品", "配料", "调味料", "肉类", "冻货", "粉面")
val DefaultFoodLocations = listOf("冰箱", "外面", "柜子")
val DefaultQuantityUnits = listOf("个", "盒", "袋", "瓶", "罐", "kg", "g", "L", "ml")

enum class ShelfLifeUnit(val label: String) { DAYS("天"), MONTHS("月"), YEARS("年") }
enum class FoodStatus { ACTIVE, CONSUMED, DISCARDED }
enum class ReminderStage { DAY, WEEK, MONTH, TWO_MONTHS, THREE_MONTHS }
enum class FoodEventType { CREATED, UPDATED, CONSUMED, DISCARDED, RESTORED, MOVED }
enum class BarcodeNameSource { LOCAL, OPEN_FOOD_FACTS }

@Entity(tableName = "foods", indices = [Index("uuid", unique = true), Index("expiryDate"), Index("status"), Index("barcode")])
data class FoodItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "''") val uuid: String = UUID.randomUUID().toString(),
    val name: String,
    val barcode: String? = null,
    @ColumnInfo(name = "type") val tag: String? = null,
    val customLabel: String? = null,
    val productionDate: LocalDate? = null,
    val shelfLifeValue: Int? = null,
    val shelfLifeUnit: ShelfLifeUnit? = null,
    val expiryDate: LocalDate,
    val location: String? = null,
    val quantity: String? = null,
    val quantityUnit: String? = null,
    val photoPath: String? = null,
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

@Entity(tableName = "barcode_catalog")
data class BarcodeCatalogEntry(
    @PrimaryKey val barcode: String,
    val preferredName: String,
    val source: BarcodeNameSource,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "reminder_deliveries",
    primaryKeys = ["foodId", "stage"],
    foreignKeys = [ForeignKey(entity = FoodItem::class, parentColumns = ["id"], childColumns = ["foodId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("foodId")],
)
data class ReminderDelivery(val foodId: Long, val stage: ReminderStage, val deliveredAt: Long = System.currentTimeMillis())

@Entity(
    tableName = "food_events",
    foreignKeys = [ForeignKey(entity = FoodItem::class, parentColumns = ["id"], childColumns = ["foodId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("foodId"), Index("createdAt")],
)
data class FoodEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val foodId: Long,
    val type: FoodEventType,
    val previousStatus: String? = null,
    val previousQuantity: String? = null,
    val previousLocation: String? = null,
    val previousConsumedAt: Long? = null,
    val newStatus: String? = null,
    val newLocation: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

class DbConverters {
    @TypeConverter fun dateToString(value: LocalDate?): String? = value?.toString()
    @TypeConverter fun stringToDate(value: String?): LocalDate? = value?.let(LocalDate::parse)
    @TypeConverter fun unitToString(value: ShelfLifeUnit?): String? = value?.name
    @TypeConverter fun stringToUnit(value: String?): ShelfLifeUnit? = value?.let(ShelfLifeUnit::valueOf)
    @TypeConverter fun statusToString(value: FoodStatus): String = value.name
    @TypeConverter fun stringToStatus(value: String): FoodStatus = FoodStatus.valueOf(value)
    @TypeConverter fun stageToString(value: ReminderStage): String = value.name
    @TypeConverter fun stringToStage(value: String): ReminderStage = ReminderStage.valueOf(value)
    @TypeConverter fun eventTypeToString(value: FoodEventType): String = value.name
    @TypeConverter fun stringToEventType(value: String): FoodEventType = FoodEventType.valueOf(value)
    @TypeConverter fun barcodeSourceToString(value: BarcodeNameSource): String = value.name
    @TypeConverter fun stringToBarcodeSource(value: String): BarcodeNameSource = BarcodeNameSource.valueOf(value)
}

@Dao
interface FoodDao {
    @Query("SELECT * FROM foods") fun observeAll(): Flow<List<FoodItem>>
    @Query("SELECT * FROM foods WHERE status = 'ACTIVE'") suspend fun getActive(): List<FoodItem>
    @Query("SELECT * FROM foods") suspend fun getAll(): List<FoodItem>
    @Query("SELECT * FROM foods WHERE id = :id LIMIT 1") suspend fun getById(id: Long): FoodItem?
    @Query("SELECT * FROM foods WHERE uuid = :uuid LIMIT 1") suspend fun getByUuid(uuid: String): FoodItem?
    @Insert suspend fun insert(item: FoodItem): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(items: List<FoodItem>)
    @Update suspend fun update(item: FoodItem): Int
    @Delete suspend fun delete(item: FoodItem)
    @Query("DELETE FROM foods") suspend fun deleteAll()
    @Query("UPDATE foods SET status = 'CONSUMED', quantity = '0', consumedAt = :now, updatedAt = :now WHERE id = :id") suspend fun markConsumed(id: Long, now: Long = System.currentTimeMillis())
    @Query("UPDATE foods SET status = 'DISCARDED', quantity = '0', consumedAt = :now, updatedAt = :now WHERE id = :id") suspend fun markDiscarded(id: Long, now: Long = System.currentTimeMillis())
    @Query("UPDATE foods SET status = :status, quantity = '0', consumedAt = :now, updatedAt = :now WHERE id IN (:ids)") suspend fun markAll(ids: List<Long>, status: FoodStatus, now: Long): Int
    @Query("UPDATE foods SET location = :location, updatedAt = :now WHERE id IN (:ids)") suspend fun moveAll(ids: List<Long>, location: String?, now: Long): Int
    @Query("UPDATE foods SET status = 'ACTIVE', consumedAt = NULL, quantity = CASE WHEN quantity = '0' THEN NULL ELSE quantity END, updatedAt = :now WHERE id = :id") suspend fun restore(id: Long, now: Long = System.currentTimeMillis())
}

@Dao
interface ReminderDeliveryDao {
    @Query("SELECT * FROM reminder_deliveries WHERE foodId = :foodId") suspend fun forFood(foodId: Long): List<ReminderDelivery>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(delivery: ReminderDelivery): Long
    @Query("DELETE FROM reminder_deliveries WHERE foodId = :foodId AND stage IN (:stages)")
    suspend fun delete(foodId: Long, stages: List<ReminderStage>)
    @Query("DELETE FROM reminder_deliveries WHERE foodId = :foodId") suspend fun clearForFood(foodId: Long)
    @Query("DELETE FROM reminder_deliveries") suspend fun clearAll()
}

@Dao
interface FoodEventDao {
    @Query("SELECT * FROM food_events WHERE foodId = :foodId ORDER BY createdAt DESC LIMIT :limit") fun observeForFood(foodId: Long, limit: Int = 20): Flow<List<FoodEvent>>
    @Insert suspend fun insert(event: FoodEvent): Long
    @Query("SELECT * FROM food_events WHERE id IN (:ids) ORDER BY id DESC") suspend fun getByIds(ids: List<Long>): List<FoodEvent>
    @Query("DELETE FROM food_events WHERE id IN (:ids)") suspend fun deleteByIds(ids: List<Long>)
    @Query("DELETE FROM food_events") suspend fun clearAll()
}

@Dao
interface BarcodeCatalogDao {
    @Query("SELECT * FROM barcode_catalog WHERE barcode = :barcode LIMIT 1")
    suspend fun get(barcode: String): BarcodeCatalogEntry?
    @Query("SELECT * FROM barcode_catalog")
    suspend fun getAll(): List<BarcodeCatalogEntry>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: BarcodeCatalogEntry)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<BarcodeCatalogEntry>)
    @Query("DELETE FROM barcode_catalog")
    suspend fun deleteAll()
}

@Database(entities = [FoodItem::class, ReminderDelivery::class, FoodEvent::class, BarcodeCatalogEntry::class], version = 5, exportSchema = true)
@TypeConverters(DbConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao
    abstract fun reminderDeliveryDao(): ReminderDeliveryDao
    abstract fun foodEventDao(): FoodEventDao
    abstract fun barcodeCatalogDao(): BarcodeCatalogDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE foods ADD COLUMN uuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE foods ADD COLUMN quantity TEXT")
                db.execSQL("ALTER TABLE foods ADD COLUMN quantityUnit TEXT")
                db.execSQL("ALTER TABLE foods ADD COLUMN photoPath TEXT")
                db.execSQL("UPDATE foods SET uuid = lower(hex(randomblob(4))) || '-' || lower(hex(randomblob(2))) || '-4' || substr(lower(hex(randomblob(2))),2) || '-' || substr('89ab',abs(random()) % 4 + 1,1) || substr(lower(hex(randomblob(2))),2) || '-' || lower(hex(randomblob(6)))")
                db.execSQL("UPDATE foods SET type = CASE type WHEN 'SNACK' THEN '零食' WHEN 'DRINK' THEN '饮料' WHEN 'DESSERT' THEN '甜品' WHEN 'FRUIT' THEN '水果' WHEN 'VEGETABLE' THEN '蔬菜' WHEN 'MEAT' THEN '肉类' WHEN 'FROZEN' THEN '冻货' WHEN 'NOODLES' THEN '粉面' ELSE type END")
                db.execSQL("UPDATE foods SET location = CASE location WHEN 'FRIDGE' THEN '冰箱' WHEN 'OUTSIDE' THEN '外面' WHEN 'CABINET' THEN '柜子' WHEN 'OTHER' THEN '其他' ELSE location END")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_foods_uuid ON foods(uuid)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_foods_expiryDate ON foods(expiryDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_foods_status ON foods(status)")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS reminder_deliveries (
                        foodId INTEGER NOT NULL,
                        stage TEXT NOT NULL,
                        deliveredAt INTEGER NOT NULL,
                        PRIMARY KEY(foodId, stage),
                        FOREIGN KEY(foodId) REFERENCES foods(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reminder_deliveries_foodId ON reminder_deliveries(foodId)")
            }
        }

        // FoodStatus is persisted as text, so adding DISCARDED does not require a
        // table rewrite. Keeping an explicit migration makes the version boundary
        // visible and leaves existing installations fully compatible.
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) = Unit
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE foods ADD COLUMN customLabel TEXT")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS food_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        foodId INTEGER NOT NULL,
                        type TEXT NOT NULL,
                        previousStatus TEXT,
                        previousQuantity TEXT,
                        previousLocation TEXT,
                        previousConsumedAt INTEGER,
                        newStatus TEXT,
                        newLocation TEXT,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(foodId) REFERENCES foods(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_food_events_foodId ON food_events(foodId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_food_events_createdAt ON food_events(createdAt)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE foods ADD COLUMN barcode TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_foods_barcode ON foods(barcode)")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS barcode_catalog (
                        barcode TEXT NOT NULL,
                        preferredName TEXT NOT NULL,
                        source TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        PRIMARY KEY(barcode)
                    )
                """.trimIndent())
            }
        }

        fun create(context: Context): AppDatabase = Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "foodpiration.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            .build()
    }
}
