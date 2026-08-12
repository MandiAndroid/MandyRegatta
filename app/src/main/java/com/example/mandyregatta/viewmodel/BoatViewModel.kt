package com.example.mandyregatta.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.mandyregatta.data.local.BoatDataStore
import com.example.mandyregatta.data.model.Boat
import com.example.mandyregatta.data.model.PolarPoint
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BoatViewModel(application: Application) : AndroidViewModel(application) {

    private val dataStore = BoatDataStore(application.applicationContext)

    val boats: StateFlow<List<Boat>> = dataStore.boats
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun addBoat(name: String, polarData: List<PolarPoint> = emptyList()) {
        viewModelScope.launch {
            val boat = Boat(name = name, polarData = polarData)
            dataStore.addBoat(boat)
        }
    }

    fun removeBoat(boatId: String) {
        viewModelScope.launch {
            dataStore.removeBoat(boatId)
        }
    }

    fun updateBoat(updatedBoat: Boat) {
        viewModelScope.launch {
            dataStore.updateBoat(updatedBoat)
        }
    }
}

class BoatViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BoatViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return BoatViewModel(application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}