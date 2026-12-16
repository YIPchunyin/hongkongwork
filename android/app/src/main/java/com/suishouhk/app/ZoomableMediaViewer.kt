package com.suishouhk.app

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState

/**
 * 全屏图片浏览：Telephoto 提供双指缩放、上下左右拖动、双击放大和超大图降采样。
 * models 可以是字符串 URL、Uri 或其他 Coil 3 支持的模型。
 */
@Composable
internal fun ZoomableMediaViewer(
    models: List<Any>,
    initialIndex: Int = 0,
    title: String? = null,
    onDismiss: () -> Unit
) {
    if (models.isEmpty()) return
    var index by remember { mutableIntStateOf(initialIndex.coerceIn(0, models.lastIndex)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black
        ) {
            ImmersiveSystemBars()
            Box(Modifier.fillMaxSize()) {
                key(models[index]) {
                    ZoomableMediaPage(
                        model = models[index],
                        contentDescription = title ?: "图片 ${index + 1}"
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "关闭",
                                tint = Color.White
                            )
                        }
                        Text(
                            text = title ?: "图片预览",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (models.size > 1) {
                            IconButton(
                                onClick = { if (index > 0) index-- },
                                enabled = index > 0
                            ) {
                                Icon(
                                    Icons.Filled.ChevronLeft,
                                    contentDescription = "上一张",
                                    tint = Color.White.copy(alpha = if (index > 0) 1f else 0.3f)
                                )
                            }
                            Text(
                                "${index + 1}/${models.size}",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 12.sp
                            )
                            IconButton(
                                onClick = { if (index < models.lastIndex) index++ },
                                enabled = index < models.lastIndex
                            ) {
                                Icon(
                                    Icons.Filled.ChevronRight,
                                    contentDescription = "下一张",
                                    tint = Color.White.copy(
                                        alpha = if (index < models.lastIndex) 1f else 0.3f
                                    )
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "双指缩放 · 拖动查看 · 双击放大",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 18.dp)
                        .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun ZoomableMediaPage(model: Any, contentDescription: String) {
    val state = rememberZoomableImageState()
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        ZoomableAsyncImage(
            model = model,
            contentDescription = contentDescription,
            state = state,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
        if (!state.isImageDisplayed) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                strokeWidth = 2.dp,
                color = Color.White
            )
        }
    }
}

/** 全屏看图时隐藏状态栏/导航栏，退出后恢复 */
@Composable
private fun ImmersiveSystemBars() {
    val view = LocalView.current
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (view.parent as? DialogWindowProvider)?.window
            ?: context.findActivity()?.window
        if (window == null) {
            onDispose {}
        } else {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            val oldLightStatus = controller.isAppearanceLightStatusBars
            val oldLightNav = controller.isAppearanceLightNavigationBars
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            onDispose {
                try {
                    controller.isAppearanceLightStatusBars = oldLightStatus
                    controller.isAppearanceLightNavigationBars = oldLightNav
                    controller.show(WindowInsetsCompat.Type.systemBars())
                } catch (_: Exception) {
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
