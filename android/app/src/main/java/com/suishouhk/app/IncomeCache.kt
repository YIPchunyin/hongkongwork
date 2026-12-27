package com.suishouhk.app

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * 收入本地缓存（SQLite）。
 * 收入页先读本地数据立即展示，再在后台同步服务器；断网时也能看历史数据。
 */
private const val DB_NAME = "income_local.db"
private const val DB_VERSION = 1
private val INCOME_COLUMNS = arrayOf(
    "id", "date", "amount", "note", "shift", "hours", "industry", "company"
)
private val syncMutex = Mutex()

private class IncomeDbHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE income_records (
                id TEXT PRIMARY KEY,
                date TEXT NOT NULL,
                amount REAL NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                shift TEXT NOT NULL DEFAULT '',
                hours REAL NOT NULL DEFAULT 0,
                industry TEXT NOT NULL DEFAULT '',
                company TEXT NOT NULL DEFAULT ''
            )"""
        )
        db.execSQL("CREATE INDEX idx_income_date ON income_records(date)")
        db.execSQL("CREATE TABLE income_sync (key TEXT PRIMARY KEY, synced_at INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE income_meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // 后续版本在此做迁移
    }
}

private object IncomeDb {
    @Volatile
    private var helper: IncomeDbHelper? = null

    fun open(context: Context): SQLiteDatabase {
        val h = helper ?: synchronized(this) {
            helper ?: IncomeDbHelper(context.applicationContext).also { helper = it }
        }
        val db = h.writableDatabase
        ensureOwner(db, context)
        return db
    }

    /**
     * 用稳定的用户 ID 判断本地缓存归属，换账号才清空。
     * 旧版本用用户名判断；改名后会把同一账号误判成新账号并清空缓存，这里同时迁移旧归属。
     * 退出登录后（没有 token）保持原样，避免重新登录前误删本地记录。
     */
    private fun ensureOwner(db: SQLiteDatabase, context: Context) {
        if (Api.token(context).isEmpty()) return

        val prefs = context.getSharedPreferences(Api.PREFS, Context.MODE_PRIVATE)
        val lastUsername = prefs.getString("last_username", "").orEmpty()
        val tokenUsername = AuthSession.username(context)
        val userId = AuthSession.userId(context)
        val desiredOwner = when {
            userId.isNotEmpty() -> "id:$userId"
            lastUsername.isNotEmpty() -> "user:$lastUsername"
            tokenUsername.isNotEmpty() -> "user:$tokenUsername"
            else -> return
        }
        val current = db.query(
            "income_meta", arrayOf("value"), "key = ?", arrayOf("owner"),
            null, null, null
        ).use { c -> if (c.moveToFirst()) c.getString(0) else null }

        if (current.isNullOrEmpty()) {
            setOwner(db, desiredOwner)
            return
        }
        if (current == desiredOwner) return

        val sameLegacyUser =
            current == lastUsername || current == tokenUsername ||
                current == "user:$lastUsername" || current == "user:$tokenUsername"
        if (!sameLegacyUser) {
            db.beginTransaction()
            try {
                db.delete("income_records", null, null)
                db.delete("income_sync", null, null)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
        setOwner(db, desiredOwner)
    }

    private fun setOwner(db: SQLiteDatabase, owner: String) {
        db.insertWithOnConflict(
            "income_meta", null,
            ContentValues().apply {
                put("key", "owner")
                put("value", owner)
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }
}

private fun cursorToItem(c: Cursor) = IncomeItem(
    id = c.getString(0),
    date = c.getString(1),
    amount = c.getDouble(2),
    note = c.getString(3),
    shift = c.getString(4),
    hours = c.getDouble(5),
    industry = c.getString(6),
    company = c.getString(7)
)

private fun itemValues(item: IncomeItem) = ContentValues().apply {
    put("id", item.id)
    put("date", item.date)
    put("amount", item.amount)
    put("note", item.note)
    put("shift", item.shift)
    put("hours", item.hours)
    put("industry", item.industry)
    put("company", item.company)
}

private fun yearStart(year: Int) = String.format(Locale.US, "%04d-", year)
private fun yearEnd(year: Int) = String.format(Locale.US, "%04d-", year + 1)

/** 本地是否已经同步过某一年（哪怕该年没有记录） */
fun isIncomeYearCached(context: Context, year: Int): Boolean {
    return try {
        val db = IncomeDb.open(context)
        db.query(
            "income_sync", arrayOf("key"), "key = ?", arrayOf("year-$year"),
            null, null, null
        ).use { it.moveToFirst() }
    } catch (_: Exception) {
        false
    }
}

/**
 * 读取本地缓存。该年还没同步过时返回 null，调用方应走首次加载流程。
 * 该年已同步但没有任何记录时，返回空列表的 IncomeResult。
 */
fun loadLocalIncome(context: Context, year: Int, month: Int?, industry: String?): IncomeResult? {
    return try {
        val db = IncomeDb.open(context)
        val cached = db.query(
            "income_sync", arrayOf("key"), "key = ?", arrayOf("year-$year"),
            null, null, null
        ).use { it.moveToFirst() }
        if (!cached) return null

        val where = StringBuilder("date >= ? AND date < ?")
        val args = mutableListOf(yearStart(year), yearEnd(year))
        if (month != null) {
            where.append(" AND date LIKE ?")
            args.add(String.format(Locale.US, "%04d-%02d%%", year, month))
        }
        if (industry != null) {
            where.append(" AND industry = ?")
            args.add(industry)
        }
        val items = mutableListOf<IncomeItem>()
        db.query(
            "income_records", INCOME_COLUMNS, where.toString(), args.toTypedArray(),
            null, null, "date DESC, id DESC"
        ).use { c ->
            while (c.moveToNext()) items.add(cursorToItem(c))
        }
        IncomeResult(items, incomeStatsFromItems(items))
    } catch (_: Exception) {
        null
    }
}

/** 首次打开或需要刷新时，把整年数据拉到本地。成功后本地立刻可用，月度/年度统计都在本地算。 */
suspend fun syncIncomeYear(context: Context, year: Int): Boolean = syncMutex.withLock {
    withContext(Dispatchers.IO) {
        val fetched = mutableListOf<IncomeItem>()
        try {
            var page = 1
            var totalPages = 1
            while (page <= totalPages && page <= 100) {
                val json = Api.request(
                    context, "GET",
                    "/api/income?year=$year&page=$page&limit=1000", null
                )
                if (!json.optBoolean("success")) return@withContext false
                val data = json.optJSONObject("data") ?: return@withContext false
                val arr = data.optJSONArray("items")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        fetched.add(IncomeItem.fromJson(o))
                    }
                }
                totalPages = data.optInt("totalPages", 1)
                page++
            }
        } catch (_: Exception) {
            return@withContext false
        }

        try {
            val db = IncomeDb.open(context)
            db.beginTransaction()
            try {
                db.delete(
                    "income_records", "date >= ? AND date < ?",
                    arrayOf(yearStart(year), yearEnd(year))
                )
                for (item in fetched) {
                    if (item.id.isEmpty()) continue
                    db.insertWithOnConflict(
                        "income_records", null, itemValues(item),
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                }
                db.insertWithOnConflict(
                    "income_sync", null,
                    ContentValues().apply {
                        put("key", "year-$year")
                        put("synced_at", System.currentTimeMillis())
                    },
                    SQLiteDatabase.CONFLICT_REPLACE
                )
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}

/** 新增/编辑成功后同步本地缓存 */
fun cacheIncomeItem(context: Context, item: IncomeItem) {
    if (item.id.isEmpty()) return
    try {
        IncomeDb.open(context).insertWithOnConflict(
            "income_records", null, itemValues(item),
            SQLiteDatabase.CONFLICT_REPLACE
        )
    } catch (_: Exception) {
        // 本地写入失败不影响服务器保存结果
    }
}

/** 删除成功后同步本地缓存 */
fun removeCachedIncome(context: Context, id: String) {
    if (id.isEmpty()) return
    try {
        IncomeDb.open(context).delete("income_records", "id = ?", arrayOf(id))
    } catch (_: Exception) {
        // 忽略
    }
}

/** 当前本地缓存里某年的记录数（账户中心统计用） */
fun countLocalIncome(context: Context, year: Int): Int {
    return try {
        val db = IncomeDb.open(context)
        db.rawQuery(
            "SELECT COUNT(*) FROM income_records WHERE date >= ? AND date < ?",
            arrayOf(yearStart(year), yearEnd(year))
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
    } catch (_: Exception) {
        0
    }
}
