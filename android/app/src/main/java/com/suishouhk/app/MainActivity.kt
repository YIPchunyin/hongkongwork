package com.suishouhk.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (maybeSkipLogin()) return

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }

        val prefs = getSharedPreferences(Api.PREFS, MODE_PRIVATE)
        val lastUsername = prefs.getString("last_username", "") ?: ""

        setContent {
            SuishouHKTheme {
                LoginScreen(
                    initialUsername = lastUsername,
                    onGuest = ::goHome,
                    onRegister = { openUrl(Api.BASE + "/register") }
                )
            }
        }
    }

    private fun maybeSkipLogin(): Boolean {
        val token = getSharedPreferences(Api.PREFS, MODE_PRIVATE).getString("token", "")
        if (!token.isNullOrEmpty()) {
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
            return true
        }
        return false
    }

    private fun goHome() {
        startActivity(Intent(this, HomeActivity::class.java))
        finish()
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
        }
    }
}

@Composable
private fun LoginScreen(
    initialUsername: String,
    onGuest: () -> Unit,
    onRegister: () -> Unit
) {
    val activity = LocalContext.current as ComponentActivity
    val scope = rememberCoroutineScope()
    var username by rememberSaveable { mutableStateOf(initialUsername) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (loading) return
        val u = username.trim()
        if (u.isEmpty() || password.isEmpty()) {
            error = "请填写用户名和密码"
            return
        }
        loading = true
        error = null
        scope.launch {
            val message: String? = withContext(Dispatchers.IO) {
                try {
                    val body = JSONObject().put("username", u).put("password", password)
                    val json = Api.request(activity.applicationContext, "POST", "/api/auth/login", body)
                    if (json.optBoolean("success")) {
                        val token = json.optJSONObject("data")?.optString("token", "") ?: ""
                        if (token.isEmpty()) {
                            "登录失败"
                        } else {
                            activity.getSharedPreferences(Api.PREFS, Context.MODE_PRIVATE).edit()
                                .putString("last_username", u)
                                .putString("token", token)
                                .apply()
                            null
                        }
                    } else {
                        json.optString("error", "登录失败")
                    }
                } catch (e: Api.AuthException) {
                    e.message ?: "登录失败"
                } catch (e: Exception) {
                    "网络错误，请稍后重试"
                }
            }
            loading = false
            if (message == null) {
                activity.startActivity(Intent(activity, HomeActivity::class.java))
                activity.finish()
            } else {
                error = message
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFF8FAFC), Color(0xFFECFDF5))))
    ) {
        // 柔和的背景光晕
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x336366F1), Color.Transparent),
                    center = Offset(size.width * 0.02f, size.height * 0.02f),
                    radius = size.width * 0.95f
                ),
                radius = size.width * 0.95f,
                center = Offset(size.width, 0f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x3310B981), Color.Transparent),
                    center = Offset(size.width * 0.05f, size.height * 0.95f),
                    radius = size.width * 0.85f
                ),
                radius = size.width * 0.85f,
                center = Offset(0f, size.height)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .systemBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(44.dp))

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                shadowElevation = 10.dp,
                modifier = Modifier.size(84.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_logo),
                    contentDescription = "随手HK",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(24.dp))
                )
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "随手HK",
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                color = Ink,
                letterSpacing = 0.5.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "香港生活助手 · 天气 · 交通 · 汇率",
                fontSize = 13.sp,
                color = Muted
            )

            Spacer(Modifier.height(28.dp))
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                shadowElevation = 3.dp,
                border = BorderStroke(1.dp, Color(0xFFE7ECF3)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 22.dp)) {
                    Text(
                        text = "欢迎回来",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "登录你的账号，同步记事、账单和自选股",
                        fontSize = 12.sp,
                        color = Muted
                    )
                    Spacer(Modifier.height(18.dp))

                    OutlinedTextField(
                        value = username,
                        onValueChange = {
                            username = it
                            error = null
                        },
                        label = { Text("用户名") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BrandEmerald,
                            unfocusedBorderColor = LineColor,
                            focusedLabelColor = BrandEmerald,
                            cursorColor = BrandEmerald
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            error = null
                        },
                        label = { Text("密码") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        visualTransformation = if (passwordVisible) VisualTransformation.None
                        else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Filled.VisibilityOff
                                    else Icons.Filled.Visibility,
                                    contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                                    tint = Color(0xFF94A3B8)
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BrandEmerald,
                            unfocusedBorderColor = LineColor,
                            focusedLabelColor = BrandEmerald,
                            cursorColor = BrandEmerald
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (error != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = error ?: "",
                            color = Color(0xFFEF4444),
                            fontSize = 12.sp
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = { submit() },
                        enabled = !loading,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandEmerald,
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFFB7C2D0),
                            disabledContentColor = Color.White
                        ),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        if (loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("登录中…", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Text("登录", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text("还没有账号？", fontSize = 12.sp, color = Muted)
                        TextButton(
                            onClick = onRegister,
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Text(
                                text = "立即注册",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandEmerald
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onGuest) {
                Text("先逛逛，不登录", fontSize = 13.sp, color = Muted)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "v${UpdateChecker.versionName(activity)} · 数据来自香港天文台 / 港铁 / 九巴",
                fontSize = 10.sp,
                color = Color(0xFF94A3B8)
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
