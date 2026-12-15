package com.silentshot.app

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.ImageView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs

class ScreenshotAccessibilityService : AccessibilityService(),
    SharedPreferences.OnSharedPreferenceChangeListener {

    private var windowManager: WindowManager? = null
    private var floatingButton: ImageView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    private var isCapturing = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        Prefs.get(this).registerOnSharedPreferenceChangeListener(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        if (Prefs.isShowButton(this)) {
            showFloatingButton()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // イベント監視は不要
    }

    override fun onInterrupt() {
        // 中断時の処理なし
    }

    override fun onDestroy() {
        Prefs.get(this).unregisterOnSharedPreferenceChangeListener(this)
        removeFloatingButton()
        ioExecutor.shutdown()
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        when (key) {
            Prefs.KEY_SHOW_BUTTON -> {
                if (Prefs.isShowButton(this)) {
                    showFloatingButton()
                } else {
                    removeFloatingButton()
                }
            }
            Prefs.KEY_ALPHA_PERCENT, Prefs.KEY_SIZE_DP -> {
                updateButtonAppearance()
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloatingButton() {
        if (floatingButton != null) return
        val wm = windowManager ?: return

        val sizePx = dpToPx(Prefs.getSizeDp(this))
        val padPx = (sizePx * 0.24f).toInt()

        val button = ImageView(this).apply {
            setImageResource(R.drawable.ic_camera)
            setBackgroundResource(R.drawable.bg_floating_button)
            setPadding(padPx, padPx, padPx, padPx)
            scaleType = ImageView.ScaleType.FIT_CENTER
            alpha = Prefs.getAlphaPercent(this@ScreenshotAccessibilityService) / 100f
            isHapticFeedbackEnabled = false
            isSoundEffectsEnabled = false
            contentDescription = "スクリーンショットを撮る"
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = Prefs.getPosX(this@ScreenshotAccessibilityService, dpToPx(16))
            y = Prefs.getPosY(this@ScreenshotAccessibilityService, dpToPx(300))
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDragging = false
        val dragThreshold = dpToPx(8)

        button.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (!isDragging && (abs(dx) > dragThreshold || abs(dy) > dragThreshold)) {
                        isDragging = true
                    }
                    if (isDragging) {
                        params.x = initialX + dx
                        params.y = initialY + dy
                        wm.updateViewLayout(button, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (isDragging) {
                        Prefs.setPosition(this@ScreenshotAccessibilityService, params.x, params.y)
                    } else {
                        captureScreenSilently()
                    }
                    true
                }
                else -> false
            }
        }

        try {
            wm.addView(button, params)
            floatingButton = button
            layoutParams = params
        } catch (_: Exception) {
            // オーバーレイ追加失敗時は無視
        }
    }

    private fun updateButtonAppearance() {
        val button = floatingButton ?: return
        val params = layoutParams ?: return
        val wm = windowManager ?: return

        val sizePx = dpToPx(Prefs.getSizeDp(this))
        val padPx = (sizePx * 0.24f).toInt()
        button.setPadding(padPx, padPx, padPx, padPx)
        button.alpha = Prefs.getAlphaPercent(this) / 100f
        params.width = sizePx
        params.height = sizePx
        try {
            wm.updateViewLayout(button, params)
        } catch (_: Exception) {
        }
    }

    private fun removeFloatingButton() {
        val button = floatingButton ?: return
        try {
            windowManager?.removeView(button)
        } catch (_: Exception) {
        }
        floatingButton = null
        layoutParams = null
    }

    private fun captureScreenSilently() {
        if (isCapturing) return
        isCapturing = true

        val button = floatingButton
        // ボタンがスクショに写り込まないよう一瞬だけ非表示にする
        button?.visibility = View.INVISIBLE

        mainHandler.postDelayed({
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshotResult: ScreenshotResult) {
                        val hardwareBuffer = screenshotResult.hardwareBuffer
                        val colorSpace = screenshotResult.colorSpace
                        val hwBitmap = Bitmap.wrapHardwareBuffer(hardwareBuffer, colorSpace)
                        val copyBitmap = hwBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                        hardwareBuffer.close()
                        hwBitmap?.recycle()

                        restoreButtonWithSilentBlink()
                        isCapturing = false

                        if (copyBitmap != null) {
                            ioExecutor.execute {
                                saveBitmapToGallery(copyBitmap)
                                copyBitmap.recycle()
                            }
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        button?.visibility = View.VISIBLE
                        isCapturing = false
                    }
                }
            )
        }, 80L)
    }

    private fun restoreButtonWithSilentBlink() {
        val button = floatingButton ?: return
        val targetAlpha = Prefs.getAlphaPercent(this) / 100f
        button.visibility = View.VISIBLE
        button.alpha = 0.2f
        button.animate().alpha(targetAlpha).setDuration(180L).start()
    }

    private fun saveBitmapToGallery(bitmap: Bitmap) {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "SilentShot_$timestamp.png"

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                Environment.DIRECTORY_PICTURES + "/Screenshots"
            )
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return

        try {
            contentResolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            contentResolver.update(uri, values, null, null)
        } catch (_: Exception) {
            contentResolver.delete(uri, null, null)
        }
    }

    private fun dpToPx(dp: Int): Int =
        (dp * resources.displayMetrics.density).toInt()
}
