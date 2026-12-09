package com.baishihao.kedebiao.weather

import android.content.Context
import androidx.core.content.edit
import com.baishihao.kedebiao.R
import com.baishihao.kedebiao.utils.getPrefer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

/**
 * 当前天气：温度 / WMO 天气代码 / 今日最高最低 / 数据时间（毫秒）
 */
data class WeatherNow(
        val temp: Int,
        val code: Int,
        val max: Int,
        val min: Int,
        val time: Long
) {

    /** 晚上换个月亮，别大半夜挂个太阳 */
    val isNight: Boolean
        get() = Calendar.getInstance().get(Calendar.HOUR_OF_DAY).let { it >= 19 || it < 6 }

    val iconRes: Int
        get() = when {
            code == 0 -> if (isNight) R.drawable.ic_weather_moon else R.drawable.ic_weather_sun
            code in 1..2 -> if (isNight) R.drawable.ic_weather_moon else R.drawable.ic_weather_partly
            code == 3 -> R.drawable.ic_weather_cloud
            code == 45 || code == 48 -> R.drawable.ic_weather_fog
            code in 51..67 || code in 80..82 -> R.drawable.ic_weather_rain
            code in 71..77 || code == 85 || code == 86 -> R.drawable.ic_weather_snow
            code in 95..99 -> R.drawable.ic_weather_thunder
            else -> R.drawable.ic_weather_cloud
        }

    val desc: String
        get() = when (code) {
            0 -> "晴"
            1 -> "晴间少云"
            2 -> "多云"
            3 -> "阴"
            45, 48 -> "有雾"
            51 -> "小毛毛雨"
            53 -> "毛毛雨"
            55 -> "大毛毛雨"
            56, 57, 66, 67 -> "冻雨"
            61 -> "小雨"
            63 -> "中雨"
            65 -> "大雨"
            71 -> "小雪"
            73 -> "中雪"
            75 -> "大雪"
            77 -> "雪粒"
            80 -> "阵雨"
            81 -> "强阵雨"
            82 -> "暴雨"
            85 -> "阵雪"
            86 -> "强阵雪"
            95 -> "雷阵雨"
            96, 99 -> "雷阵雨伴冰雹"
            else -> "未知"
        }
}

object WeatherRepo {

    private const val KEY_CITY = "weather_city"
    private const val KEY_CACHE = "weather_cache"

    /** 30 分钟内的数据不再请求 */
    const val MAX_AGE = 30 * 60 * 1000L

    fun city(ctx: Context): WeatherCity? = WeatherCities.find(ctx.getPrefer().getString(KEY_CITY, null))

    fun setCity(ctx: Context, city: WeatherCity) {
        ctx.getPrefer().edit { putString(KEY_CITY, city.name) }
    }

    fun cached(ctx: Context, city: WeatherCity): WeatherNow? {
        val raw = ctx.getPrefer().getString(KEY_CACHE, null) ?: return null
        return try {
            val o = JSONObject(raw)
            if (o.optString("city") != city.name) return null
            WeatherNow(o.getInt("temp"), o.getInt("code"), o.getInt("max"), o.getInt("min"), o.getLong("time"))
        } catch (e: Exception) {
            null
        }
    }

    private fun saveCache(ctx: Context, city: WeatherCity, now: WeatherNow) {
        val o = JSONObject()
        o.put("city", city.name)
        o.put("temp", now.temp)
        o.put("code", now.code)
        o.put("max", now.max)
        o.put("min", now.min)
        o.put("time", now.time)
        ctx.getPrefer().edit { putString(KEY_CACHE, o.toString()) }
    }

    fun isFresh(now: WeatherNow) = System.currentTimeMillis() - now.time in 0 until MAX_AGE

    /**
     * 拉取天气，失败返回 null（调用方静默处理，不弹错误）
     */
    suspend fun refresh(ctx: Context, city: WeatherCity): WeatherNow? {
        val now = fetch(city) ?: return null
        saveCache(ctx, city, now)
        return now
    }

    private suspend fun fetch(city: WeatherCity): WeatherNow? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL("https://api.open-meteo.com/v1/forecast" +
                    "?latitude=${city.lat}&longitude=${city.lon}" +
                    "&current=temperature_2m,weather_code" +
                    "&daily=temperature_2m_max,temperature_2m_min" +
                    "&timezone=auto&forecast_days=1")
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000
                readTimeout = 4000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Kedebiao/Android")
            }
            if (conn.responseCode != 200) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(body)
            val current = root.optJSONObject("current") ?: return@withContext null
            val daily = root.optJSONObject("daily")
            val temp = current.optDouble("temperature_2m", Double.NaN)
            if (temp.isNaN()) return@withContext null
            val max = daily?.optJSONArray("temperature_2m_max")?.optDouble(0, temp) ?: temp
            val min = daily?.optJSONArray("temperature_2m_min")?.optDouble(0, temp) ?: temp
            WeatherNow(
                    temp = Math.round(temp).toInt(),
                    code = current.optInt("weather_code", -1),
                    max = Math.round(max).toInt(),
                    min = Math.round(min).toInt(),
                    time = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
