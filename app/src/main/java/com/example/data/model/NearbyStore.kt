package com.example.data.model

/**
 * 透過 OpenStreetMap Overpass API 查詢並辨識出的七大合作通路門市資料。
 * 地址若 OSM 未標註則保留為 null，絕不編造地址。
 */
data class NearbyStore(
    val id: String,
    val channel: Channel,
    val name: String,
    val distanceMeters: Int,
    val address: String?,
    val latitude: Double,
    val longitude: Double,
) {
    val formattedDistance: String
        get() = if (distanceMeters < 1000) {
            "${distanceMeters} 公尺"
        } else {
            String.format("%.1f 公里", distanceMeters / 1000.0)
        }

    val formattedCoordinates: String
        get() = String.format("%.5f, %.5f", latitude, longitude)
}
