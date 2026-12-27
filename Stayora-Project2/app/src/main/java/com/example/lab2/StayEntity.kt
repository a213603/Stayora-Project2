
package com.example.lab2

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_stays")
data class StayEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Int,

    val title: String,
    val price: String,
    val rating: String,
    val description: String,
    val imageRes: Int,
    val guestFavorite: Boolean,
    val nearestStation: String,
    val transportType: String,
    val distanceKm: String,
    val walkingMinutes: String
)
