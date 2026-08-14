package com.example.mandyregatta.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mandyregatta.data.model.Boat
import com.example.mandyregatta.data.model.GeoPoint
import com.example.mandyregatta.data.model.PolarPoint
import com.example.mandyregatta.nmea.NmeaData
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.*
import java.util.Locale

class RaceViewModel : ViewModel() {

    private val _selectedBoat = MutableStateFlow<Boat?>(null)
    val selectedBoat: StateFlow<Boat?> = _selectedBoat.asStateFlow()

    private val _pin = MutableStateFlow<GeoPoint?>(null)
    val pin: StateFlow<GeoPoint?> = _pin.asStateFlow()

    private val _boatEnd = MutableStateFlow<GeoPoint?>(null)
    val boatEnd: StateFlow<GeoPoint?> = _boatEnd.asStateFlow()

    private val _mark = MutableStateFlow<GeoPoint?>(null)
    val mark: StateFlow<GeoPoint?> = _mark.asStateFlow()

    private val _countdownSeconds = MutableStateFlow(300)
    val countdownSeconds: StateFlow<Int> = _countdownSeconds.asStateFlow()

    private val _elapsedAfterStart = MutableStateFlow(0)
    val elapsedAfterStart: StateFlow<Int> =
        _elapsedAfterStart.asStateFlow()

    private val _raceStarted = MutableStateFlow(false)
    val raceStarted: StateFlow<Boolean> =
        _raceStarted.asStateFlow()

    private val _isCountdownRunning = MutableStateFlow(false)
    val isCountdownRunning: StateFlow<Boolean> = _isCountdownRunning.asStateFlow()

    private var countdownJob: Job? = null

    private val _distanceToLine = MutableStateFlow<Double?>(null)
    val distanceToLine: StateFlow<Double?> = _distanceToLine.asStateFlow()

    private val _distToPin = MutableStateFlow<Double?>(null)
    val distToPin: StateFlow<Double?> = _distToPin.asStateFlow()

    private val _distToBoatEnd = MutableStateFlow<Double?>(null)
    val distToBoatEnd: StateFlow<Double?> = _distToBoatEnd.asStateFlow()

    private val _timeToBurn = MutableStateFlow<Double?>(null)
    val timeToBurn: StateFlow<Double?> = _timeToBurn.asStateFlow()

    private val _timeToBurnPin = MutableStateFlow<Double?>(null)
    val timeToBurnPin: StateFlow<Double?> = _timeToBurnPin.asStateFlow()

    private val _timeToBurnLeftLayline = MutableStateFlow<Double?>(null)
    val timeToBurnLeftLayline: StateFlow<Double?> =
        _timeToBurnLeftLayline.asStateFlow()

    private val _timeToBurnRightLayline = MutableStateFlow<Double?>(null)
    val timeToBurnRightLayline: StateFlow<Double?> =
        _timeToBurnRightLayline.asStateFlow()

    private val _timeToBurnStarboard = MutableStateFlow<Double?>(null)
    val timeToBurnStarboard: StateFlow<Double?> =
        _timeToBurnStarboard.asStateFlow()

    private val _laylineDistance = MutableStateFlow<Double?>(null)
    val laylineDistance: StateFlow<Double?> = _laylineDistance.asStateFlow()

    private val _isOnLayline = MutableStateFlow(false)
    val isOnLayline: StateFlow<Boolean> = _isOnLayline.asStateFlow()

    private val _recommendedTwa = MutableStateFlow<Double?>(null)
    val recommendedTwa: StateFlow<Double?> = _recommendedTwa.asStateFlow()

    private val _flTwd = MutableStateFlow<Double?>(null)
    val flTwd: StateFlow<Double?> = _flTwd.asStateFlow()

    private val _timeToPin = MutableStateFlow<String?>(null)
    val timeToPin: StateFlow<String?> = _timeToPin.asStateFlow()

    private val _timeToBoatEnd = MutableStateFlow<String?>(null)
    val timeToBoatEnd: StateFlow<String?> = _timeToBoatEnd.asStateFlow()

    private val _timeToLineVmg = MutableStateFlow<String?>(null)
    val timeToLineVmg: StateFlow<String?> = _timeToLineVmg.asStateFlow()

    private val _timeToLeftLayline = MutableStateFlow<String?>(null)
    val timeToLeftLayline: StateFlow<String?> =
        _timeToLeftLayline.asStateFlow()

    private val _timeToRightLayline = MutableStateFlow<String?>(null)
    val timeToRightLayline: StateFlow<String?> =
        _timeToRightLayline.asStateFlow()

    private val _gainPin = MutableStateFlow<Double?>(null)
    val gainPin: StateFlow<Double?> = _gainPin.asStateFlow()

    private val _gainBoatEnd = MutableStateFlow<Double?>(null)
    val gainBoatEnd: StateFlow<Double?> = _gainBoatEnd.asStateFlow()

    private val _showTTB = MutableStateFlow(false)
    val showTTB: StateFlow<Boolean> = _showTTB.asStateFlow()

    private val _safetyOffset = MutableStateFlow(0)
    val safetyOffset: StateFlow<Int> = _safetyOffset.asStateFlow()

    fun selectBoat(boat: Boat) {
        _selectedBoat.value = boat
    }

    fun setStartLine(pin: GeoPoint, boatEnd: GeoPoint) {
        _pin.value = pin
        _boatEnd.value = boatEnd
        val brg = bearing(pin.latitude, pin.longitude, boatEnd.latitude, boatEnd.longitude)
        var fl = brg + 90.0
        if (fl >= 360) fl -= 360
        _flTwd.value = fl
    }

    fun updatePin(position: GeoPoint) {
        _pin.value = position
        _boatEnd.value?.let { end ->
            val brg = bearing(position.latitude, position.longitude, end.latitude, end.longitude)
            var fl = brg + 90.0
            if (fl >= 360) fl -= 360
            _flTwd.value = fl
        }
    }

    fun updateBoatEnd(position: GeoPoint) {
        _boatEnd.value = position
        _pin.value?.let { p ->
            val brg = bearing(p.latitude, p.longitude, position.latitude, position.longitude)
            var fl = brg + 90.0
            if (fl >= 360) fl -= 360
            _flTwd.value = fl
        }
    }

    fun setMarkByBearing(bearing: Double, distanceNm: Double) {
        val pin = _pin.value ?: return
        val latRad = Math.toRadians(pin.latitude)
        val bearingRad = Math.toRadians(bearing)
        val d = distanceNm * 1852.0 / 6371000.0
        val newLat = Math.toDegrees(
            asin(sin(latRad) * cos(d) + cos(latRad) * sin(d) * cos(bearingRad))
        )
        val newLon = pin.longitude + Math.toDegrees(
            atan2(sin(bearingRad) * sin(d) * cos(latRad), cos(d) - sin(latRad) * sin(Math.toRadians(newLat))))
        _mark.value = GeoPoint(newLat, newLon)
    }

    fun setMarkByPosition(position: GeoPoint) {
        _mark.value = position
    }

    fun startCountdown(seconds: Int) {
        if (_isCountdownRunning.value) {
            return
        }

        countdownJob?.cancel()

        if (!_raceStarted.value && _countdownSeconds.value <= 0) {
            _countdownSeconds.value = seconds
        }

        _isCountdownRunning.value = true

        countdownJob = viewModelScope.launch {
            while (_isCountdownRunning.value) {
                delay(1000)

                if (!_isCountdownRunning.value) {
                    break
                }

                if (!_raceStarted.value) {
                    if (_countdownSeconds.value > 0) {
                        _countdownSeconds.value -= 1
                    } else {
                        _raceStarted.value = true
                        _elapsedAfterStart.value = 1
                    }
                } else {
                    _elapsedAfterStart.value += 1
                }
            }
        }
    }

    fun stopCountdown() {
        _isCountdownRunning.value = false
        countdownJob?.cancel()
        countdownJob = null
    }

    fun resetCountdown(seconds: Int) {
        stopCountdown()

        _raceStarted.value = false
        _elapsedAfterStart.value = 0
        _countdownSeconds.value = seconds
    }

    fun adjustCountdown(deltaSeconds: Int) {
        _countdownSeconds.value =
            (_countdownSeconds.value + deltaSeconds)
                .coerceAtLeast(0)
    }

    //Sync timer al minuto più vicino
    fun syncCountdown() {
        if (!_isCountdownRunning.value) return
        val current = _countdownSeconds.value
        val remainder = current % 60
        _countdownSeconds.value = if (remainder > 30) {
            current + (60 - remainder)
        } else {
            current - remainder
        }
    }

    fun toggleTTB() {
        _showTTB.value = !_showTTB.value
    }

    fun setSafetyOffset(seconds: Int) {
        _safetyOffset.value = seconds
    }

    fun updateCalculations(nmea: NmeaData) {
        val pin = _pin.value
        val boatEnd = _boatEnd.value
        val mark = _mark.value
        val boat = _selectedBoat.value

//        println(
//            println(
//                "TTB DEBUG boat=${_selectedBoat.value?.name}, " +
//                        "tws=${nmea.tws}, twd=${nmea.twd}, " +
//                        "lat=${nmea.latitude}, lon=${nmea.longitude}, " +
//                        "pin=$_pin, boatEnd=$_boatEnd"
//            )
//        )

        if (pin != null && boatEnd != null && nmea.latitude != null && nmea.longitude != null) {
            val distLine = distancePointToLine(
                nmea.latitude, nmea.longitude,
                pin.latitude, pin.longitude,
                boatEnd.latitude, boatEnd.longitude
            )
            _distanceToLine.value = distLine

            val dPin = haversine(nmea.latitude, nmea.longitude, pin.latitude, pin.longitude)
            val dEnd = haversine(nmea.latitude, nmea.longitude, boatEnd.latitude, boatEnd.longitude)
            _distToPin.value = dPin
            _distToBoatEnd.value = dEnd

            val lineLen = haversine(
                pin.latitude,
                pin.longitude,
                boatEnd.latitude,
                boatEnd.longitude
            )

            val currentFairLineTwd = _flTwd.value
            val currentTwd = nmea.twd

            if (currentFairLineTwd != null && currentTwd != null) {
                val windBias = normalizeAngleDifference(
                    currentTwd - currentFairLineTwd
                )

                val gainMeters =
                    abs(sin(Math.toRadians(windBias))) * lineLen

                when {
                    windBias > 0.0 -> {
                        // Starboard/S è il lato favorito.
                        _gainPin.value = null
                        _gainBoatEnd.value = gainMeters
                    }

                    windBias < 0.0 -> {
                        // Pin/P è il lato favorito.
                        _gainPin.value = gainMeters
                        _gainBoatEnd.value = null
                    }

                    else -> {
                        // Linea neutra.
                        _gainPin.value = 0.0
                        _gainBoatEnd.value = 0.0
                    }
                }
            } else {
                _gainPin.value = null
                _gainBoatEnd.value = null
            }

            if (boat != null && nmea.tws != null) {
                val upwindPolarPoint = boat.polarData
                    .filter {
                        abs(it.tws - nmea.tws) < 2.0 &&
                                it.twa in 0.0..90.0
                    }
                    .maxByOrNull {
                        it.speed * cos(Math.toRadians(it.twa))
                    }

                val optimalTwa = upwindPolarPoint?.twa ?: 45.0
                val polarSpeed = upwindPolarPoint?.speed
                    ?: getPolarSpeed(boat, nmea.tws, optimalTwa)

                val vmg = (
                        polarSpeed * cos(Math.toRadians(optimalTwa))
                        ).coerceAtLeast(0.1)
                var leftLaylineDistance: Double? = null
                var rightLaylineDistance: Double? = null

                _timeToPin.value = formatTime(dPin, vmg)
                _timeToBoatEnd.value = formatTime(dEnd, vmg)
                _timeToLineVmg.value = formatTime(distLine, vmg)

//                println(
//                    "TTB VALUES pin=${_timeToPin.value}, " +
//                            "line=${_timeToLineVmg.value}, " +
//                            "starboard=${_timeToBoatEnd.value}, " +
//                            "vmg=$vmg"
//                )

                val windDirection = nmea.twd
                if (windDirection != null) {
                    val upwindDirection =
                        normalizeHeading(windDirection + 180.0)

                    val leftLaylineBearing =
                        normalizeHeading(upwindDirection + optimalTwa)

                    val rightLaylineBearing =
                        normalizeHeading(upwindDirection - optimalTwa)

                    leftLaylineDistance = distanceToLineAlongBearing(
                        current = GeoPoint(nmea.latitude, nmea.longitude),
                        pin = pin,
                        boatEnd = boatEnd,
                        bearingDegrees = leftLaylineBearing
                    )

                    rightLaylineDistance = distanceToLineAlongBearing(
                        current = GeoPoint(nmea.latitude, nmea.longitude),
                        pin = pin,
                        boatEnd = boatEnd,
                        bearingDegrees = rightLaylineBearing
                    )

//                    println(
//                        "LAYLINE DEBUG " +
//                                "twd=$windDirection " +
//                                "twa=$optimalTwa " +
//                                "leftBearing=$leftLaylineBearing " +
//                                "rightBearing=$rightLaylineBearing " +
//                                "leftDistance=$leftLaylineDistance " +
//                                "rightDistance=$rightLaylineDistance"
//                    )

                    _timeToLeftLayline.value = leftLaylineDistance?.let {
                        formatTime(it, vmg)
                    } ?: "OUT"

                    _timeToRightLayline.value = rightLaylineDistance?.let {
                        formatTime(it, vmg)
                    } ?: "OUT"
                } else {
                    _timeToLeftLayline.value = null
                    _timeToRightLayline.value = null
                }

                val nearLineDistance = distLine
                    .takeIf { abs(it) <= 100.0 }

                if (nearLineDistance != null) {
                    leftLaylineDistance =
                        leftLaylineDistance ?: nearLineDistance

                    rightLaylineDistance =
                        rightLaylineDistance ?: nearLineDistance

                    _timeToLeftLayline.value =
                        _timeToLeftLayline.value ?: formatTime(nearLineDistance, vmg)

                    _timeToRightLayline.value =
                        _timeToRightLayline.value ?: formatTime(nearLineDistance, vmg)
                }

                _timeToBurnPin.value =
                    calculateTimeToBurn(dPin, vmg)

                _timeToBurnLeftLayline.value =
                    calculateTimeToBurn(leftLaylineDistance, vmg)

                _timeToBurnRightLayline.value =
                    calculateTimeToBurn(rightLaylineDistance, vmg)

                _timeToBurnStarboard.value =
                    calculateTimeToBurn(dEnd, vmg)

                // Mantiene il valore già usato dal resto della schermata.
                _timeToBurn.value =
                    calculateTimeToBurn(distLine, vmg)

                val timeToLineMin = (distLine ?: 0.0) / 1852.0 / vmg * 60.0
                val remainingSec = _countdownSeconds.value - _safetyOffset.value
                _timeToBurn.value = (remainingSec / 60.0) - timeToLineMin
            }
        }

        if (mark != null && nmea.latitude != null && nmea.longitude != null && boat != null && nmea.tws != null) {
            val bearingToMark = bearing(nmea.latitude, nmea.longitude, mark.latitude, mark.longitude)
            val optimalTwa = findOptimalTwa(boat, nmea.tws)
            _recommendedTwa.value = optimalTwa

            val twaRad = Math.toRadians(nmea.twa ?: 0.0)
            val bearingRad = Math.toRadians(bearingToMark)
            val diff = Math.toDegrees(abs(atan2(sin(bearingRad - twaRad), cos(bearingRad - twaRad))))
            _isOnLayline.value = diff < 5.0

            val distToMark = haversine(nmea.latitude, nmea.longitude, mark.latitude, mark.longitude)
            _laylineDistance.value = distToMark
        }
    }

    private fun calculateTimeToBurn(
        distanceMeters: Double?,
        vmgKnots: Double
    ): Double? {
        if (distanceMeters == null || vmgKnots <= 0.1) {
            return null
        }

        val availableMinutes =
            (_countdownSeconds.value - _safetyOffset.value) / 60.0

        val travelMinutes =
            (distanceMeters / 1852.0) / vmgKnots * 60.0

        return availableMinutes - travelMinutes
    }
    private fun formatTime(
        distanceMeters: Double,
        vmgKnots: Double
    ): String {
        if (vmgKnots <= 0.1) {
            return "-:-"
        }

        val hours = (distanceMeters / 1852.0) / vmgKnots

        if (hours.isInfinite() || hours.isNaN()) {
            return "-:-"
        }

        val totalSeconds = (hours * 3600.0)
            .roundToInt()
            .coerceAtLeast(0)

        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60

        return String.format(
            Locale.getDefault(),
            "%d:%02d",
            minutes,
            seconds
        )
    }

    private fun getPolarSpeed(boat: Boat, tws: Double, twa: Double): Double {
        val points = boat.polarData
        if (points.isEmpty()) return 5.0
        val closest = points.minByOrNull {
            val dTws = it.tws - tws
            val dTwa = it.twa - twa
            dTws * dTws + dTwa * dTwa
        }
        return closest?.speed ?: 5.0
    }

    private fun findOptimalTwa(boat: Boat, tws: Double): Double {
        val points = boat.polarData.filter { abs(it.tws - tws) < 2.0 }
        return if (points.isNotEmpty()) {
            points.maxByOrNull { it.speed }?.twa ?: 45.0
        } else 45.0
    }

    private fun haversine(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val R = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * R * atan2(sqrt(a), sqrt(1 - a))
    }

    private fun distancePointToLine(
        latitude: Double,
        longitude: Double,
        pinLatitude: Double,
        pinLongitude: Double,
        starboardLatitude: Double,
        starboardLongitude: Double
    ): Double {
        val distanceFromPin = haversine(
            latitude,
            longitude,
            pinLatitude,
            pinLongitude
        )

        val lineBearing = bearing(
            pinLatitude,
            pinLongitude,
            starboardLatitude,
            starboardLongitude
        )

        val bearingFromPin = bearing(
            pinLatitude,
            pinLongitude,
            latitude,
            longitude
        )

        val angle = Math.toRadians(
            normalizeAngleDifference(bearingFromPin - lineBearing)
        )

        return distanceFromPin * sin(angle)
    }

    private fun projectOnLine(lat: Double, lon: Double, p: GeoPoint, s: GeoPoint): Double {
        val brgLine = bearing(p.latitude, p.longitude, s.latitude, s.longitude)
        val brgPoint = bearing(p.latitude, p.longitude, lat, lon)
        val dist = haversine(p.latitude, p.longitude, lat, lon)
        val angle = Math.toRadians(brgPoint - brgLine)
        return dist * cos(angle)
    }

    private fun normalizeHeading(value: Double): Double {
        return ((value % 360.0) + 360.0) % 360.0
    }
    private fun distanceToLineAlongBearing(
        current: GeoPoint,
        pin: GeoPoint,
        boatEnd: GeoPoint,
        bearingDegrees: Double
    ): Double? {
        val earthRadius = 6371000.0
        val referenceLat = Math.toRadians(current.latitude)
        val metersPerDegreeLat = Math.PI * earthRadius / 180.0
        val metersPerDegreeLon = metersPerDegreeLat * cos(referenceLat)

        fun east(point: GeoPoint): Double {
            return (point.longitude - current.longitude) * metersPerDegreeLon
        }

        fun north(point: GeoPoint): Double {
            return (point.latitude - current.latitude) * metersPerDegreeLat
        }

        val pinEast = east(pin)
        val pinNorth = north(pin)
        val lineEast = east(boatEnd) - pinEast
        val lineNorth = north(boatEnd) - pinNorth

        val bearingRad = Math.toRadians(bearingDegrees)
        val directionEast = sin(bearingRad)
        val directionNorth = cos(bearingRad)

        val denominator =
            directionEast * lineNorth - directionNorth * lineEast

        if (abs(denominator) < 0.000001) {
            return null
        }

        val distanceAlongBearing =
            (pinEast * lineNorth - pinNorth * lineEast) / denominator

        val linePosition =
            (pinEast * directionNorth - pinNorth * directionEast) / denominator

        if (distanceAlongBearing < 0.0) {
//            println(
//                "LAYLINE OUT: rotta opposta " +
//                        "distance=$distanceAlongBearing " +
//                        "position=$linePosition"
//            )
            return null
        }

        if (linePosition !in 0.0..1.0) {
//            println(
//                "LAYLINE OUT: fuori segmento " +
//                        "distance=$distanceAlongBearing " +
//                        "position=$linePosition"
//            )
            return null
        }

        return distanceAlongBearing
    }
    private fun bearing(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLon = Math.toRadians(lon2 - lon1)
        val lat1Rad = Math.toRadians(lat1)
        val lat2Rad = Math.toRadians(lat2)
        val y = sin(dLon) * cos(lat2Rad)
        val x = cos(lat1Rad) * sin(lat2Rad) - sin(lat1Rad) * cos(lat2Rad) * cos(dLon)
        var brng = Math.toDegrees(atan2(y, x))
        if (brng < 0) brng += 360.0
        return brng
    }
    private fun normalizeAngleDifference(angle: Double): Double {
        var normalized = angle % 360.0

        if (normalized > 180.0) {
            normalized -= 360.0
        }

        if (normalized < -180.0) {
            normalized += 360.0
        }

        return normalized
    }
}