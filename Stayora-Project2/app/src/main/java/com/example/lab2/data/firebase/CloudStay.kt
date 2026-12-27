
package com.example.lab2.data.firebase

data class CloudStay(
    val id: String = "",
    val title: String = "",
    val price: String = "",
    val rating: String = "",
    val description: String = "",
    val city: String = "",
    val nearestStation: String = "",
    val transportType: String = "",
    val distanceKm: String = "",
    val walkingMinutes: String = "",
    val uploadedBy: String = "",
    val uploadedAt: Long = 0L
)
