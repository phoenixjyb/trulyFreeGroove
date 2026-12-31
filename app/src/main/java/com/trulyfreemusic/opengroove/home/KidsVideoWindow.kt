package com.trulyfreemusic.opengroove.home

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Build
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
internal fun KidsVideoWindow(activity: Activity?, video: KidsVideoSession) {
    if (activity == null) return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val view = LocalView.current
    val fullscreen = video.fullscreen
    val config = LocalConfiguration.current
    val rotate = fullscreen && video.landscapeVideo &&
        config.smallestScreenWidthDp in 1 until 600 && !activity.isInMultiWindowMode && !activity.isInPictureInPictureMode

    DisposableEffect(activity, rotate) {
        if (rotate) {
            if (video.previousOrientation == null) video.previousOrientation = activity.requestedOrientation
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            restoreOrientation(activity, video)
        }
        onDispose {
            if (!activity.isChangingConfigurations) restoreOrientation(activity, video)
        }
    }

    DisposableEffect(activity, fullscreen, lifecycle) {
        if (!fullscreen) return@DisposableEffect onDispose { }
        val window = activity.window
        val controller = WindowCompat.getInsetsController(window, view)
        val oldBehavior = controller.systemBarsBehavior
        val cutoutMode = if (Build.VERSION.SDK_INT >= 28) window.attributes.layoutInDisplayCutoutMode else null
        if (Build.VERSION.SDK_INT >= 28) {
            val attributes = window.attributes
            attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = attributes
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = oldBehavior
            WindowCompat.setDecorFitsSystemWindows(window, true)
            if (Build.VERSION.SDK_INT >= 28 && cutoutMode != null) {
                val attributes = window.attributes
                attributes.layoutInDisplayCutoutMode = cutoutMode
                window.attributes = attributes
            }
        }
    }
}

private fun restoreOrientation(activity: Activity, video: KidsVideoSession) {
    val previous = video.previousOrientation ?: return
    video.previousOrientation = null
    activity.requestedOrientation = previous
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
