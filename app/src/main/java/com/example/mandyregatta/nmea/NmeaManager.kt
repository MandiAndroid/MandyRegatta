package com.example.mandyregatta.nmea

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class NmeaManager {

    private val _nmeaData = MutableStateFlow(NmeaData())
    val nmeaData: StateFlow<NmeaData> = _nmeaData.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _connectionType = MutableStateFlow("NESSUNA")
    val connectionType: StateFlow<String> = _connectionType.asStateFlow()

    fun connectBluetooth(address: String) {
        _connectionType.value = "BLUETOOTH"
        _isConnected.value = true
    }

    fun connectWifi(ip: String, port: Int) {
        _connectionType.value = "WIFI"
        _isConnected.value = true
    }

    fun disconnect() {
        _isConnected.value = false
        _connectionType.value = "NESSUNA"
        _nmeaData.value = NmeaData()
    }

    fun parseSentence(sentence: String) {
        if (!sentence.startsWith("$")) return
        val parts = sentence.split(",")
        val type = parts.getOrNull(0) ?: return

        when {
            type.contains("MWV") -> parseWind(parts)
            type.contains("RMC") -> parseRmc(parts)
            type.contains("VHW") -> parseVhw(parts)
        }
    }

    private fun parseWind(parts: List<String>) {
        val angle = parts.getOrNull(1)?.toDoubleOrNull()
        val speed = parts.getOrNull(3)?.toDoubleOrNull()
        val reference = parts.getOrNull(2)
        val current = _nmeaData.value
        if (reference == "R" && angle != null && speed != null) {
            _nmeaData.value = current.copy(awa = angle, aws = speed)
        } else if (reference == "T" && angle != null && speed != null) {
            val newTwa = angle
            val newTws = speed
            val newTwd = current.heading?.let { hdg ->
                var twd = hdg + newTwa
                if (twd >= 360) twd -= 360
                if (twd < 0) twd += 360
                twd
            }
            _nmeaData.value = current.copy(twa = newTwa, tws = newTws, twd = newTwd)
        }
    }

    private fun parseRmc(parts: List<String>) {
        val lat = parseLatLon(parts.getOrNull(3), parts.getOrNull(4))
        val lon = parseLatLon(parts.getOrNull(5), parts.getOrNull(6))
        val sog = parts.getOrNull(7)?.toDoubleOrNull()
        val cog = parts.getOrNull(8)?.toDoubleOrNull()
        val current = _nmeaData.value
        _nmeaData.value = current.copy(
            latitude = lat,
            longitude = lon,
            sog = sog,
            cog = cog
        )
    }

    private fun parseVhw(parts: List<String>) {
        val heading = parts.getOrNull(1)?.toDoubleOrNull()
        val stw = parts.getOrNull(5)?.toDoubleOrNull()
        val current = _nmeaData.value
        val newTwd = if (heading != null && current.twa != null) {
            var twd = heading + current.twa
            if (twd >= 360) twd -= 360
            if (twd < 0) twd += 360
            twd
        } else current.twd
        _nmeaData.value = current.copy(heading = heading, stw = stw, twd = newTwd)
    }

    private fun parseLatLon(value: String?, dir: String?): Double? {
        if (value == null || dir == null) return null
        val deg = value.substring(0, 2).toDoubleOrNull() ?: return null
        val min = value.substring(2).toDoubleOrNull() ?: return null
        var result = deg + min / 60.0
        if (dir == "S" || dir == "W") result = -result
        return result
    }

    fun setSimulatedData(data: NmeaData) {
        val twd = data.twd ?: if (data.heading != null && data.twa != null) {
            var t = data.heading + data.twa
            if (t >= 360) t -= 360
            t
        } else null
        _nmeaData.value = data.copy(twd = twd)
        _isConnected.value = true
        _connectionType.value = "SIMULAZIONE"
    }
}