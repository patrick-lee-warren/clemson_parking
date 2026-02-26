package com.example.parkingmap.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.parkingmap.data.ParkingRepository
import com.example.parkingmap.model.ParkingZone
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val REFRESH_INTERVAL_MS = 30_000L

data class ParkingMapUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val zones: List<ParkingZone> = emptyList(),
    val allCategories: List<String> = emptyList(),
    val selectedCategory: String? = null,
    val lastUpdatedEpochMs: Long? = null,
    val errorMessage: String? = null,
)

class ParkingMapViewModel(
    private val repository: ParkingRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ParkingMapUiState())
    val uiState: StateFlow<ParkingMapUiState> = _uiState.asStateFlow()

    private var refreshJob: Job? = null

    init {
        startRefreshing()
    }

    fun setCategory(category: String?) {
        _uiState.value = _uiState.value.copy(selectedCategory = category)
        restartRefreshing()
    }

    fun refreshNow() {
        viewModelScope.launch { refreshOnce(isManual = true) }
    }

    private fun startRefreshing() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            refreshOnce(isManual = false)
            while (true) {
                delay(REFRESH_INTERVAL_MS)
                refreshOnce(isManual = false)
            }
        }
    }

    private fun restartRefreshing() = startRefreshing()

    private suspend fun refreshOnce(isManual: Boolean) {
        val state = _uiState.value
        _uiState.value = state.copy(
            isLoading = state.zones.isEmpty(),
            isRefreshing = state.zones.isNotEmpty(),
            errorMessage = if (isManual) null else state.errorMessage,
        )
        runCatching {
            repository.fetchZones(state.selectedCategory)
        }.onSuccess { response ->
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                isRefreshing = false,
                zones = response.zones,
                allCategories = response.categories,
                lastUpdatedEpochMs = response.updated_at_epoch_ms,
                errorMessage = null,
            )
        }.onFailure { t ->
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                isRefreshing = false,
                errorMessage = t.message ?: "Failed to load parking data",
            )
        }
    }

    class Factory(
        private val repository: ParkingRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ParkingMapViewModel(repository) as T
        }
    }
}
