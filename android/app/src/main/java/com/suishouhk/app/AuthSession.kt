package com.suishouhk.app

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * 全局登录态事件。
 * 服务端返回 401 或本地 JWT 已过期时通知界面自动回到登录页。
 */
object AuthSession {
    private val _expired = MutableStateFlow(false)
    val expired: StateFlow<Boolean> = _expired.asStateFlow()

    fun expire(context: Context) {
        expire(context, Api.token(context))
    }

    /**
     * 只让「当初发出这次失败请求的那枚 token」负责退出。
     * 避免旧请求稍后才返回 401，把用户刚重新登录得到的新 token 清掉。
     */
    fun expire(context: Context, expectedToken: String?) {
        if (expectedToken.isNullOrEmpty()) return
        val prefs = context.applicationContext
            .getSharedPreferences(Api.PREFS, Context.MODE_PRIVATE)
        if (prefs.getString("token", "").orEmpty() != expectedToken) return
        prefs.edit().remove("token").apply()
        _expired.value = true
    }

    fun clearToken(context: Context) {
        context.applicationContext
            .getSharedPreferences(Api.PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove("token")
            .apply()
        _expired.value = false
    }

    fun reset() {
        _expired.value = false
    }

    fun isTokenExpired(context: Context): Boolean {
        val payload = tokenPayload(context) ?: return false
        val exp = payload.optLong("exp", 0L)
        return exp > 0L && exp * 1000L <= System.currentTimeMillis()
    }

    fun userId(context: Context): String =
        tokenPayload(context)?.optString("userId", "").orEmpty()

    fun username(context: Context): String =
        tokenPayload(context)?.optString("username", "").orEmpty()

    private fun tokenPayload(context: Context): JSONObject? {
        val token = Api.token(context)
        if (token.isEmpty()) return null
        val parts = token.split('.')
        if (parts.size < 2) return null
        return try {
            val bytes = Base64.decode(
                parts[1],
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            JSONObject(String(bytes, Charsets.UTF_8))
        } catch (_: Exception) {
            null
        }
    }
}
