// Lucian UX/UI Prompt #403 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#403
// Ported to Jetpack Compose for the SuishouHK login screen.

package com.suishouhk.app

import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private enum class SignInPhase { Idle, Busy, Success }

// --ux-* tokens ported from lucian-uxui tokens.css, colors mapped to this app's palette.
private val UxPage = Color(0xFFF4F2EE)
private val UxSurface = Color(0xFFFFFFFF)
private val UxInk = Color(0xFF16151B)
private val UxInk2 = Color(0xFF57535F)
private val UxInk3 = Color(0xFF8E8A97)
private val UxLine2 = Color(0x2B16151B)
private val UxAccent = BrandIndigo
private val UxDanger = Color(0xFFD93A55)
private val UxMint = Color(0xFF119C72)
private val UxSurface2 = Color(0xFFF5F3EF)

@Composable
internal fun LoginScreen(
    initialUsername: String,
    onGuest: () -> Unit,
    onRegister: () -> Unit
) {
    val activity = LocalContext.current as ComponentActivity
    val scope = rememberCoroutineScope()
    var username by rememberSaveable { mutableStateOf(initialUsername) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf(SignInPhase.Idle) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var usernameError by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf(false) }
    var usernameShake by remember { mutableIntStateOf(0) }
    var passwordShake by remember { mutableIntStateOf(0) }
    val usernameFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }

    fun submit() {
        if (phase != SignInPhase.Idle) return
        val u = username.trim()
        usernameError = false
        passwordError = false
        errorText = null
        phase = SignInPhase.Busy
        scope.launch {
            val started = System.currentTimeMillis()
            var message: String? = null
            var errorField = 0 // 1 用户名, 2 密码
            if (u.isEmpty() || password.isEmpty()) {
                if (u.isEmpty()) {
                    errorField = 1
                    message = "请填写用户名"
                } else {
                    errorField = 2
                    message = "请填写密码"
                }
            } else {
                message = withContext(Dispatchers.IO) {
                    attemptSignIn(activity, u, password)
                }
                if (message != null) {
                    errorField = when {
                        message.contains("用户名") && !message.contains("密码") -> 1
                        message.contains("密码") -> 2
                        else -> 0
                    }
                }
            }
            val elapsed = System.currentTimeMillis() - started
            // Element #403 waits 650 ms in its busy state before resolving.
            if (elapsed < 650) delay(650 - elapsed)
            if (message == null) {
                phase = SignInPhase.Success
                // Show the round check, then enter the app.
                delay(1400)
                if (!activity.isFinishing) {
                    activity.startActivity(Intent(activity, HomeActivity::class.java))
                    activity.finish()
                }
            } else {
                phase = SignInPhase.Idle
                errorText = message
                when (errorField) {
                    1 -> {
                        usernameError = true
                        usernameShake++
                        usernameFocus.requestFocus()
                    }
                    2 -> {
                        passwordError = true
                        passwordShake++
                        passwordFocus.requestFocus()
                    }
                }
            }
        }
    }

    val busy = phase == SignInPhase.Busy
    val success = phase == SignInPhase.Success

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(UxPage)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(UxAccent.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.98f, size.height * 0.02f),
                    radius = size.width * 0.95f
                ),
                radius = size.width * 0.95f,
                center = Offset(size.width * 0.98f, size.height * 0.02f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(UxMint.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(0f, size.height * 0.92f),
                    radius = size.width * 0.9f
                ),
                radius = size.width * 0.9f,
                center = Offset(0f, size.height * 0.92f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(46.dp))

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = UxSurface,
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
                color = UxInk,
                letterSpacing = 0.5.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "香港生活助手 · 天气 · 交通 · 汇率",
                fontSize = 13.sp,
                color = UxInk2
            )

            Spacer(Modifier.height(34.dp))
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 340.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = "欢迎回来",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = UxInk
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "登录你的账号，同步记事、账单和自选股",
                        fontSize = 13.sp,
                        color = UxInk2
                    )
                    Spacer(Modifier.height(22.dp))

                    FloatingField(
                        value = username,
                        onValueChange = {
                            username = it
                            if (usernameError || passwordError || errorText != null) {
                                usernameError = false
                                passwordError = false
                                errorText = null
                            }
                        },
                        label = "用户名",
                        error = usernameError,
                        shakeTrigger = usernameShake,
                        focusRequester = usernameFocus,
                        imeAction = ImeAction.Next,
                        keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() })
                    )

                    Spacer(Modifier.height(10.dp))

                    FloatingField(
                        value = password,
                        onValueChange = {
                            password = it
                            if (usernameError || passwordError || errorText != null) {
                                usernameError = false
                                passwordError = false
                                errorText = null
                            }
                        },
                        label = "密码",
                        isPassword = true,
                        passwordVisible = passwordVisible,
                        onTogglePassword = { passwordVisible = !passwordVisible },
                        error = passwordError,
                        shakeTrigger = passwordShake,
                        focusRequester = passwordFocus,
                        imeAction = ImeAction.Done,
                        keyboardActions = KeyboardActions(onDone = { submit() })
                    )

                    LoginErrorText(errorText)

                    Spacer(Modifier.height(6.dp))
                    SignInButton(
                        phase = phase,
                        onClick = { submit() }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("还没有账号？", fontSize = 12.sp, color = UxInk3)
                        TextButton(
                            onClick = onRegister,
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Text(
                                text = "立即注册",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = UxAccent
                            )
                        }
                    }

                    TextButton(
                        onClick = onGuest,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("先逛逛，不登录", fontSize = 13.sp, color = UxInk3)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "v${UpdateChecker.versionName(activity)} · 数据来自香港天文台 / 港铁 / 九巴",
                fontSize = 10.sp,
                color = UxInk3
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

private suspend fun attemptSignIn(activity: ComponentActivity, username: String, password: String): String? {
    return withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("username", username).put("password", password)
            val json = Api.request(activity.applicationContext, "POST", "/api/auth/login", body)
            if (json.optBoolean("success")) {
                val token = json.optJSONObject("data")?.optString("token", "") ?: ""
                if (token.isEmpty()) {
                    "登录失败"
                } else {
                    activity.getSharedPreferences(Api.PREFS, Context.MODE_PRIVATE).edit()
                        .putString("last_username", username)
                        .putString("token", token)
                        .apply()
                    AuthSession.reset()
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
}

@Composable
private fun FloatingField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: Boolean,
    shakeTrigger: Int,
    focusRequester: FocusRequester,
    imeAction: ImeAction,
    keyboardActions: KeyboardActions,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePassword: () -> Unit = {}
) {
    var focused by remember { mutableStateOf(false) }
    val floating = focused || value.isNotEmpty()
    val labelFloat by animateFloatAsState(
        targetValue = if (floating) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "labelFloat"
    )
    val ringProgress by animateFloatAsState(
        targetValue = if (focused && !error) 1f else 0f,
        animationSpec = tween(200),
        label = "ring"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            error -> UxDanger.copy(alpha = 0.55f)
            focused -> UxAccent
            else -> UxLine2
        },
        animationSpec = tween(200),
        label = "borderColor"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (focused && !error) 1.5.dp else 1.dp,
        animationSpec = tween(200),
        label = "borderWidth"
    )
    val labelColor by animateColorAsState(
        targetValue = when {
            error -> UxDanger
            focused -> UxAccent
            floating -> UxInk2
            else -> UxInk3
        },
        animationSpec = tween(200),
        label = "labelColor"
    )
    val underlineProgress by animateFloatAsState(
        targetValue = if (error) 1f else 0f,
        animationSpec = tween(500, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)),
        label = "underline"
    )
    val shake = remember { Animatable(0f) }
    val density = LocalDensity.current
    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0) {
            val amp = with(density) { 7.dp.toPx() }
            shake.snapTo(0f)
            shake.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 450
                    (-amp) at 67
                    (amp * 6f / 7f) at 157
                    (-amp * 4f / 7f) at 247
                    (amp * 2f / 7f) at 337
                    0f at 450
                }
            )
        }
    }

    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .graphicsLayer { translationX = shake.value }
            .drawBehind {
                if (ringProgress > 0f) {
                    val extra = 4.dp.toPx()
                    drawRoundRect(
                        color = UxAccent.copy(alpha = 0.12f * ringProgress),
                        topLeft = Offset(-extra, -extra),
                        size = Size(size.width + extra * 2f, size.height + extra * 2f),
                        cornerRadius = CornerRadius(16.dp.toPx())
                    )
                }
            }
            .drawWithContent {
                drawContent()
                if (underlineProgress > 0f) {
                    val inset = 12.dp.toPx()
                    val lineHeight = 2.dp.toPx()
                    val full = size.width - inset * 2f
                    drawRoundRect(
                        color = UxDanger,
                        topLeft = Offset(inset, size.height - 1.dp.toPx()),
                        size = Size(full * underlineProgress, lineHeight),
                        cornerRadius = CornerRadius(lineHeight / 2f)
                    )
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(UxSurface)
                .border(borderWidth, borderColor, shape)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 14.sp,
                    color = UxInk,
                    letterSpacing = if (isPassword && !passwordVisible) 0.14.em else 0.sp
                ),
                visualTransformation = if (isPassword && !passwordVisible)
                    PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (isPassword && !passwordVisible) KeyboardType.Password else KeyboardType.Text,
                    imeAction = imeAction
                ),
                keyboardActions = keyboardActions,
                cursorBrush = SolidColor(UxAccent),
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(focusRequester)
                    .onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = label },
                decorationBox = { innerTextField ->
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(
                                start = 15.dp,
                                top = 21.dp,
                                end = if (isPassword) 48.dp else 15.dp,
                                bottom = 6.dp
                            )
                    ) {
                        innerTextField()
                    }
                }
            )
            Text(
                text = label,
                fontSize = 14.sp,
                color = labelColor,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 15.dp, top = 17.dp)
                    .graphicsLayer {
                        translationY = with(density) { (-10).dp.toPx() } * labelFloat
                        val s = 1f - 0.24f * labelFloat
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
            )
            if (isPassword) {
                EyeButton(
                    visible = passwordVisible,
                    onToggle = onTogglePassword,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 9.dp, end = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun EyeButton(visible: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val lid by animateFloatAsState(
        targetValue = if (visible) 1f else 0.1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "lid"
    )
    val lashAlpha by animateFloatAsState(
        targetValue = if (visible) 0f else 1f,
        animationSpec = tween(200),
        label = "lashAlpha"
    )
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onToggle)
            .semantics {
                contentDescription = if (visible) "隐藏密码" else "显示密码"
                role = Role.Button
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(20.dp)) {
            val s = size.width / 20f
            val eye = Path().apply {
                moveTo(2f * s, 10f * s)
                cubicTo(5f * s, 4.8f * s, 15f * s, 4.8f * s, 18f * s, 10f * s)
                cubicTo(15f * s, 15.2f * s, 5f * s, 15.2f * s, 2f * s, 10f * s)
                close()
            }
            scale(scaleX = 1f, scaleY = lid, pivot = Offset(10f * s, 10f * s)) {
                drawPath(
                    eye,
                    color = UxInk3,
                    style = Stroke(width = 1.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawCircle(
                    color = UxInk3,
                    radius = 2.4f * s,
                    center = Offset(10f * s, 10f * s),
                    style = Stroke(width = 1.6f * s)
                )
            }
            if (lashAlpha > 0f) {
                val lash = Path().apply {
                    moveTo(3f * s, 10.4f * s)
                    cubicTo(5f * s, 12.8f * s, 7.4f * s, 13.8f * s, 10f * s, 13.8f * s)
                    cubicTo(12.6f * s, 13.8f * s, 15f * s, 12.8f * s, 17f * s, 10.4f * s)
                    moveTo(6f * s, 13f * s)
                    lineTo(5f * s, 14.6f * s)
                    moveTo(10f * s, 14f * s)
                    lineTo(10f * s, 15.8f * s)
                    moveTo(14f * s, 13f * s)
                    lineTo(15f * s, 14.6f * s)
                }
                drawPath(
                    lash,
                    color = UxInk3.copy(alpha = lashAlpha),
                    style = Stroke(width = 1.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

@Composable
private fun LoginErrorText(message: String?) {
    val alpha by animateFloatAsState(
        targetValue = if (message != null) 1f else 0f,
        animationSpec = tween(200),
        label = "errorAlpha"
    )
    val offset by animateDpAsState(
        targetValue = if (message != null) 0.dp else (-4).dp,
        animationSpec = tween(350, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)),
        label = "errorOffset"
    )
    Box(Modifier.fillMaxWidth().heightIn(min = 24.dp)) {
        Text(
            text = message ?: "",
            color = UxDanger,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(start = 4.dp, top = 6.dp, end = 4.dp)
                .graphicsLayer {
                    this.alpha = alpha
                    translationY = offset.toPx()
                }
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
    }
}

@Composable
private fun SignInButton(phase: SignInPhase, onClick: () -> Unit) {
    val busy = phase == SignInPhase.Busy
    val success = phase == SignInPhase.Success
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val fullWidth = maxWidth
        val width by animateDpAsState(
            targetValue = if (busy || success) 48.dp else fullWidth,
            animationSpec = tween(550, easing = CubicBezierEasing(0.34f, 1.45f, 0.64f, 1f)),
            label = "buttonWidth"
        )
        val radius by animateDpAsState(
            targetValue = if (busy || success) 24.dp else 14.dp,
            animationSpec = tween(450, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)),
            label = "buttonRadius"
        )
        val background by animateColorAsState(
            targetValue = if (success) UxMint else UxInk,
            animationSpec = tween(350),
            label = "buttonBackground"
        )
        val labelAlpha by animateFloatAsState(
            targetValue = if (busy || success) 0f else 1f,
            animationSpec = tween(200),
            label = "buttonLabelAlpha"
        )
        val labelScale by animateFloatAsState(
            targetValue = if (busy || success) 0.8f else 1f,
            animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
            label = "buttonLabelScale"
        )
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .height(48.dp)
                .width(width)
                .clip(RoundedCornerShape(radius))
                .background(background)
                .clickable(enabled = phase == SignInPhase.Idle, onClick = onClick)
                .semantics {
                    contentDescription = when (phase) {
                        SignInPhase.Idle -> "登录"
                        SignInPhase.Busy -> "正在登录"
                        SignInPhase.Success -> "登录成功"
                    }
                    role = Role.Button
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "登录",
                color = Color.White,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.graphicsLayer {
                    alpha = labelAlpha
                    scaleX = labelScale
                    scaleY = labelScale
                }
            )
            if (busy) {
                SignInSpinner()
            }
            AnimatedCheckMark(
                visible = success,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun SignInSpinner() {
    val transition = rememberInfiniteTransition(label = "spinner")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing)),
        label = "spinnerAngle"
    )
    Canvas(Modifier.size(18.dp).graphicsLayer { rotationZ = angle }) {
        drawArc(
            color = Color.White,
            startAngle = -90f,
            sweepAngle = 290f,
            useCenter = false,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun AnimatedCheckMark(visible: Boolean, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(200),
        label = "checkAlpha"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.5f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "checkScale"
    )
    LaunchedEffect(visible) {
        if (visible) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 400,
                    delayMillis = 100,
                    easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
                )
            )
        } else {
            progress.snapTo(0f)
        }
    }
    Canvas(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            scaleX = checkScale
            scaleY = checkScale
        }
    ) {
        val s = size.width / 22f
        val path = Path().apply {
            moveTo(5.5f * s, 11.5f * s)
            lineTo(9.5f * s, 15.5f * s)
            lineTo(17f * s, 7.5f * s)
        }
        val measure = PathMeasure()
        measure.setPath(path, false)
        val partial = Path()
        measure.getSegment(0f, measure.length * progress.value, partial, true)
        drawPath(
            partial,
            color = Color.White,
            style = Stroke(width = 2.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
