package com.example.lab2.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lab2.data.remote.TransportElement
import com.example.lab2.data.remote.TransportRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TransportViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TransportRepository(application.cacheDir)

    private val _transportList =
        MutableStateFlow<List<TransportElement>>(emptyList())
    val transportList: StateFlow<List<TransportElement>> = _transportList

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    private val _lastUpdated = MutableStateFlow<String?>(null)
    val lastUpdated: StateFlow<String?> = _lastUpdated

    private var refreshJob: Job? = null

    companion object {
        private const val REFRESH_INTERVAL_MS = 30_000L
    }

    fun loadNearbyTransport(latitude: Double, longitude: Double) {
        // Cancel an earlier refresh loop before starting a new location search.
        refreshJob?.cancel()

        refreshJob = viewModelScope.launch {
            var firstLoad = true

            while (true) {
                if (firstLoad) {
                    _isLoading.value = true
                }

                try {
                    val results = repository.getNearbyTransport(
                        latitude,
                        longitude
                    )

                    _transportList.value = results
                    _errorMessage.value = null
                    _lastUpdated.value = SimpleDateFormat(
                        "HH:mm:ss",
                        Locale.getDefault()
                    ).format(Date())

                } catch (exception: Exception) {
                    _errorMessage.value = exception.localizedMessage
                        ?: "Unable to load Malaysian transport data."
                } finally {
                    if (firstLoad) {
                        _isLoading.value = false
                        firstLoad = false
                    }
                }

                delay(REFRESH_INTERVAL_MS)
            }
        }
    }

    fun stopAutoRefresh() {
        refreshJob?.cancel()
        refreshJob = null
    }

    override fun onCleared() {
        stopAutoRefresh()
        super.onCleared()
    }
}
