package com.bloggervat.grab

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Message
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import kotlin.math.sin

class MainActivity : Activity() {
    private lateinit var root: FrameLayout
    private lateinit var webView: WebView
    private lateinit var loadingCard: LinearLayout
    private lateinit var retryOverlay: FrameLayout
    private lateinit var snowView: SnowfallView

    private var settingsOverlay: FrameLayout? = null
    private var creatorOverlay: FrameLayout? = null

    private val preferences by lazy { getSharedPreferences("grab_preferences", MODE_PRIVATE) }

    companion object {
        private const val HOME_URL = "https://grabdot.app/?app=1"
        private const val CREATOR_URL = "https://t.me/bedrockarzrp"

        private const val BACKGROUND = 0xFF090810.toInt()
        private const val SURFACE = 0xFF171326.toInt()
        private const val SURFACE_LIGHT = 0xFF211A35.toInt()
        private const val PURPLE = 0xFFAA7BFF.toInt()
        private const val TEXT_MUTED = 0xFFAAA3BB.toInt()
        private const val BORDER = 0x35FFFFFF
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = BACKGROUND
        window.navigationBarColor = Color.BLACK
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }

        root = FrameLayout(this).apply {
            setBackgroundColor(BACKGROUND)
            clipChildren = false
            clipToPadding = false
            setOnApplyWindowInsetsListener { view, insets ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val safeInsets = insets.getInsets(
                        WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                    )
                    view.setPadding(safeInsets.left, safeInsets.top, safeInsets.right, safeInsets.bottom)
                } else {
                    @Suppress("DEPRECATION")
                    view.setPadding(
                        insets.systemWindowInsetLeft,
                        insets.systemWindowInsetTop,
                        insets.systemWindowInsetRight,
                        insets.systemWindowInsetBottom
                    )
                }
                insets
            }
        }

        webView = createWebView()
        root.addView(
            webView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        snowView = SnowfallView(this).apply {
            visibility = if (preferences.getBoolean("grabSnowEnabled", true)) View.VISIBLE else View.GONE
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        root.addView(
            snowView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        loadingCard = createLoadingCard()
        root.addView(loadingCard, centeredCardParams())

        retryOverlay = createRetryOverlay()
        root.addView(
            retryOverlay,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        root.addView(createSettingsButton())
        setContentView(root)
        root.requestApplyInsets()

        webView.loadUrl(HOME_URL)

        if (!preferences.getBoolean("didShowCreatorWelcomeV2", false)) {
            root.post { showCreatorWelcome() }
        }
    }

    private fun centeredCardParams(): FrameLayout.LayoutParams =
        FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        ).apply {
            leftMargin = dp(34)
            rightMargin = dp(34)
        }

    private fun createSettingsButton(): View {
        val button = ImageView(this).apply {
            setImageResource(R.drawable.ic_settings)
            imageTintList = ColorStateList.valueOf(Color.WHITE)
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = "Настройки Grab"
            background = ripple(
                circleDrawable(0xB8201A32.toInt(), BORDER),
                0x40FFFFFF
            )
            elevation = dp(8).toFloat()
            setOnClickListener { showSettings() }
        }
        return FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.END).let { params ->
            params.topMargin = dp(10)
            params.marginEnd = dp(14)
            FrameLayout(this).apply {
                addView(button, FrameLayout.LayoutParams(dp(48), dp(48)))
                layoutParams = params
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(): WebView {
        return WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false

            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.setSupportMultipleWindows(true)
            settings.loadsImagesAutomatically = true
            settings.allowFileAccess = false
            settings.allowContentAccess = true

            // Let the HTTPS site load legacy HTTP stylesheets only when it requests them.
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

            // Remove the WebView marker so the server returns its normal mobile web layout.
            settings.userAgentString = settings.userAgentString
                .replace(Regex(";\\s*wv\\)"), ")")
                .replace("Version/4.0 ", "")

            settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
            settings.blockNetworkImage = false
            settings.loadsImagesAutomatically = true
            settings.setNeedInitialFocus(false)

            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    loadingCard.visibility = View.VISIBLE
                    retryOverlay.visibility = View.GONE
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    loadingCard.visibility = View.GONE
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    super.onReceivedError(view, request, error)
                    if (request?.isForMainFrame == true) showLoadError()
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest
                ): Boolean {
                    val userGesture = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && request.hasGesture()
                    return handleNavigation(request.url, userGesture)
                }

                @Suppress("DEPRECATION")
                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                    return url?.let { handleNavigation(Uri.parse(it), false) } ?: false
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (newProgress >= 100) loadingCard.visibility = View.GONE
                }

                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message?
                ): Boolean {
                    val message = resultMsg ?: return false
                    val transport = message.obj as? WebView.WebViewTransport ?: return false
                    val popup = WebView(this@MainActivity)
                    popup.settings.javaScriptEnabled = true
                    popup.webViewClient = object : WebViewClient() {
                        @Suppress("DEPRECATION")
                        override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                            openPopupUrl(url)
                            view?.post { view.destroy() }
                            return true
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest
                        ): Boolean {
                            openPopupUrl(request.url.toString())
                            view?.post { view.destroy() }
                            return true
                        }
                    }
                    transport.webView = popup
                    message.sendToTarget()
                    return true
                }
            }
        }
    }

    private fun isGrabHost(hostValue: String?): Boolean {
        val host = hostValue?.lowercase().orEmpty()
        return host == "grabdot.app" || host.endsWith(".grabdot.app")
    }

    private fun handleNavigation(uri: Uri, userGesture: Boolean): Boolean {
        val scheme = uri.scheme?.lowercase()

        if (scheme == "http" || scheme == "https") {
            if (isGrabHost(uri.host) || !userGesture) return false
            openExternal(uri)
            return true
        }

        if (scheme == null || scheme == "about" || scheme == "blob" ||
            scheme == "data" || scheme == "javascript"
        ) {
            return false
        }

        if (userGesture || scheme == "mailto" || scheme == "tel" || scheme == "sms") {
            openExternal(uri)
            return true
        }
        return false
    }

    private fun openPopupUrl(url: String?) {
        if (url.isNullOrBlank() || url == "about:blank") return
        val uri = Uri.parse(url)
        if (isGrabHost(uri.host)) webView.loadUrl(url) else openExternal(uri)
    }

    private fun openExternal(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Не найдено приложение для открытия ссылки", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show()
        }
    }

    private fun createLoadingCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(16), dp(22), dp(16))
            background = roundedDrawable(SURFACE, 20, BORDER)
            elevation = dp(12).toFloat()

            val spinner = ProgressBar(this@MainActivity).apply {
                isIndeterminate = true
                indeterminateTintList = ColorStateList.valueOf(PURPLE)
            }
            addView(spinner, LinearLayout.LayoutParams(dp(28), dp(28)))

            val label = TextView(this@MainActivity).apply {
                text = "Загружаем Grab…"
                textSize = 14f
                setTextColor(Color.WHITE)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(dp(14), 0, 0, 0)
            }
            addView(label, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
    }

    private fun createRetryOverlay(): FrameLayout {
        val overlay = FrameLayout(this).apply {
            visibility = View.GONE
            setBackgroundColor(0xB8000000.toInt())
            isClickable = true
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(26), dp(28), dp(26), dp(24))
            background = roundedDrawable(SURFACE, 26, BORDER)
            elevation = dp(18).toFloat()

            addView(TextView(this@MainActivity).apply {
                text = "Не удалось загрузить Grab"
                textSize = 21f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
            })

            addView(TextView(this@MainActivity).apply {
                text = "Проверь подключение к интернету и попробуй ещё раз."
                textSize = 14f
                setTextColor(TEXT_MUTED)
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, dp(22))
            })

            addView(actionButton("Повторить") {
                retryOverlay.visibility = View.GONE
                webView.loadUrl(HOME_URL)
            })
        }

        overlay.addView(card, centeredCardParams())
        return overlay
    }

    private fun showLoadError() {
        loadingCard.visibility = View.GONE
        retryOverlay.visibility = View.VISIBLE
    }

    private fun showSettings() {
        settingsOverlay?.let {
            root.removeView(it)
            settingsOverlay = null
        }

        val overlay = modalScrim { closeSettings() }
        val card = modalCard()

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val titleColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@MainActivity).apply {
                text = "Настройки"
                textSize = 25f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                setTextColor(Color.WHITE)
            })
            addView(TextView(this@MainActivity).apply {
                text = "Настрой Grab под себя"
                textSize = 13f
                setTextColor(TEXT_MUTED)
                setPadding(0, dp(3), 0, 0)
            })
        }
        header.addView(titleColumn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(closeButton { closeSettings() })
        card.addView(header)

        val divider = View(this).apply { setBackgroundColor(0x20FFFFFF) }
        card.addView(divider, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply {
            topMargin = dp(22)
            bottomMargin = dp(18)
        })

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val icon = TextView(this).apply {
            text = "❄"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(PURPLE)
            background = roundedDrawable(0x332D2148, 14, 0)
        }
        row.addView(icon, LinearLayout.LayoutParams(dp(46), dp(46)))

        val labels = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), 0, dp(8), 0)
            addView(TextView(this@MainActivity).apply {
                text = "Снегопад"
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(Color.WHITE)
            })
            addView(TextView(this@MainActivity).apply {
                text = "Падающие снежинки поверх сайта"
                textSize = 12f
                setTextColor(TEXT_MUTED)
                setPadding(0, dp(4), 0, 0)
            })
        }
        row.addView(labels, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val snowSwitch = Switch(this).apply {
            isChecked = snowView.visibility == View.VISIBLE
            thumbTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(PURPLE, 0xFFB8B2C4.toInt())
            )
            trackTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(0x887D54C7.toInt(), 0x557A7485)
            )
            setOnCheckedChangeListener { _, enabled ->
                preferences.edit().putBoolean("grabSnowEnabled", enabled).apply()
                snowView.visibility = if (enabled) View.VISIBLE else View.GONE
            }
        }
        row.addView(snowSwitch)
        card.addView(row)

        card.addView(TextView(this).apply {
            text = "Изменения сохраняются автоматически."
            textSize = 12f
            setTextColor(0xFF827B91.toInt())
            setPadding(dp(2), dp(20), 0, 0)
        })

        overlay.addView(card, centeredCardParams())
        root.addView(overlay)
        settingsOverlay = overlay
    }

    private fun closeSettings() {
        settingsOverlay?.let(root::removeView)
        settingsOverlay = null
    }

    private fun showCreatorWelcome() {
        if (isFinishing || isDestroyed || creatorOverlay != null) return

        val overlay = modalScrim { /* The first-run message stays until a choice is made. */ }
        val card = modalCard()

        val spark = TextView(this).apply {
            text = "✦"
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(PURPLE)
        }
        card.addView(spark, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)))

        card.addView(TextView(this).apply {
            text = "Небольшое сообщение"
            textSize = 21f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(10))
        })

        card.addView(TextView(this).apply {
            text = "Это приложение адаптировал bloggervat. Если ты хочешь следить за обновлением приложения или за моей жизнью, подпишись на мой тгк:)"
            textSize = 14f
            setTextColor(0xFFE0DCE9.toInt())
            gravity = Gravity.CENTER
            setLineSpacing(dp(3).toFloat(), 1f)
        })

        val subscribe = actionButton("Подписаться") {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(CREATOR_URL)))
                preferences.edit().putBoolean("didShowCreatorWelcomeV2", true).apply()
                closeCreatorWelcome()
            } catch (_: Exception) {
                Toast.makeText(this, "Не удалось открыть Telegram", Toast.LENGTH_SHORT).show()
            }
        }
        card.addView(subscribe, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)).apply {
            topMargin = dp(22)
        })

        val skip = TextView(this).apply {
            text = "Та не, спасибо"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFFC1BACA.toInt())
            background = ripple(roundedDrawable(Color.TRANSPARENT, 14, 0), 0x20FFFFFF)
            setOnClickListener {
                preferences.edit().putBoolean("didShowCreatorWelcomeV2", true).apply()
                closeCreatorWelcome()
            }
        }
        card.addView(skip, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)).apply {
            topMargin = dp(4)
        })

        overlay.addView(card, centeredCardParams())
        root.addView(overlay)
        creatorOverlay = overlay
    }

    private fun closeCreatorWelcome() {
        creatorOverlay?.let(root::removeView)
        creatorOverlay = null
    }

    private fun modalScrim(onOutsideTap: () -> Unit): FrameLayout =
        FrameLayout(this).apply {
            setBackgroundColor(0xC9000000.toInt())
            isClickable = true
            setOnClickListener { onOutsideTap() }
        }

    private fun modalCard(): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(24), dp(24), dp(22))
            background = roundedDrawable(SURFACE, 28, 0x38FFFFFF)
            elevation = dp(22).toFloat()
            isClickable = true
            setOnClickListener { /* Keep taps inside the panel from closing the overlay. */ }
        }

    private fun closeButton(onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = "×"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = ripple(circleDrawable(0x22FFFFFF, 0), 0x30FFFFFF)
            setOnClickListener { onClick() }
            contentDescription = "Закрыть"
        }.also {
            it.layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
        }

    private fun actionButton(title: String, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = title
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = ripple(
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(0xFF9458E8.toInt(), 0xFF5C55D9.toInt())
                ).apply { cornerRadius = dp(15).toFloat() },
                0x35FFFFFF
            )
            setOnClickListener { onClick() }
        }

    private fun roundedDrawable(color: Int, radius: Int, stroke: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != 0) setStroke(dp(1), stroke)
        }

    private fun circleDrawable(color: Int, stroke: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            if (stroke != 0) setStroke(dp(1), stroke)
        }

    private fun ripple(content: android.graphics.drawable.Drawable, color: Int): RippleDrawable =
        RippleDrawable(ColorStateList.valueOf(color), content, null)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        when {
            creatorOverlay != null -> Unit
            settingsOverlay != null -> closeSettings()
            ::webView.isInitialized && webView.canGoBack() -> webView.goBack()
            else -> super.onBackPressed()
        }
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }
}

private class SnowfallView(context: android.content.Context) : View(context) {
    private data class Flake(
        var x: Float,
        var y: Float,
        val radius: Float,
        val speed: Float,
        val drift: Float
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        alpha = 145
    }
    private var lastFrameTime = 0L
    private val flakes = (0 until 36).map { index ->
        Flake(
            x = ((index * 37 + 13) % 100) / 100f,
            y = ((index * 61 + 7) % 100) / 100f,
            radius = (index % 3 + 1).toFloat(),
            speed = (18 + index % 5 * 7).toFloat(),
            drift = ((index % 7) - 3) * 4f
        )
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0 || visibility != VISIBLE) return

        val now = SystemClock.uptimeMillis()
        val delta = if (lastFrameTime == 0L) 0f else
            ((now - lastFrameTime) / 1000f).coerceIn(0f, 0.05f)
        lastFrameTime = now

        flakes.forEachIndexed { index, flake ->
            flake.y += flake.speed * delta
            flake.x += (
                sin(now / 1100.0 + index) * flake.drift.toDouble() *
                    delta.toDouble() / width.toDouble()
                ).toFloat()

            if (flake.y > height + flake.radius) {
                flake.y = -flake.radius
                flake.x = ((index * 29 + 17) % 100) / 100f
            }
            if (flake.x < 0f) flake.x = 1f
            if (flake.x > 1f) flake.x = 0f

            canvas.drawCircle(flake.x * width, flake.y, flake.radius, paint)
        }

        postInvalidateDelayed(33)
    }
}
