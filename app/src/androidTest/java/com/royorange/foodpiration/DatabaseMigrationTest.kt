package com.royorange.foodpiration

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.royorange.foodpiration.data.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @After fun cleanup() { context.deleteDatabase(DB_NAME); context.deleteDatabase(DB_CHAIN_NAME) }

    @Test fun migrate1Through5PreservesFoodAndBuildsCompleteSchema() {
        context.deleteDatabase(DB_CHAIN_NAME)
        val legacy = FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration.builder(context).name(DB_CHAIN_NAME).callback(object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE foods (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, type TEXT, productionDate TEXT, shelfLifeValue INTEGER, shelfLifeUnit TEXT, expiryDate TEXT NOT NULL, location TEXT, remindDay INTEGER NOT NULL, remindWeek INTEGER NOT NULL, remindMonth INTEGER NOT NULL, remindTwoMonths INTEGER NOT NULL, remindThreeMonths INTEGER NOT NULL, status TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, consumedAt INTEGER)""")
                db.execSQL("""INSERT INTO foods (name,type,expiryDate,remindDay,remindWeek,remindMonth,remindTwoMonths,remindThreeMonths,status,createdAt,updatedAt) VALUES ('legacy','DRINK','2026-08-01',1,1,0,0,0,'ACTIVE',1,1)""")
            }
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }).build())
        legacy.writableDatabase
        legacy.close()

        val database = Room.databaseBuilder(context, AppDatabase::class.java, DB_CHAIN_NAME)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5)
            .allowMainThreadQueries().build()
        try {
            val food = runBlocking { database.foodDao().getAll().single() }
            assertEquals("legacy", food.name)
            assertEquals("饮料", food.tag)
            assertEquals(36, food.uuid.length)
            assertEquals(null, food.barcode)
            database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM food_events").use { cursor -> cursor.moveToFirst(); assertEquals(0, cursor.getInt(0)) }
            database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM barcode_catalog").use { cursor -> cursor.moveToFirst(); assertEquals(0, cursor.getInt(0)) }
        } finally { database.close() }
    }

    @Test fun migrate3To4PreservesFoodAndAddsLabelsAndEvents() {
        context.deleteDatabase(DB_NAME)
        val legacy = FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration.builder(context).name(DB_NAME).callback(object : SupportSQLiteOpenHelper.Callback(3) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE foods (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, uuid TEXT NOT NULL DEFAULT '', name TEXT NOT NULL, type TEXT, productionDate TEXT, shelfLifeValue INTEGER, shelfLifeUnit TEXT, expiryDate TEXT NOT NULL, location TEXT, quantity TEXT, quantityUnit TEXT, photoPath TEXT, remindDay INTEGER NOT NULL, remindWeek INTEGER NOT NULL, remindMonth INTEGER NOT NULL, remindTwoMonths INTEGER NOT NULL, remindThreeMonths INTEGER NOT NULL, status TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, consumedAt INTEGER)""")
                db.execSQL("CREATE UNIQUE INDEX index_foods_uuid ON foods(uuid)")
                db.execSQL("CREATE INDEX index_foods_expiryDate ON foods(expiryDate)")
                db.execSQL("CREATE INDEX index_foods_status ON foods(status)")
                db.execSQL("""CREATE TABLE reminder_deliveries (foodId INTEGER NOT NULL, stage TEXT NOT NULL, deliveredAt INTEGER NOT NULL, PRIMARY KEY(foodId,stage), FOREIGN KEY(foodId) REFERENCES foods(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
                db.execSQL("CREATE INDEX index_reminder_deliveries_foodId ON reminder_deliveries(foodId)")
                db.execSQL("""INSERT INTO foods (uuid,name,type,expiryDate,remindDay,remindWeek,remindMonth,remindTwoMonths,remindThreeMonths,status,createdAt,updatedAt) VALUES ('migration-food','牛奶','饮料','2026-08-01',1,1,0,0,0,'ACTIVE',1,1)""")
            }
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }).build())
        legacy.writableDatabase
        legacy.close()

        val database = Room.databaseBuilder(context, AppDatabase::class.java, DB_NAME).addMigrations(AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5).allowMainThreadQueries().build()
        try {
            val food = runBlocking { database.foodDao().getAll().single() }
            assertEquals("牛奶", food.name)
            assertEquals(null, food.customLabel)
            database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM food_events").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        } finally {
            database.close()
        }
    }

    companion object {
        private const val DB_NAME = "migration-v3-v5"
        private const val DB_CHAIN_NAME = "migration-v1-v5"
    }
}
