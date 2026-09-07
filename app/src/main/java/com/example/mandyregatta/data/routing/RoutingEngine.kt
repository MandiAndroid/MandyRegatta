package com.example.mandyregatta.data.routing

import com.example.mandyregatta.data.model.Boat
import com.example.mandyregatta.ui.screens.Waypoint
import com.google.android.gms.maps.model.LatLng
import kotlin.math.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RoutingEngine {

    suspend fun calculateOptimalPath(
        boat: Boat,
        waypoints: List<Waypoint>,
        windGrid: List<WindPoint>
    ): List<LatLng> = withContext(Dispatchers.Default) {
        if (waypoints.size < 2) return@withContext waypoints.map { it.position }
        if (boat.polarData.isEmpty() || windGrid.isEmpty()) return@withContext waypoints.map { it.position }

        val path = mutableListOf<LatLng>()
        var currentPos = waypoints[0].position
        path.add(currentPos)

        var currentTackSide = 1 // 1 per destra, -1 per sinistra

        for (i in 1 until waypoints.size) {
            val start = waypoints[i - 1].position
            val target = waypoints[i].position
            val stepSize = 2500.0 // Passo di 2.5km

            var safetyCounter = 0
            while (distanceBetween(currentPos, target) > stepSize && safetyCounter < 1500) {
                safetyCounter++
                
                val wind = findNearestWind(currentPos, windGrid)
                val windSpeed = wind.speed
                val windDir = wind.direction
                
                val bearingToTarget = bearingBetween(currentPos, target)
                
                // 1. Troviamo il miglior angolo di bolina dalle polari (VMG Max)
                val bestUpwindTwa = findBestUpwindTwa(boat, windSpeed)
                
                // 2. Calcoliamo l'angolo target rispetto al vento
                val relativeTargetAngle = (bearingToTarget - windDir + 360) % 360
                val targetTwa = if (relativeTargetAngle > 180) 360 - relativeTargetAngle else relativeTargetAngle

                val heading: Double
                if (targetTwa < bestUpwindTwa && windSpeed > 1.5) {
                    val xte = crossTrackError(start, target, currentPos)
                    
                    // CORRIDOIO TATTICO: 15km
                    if (abs(xte) > 15000.0) {
                        currentTackSide = if (xte > 0) -1 else 1
                    }
                    
                    heading = (windDir + (currentTackSide * bestUpwindTwa) + 360) % 360
                } else {
                    // Wind Hunting: Cerchiamo vento più forte lateralmente
                    val gradient = evaluateWindGradient(currentPos, target, windGrid, boat)
                    heading = (bearingToTarget + gradient + 360) % 360
                }

                currentPos = movePoint(currentPos, heading, stepSize)
                path.add(currentPos)
            }
            path.add(target)
            currentPos = target
        }
        path
    }

    private fun findNearestWind(pos: LatLng, grid: List<WindPoint>): WindPoint {
        return grid.minByOrNull { distanceBetween(pos, LatLng(it.lat, it.lon)) } ?: grid[0]
    }

    private fun evaluateWindGradient(pos: LatLng, target: LatLng, grid: List<WindPoint>, boat: Boat): Double {
        val bearing = bearingBetween(pos, target)
        val lookAheadDist = 30000.0
        
        fun getScore(offset: Double): Double {
            val testPos = movePoint(pos, bearing + offset, lookAheadDist)
            val wind = findNearestWind(testPos, grid)
            val speeds = boat.polarData.filter { abs(it.tws - wind.speed) < 4.0 }
            val maxBoatSpeed = speeds.maxOfOrNull { it.speed } ?: 0.0
            return maxBoatSpeed * cos(Math.toRadians(offset))
        }

        val scoreCenter = getScore(0.0)
        val scoreLeft = getScore(-35.0)
        val scoreRight = getScore(35.0)

        return when {
            // Se andare lateralmente rende la barca più veloce del 10%, deviamo
            scoreLeft > scoreCenter * 1.10 -> -35.0 
            scoreRight > scoreCenter * 1.10 -> 35.0
            else -> 0.0
        }
    }

    private fun findBestUpwindTwa(boat: Boat, windSpeed: Double): Double {
        val speeds = boat.polarData.map { it.tws }.distinct().sorted()
        if (speeds.isEmpty()) return 45.0
        val s1 = speeds.lastOrNull { it <= windSpeed } ?: speeds.first()
        val polars = boat.polarData.filter { it.tws == s1 }
        var maxVmg = -1.0
        var bestTwa = 45.0
        for (p in polars) {
            if (p.twa < 90) {
                val vmg = p.speed * cos(Math.toRadians(p.twa))
                if (vmg > maxVmg) {
                    maxVmg = vmg
                    bestTwa = p.twa
                }
            }
        }
        return bestTwa
    }

    private fun crossTrackError(start: LatLng, end: LatLng, current: LatLng): Double {
        val d13 = distanceBetween(start, current)
        val b13 = Math.toRadians(bearingBetween(start, current))
        val b12 = Math.toRadians(bearingBetween(start, end))
        return asin(sin(d13 / 6371e3) * sin(b13 - b12)) * 6371e3
    }

    private fun distanceBetween(p1: LatLng, p2: LatLng): Double {
        val R = 6371e3
        val lat1 = Math.toRadians(p1.latitude)
        val lat2 = Math.toRadians(p2.latitude)
        val dLat = Math.toRadians(p2.latitude - p1.latitude)
        val dLon = Math.toRadians(p2.longitude - p1.longitude)
        val a = sin(dLat / 2) * sin(dLat / 2) + cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        return R * 2 * atan2(sqrt(a), sqrt(1 - a))
    }

    private fun bearingBetween(p1: LatLng, p2: LatLng): Double {
        val lat1 = Math.toRadians(p1.latitude)
        val lat2 = Math.toRadians(p2.latitude)
        val lon1 = Math.toRadians(p1.longitude)
        val lon2 = Math.toRadians(p2.longitude)
        val y = sin(lon2 - lon1) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(lon2 - lon1)
        return (Math.toDegrees(atan2(y, x)) + 360) % 360
    }

    private fun movePoint(p: LatLng, bearing: Double, distance: Double): LatLng {
        val R = 6371e3
        val brng = Math.toRadians(bearing)
        val lat1 = Math.toRadians(p.latitude)
        val lon1 = Math.toRadians(p.longitude)
        val lat2 = asin(sin(lat1) * cos(distance / R) + cos(lat1) * sin(distance / R) * cos(brng))
        val lon2 = lon1 + atan2(sin(brng) * sin(distance / R) * cos(lat1), cos(distance / R) - sin(lat1) * sin(lat2))
        return LatLng(Math.toDegrees(lat2), Math.toDegrees(lon2))
    }
}
