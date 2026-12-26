package com.example.data.weather

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class WeatherResult(
    val locationName: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidityPct: Int,
    val windKmh: Double,
    val condition: String
)

class WeatherService(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun fetchWeather(cityQuery: String?, hasLocationPermission: Boolean): Result<WeatherResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (lat, lon, resolvedName) = if (!cityQuery.isNullOrBlank()) {
                    geocodeCity(cityQuery.trim())
                } else if (hasLocationPermission) {
                    val loc = getLastKnownLocation()
                        ?: throw IllegalStateException("Location unavailable right now. Try asking with a city name, like 'weather in Delhi'.")
                    Triple(loc.latitude, loc.longitude, String.format(Locale.US, "Your Location (%.2f, %.2f)", loc.latitude, loc.longitude))
                } else {
                    throw IllegalStateException("Grant Location permission in the Security tab, or mention a city name like 'Weather in Mumbai'.")
                }

                val url = "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
                    "&timezone=auto"
                val request = Request.Builder().url(url).get().build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Weather service returned HTTP ${response.code}.")
                    }
                    val body = response.body?.string().orEmpty()
                    val current = JSONObject(body).getJSONObject("current")
                    val code = current.optInt("weather_code", 0)
                    WeatherResult(
                        locationName = resolvedName,
                        temperatureC = current.optDouble("temperature_2m", 0.0),
                        feelsLikeC = current.optDouble("apparent_temperature", 0.0),
                        humidityPct = current.optInt("relative_humidity_2m", 0),
                        windKmh = current.optDouble("wind_speed_10m", 0.0),
                        condition = weatherCodeToText(code)
                    )
                }
            }
        }

    private fun geocodeCity(city: String): Triple<Double, Double, String> {
        val encoded = URLEncoder.encode(city, "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("City lookup failed (HTTP ${response.code}).")
            }
            val body = response.body?.string().orEmpty()
            val results = JSONObject(body).optJSONArray("results")
                ?: throw IllegalStateException("Could not find location '$city'.")
            if (results.length() == 0) {
                throw IllegalStateException("Could not find location '$city'.")
            }
            val first = results.getJSONObject(0)
            val name = first.optString("name", city)
            val country = first.optString("country", "")
            val label = if (country.isNotBlank()) "$name, $country" else name
            return Triple(first.getDouble("latitude"), first.getDouble("longitude"), label)
        }
    }

    @SuppressLint("MissingPermission")
    private fun getLastKnownLocation(): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = lm.getProviders(true)
        var best: Location? = null
        for (provider in providers) {
            val l = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null || l.accuracy < best.accuracy) {
                best = l
            }
        }
        return best
    }

    private fun weatherCodeToText(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Rain showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Moderate conditions"
    }
}
