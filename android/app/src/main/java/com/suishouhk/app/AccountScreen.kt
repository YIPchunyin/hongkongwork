// Lucian UX/UI Prompt #054 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#054
// Profile card / cover / avatar treatment adapted for the account center.

package com.suishouhk.app

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate

private data class AccountProfile(
    val id: String,
    val username: String,
    val name: String,
    val email: String,
    val avatar: String
)

private suspend fun fetchIncomeRecordCount(context: android.content.Context, year: Int): Int? =
    withContext(Dispatchers.IO) {
        try {
            val json = Api.request(context, "GET", "/api/income?year=$year&page=1&limit=1", null)
            if (!json.optBoolean("success")) return@withContext null
            json.optJSONObject("data")?.optInt("total", -1)?.takeIf { it >= 0 }
        } catch (_: Exception) {
            null
        }
    }

private suspend fun fetchAccountProfile(context: android.content.Context): AccountProfile? =
    withContext(Dispatchers.IO) {
        try {
            val json = Api.request(context, "GET", "/api/auth/me", null)
            if (!json.optBoolean("success")) return@withContext null
            val d = json.optJSONObject("data") ?: return@withContext null
            AccountProfile(
                id = d.optString("id", ""),
                username = d.optString("username", ""),
                name = d.optString("name", d.optString("username", "")),
                email = d.optString("email", ""),
                avatar = d.optString("avatar", "")
            )
        } catch (_: Exception) {
            null
        }
    }

private suspend fun updateAccountProfile(
    context: android.content.Context,
    username: String,
    name: String
): Pair<AccountProfile?, String?> = withContext(Dispatchers.IO) {
    try {
        val body = JSONObject().put("username", username).put("name", name)
        val json = Api.request(context, "PUT", "/api/auth/profile", body)
        if (json.optBoolean("success")) {
            val d = json.optJSONObject("data")
            val profile = d?.let {
                AccountProfile(
                    id = it.optString("id", ""),
                    username = it.optString("username", username),
                    name = it.optString("name", name),
                    email = it.optString("email", ""),
                    avatar = it.optString("avatar", "")
                )
            }
            context.getSharedPreferences(Api.PREFS, android.content.Context.MODE_PRIVATE)
                .edit().putString("last_username", username).apply()
            Pair(profile, null)
        } else {
            Pair(null, json.optString("error", "保存失败"))
        }
    } catch (e: Api.AuthException) {
        Pair(null, e.message ?: "登录已过期")
    } catch (_: Exception) {
        Pair(null, "网络错误，请稍后重试")
    }
}

private suspend fun changeAccountPassword(
    context: android.content.Context,
    currentPassword: String,
    newPassword: String
): String? = withContext(Dispatchers.IO) {
    try {
        val body = JSONObject()
            .put("currentPassword", currentPassword)
            .put("newPassword", newPassword)
        val json = Api.request(context, "POST", "/api/auth/change-password", body)
        if (json.optBoolean("success")) null else json.optString("error", "修改失败")
    } catch (e: Api.AuthException) {
        e.message ?: "登录已过期"
    } catch (_: Exception) {
        "网络错误，请稍后重试"
    }
}

@Composable
internal fun AccountScreen(activity: ComponentActivity) {
    val context = LocalContext.current as ComponentActivity
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences(Api.PREFS, android.content.Context.MODE_PRIVATE) }
    var token by remember { mutableStateOf(Api.token(context)) }
    var profile by remember { mutableStateOf<AccountProfile?>(null) }
    var loading by remember { mutableStateOf(token.isNotEmpty()) }
    var failed by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var notesCount by remember { mutableStateOf<Int?>(null) }
    var incomeCount by remember { mutableStateOf<Int?>(null) }
    var showEditProfile by remember { mutableStateOf(false) }
    var showChangePassword by remember { mutableStateOf(false) }
    var showLogout by remember { mutableStateOf(false) }

    LaunchedEffect(token, refreshKey) {
        if (token.isEmpty()) {
            profile = null
            loading = false
            failed = false
            notesCount = null
            incomeCount = null
            return@LaunchedEffect
        }
        loading = true
        failed = false
        val p = fetchAccountProfile(context)
        if (p != null) profile = p else failed = true
        loading = false
        notesCount = fetchNotesCount(context)
        incomeCount = fetchIncomeRecordCount(context, LocalDate.now().year)
    }

    fun loginAgain() {
        context.startActivity(Intent(context, MainActivity::class.java))
        activity.finish()
    }

    fun logout() {
        showLogout = false
        prefs.edit().remove("token").apply()
        clearLocalIncome(context)
        token = ""
        val intent = Intent(context, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        activity.finish()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmPage)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = BrandIndigo.copy(alpha = 0.07f),
                radius = size.width * 0.7f,
                center = Offset(size.width * 1.0f, 0f)
            )
            drawCircle(
                color = BrandEmerald.copy(alpha = 0.07f),
                radius = size.width * 0.65f,
                center = Offset(0f, size.height * 0.9f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp, bottom = 118.dp)
        ) {
            RevealOnEnter(index = 0, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text(
                        "账户中心",
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Black,
                        color = WarmInk
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("管理你的账号与偏好", fontSize = 12.sp, color = WarmInk3)
                    Spacer(Modifier.height(16.dp))
                }
            }

            RevealOnEnter(index = 1, modifier = Modifier.fillMaxWidth()) {
                when {
                    token.isEmpty() -> GuestAccountCard(onLogin = { loginAgain() })
                    loading && profile == null -> AccountLoadingCard()
                    failed && profile == null -> AccountErrorCard(onRetry = { refreshKey++ })
                    profile != null -> ProfileCard(
                        profile = profile!!,
                        notesCount = notesCount,
                        incomeCount = incomeCount,
                        version = UpdateChecker.versionName(activity)
                    )
                    else -> AccountLoadingCard()
                }
            }

            Spacer(Modifier.height(14.dp))
            RevealOnEnter(index = 2, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(WarmSurface)
                        .border(1.dp, WarmLine, RoundedCornerShape(24.dp))
                ) {
                    if (token.isNotEmpty() && profile != null) {
                        AccountMenuRow(
                            icon = { Icon(Icons.Filled.Person, null, tint = BrandIndigo) },
                            title = "修改资料",
                            subtitle = "${profile!!.name.ifBlank { profile!!.username }} · @${profile!!.username}",
                            onClick = { showEditProfile = true }
                        )
                        AccountDivider()
                        AccountMenuRow(
                            icon = { Icon(Icons.Filled.Lock, null, tint = Color(0xFFD6731E)) },
                            title = "修改密码",
                            subtitle = "更新你的登录密码",
                            onClick = { showChangePassword = true }
                        )
                        AccountDivider()
                    }
                    AccountMenuRow(
                        icon = { Icon(Icons.Filled.Refresh, null, tint = Color(0xFF2F7FD8)) },
                        title = "检查更新",
                        subtitle = "当前版本 v${UpdateChecker.versionName(activity)}",
                        onClick = { UpdateChecker.check(activity, true) }
                    )
                    AccountDivider()
                    AccountMenuRow(
                        icon = { Icon(Icons.Filled.OpenInNew, null, tint = Color(0xFF2F8F86)) },
                        title = "打开随手HK 网站",
                        subtitle = Api.BASE.replace("https://", ""),
                        onClick = {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Api.BASE)))
                            } catch (_: Exception) {
                                Toast.makeText(context, "没有可用的浏览器", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    if (token.isNotEmpty()) {
                        AccountDivider()
                        AccountMenuRow(
                            icon = { Icon(Icons.Filled.Logout, null, tint = Color(0xFFD64545)) },
                            title = "退出登录",
                            subtitle = "退出后本地收入缓存会被清空",
                            tint = Color(0xFFD64545),
                            onClick = { showLogout = true }
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                "随手HK · 香港生活助手",
                fontSize = 10.sp,
                color = WarmInk3,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showEditProfile && profile != null) {
        EditProfileDialog(
            profile = profile!!,
            onDismiss = { showEditProfile = false },
            onSaved = {
                profile = it
                showEditProfile = false
                refreshKey++
                Toast.makeText(context, "资料已保存", Toast.LENGTH_SHORT).show()
            }
        )
    }
    if (showChangePassword) {
        ChangePasswordDialog(
            onDismiss = { showChangePassword = false },
            onSuccess = {
                showChangePassword = false
                Toast.makeText(context, "密码已修改", Toast.LENGTH_SHORT).show()
            }
        )
    }
    if (showLogout) {
        AlertDialog(
            onDismissRequest = { showLogout = false },
            title = { Text("退出登录") },
            text = { Text("确定要退出当前账号吗？本地收入缓存也会被清空。") },
            confirmButton = {
                TextButton(onClick = { logout() }) {
                    Text("退出", color = Color(0xFFD64545))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogout = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun GuestAccountCard(onLogin: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF7B61FF), Color(0xFF3D8BFF), Color(0xFF1FB89A))
                )
            )
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(66.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Person,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Text("还没有登录", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(3.dp))
        Text("登录后同步记事、收入和汇率", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White)
                .pressClickable(onClick = onLogin)
                .padding(horizontal = 22.dp, vertical = 10.dp)
        ) {
            Text("去登录", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BrandIndigo)
        }
    }
}

@Composable
private fun AccountLoadingCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(WarmSurface)
            .border(1.dp, WarmLine, RoundedCornerShape(26.dp))
            .padding(18.dp)
    ) {
        ShimmerBox(Modifier.fillMaxWidth().height(96.dp), RoundedCornerShape(18.dp))
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShimmerBox(Modifier.size(64.dp), CircleShape)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                ShimmerBox(Modifier.width(130.dp).height(16.dp))
                Spacer(Modifier.height(8.dp))
                ShimmerBox(Modifier.width(90.dp).height(12.dp))
            }
        }
    }
}

@Composable
private fun AccountErrorCard(onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(WarmSurface)
            .border(1.dp, WarmLine, RoundedCornerShape(24.dp))
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("账户信息加载失败", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = WarmInk)
        Spacer(Modifier.height(4.dp))
        Text("检查网络后再试一次", fontSize = 12.sp, color = WarmInk3)
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(BrandEmerald)
                .pressClickable(onClick = onRetry)
                .padding(horizontal = 18.dp, vertical = 9.dp)
        ) {
            Text("重试", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@Composable
private fun ProfileCard(
    profile: AccountProfile,
    notesCount: Int?,
    incomeCount: Int?,
    version: String
) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WarmSurface)
            .border(1.dp, WarmLine, shape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(98.dp)
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFFFFB547), Color(0xFFFF6B8B), Color(0xFF7B61FF))
                    )
                )
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.22f),
                    radius = size.width * 0.28f,
                    center = Offset(size.width * 0.95f, -size.height * 0.2f)
                )
                drawCircle(
                    color = Color(0xFF28145A).copy(alpha = 0.20f),
                    radius = size.width * 0.32f,
                    center = Offset(-size.width * 0.06f, size.height * 1.1f)
                )
            }
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFFFB547), Color(0xFFFF6B8B), Color(0xFF7B61FF))
                            )
                        )
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(WarmSurface),
                    contentAlignment = Alignment.Center
                ) {
                    if (profile.avatar.startsWith("http")) {
                        AsyncImage(
                            model = profile.avatar,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        val initial = (profile.name.ifBlank { profile.username })
                            .trim()
                            .take(1)
                            .uppercase()
                        Text(
                            if (initial.isEmpty()) "?" else initial,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                            color = WarmInk
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        profile.name.ifBlank { profile.username },
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = WarmInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text("@${profile.username}", fontSize = 12.sp, color = WarmInk3)
                    if (profile.email.isNotEmpty()) {
                        Text(
                            profile.email,
                            fontSize = 11.sp,
                            color = WarmInk3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountStat(notesCount?.toString() ?: "—", "记事", Modifier.weight(1f))
                AccountStat(incomeCount?.toString() ?: "—", "今年收入记录", Modifier.weight(1f))
                AccountStat(version.ifEmpty { "—" }, "版本", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AccountStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFF8F4EF))
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            value,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = WarmInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            fontSize = 9.sp,
            color = WarmInk3,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AccountMenuRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tint: Color = WarmInk
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFF8F4EF)),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = tint)
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                fontSize = 10.sp,
                color = WarmInk3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = Color(0xFFC4BDB4),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun AccountDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(1.dp)
            .background(WarmDivider)
    )
}

@Composable
private fun EditProfileDialog(
    profile: AccountProfile,
    onDismiss: () -> Unit,
    onSaved: (AccountProfile) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var username by remember(profile) { mutableStateOf(profile.username) }
    var name by remember(profile) { mutableStateOf(profile.name) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun save() {
        if (saving) return
        val u = username.trim()
        val n = name.trim()
        if (u.length !in 2..20) {
            error = "用户名长度需为 2-20 个字符"
            return
        }
        if (n.isEmpty()) {
            error = "姓名不能为空"
            return
        }
        if (n.length > 30) {
            error = "姓名最多 30 个字符"
            return
        }
        saving = true
        error = null
        scope.launch {
            val (updated, err) = updateAccountProfile(context, u, n)
            saving = false
            if (err == null && updated != null) {
                onSaved(updated.copy(email = updated.email.ifEmpty { profile.email }, avatar = updated.avatar.ifEmpty { profile.avatar }))
            } else {
                error = err ?: "保存失败"
            }
        }
    }

    Dialog(onDismissRequest = { if (!saving) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = WarmSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "修改资料",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = WarmInk,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { if (!saving) onDismiss() }) {
                        Icon(Icons.Filled.Close, contentDescription = "关闭", tint = WarmInk3)
                    }
                }
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it; error = null },
                    label = { Text("用户名") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = accountFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("姓名") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = accountFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error ?: "", fontSize = 12.sp, color = Color(0xFFD64545))
                }
                Spacer(Modifier.height(14.dp))
                AccountPrimaryButton(
                    text = if (saving) "保存中…" else "保存",
                    busy = saving,
                    onClick = { save() }
                )
            }
        }
    }
}

@Composable
private fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun save() {
        if (saving) return
        if (currentPassword.isEmpty() || newPassword.isEmpty()) {
            error = "请填写当前密码和新密码"
            return
        }
        if (newPassword.length < 6) {
            error = "新密码至少 6 个字符"
            return
        }
        if (newPassword != confirmPassword) {
            error = "两次输入的新密码不一致"
            return
        }
        saving = true
        error = null
        scope.launch {
            val err = changeAccountPassword(context, currentPassword, newPassword)
            saving = false
            if (err == null) {
                onSuccess()
            } else {
                error = err
            }
        }
    }

    Dialog(onDismissRequest = { if (!saving) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = WarmSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "修改密码",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = WarmInk,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { if (!saving) onDismiss() }) {
                        Icon(Icons.Filled.Close, contentDescription = "关闭", tint = WarmInk3)
                    }
                }
                OutlinedTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it; error = null },
                    label = { Text("当前密码") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = accountFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it; error = null },
                    label = { Text("新密码") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = accountFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; error = null },
                    label = { Text("确认新密码") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = accountFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (visible) "隐藏密码" else "显示密码",
                    fontSize = 11.sp,
                    color = BrandIndigo,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { visible = !visible }
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                )
                if (error != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(error ?: "", fontSize = 12.sp, color = Color(0xFFD64545))
                }
                Spacer(Modifier.height(12.dp))
                AccountPrimaryButton(
                    text = if (saving) "保存中…" else "确认修改",
                    busy = saving,
                    onClick = { save() }
                )
            }
        }
    }
}

@Composable
private fun AccountPrimaryButton(text: String, busy: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(BrandIndigo)
            .pressClickable(enabled = !busy, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (busy) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = Color.White
                )
                Spacer(Modifier.width(8.dp))
                Text(text, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        } else {
            Text(text, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@Composable
private fun accountFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = BrandIndigo,
    unfocusedBorderColor = WarmLine,
    focusedLabelColor = BrandIndigo,
    cursorColor = BrandIndigo
)
