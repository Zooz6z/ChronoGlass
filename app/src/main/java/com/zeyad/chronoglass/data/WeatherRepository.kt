package com.zeyad.chronoglass.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class WeatherSnapshot(
    val temperatureC: Int,
    val conditionCode: Int,
    val description: String
)

object WeatherRepository {
    /**
     * Fetches current local weather from Open-Meteo (free, zero API key, zero Chinese servers).
     * Defaults to Cairo/Fayoum region (30.0444, 31.2357) if no custom coordinates are supplied.
     */
    suspend fun fetchCurrentWeather(
        latitude: Double = 30.0444,
        longitude: Double = 31.2357
    ): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint =
                "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current=temperature_2m,weather_code"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val current = JSONObject(body).getJSONObject("current")
            val temp = current.getDouble("temperature_2m").toInt()
            val code = current.getInt("weather_code")
            val desc = when (code) {
                0 -> "Clear Sky"
                1, 2, 3 -> "Partly Cloudy"
                45, 48 -> "Foggy"
                in 51..67 -> "Rain"
                in 80..82 -> "Showers"
                in 95..99 -> "Thunderstorm"
                else -> "Fair"
            }
            WeatherSnapshot(temp, code, desc)
        }
    }
}
