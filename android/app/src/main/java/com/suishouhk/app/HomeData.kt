package com.suishouhk.app

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class RainHour(val time: String, val prob: Int)

data class HourForecast(
    val time: String,
    val date: String,
    val temp: Int,
    val feelsLike: Double,
    val rainProb: Int,
    val code: Int,
    val windSpeed: Double,
    val humidity: Int,
    val uvIndex: Double
)

data class WeatherDay(
    val date: String,
    val tempMax: Double,
    val tempMin: Double,
    val weatherCode: Int,
    val weatherIcon: String,
    val weatherDesc: String,
    val weatherText: String,
    val rainProb: Int,
    val psrRating: String,
    val wind: String,
    val humidityMax: Int,
    val humidityMin: Int
)

data class WeatherForecast(
    val generalSituation: String,
    val forecastDesc: String,
    val forecastPeriod: String,
    val outlook: String,
    val tcInfo: String
)

data class LightningStrike(val date: String, val time: String, val color: String)

data class WeatherUi(
    val district: String,
    val temp: String,
    val tempValue: Double,
    val code: Int,
    val cond: String,
    val feelsLike: String,
    val humidity: Int,
    val wind: String,
    val uv: Int,
    val cloud: Int,
    val rain: String,
    val next3: List<RainHour>,
    val hourly: List<HourForecast>,
    val updateTime: String,
    val source: String,
    val pressure: Int,
    val windSpeed: Int,
    val windDirection: Int,
    val windDirectionText: String,
    val daily: List<WeatherDay>,
    val forecast: WeatherForecast,
    val lightning: List<LightningStrike>
)

data class MtrTrain(val dest: String, val etaText: String, val platform: String, val destCode: String = "")
data class MtrLineUi(val code: String, val name: String, val up: List<MtrTrain>, val down: List<MtrTrain>)

data class MtrUi(
    val station: String,
    val stationCode: String = "",
    val stationEn: String,
    val distance: String,
    val lines: String,
    val next: String,
    val stationLines: List<String>,
    val stationLineCodes: List<String>,
    val lineInfos: List<MtrLineUi>,
    val updateTime: String
)

data class ExchangeUi(
    val value: String,
    val sub: String,
    val rate: Double,
    val reverse: Double,
    val updateTime: String,
    val source: String
)

data class ExchangePoint(val date: String, val rate: Double)
data class ExchangeStats(
    val min: Double,
    val max: Double,
    val avg: Double,
    val changePercent: Double
)
data class ExchangeHistory(
    val points: List<ExchangePoint>,
    val current: Double,
    val stats: ExchangeStats
)

data class BusRoute(val route: String, val bound: String, val orig: String, val dest: String)
data class BusStop(val stop: String, val seq: Int, val nameTc: String, val nameEn: String)
data class BusEta(val eta: String, val remark: String)
data class BusFavorite(
    val route: String,
    val bound: String,
    val stopId: String,
    val stopName: String,
    val destTc: String,
    val origTc: String
)

private fun timePart(raw: String): String =
    if (raw.length >= 16) raw.substring(11, 16) else raw

fun windDirectionName(deg: Int): String {
    val dirs = listOf("北", "东北", "东", "东南", "南", "西南", "西", "西北")
    val normalized = ((deg % 360) + 360) % 360
    val index = (((normalized + 22.5) / 45.0).toInt()) % 8
    return dirs[index]
}

fun uvLevel(value: Double): String = when {
    value < 3 -> "低"
    value < 6 -> "中"
    value < 8 -> "高"
    value < 11 -> "很高"
    else -> "极高"
}

fun mtrLineColorOf(code: String): Color = when (code.uppercase()) {
    "TWL" -> Color(0xFFE2231A)
    "KTL" -> Color(0xFF00A040)
    "ISL" -> Color(0xFF0075C2)
    "TKL" -> Color(0xFF7D499D)
    "EAL" -> Color(0xFF53B7E8)
    "TCL" -> Color(0xFFF7943E)
    "AEL" -> Color(0xFF00888A)
    "DRL" -> Color(0xFFB5BD00)
    "TML" -> Color(0xFF9A3B26)
    "SIL" -> Color(0xFFCBD300)
    else -> Color(0xFF64748B)
}

private fun weatherName(code: Int): String = when (code) {
    0 -> "晴天"
    1 -> "大致晴朗"
    2 -> "多云"
    3 -> "阴天"
    45 -> "雾"
    48 -> "雾凇"
    51 -> "小毛毛雨"
    53 -> "毛毛雨"
    55 -> "大毛毛雨"
    61 -> "小雨"
    63 -> "中雨"
    65 -> "大雨"
    71 -> "小雪"
    73 -> "中雪"
    75 -> "大雪"
    77 -> "雪粒"
    80 -> "小阵雨"
    81 -> "中阵雨"
    82 -> "大阵雨"
    85 -> "小阵雪"
    86 -> "大阵雪"
    95 -> "雷暴"
    96 -> "雷暴伴冰雹"
    99 -> "雷暴伴大冰雹"
    else -> "未知天气"
}

fun weatherEmoji(code: Int): String = when (code) {
    0 -> "☀️"
    1, 2 -> "⛅"
    3 -> "☁️"
    45, 48 -> "🌫️"
    51, 53, 55 -> "🌦️"
    61, 63, 65 -> "🌧️"
    71, 73, 75, 77 -> "🌨️"
    80, 81, 82 -> "🌦️"
    85, 86 -> "🌨️"
    95, 96, 99 -> "⛈️"
    else -> "🌤️"
}

suspend fun fetchWeather(context: Context, lat: Double, lng: Double): WeatherUi? =
    withContext(Dispatchers.IO) {
        try {
            val json = Api.request(context, "GET", "/api/weather?lat=$lat&lng=$lng", null)
            if (!json.optBoolean("success")) return@withContext null
            val d = json.optJSONObject("data") ?: return@withContext null
            val cur = d.optJSONObject("current") ?: return@withContext null
            val loc = d.optJSONObject("location") ?: JSONObject()
            val code = cur.optInt("weatherCode", -1)

            val rainArr = d.optJSONArray("next3Hours")
            val next3 = mutableListOf<RainHour>()
            var maxProb = 0
            if (rainArr != null) {
                for (i in 0 until rainArr.length()) {
                    val r = rainArr.optJSONObject(i) ?: continue
                    val prob = r.optInt("prob", 0)
                    maxProb = maxOf(maxProb, prob)
                    next3.add(RainHour(r.optString("time", ""), prob))
                }
            }

            val hourlyArr = d.optJSONArray("hourly")
            val hourly = mutableListOf<HourForecast>()
            if (hourlyArr != null) {
                for (i in 0 until minOf(hourlyArr.length(), 48)) {
                    val h = hourlyArr.optJSONObject(i) ?: continue
                    hourly.add(
                        HourForecast(
                            time = h.optString("time", ""),
                            date = h.optString("date", ""),
                            temp = Math.round(h.optDouble("temp", 0.0)).toInt(),
                            feelsLike = h.optDouble("feelsLike", 0.0),
                            rainProb = h.optInt("rainProb", 0),
                            code = h.optInt("weatherCode", -1),
                            windSpeed = h.optDouble("windSpeed", 0.0),
                            humidity = Math.round(h.optDouble("humidity", 0.0)).toInt(),
                            uvIndex = h.optDouble("uvIndex", 0.0)
                        )
                    )
                }
            }

            val dailyArr = d.optJSONArray("daily")
            val daily = mutableListOf<WeatherDay>()
            if (dailyArr != null) {
                for (i in 0 until minOf(dailyArr.length(), 14)) {
                    val o = dailyArr.optJSONObject(i) ?: continue
                    val hum = o.optJSONObject("humidity")
                    daily.add(
                        WeatherDay(
                            date = o.optString("date", ""),
                            tempMax = o.optDouble("tempMax", 0.0),
                            tempMin = o.optDouble("tempMin", 0.0),
                            weatherCode = o.optInt("weatherCode", -1),
                            weatherIcon = o.optString("weatherIcon", ""),
                            weatherDesc = o.optString("weatherDesc", ""),
                            weatherText = o.optString("weatherText", ""),
                            rainProb = o.optInt("rainProb", 0),
                            psrRating = o.optString("psrRating", ""),
                            wind = o.optString("wind", ""),
                            humidityMax = hum?.optInt("max", 0) ?: 0,
                            humidityMin = hum?.optInt("min", 0) ?: 0
                        )
                    )
                }
            }

            val forecastObj = d.optJSONObject("forecast")
            val forecast = WeatherForecast(
                generalSituation = forecastObj?.optString("generalSituation", "") ?: "",
                forecastDesc = forecastObj?.optString("forecastDesc", "") ?: "",
                forecastPeriod = forecastObj?.optString("forecastPeriod", "") ?: "",
                outlook = forecastObj?.optString("outlook", "") ?: "",
                tcInfo = if (forecastObj?.isNull("tcInfo") == false) forecastObj.optString("tcInfo", "") else ""
            )

            val lightningArr = d.optJSONArray("lightning")
            val lightning = mutableListOf<LightningStrike>()
            if (lightningArr != null) {
                for (i in 0 until minOf(lightningArr.length(), 30)) {
                    val o = lightningArr.optJSONObject(i) ?: continue
                    lightning.add(
                        LightningStrike(
                            date = o.optString("date", ""),
                            time = o.optString("time", ""),
                            color = o.optString("color", "#F59E0B")
                        )
                    )
                }
            }

            val tempValue = cur.optDouble("temperature", 0.0)
            val feels = Math.round(cur.optDouble("feelsLike", tempValue))
            val name = weatherName(code)
            val windSpeedD = cur.optDouble("windSpeed", 0.0)
            val direction = cur.optInt("windDirection", 0)
            WeatherUi(
                district = loc.optString("district", "香港"),
                temp = "${Math.round(tempValue)}°",
                tempValue = tempValue,
                code = code,
                cond = "$name · 体感 ${feels}°",
                feelsLike = "体感 ${feels}°",
                humidity = Math.round(cur.optDouble("humidity", 0.0)).toInt(),
                wind = "${Math.round(windSpeedD)} km/h",
                uv = cur.optInt("uvIndex", 0),
                cloud = Math.round(cur.optDouble("cloudCover", 0.0)).toInt(),
                rain = if (next3.isEmpty()) "☔ 暂无降雨数据" else "☔ 3 小时降雨 $maxProb%",
                next3 = next3,
                hourly = hourly,
                updateTime = timePart(cur.optString("updateTime", "")),
                source = d.optString("source", "香港天文台"),
                pressure = cur.optInt("pressure", 0),
                windSpeed = Math.round(windSpeedD).toInt(),
                windDirection = direction,
                windDirectionText = windDirectionName(direction),
                daily = daily,
                forecast = forecast,
                lightning = lightning
            )
        } catch (_: Exception) {
            null
        }
    }

private fun parseMtrTrains(arr: JSONArray?, nowMillis: Long): List<MtrTrain> {
    val list = mutableListOf<MtrTrain>()
    if (arr == null) return list
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val ttnt = o.optInt("ttnt", 0)
        val time = o.optString("time", "")
        val eta = mtrEtaText(time, nowMillis, ttnt) ?: continue
        list.add(
            MtrTrain(
                dest = o.optString("dest", ""),
                destCode = o.optString("destCode", ""),
                etaText = eta,
                platform = o.optString("plat", "")
            )
        )
    }
    return list
}

suspend fun fetchMtr(context: Context, lat: Double, lng: Double): MtrUi? =
    withContext(Dispatchers.IO) {
        try {
            val json = Api.request(context, "GET", "/api/mtr?lat=$lat&lng=$lng", null)
            if (!json.optBoolean("success")) return@withContext null
            val d = json.optJSONObject("data") ?: return@withContext null
            val station = d.optJSONObject("station") ?: return@withContext null
            val nowMillis = mtrReferenceNow(d.optString("sysTime", ""))
            val distanceKm = d.optDouble("distanceKm", -1.0)
            val distance = when {
                distanceKm < 0 -> ""
                distanceKm < 1 -> "${Math.round(distanceKm * 1000)}m"
                else -> String.format(Locale.US, "%.1fkm", distanceKm)
            }
            val stationLinesArr = station.optJSONArray("lines")
            val stationLines = mutableListOf<String>()
            val stationLineCodes = mutableListOf<String>()
            if (stationLinesArr != null) {
                for (i in 0 until stationLinesArr.length()) {
                    val l = stationLinesArr.optJSONObject(i) ?: continue
                    stationLines.add(l.optString("name", ""))
                    stationLineCodes.add(l.optString("code", ""))
                }
            }
            val linesArr = d.optJSONArray("lines")
            val lineInfos = mutableListOf<MtrLineUi>()
            var nextText = "暂无班次"
            var nextSet = false
            if (linesArr != null) {
                for (i in 0 until linesArr.length()) {
                    val line = linesArr.optJSONObject(i) ?: continue
                    val up = parseMtrTrains(line.optJSONArray("up"), nowMillis)
                    val down = parseMtrTrains(line.optJSONArray("down"), nowMillis)
                    lineInfos.add(
                        MtrLineUi(
                            code = line.optString("line", ""),
                            name = line.optString("lineName", ""),
                            up = up,
                            down = down
                        )
                    )
                    if (!nextSet) {
                        val first = up.firstOrNull() ?: down.firstOrNull()
                        if (first != null) {
                            nextText = "下一班 ${mtrStationDisplayName(first.destCode, first.dest)} ${first.etaText}"
                            nextSet = true
                        }
                    }
                }
            }
            MtrUi(
                station = station.optString("nameTc", "—"),
                stationCode = station.optString("code", ""),
                stationEn = station.optString("nameEn", ""),
                distance = distance,
                lines = if (stationLines.isNotEmpty()) stationLines.joinToString(" · ") else "—",
                next = nextText,
                stationLines = stationLines,
                stationLineCodes = stationLineCodes,
                lineInfos = lineInfos,
                updateTime = timePart(d.optString("sysTime", ""))
            )
        } catch (_: Exception) {
            null
        }
    }

suspend fun fetchExchange(context: Context): ExchangeUi? =
    withContext(Dispatchers.IO) {
        try {
            val json = Api.request(context, "GET", "/api/exchange-rate", null)
            if (!json.optBoolean("success")) return@withContext null
            val d = json.optJSONObject("data") ?: return@withContext null
            val rate = d.optDouble("hkdToCny", 0.0)
            val reverse = d.optDouble("cnyToHkd", 0.0)
            if (rate <= 0.0) return@withContext null
            ExchangeUi(
                value = String.format(Locale.US, "¥%.2f", 100 * rate),
                sub = String.format(Locale.US, "1 CNY = %.4f HKD", reverse),
                rate = rate,
                reverse = reverse,
                updateTime = d.optString("updateTime", ""),
                source = d.optString("source", "")
            )
        } catch (_: Exception) {
            null
        }
    }

suspend fun fetchExchangeHistory(context: Context, period: String): ExchangeHistory? =
    withContext(Dispatchers.IO) {
        try {
            val json = Api.request(context, "GET", "/api/exchange-rate/history?period=$period", null)
            if (!json.optBoolean("success")) return@withContext null
            val d = json.optJSONObject("data") ?: return@withContext null
            val arr = d.optJSONArray("history")
            val points = mutableListOf<ExchangePoint>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    points.add(ExchangePoint(o.optString("date", ""), o.optDouble("rate", 0.0)))
                }
            }
            val statsObj = d.optJSONObject("stats")
            val stats = ExchangeStats(
                min = statsObj?.optDouble("min", 0.0) ?: 0.0,
                max = statsObj?.optDouble("max", 0.0) ?: 0.0,
                avg = statsObj?.optDouble("avg", 0.0) ?: 0.0,
                changePercent = statsObj?.optDouble("changePercent", 0.0) ?: 0.0
            )
            ExchangeHistory(points, d.optDouble("current", 0.0), stats)
        } catch (_: Exception) {
            null
        }
    }

suspend fun searchBusRoutes(context: Context, query: String): List<BusRoute> =
    withContext(Dispatchers.IO) {
        try {
            val json = Api.request(context, "GET", "/api/bus?search=" + Uri.encode(query), null)
            if (!json.optBoolean("success")) return@withContext emptyList()
            val arr = json.optJSONArray("data") ?: return@withContext emptyList()
            val list = mutableListOf<BusRoute>()
            val seen = HashSet<String>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                // 路线详情接口只查询常规班次（service_type=1）；过滤特别班次并去重，避免列表 key 重复
                val serviceType = o.optString("service_type", "1")
                if (serviceType.isNotEmpty() && serviceType != "1") continue
                val route = o.optString("route", "")
                val bound = o.optString("bound", "")
                if (route.isEmpty() || !seen.add(route + "|" + bound)) continue
                val dest = o.optString("dest_tc", o.optString("dest_en", ""))
                val orig = o.optString("orig_tc", o.optString("orig_en", ""))
                list.add(BusRoute(route, bound, orig, dest))
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

suspend fun fetchBusStops(context: Context, route: String, bound: String): List<BusStop> =
    withContext(Dispatchers.IO) {
        try {
            val json = Api.request(
                context, "GET",
                "/api/bus?route=" + Uri.encode(route) + "&bound=" + Uri.encode(bound), null
            )
            if (!json.optBoolean("success")) return@withContext emptyList()
            val arr = json.optJSONArray("data") ?: return@withContext emptyList()
            val list = mutableListOf<BusStop>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    BusStop(
                        stop = o.optString("stop", ""),
                        seq = o.optInt("seq", i + 1),
                        nameTc = o.optString("nameTc", ""),
                        nameEn = o.optString("nameEn", "")
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

suspend fun fetchBusEta(context: Context, route: String, bound: String, stopId: String): List<BusEta> =
    withContext(Dispatchers.IO) {
        try {
            val json = Api.request(
                context, "GET",
                "/api/bus?route=" + Uri.encode(route) + "&bound=" + Uri.encode(bound) +
                        "&stop=" + Uri.encode(stopId), null
            )
            if (!json.optBoolean("success")) return@withContext emptyList()
            val arr = json.optJSONArray("data") ?: return@withContext emptyList()
            val list = mutableListOf<BusEta>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val eta = if (o.isNull("eta")) "" else o.optString("eta", "")
                list.add(BusEta(eta, o.optString("rmk_tc", "")))
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

fun busEtaText(eta: String): String {
    if (eta.isEmpty()) return "--"
    return try {
        val t = OffsetDateTime.parse(eta)
        val zone = ZoneId.of("Asia/Hong_Kong")
        val local = t.atZoneSameInstant(zone)
        val now = java.time.ZonedDateTime.now(zone)
        val minutes = java.time.Duration.between(now, local).toMinutes()
        when {
            minutes <= 0 -> "即将到站"
            minutes <= 5 -> "$minutes 分"
            else -> local.format(DateTimeFormatter.ofPattern("HH:mm"))
        }
    } catch (_: Exception) {
        "--"
    }
}

fun loadBusFavorites(context: Context): List<BusFavorite> {
    return try {
        val raw = context.getSharedPreferences(Api.PREFS, Context.MODE_PRIVATE)
            .getString("busFavorites", "") ?: ""
        if (raw.isEmpty()) return emptyList()
        val arr = JSONArray(raw)
        val list = mutableListOf<BusFavorite>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                BusFavorite(
                    route = o.optString("route", ""),
                    bound = o.optString("bound", ""),
                    stopId = o.optString("stopId", ""),
                    stopName = o.optString("stopName", ""),
                    destTc = o.optString("destTc", ""),
                    origTc = o.optString("origTc", "")
                )
            )
        }
        list
    } catch (_: Exception) {
        emptyList()
    }
}

fun saveBusFavorites(context: Context, favorites: List<BusFavorite>) {
    try {
        val arr = JSONArray()
        for (f in favorites) {
            arr.put(
                JSONObject()
                    .put("route", f.route)
                    .put("bound", f.bound)
                    .put("stopId", f.stopId)
                    .put("stopName", f.stopName)
                    .put("destTc", f.destTc)
                    .put("origTc", f.origTc)
            )
        }
        context.getSharedPreferences(Api.PREFS, Context.MODE_PRIVATE)
            .edit().putString("busFavorites", arr.toString()).apply()
    } catch (_: Exception) {
    }
}
