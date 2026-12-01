package com.pacefit.ai.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pacefit.ai.data.local.FoodCatalog
import com.pacefit.ai.data.local.SampleRoutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        FoodItemEntity::class,
        MealEntity::class,
        MealItemEntity::class,
        SampleRouteEntity::class,
        ChatMessageEntity::class,
        EffortResultEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PaceFitDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao
    abstract fun mealDao(): MealDao
    abstract fun mealItemDao(): MealItemDao
    abstract fun sampleRouteDao(): SampleRouteDao
    abstract fun chatDao(): ChatDao
    abstract fun effortDao(): EffortDao

    companion object {
        @Volatile private var INSTANCE: PaceFitDatabase? = null

        fun getInstance(context: Context): PaceFitDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: build(context).also { INSTANCE = it }
            }
        }

        private fun build(context: Context): PaceFitDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                PaceFitDatabase::class.java,
                "pacefit_ai.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        // Seed runs after open via repository
                    }
                })
                .fallbackToDestructiveMigration()
                .build()
        }

        suspend fun seedIfNeeded(db: PaceFitDatabase) {
            if (db.foodDao().count() == 0) {
                db.foodDao().insertAll(FoodCatalog.allEntities())
            }
            if (db.sampleRouteDao().count() == 0) {
                db.sampleRouteDao().insertAll(SampleRoutes.allEntities())
            }
        }
    }
}
