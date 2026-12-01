package com.pacefit.ai.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodDao {
    @Query("SELECT * FROM food_items ORDER BY name ASC")
    fun observeAll(): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_items WHERE name LIKE '%' || :query || '%' ORDER BY name ASC")
    fun search(query: String): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_items WHERE id = :id")
    suspend fun getById(id: String): FoodItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<FoodItemEntity>)

    @Query("SELECT COUNT(*) FROM food_items")
    suspend fun count(): Int
}

@Dao
interface MealDao {
    @Query("SELECT * FROM meals ORDER BY dateEpochDay DESC, createdAtMs DESC")
    fun observeAll(): Flow<List<MealEntity>>

    @Query("SELECT * FROM meals WHERE dateEpochDay = :epochDay ORDER BY createdAtMs DESC")
    fun observeByDay(epochDay: Long): Flow<List<MealEntity>>

    @Query("SELECT * FROM meals WHERE id = :id")
    suspend fun getById(id: Long): MealEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(meal: MealEntity): Long

    @Update
    suspend fun update(meal: MealEntity)

    @Delete
    suspend fun delete(meal: MealEntity)

    @Query("DELETE FROM meals WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface MealItemDao {
    @Query("SELECT * FROM meal_items WHERE mealId = :mealId")
    suspend fun getByMealId(mealId: Long): List<MealItemEntity>

    @Query("SELECT * FROM meal_items WHERE mealId = :mealId")
    fun observeByMealId(mealId: Long): Flow<List<MealItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: MealItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<MealItemEntity>)

    @Update
    suspend fun update(item: MealItemEntity)

    @Delete
    suspend fun delete(item: MealItemEntity)

    @Query("DELETE FROM meal_items WHERE mealId = :mealId")
    suspend fun deleteByMealId(mealId: Long)
}

@Dao
interface SampleRouteDao {
    @Query("SELECT * FROM sample_routes")
    fun observeAll(): Flow<List<SampleRouteEntity>>

    @Query("SELECT * FROM sample_routes WHERE id = :id")
    suspend fun getById(id: String): SampleRouteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(routes: List<SampleRouteEntity>)

    @Query("SELECT COUNT(*) FROM sample_routes")
    suspend fun count(): Int
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestampMs ASC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Insert
    suspend fun insert(msg: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clear()
}

@Dao
interface EffortDao {
    @Query("SELECT * FROM effort_results ORDER BY calculatedAtMs DESC")
    fun observeAll(): Flow<List<EffortResultEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(result: EffortResultEntity)

    @Query("SELECT * FROM effort_results WHERE routeId = :id")
    suspend fun getById(id: String): EffortResultEntity?
}
