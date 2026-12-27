package com.suishouhk.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal const val RESTOCK_PENDING = 0
internal const val RESTOCK_DONE = 1
internal const val RESTOCK_CROSSED = 2

internal data class RestockItem(
    val id: Long,
    val name: String,
    val status: Int = RESTOCK_PENDING
)

internal data class RestockList(
    val id: Long,
    val title: String,
    val createdAt: Long,
    val items: List<RestockItem>,
    val columns: Int = 1
)

internal data class ParsedRestock(
    val title: String,
    val items: List<String>
)

private const val RESTOCK_PREFS = "restock_prefs"
private const val RESTOCK_KEY = "restock_lists_v1"
private const val RESTOCK_LARGE_FONT_KEY = "restock_large_font"

private val restockNumberPrefix = Regex("^\\s*(?:\\d+|[一二三四五六七八九十百]+)\\s*[.、．)）:：\\-]\\s*")
private val restockBulletPrefix = Regex("^\\s*[-•·*]\\s*")

private val restockIdLock = Any()
private var restockIdCounter = System.currentTimeMillis() * 1000

internal fun nextRestockId(): Long = synchronized(restockIdLock) {
    restockIdCounter += 1
    restockIdCounter
}

private fun isRestockHeader(line: String): Boolean {
    val t = line.trim()
    return t.endsWith(":") || t.endsWith("：") ||
        t.contains("清單") || t.contains("清单") ||
        t.contains("補貨") || t.contains("补货") ||
        t.contains("備貨") || t.contains("备货")
}

private fun cleanRestockTitle(line: String): String {
    var title = line.trim().trimEnd(':', '：').trim()
    val before = title
    title = title.replace(restockNumberPrefix, "").replace(restockBulletPrefix, "").trim()
    if (title.isEmpty()) title = before
    return title.ifEmpty { "补货清单" }
}

private fun stripRestockPrefix(line: String): String {
    var value = line.trim()
    while (true) {
        val stripped = value
            .replace(restockNumberPrefix, "")
            .replace(restockBulletPrefix, "")
            .trim()
        if (stripped == value) break
        value = stripped
    }
    return value
}

internal fun parseRestockText(raw: String): ParsedRestock {
    val lines = raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.isEmpty()) return ParsedRestock("补货清单", emptyList())

    var title = "补货清单"
    var itemLines = lines
    val first = lines.first()
    if (isRestockHeader(first)) {
        title = cleanRestockTitle(first)
        itemLines = lines.drop(1)
    }
    val items = itemLines.map { stripRestockPrefix(it) }.filter { it.isNotEmpty() }
    return ParsedRestock(title, items)
}

internal fun loadRestockLargeFont(context: Context): Boolean =
    context.applicationContext
        .getSharedPreferences(RESTOCK_PREFS, Context.MODE_PRIVATE)
        .getBoolean(RESTOCK_LARGE_FONT_KEY, false)

internal fun saveRestockLargeFont(context: Context, large: Boolean) {
    context.applicationContext
        .getSharedPreferences(RESTOCK_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(RESTOCK_LARGE_FONT_KEY, large)
        .apply()
}

internal fun loadRestockLists(context: Context): List<RestockList> {
    val raw = context.applicationContext
        .getSharedPreferences(RESTOCK_PREFS, Context.MODE_PRIVATE)
        .getString(RESTOCK_KEY, null) ?: return emptyList()
    return try {
        val array = JSONArray(raw)
        val result = mutableListOf<RestockList>()
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val itemsArray = o.optJSONArray("items")
            val items = mutableListOf<RestockItem>()
            if (itemsArray != null) {
                for (j in 0 until itemsArray.length()) {
                    val itemObj = itemsArray.optJSONObject(j) ?: continue
                    val itemId = itemObj.optLong("id", 0L).takeIf { it != 0L } ?: nextRestockId()
                    val status = itemObj.optInt("status", RESTOCK_PENDING)
                        .takeIf { it == RESTOCK_DONE || it == RESTOCK_CROSSED } ?: RESTOCK_PENDING
                    items.add(
                        RestockItem(
                            id = itemId,
                            name = itemObj.optString("name", ""),
                            status = status
                        )
                    )
                }
            }
            val listId = o.optLong("id", 0L).takeIf { it != 0L } ?: nextRestockId()
            result += RestockList(
                id = listId,
                title = o.optString("title", "补货清单"),
                createdAt = o.optLong("createdAt", 0L),
                items = items,
                columns = o.optInt("columns", 1).coerceIn(1, 2)
            )
        }
        result.sortedWith(
            compareByDescending<RestockList> { it.createdAt }.thenByDescending { it.id }
        )
    } catch (_: Exception) {
        emptyList()
    }
}

internal fun saveRestockLists(context: Context, lists: List<RestockList>) {
    val array = JSONArray()
    for (list in lists) {
        val o = JSONObject()
        o.put("id", list.id)
        o.put("title", list.title)
        o.put("createdAt", list.createdAt)
        o.put("columns", list.columns.coerceIn(1, 2))
        val itemsArray = JSONArray()
        for (item in list.items) {
            val itemObj = JSONObject()
            itemObj.put("id", item.id)
            itemObj.put("name", item.name)
            itemObj.put("status", item.status)
            itemsArray.put(itemObj)
        }
        o.put("items", itemsArray)
        array.put(o)
    }
    context.applicationContext
        .getSharedPreferences(RESTOCK_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(RESTOCK_KEY, array.toString())
        .apply()
}
