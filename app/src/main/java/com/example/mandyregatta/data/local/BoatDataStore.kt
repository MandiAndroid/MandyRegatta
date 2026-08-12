package com.example.mandyregatta.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.mandyregatta.data.model.Boat
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.text.set

// Crea la "cassaforte" interna dell'app
private val Context.dataStore by preferencesDataStore(name = "boats_prefs")

class BoatDataStore(private val context: Context) {

    companion object {
        private val BOATS_KEY = stringPreferencesKey("boats_list")
    }

    private val gson = Gson()

    // Legge tutte le barche salvate (si aggiorna automaticamente)
    val boats: Flow<List<Boat>> = context.dataStore.data.map { preferences ->
        val json = preferences[BOATS_KEY] ?: "[]"
        val type = object : TypeToken<List<Boat>>() {}.type
        gson.fromJson(json, type) ?: emptyList()
    }

    // Salva l'intera lista di barche
    suspend fun saveBoats(boats: List<Boat>) {
        val json = gson.toJson(boats)
        context.dataStore.edit { preferences ->
            preferences[BOATS_KEY] = json
        }
    }

    // Aggiunge una barca alla lista
    suspend fun addBoat(boat: Boat) {
        val currentList = boats.first().toMutableList()
        currentList.add(boat)
        saveBoats(currentList)
    }

    // Rimuove una barca
    suspend fun removeBoat(boatId: String) {
        val currentList = boats.first().toMutableList()
        currentList.removeAll { it.id == boatId }
        saveBoats(currentList)
    }

    suspend fun updateBoat(updatedBoat: Boat) {
        val currentList = boats.first().toMutableList()
        val index = currentList.indexOfFirst { it.id == updatedBoat.id }
        if (index != -1) {
            currentList[index] = updatedBoat
            saveBoats(currentList)
        }
    }
}