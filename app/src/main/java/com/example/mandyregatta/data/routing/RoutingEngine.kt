package com.example.mandyregatta.data.routing

import com.example.mandyregatta.data.model.Boat
import com.example.mandyregatta.ui.screens.Waypoint
import com.google.android.gms.maps.model.LatLng
import kotlin.math.*

class RoutingEngine {

    fun calculateOptimalPath(
        boat: Boat,
        waypoints: List<Waypoint>,
        windGrid: List<WindPoint>
    ): List<LatLng> {
        if (waypoints.size < 2) return waypoints.map { it.position }
        if (boat.polarData.isEmpty() || windGrid.isEmpty()) return waypoints.map { it.position }

        val path = mutableListOf<LatLng>()
        var currentPos = waypoints[0].position
        path.add(currentPos)

        var currentTackSide = 1 

        for (i in 1 until waypoints.size) {
            val start = waypoints[i - 1].position
            val target = waypoints[i].position
            
            // Similiamo a passi di 500m per velocizzare il wind-hunting su lunghe distanze
            val stepSize = 500.0 

            while (distanceBetween(currentPos, target) > stepSize) {
                // 1. Interpolazione del vento locale (Wind Hunting)
                val wind = interpolateWind(currentPos, windGrid)
                val windSpeed = wind.first
                val windDir = wind.second
                
                val bestUpwindTwa = findBestUpwindTwa(boat, windSpeed)
                val bearingToTarget = bearingBetween(currentPos, target)
                
                // 2. Valutiamo se c'è più vento lateralmente (Search breadth)
                // Se siamo a più di 10 miglia dal target, proviamo a "guardare" lateralmente
                val searchOffset = if (distanceBetween(currentPos, target) > 15000.0) {
                    evaluateWindGradient(currentPos, target, windGrid, boat)
                } else 0.0

                val adjustedBearing = bearingToTarget + searchOffset
                val relativeTargetAngle = (adjustedBearing - windDir + 360) % 360
                val targetTwa = if (relativeTargetAngle > 180) 360 - relativeTargetAngle else relativeTargetAngle

                val heading: Double
                if (targetTwa < bestUpwindTwa && windSpeed > 1.5) {
                    val xte = crossTrackError(start, target, currentPos)
                    // Corridoio dinamico per bolina: se stiamo facendo wind-hunting (searchOffset != 0), allarghiamo il corridoio
                    val corridorLimit = if (searchOffset != 0.0) 25000.0 else 5000.0
                    if (abs(xte) > corridorLimit) {
                        currentTackSide *= -1
                    }
                    heading = (windDir + (currentTackSide * bestUpwindTwa) + 360) % 360
                } else {
                    heading = adjustedBearing
                }

                currentPos = movePoint(currentPos, heading, stepSize)
                path.add(currentPos)
                if (path.size > 10000) break
            }
            path.add(target)
            currentPos = target
        }
        return path
    }

    private fun interpolateWind(pos: LatLng, grid: List<WindPoint>): Pair<Double, Double> {
        // Troviamo i 4 punti più vicini per un'interpolazione basica
        val sorted = grid.sortedBy { distanceBetween(pos, LatLng(it.lat, it.lon)) }
        val nearest = sorted.take(3)
        if (nearest.isEmpty()) return Pair(0.0, 0.0)
        
        val avgSpeed = nearest.map { it.speed }.average()
        val avgDir = nearest.map { it.direction }.average()
        return Pair(avgSpeed, avgDir)
    }

    private fun evaluateWindGradient(pos: LatLng, target: LatLng, grid: List<WindPoint>, boat: Boat): Double {
        val bearing = bearingBetween(pos, target)
        
        // Guardiamo 30km avanti per decidere se deviare verso il vento forte
        val lookAheadDist = 30000.0
        
        fun getScore(offset: Double): Double {
            val testPos = movePoint(pos, bearing + offset, lookAheadDist)
            val wind = interpolateWind(testPos, grid)
            
            // Troviamo la velocità potenziale della barca in quella zona
            // Più vento = più velocità. Cerchiamo la massima velocità possibile nelle polari per quel vento.
            val speeds = boat.polarData.filter { abs(it.tws - wind.first) < 4.0 }
            val maxBoatSpeed = speeds.maxOfOrNull { it.speed } ?: 0.0
            
            // Il punteggio è la velocità ponderata per quanto ci avviciniamo al target
            return maxBoatSpeed * cos(Math.toRadians(offset))
        }

        val scoreCenter = getScore(0.0)
        val scoreLeft = getScore(-35.0) // Testiamo una deviazione significativa a sinistra
        val scoreRight = getScore(35.0) // Testiamo una deviazione significativa a destra

        return when {
            // Se andare a sinistra rende la barca più veloce del 15%, deviamo decisamente
            scoreLeft > scoreCenter * 1.15 -> -30.0 
            scoreRight > scoreCenter * 1.15 -> 30.0
            else -> 0.0
        }
    }

    private fun findBestUpwindTwa(boat: Boat, windSpeed: Double): Double {
        // Group polars by speed to interpolate
        val speeds = boat.polarData.map { it.tws }.distinct().sorted()
        if (speeds.isEmpty()) return 45.0

        // Find two closest speeds
        val s1 = speeds.lastOrNull { it <= windSpeed } ?: speeds.first()
        val s2 = speeds.firstOrNull { it > windSpeed } ?: s1

        val bestTwa1 = findBestTwaForFixedSpeed(boat, s1)
        val bestTwa2 = findBestTwaForFixedSpeed(boat, s2)

        return if (s1 == s2) {
            bestTwa1
        } else {
            // Linear interpolation
            bestTwa1 + (bestTwa2 - bestTwa1) * (windSpeed - s1) / (s2 - s1)
        }
    }

    private fun findBestTwaForFixedSpeed(boat: Boat, speed: Double): Double {
        val polars = boat.polarData.filter { it.tws == speed }
        var maxVmg = -1.0
        var bestTwa = 45.0
        for (polar in polars) {
            if (polar.twa < 90) {
                val vmg = polar.speed * cos(Math.toRadians(polar.twa))
                if (vmg > maxVmg) {
                    maxVmg = vmg
                    bestTwa = polar.twa
                }
            }
        }
        return bestTwa
    }

    // Cross Track Error in meters
    private fun crossTrackError(start: LatLng, end: LatLng, current: LatLng): Double {
        val d13 = distanceBetween(start, current)
        val b13 = Math.toRadians(bearingBetween(start, current))
        val b12 = Math.toRadians(bearingBetween(start, end))
        val R = 6371e3
        
        return asin(sin(d13 / R) * sin(b13 - b12)) * R
    }

    // Helper functions for GPS calculations
    private fun distanceBetween(p1: LatLng, p2: LatLng): Double {
        val R = 6371e3 // Earth radius in meters
        val lat1 = Math.toRadians(p1.latitude)
        val lat2 = Math.toRadians(p2.latitude)
        val dLat = Math.toRadians(p2.latitude - p1.latitude)
        val dLon = Math.toRadians(p2.longitude - p1.longitude)

        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(lat1) * cos(lat2) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return R * c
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

        val lat2 = asin(sin(lat1) * cos(distance / R) +
                cos(lat1) * sin(distance / R) * cos(brng))
        val lon2 = lon1 + atan2(sin(brng) * sin(distance / R) * cos(lat1),
                cos(distance / R) - sin(lat1) * sin(lat2))

        return LatLng(Math.toDegrees(lat2), Math.toDegrees(lon2))
    }
}
