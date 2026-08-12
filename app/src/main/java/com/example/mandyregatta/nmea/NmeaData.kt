package com.example.mandyregatta.nmea

data class NmeaData(
    val tws: Double? = null,
    val twa: Double? = null,
    val twd: Double? = null,
    val aws: Double? = null,
    val awa: Double? = null,
    val sog: Double? = null,
    val cog: Double? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val heading: Double? = null,
    val stw: Double? = null
)