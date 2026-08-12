package com.example.mandyregatta.data.model

import java.util.UUID

data class PolarPoint(
    val tws: Double,
    val twa: Double,
    val speed: Double
)

data class Boat(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val polarData: List<PolarPoint> = emptyList()
)

data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)