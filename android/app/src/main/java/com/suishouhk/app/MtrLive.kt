package com.suishouhk.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private data class MtrLineSchedule(
    val up: List<MtrTrain>,
    val down: List<MtrTrain>,
    val currTime: String
)

/** 直接读取港铁官方 open data，按所选车站查询所有线路的实时班次。 */
internal suspend fun fetchMtrStation(
    context: Context,
    station: MtrStationOption
): MtrUi? = withContext(Dispatchers.IO) {
    val schedules = mutableListOf<Pair<String, MtrLineSchedule>>()
    var sysTime = ""
    for (lineCode in station.lineCodes) {
        val schedule = fetchMtrLineSchedule(lineCode, station.code) ?: continue
        schedules += lineCode to schedule
        if (sysTime.isEmpty()) sysTime = schedule.currTime
    }
    if (schedules.isEmpty()) return@withContext null

    val lineInfos = schedules.map { (lineCode, schedule) ->
        MtrLineUi(
            code = lineCode,
            name = mtrLineNameOf(lineCode),
            up = schedule.up,
            down = schedule.down
        )
    }
    val stationLines = station.lineCodes.map { mtrLineNameOf(it) }
    val firstTrain = lineInfos.firstNotNullOfOrNull { line ->
        line.up.firstOrNull() ?: line.down.firstOrNull()
    }

    MtrUi(
        station = station.name,
        stationCode = station.code,
        stationEn = station.nameEn,
        distance = "",
        lines = stationLines.joinToString(" · "),
        next = if (firstTrain != null) {
            val dest = mtrStationDisplayName(firstTrain.destCode, firstTrain.dest)
            "下一班 $dest ${firstTrain.etaText}"
        } else {
            "暂无班次"
        },
        stationLines = stationLines,
        stationLineCodes = station.lineCodes,
        lineInfos = lineInfos,
        updateTime = mtrTimePart(sysTime)
    )
}

private fun fetchMtrLineSchedule(
    lineCode: String,
    stationCode: String
): MtrLineSchedule? {
    var conn: HttpURLConnection? = null
    return try {
        val url = URL(
            "https://rt.data.gov.hk/v1/transport/mtr/getSchedule.php" +
                "?line=$lineCode&sta=$stationCode"
        )
        conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12000
            readTimeout = 12000
            setRequestProperty("Accept", "application/json")
        }
        val code = conn.responseCode
        if (code !in 200..299) return null
        val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val json = try {
            JSONObject(text)
        } catch (_: Exception) {
            return null
        }
        if (json.optInt("status", 0) != 1) return null
        val data = json.optJSONObject("data") ?: return null
        val stationData = data.optJSONObject("$lineCode-$stationCode") ?: return null
        val currTime = stationData.optString(
            "curr_time",
            json.optString("sys_time", "")
        )
        val nowMillis = mtrReferenceNow(currTime)
        val up = parseMtrLiveTrains(stationData.optJSONArray("UP"), nowMillis)
        val down = parseMtrLiveTrains(stationData.optJSONArray("DOWN"), nowMillis)
        MtrLineSchedule(up = up, down = down, currTime = currTime)
    } catch (_: Exception) {
        null
    } finally {
        conn?.disconnect()
    }
}

private fun parseMtrLiveTrains(array: JSONArray?, nowMillis: Long): List<MtrTrain> {
    if (array == null) return emptyList()
    val result = mutableListOf<MtrTrain>()
    for (i in 0 until array.length()) {
        val o = array.optJSONObject(i) ?: continue
        val destCode = o.optString("dest", "").trim()
        val ttnt = o.optString("ttnt", "0").trim().toIntOrNull() ?: 0
        val time = o.optString("time", "")
        val eta = mtrEtaText(time, nowMillis, ttnt) ?: continue
        result += MtrTrain(
            dest = mtrStationDisplayName(destCode, destCode),
            destCode = destCode,
            etaText = eta,
            platform = o.optString("plat", "")
        )
    }
    return result
}

private fun mtrTimePart(raw: String): String =
    if (raw.length >= 16) raw.substring(11, 16) else raw
