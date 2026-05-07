package com.websmithing.gpstracker.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTime: Long,
    val endTime: Long? = null,
    val totalDistance: Float = 0f,
    val maxSpeed: Float = 0f,
    val avgSpeed: Float = 0f,
    val maxElevation: Double = 0.0,
    val minElevation: Double = 0.0,
    val turnCount: Int = 0,
    val durationMillis: Long = 0,
    val maxGForce: Float = 0f,
    val harshEvents: Int = 0,
    val name: String? = null,
    val weatherTemp: Float? = null,
    val weatherCondition: String? = null
)

@Entity(tableName = "trip_points")
data class TripPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long,
    val latitude: Double,
    val longitude: Double,
    val speed: Float,
    val elevation: Double,
    val bearing: Float,
    val accuracy: Float,
    val gForce: Float,
    val gX: Float = 0f,
    val gY: Float = 0f,
    val timestamp: Long,
    val isTurn: Boolean = false,
    val isHarshEvent: Boolean = false
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val category: String,
    val unlockedAt: Long? = null
)

@Entity(tableName = "performance_records")
data class PerformanceRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // "0-60", "1/4 mile"
    val value: Float, // seconds
    val timestamp: Long,
    val tripId: Long? = null
)
