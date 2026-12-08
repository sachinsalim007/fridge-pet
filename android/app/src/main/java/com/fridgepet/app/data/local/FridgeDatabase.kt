package com.fridgepet.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [FoodItemEntity::class, PetProfileEntity::class, WasteEventEntity::class, CachedRecipeEntity::class],
    version = 7,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class FridgeDatabase : RoomDatabase() {
    abstract fun fridgeDao(): FridgeDao

    companion object {
        @Volatile
        private var instance: FridgeDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pet_profile ADD COLUMN backupPromptCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE pet_profile ADD COLUMN isAccountLinked INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE pet_profile ADD COLUMN linkedAccountEmail TEXT")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pet_profile ADD COLUMN notificationMinute INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE food_items ADD COLUMN syncId TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pet_profile ADD COLUMN primaryCurrency TEXT NOT NULL DEFAULT 'AED'")
                db.execSQL("ALTER TABLE waste_events ADD COLUMN syncId TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pet_profile ADD COLUMN ownerFirstName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE pet_profile ADD COLUMN ownerLastName TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_recipes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `prepMinutes` INTEGER NOT NULL,
                        `usedIngredients` TEXT NOT NULL,
                        `extraStaples` TEXT NOT NULL,
                        `steps` TEXT NOT NULL,
                        `petCheerLine` TEXT NOT NULL,
                        `ingredientTokens` TEXT NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `timesCooked` INTEGER NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): FridgeDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FridgeDatabase::class.java,
                    "fridge_pet.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
