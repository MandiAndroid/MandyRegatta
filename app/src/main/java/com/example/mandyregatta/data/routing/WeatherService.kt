package com.example.mandyregatta.data.routing

import com.google.gson.Gson
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class WeatherResponse(
    val latitude: Double,
    val longitude: Double,
    val current: CurrentWeather
)

data class CurrentWeather(
    val wind_speed_10m: Double,
    val wind_direction_10m: Double,
    val time: String
)

data class WindPoint(
    val lat: Double,
    val lon: Double,
    val speed: Double,
    val direction: Double,
    val time: String
)

class WeatherService {
    private val gson = Gson()

    suspend fun fetchWeather(lat: Double, lon: Double): WindPoint? = withContext(Dispatchers.IO) {
        try {
            // Modello predefinito per il punto singolo
            val urlString = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=wind_speed_10m,wind_direction_10m&wind_speed_unit=kn"
            val response = URL(urlString).readText()
            val weatherData = gson.fromJson(response, WeatherResponse::class.java)
            
            WindPoint(
                weatherData.latitude,
                weatherData.longitude,
                weatherData.current.wind_speed_10m,
                weatherData.current.wind_direction_10m,
                weatherData.current.time
            )
        } catch (e: Exception) {
            null
        }
    }

    suspend fun fetchWeatherGrid(
        latMin: Double,
        lonMin: Double,
        latMax: Double,
        lonMax: Double
    ): List<WindPoint> = withContext(Dispatchers.IO) {
        try {
            val lats = mutableListOf<Double>()
            val lons = mutableListOf<Double>()
            
            // Griglia 10x10 (100 punti): Perfetto equilibrio tra precisione e stabilità URL
            val steps = 10
            for (i in 0 until steps) {
                lats.add(latMin + (latMax - latMin) * i / (steps - 1).toDouble())
                lons.add(lonMin + (lonMax - lonMin) * i / (steps - 1).toDouble())
            }
            
            val latQuery = mutableListOf<Double>()
            val lonQuery = mutableListOf<Double>()
            for (la in lats) {
                for (lo in lons) {
                    latQuery.add(la)
                    lonQuery.add(lo)
                }
            }

            // Usiamo il modello ECMWF (il migliore al mondo per il routing d'altura)
            val urlString = "https://api.open-meteo.com/v1/forecast?latitude=${latQuery.joinToString(",")}&longitude=${lonQuery.joinToString(",")}&current=wind_speed_10m,wind_direction_10m&wind_speed_unit=kn&models=ecmwf_ifs04"
            val response = URL(urlString).readText()
            
            if (response.startsWith("[")) {
                val weatherDataArray = gson.fromJson(response, Array<WeatherResponse>::class.java)
                weatherDataArray.map {
                    WindPoint(it.latitude, it.longitude, it.current.wind_speed_10m, it.current.wind_direction_10m, it.current.time)
                }
            } else {
                val single = gson.fromJson(response, WeatherResponse::class.java)
                listOf(WindPoint(single.latitude, single.longitude, single.current.wind_speed_10m, single.current.wind_direction_10m, single.current.time))
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }
}
