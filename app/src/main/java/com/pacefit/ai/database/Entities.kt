package com.pacefit.ai.database

import androidx.room.*

@Entity(tableName = "food_items")
data class FoodItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val portionSizeGrams: Double,
    val unit: String,
    val caloriesKcal: Double?,
    val proteinG: Double?,
    val carbsG: Double?,
    val fatG: Double?,
    val source: String,
    val referenceVersion: String,
    val notes: String?
)

@Entity(tableName = "meals")
data class MealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val dateEpochDay: Long,
    val notes: String?,
    val createdAtMs: Long
)

@Entity(
    tableName = "meal_items",
    foreignKeys = [
        ForeignKey(
            entity = MealEntity::class,
            parentColumns = ["id"],
            childColumns = ["mealId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("mealId"), Index("foodId")]
)
data class MealItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mealId: Long,
    val foodId: String,
    val foodName: String,
    val quantityGrams: Double,
    val caloriesKcal: Double?,
    val proteinG: Double?,
    val carbsG: Double?,
    val fatG: Double?
)

@Entity(tableName = "sample_routes")
data class SampleRouteEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val pointsJson: String,
    val movementType: String
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String,
    val content: String,
    val timestampMs: Long,
    val isLocalDemo: Boolean,
    val error: String?
)

@Entity(tableName = "effort_results")
data class EffortResultEntity(
    @PrimaryKey val routeId: String,
    val routeName: String,
    val totalDistanceMeters: Double,
    val positiveElevationMeters: Double,
    val negativeElevationMeters: Double,
    val averageSlope: Double,
    val estimatedTimeHours: Double,
    val estimatedEnergyKcal: Double,
    val movementType: String,
    val warningsJson: String,
    val calculatedAtMs: Long
)
