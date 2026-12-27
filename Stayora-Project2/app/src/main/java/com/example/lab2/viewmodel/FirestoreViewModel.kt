
package com.example.lab2.viewmodel

import androidx.lifecycle.ViewModel
import com.example.lab2.data.firebase.CloudStay
import com.example.lab2.data.firebase.FirestoreRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FirestoreViewModel : ViewModel() {

    private val repository = FirestoreRepository()

    private val _sharedStays =
        MutableStateFlow<List<CloudStay>>(emptyList())
    val sharedStays: StateFlow<List<CloudStay>> = _sharedStays

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    private val _isSignedIn = MutableStateFlow(false)
    val isSignedIn: StateFlow<Boolean> = _isSignedIn

    // Connect to Firebase Authentication
    fun signIn() {
        _isLoading.value = true
        _message.value = null

        repository.signInAnonymously { result ->
            _isLoading.value = false

            result.onSuccess {
                _isSignedIn.value = true
                _message.value = "Connected to Firebase successfully!"
            }

            result.onFailure { exception ->
                _message.value =
                    exception.localizedMessage
                        ?: "Firebase sign-in failed."
            }
        }
    }

    // Upload an accommodation
    fun uploadStay(stay: CloudStay) {
        _isLoading.value = true
        _message.value = null

        repository.uploadStay(stay) { result ->
            _isLoading.value = false

            result.onSuccess {
                _message.value =
                    "Accommodation uploaded successfully!"
                loadSharedStays()
            }

            result.onFailure { exception ->
                _message.value =
                    exception.localizedMessage
                        ?: "Unable to upload accommodation."
            }
        }
    }

    // Retrieve accommodations
    fun loadSharedStays() {
        _isLoading.value = true
        _message.value = null

        repository.getSharedStays { result ->
            _isLoading.value = false

            result.onSuccess { stays ->
                _sharedStays.value = stays
                _message.value =
                    "Loaded ${stays.size} shared accommodation(s)."
            }

            result.onFailure { exception ->
                _message.value =
                    exception.localizedMessage
                        ?: "Unable to retrieve accommodations."
            }
        }
    }
}
