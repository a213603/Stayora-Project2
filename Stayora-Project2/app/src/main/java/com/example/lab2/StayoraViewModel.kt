
package com.example.lab2

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StayoraViewModel(application: Application) : AndroidViewModel(application) {

    // Room Database and Repository
    private val database = StayDatabase.getDatabase(application)
    private val repository = StayRepository(database.stayDao())

    // User Profile State
    var userProfile by mutableStateOf(UserProfile())
        private set

    // Login State
    var isLoggedIn by mutableStateOf(false)
        private set

    // Demo Accounts
    private var accounts by mutableStateOf<Map<String, DemoAccount>>(emptyMap())

    // Saved Accommodations from Room Database
    val savedAccommodations: StateFlow<List<StayInfo>> =
        repository.allSavedStays
            .map { stays ->
                stays.map { it.toStayInfo() }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    // Register
    fun register(name: String, email: String, password: String): Boolean {
        val cleanEmail = email.trim().lowercase()

        if (
            name.isBlank() ||
            cleanEmail.isBlank() ||
            password.length < 6 ||
            accounts.containsKey(cleanEmail)
        ) return false

        accounts = accounts + (
                cleanEmail to DemoAccount(name.trim(), password)
                )

        userProfile = UserProfile(name.trim(), cleanEmail)
        isLoggedIn = true

        return true
    }

    // Login
    fun login(email: String, password: String): Boolean {
        val cleanEmail = email.trim().lowercase()
        val account = accounts[cleanEmail]

        if (account == null || account.password != password) {
            return false
        }

        userProfile = UserProfile(account.name, cleanEmail)
        isLoggedIn = true

        return true
    }

    // Logout
    fun logout() {
        isLoggedIn = false
        userProfile = UserProfile()

        // Saved accommodations remain stored in Room.
    }

    // Update Profile
    fun updateProfile(name: String, email: String) {
        userProfile = UserProfile(name, email)
    }

    // Save or Remove Accommodation
    fun toggleSavedAccommodation(stay: StayInfo) {
        viewModelScope.launch {
            val existingStay = savedAccommodations.value
                .any { it.title == stay.title }

            if (existingStay) {
                repository.deleteStayByTitle(stay.title)
            } else {
                repository.insertStay(stay.toStayEntity())
            }
        }
    }
}

// Convert StayInfo to StayEntity
fun StayInfo.toStayEntity(): StayEntity {
    return StayEntity(
        id = 0,
        title = title,
        price = price,
        rating = rating,
        description = description,
        imageRes = imageRes,
        guestFavorite = guestFavorite,
        nearestStation = nearestStation,
        transportType = transportType,
        distanceKm = distanceKm,
        walkingMinutes = walkingMinutes
    )
}

// Convert StayEntity to StayInfo
fun StayEntity.toStayInfo(): StayInfo {
    return StayInfo(
        title = title,
        price = price,
        rating = rating,
        description = description,
        imageRes = imageRes,
        guestFavorite = guestFavorite,
        nearestStation = nearestStation,
        transportType = transportType,
        distanceKm = distanceKm,
        walkingMinutes = walkingMinutes
    )
}

// Demo Account Data Class
data class DemoAccount(
    val name: String,
    val password: String
)
