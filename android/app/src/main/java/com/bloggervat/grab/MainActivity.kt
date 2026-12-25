package com.bloggervat.grab

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import kotlin.math.sin

class MainActivity : Activity() {
    private lateinit var root: FrameLayout
    private lateinit var webView: WebView
    private lateinit var progress: ProgressBar
    private lateinit var errorPanel: LinearLayout
    private lateinit var snowView: SnowfallView

    private val preferences by lazy { getSharedPreferences("grab_preferences", MODE_PRIVATE) }

    companion object {
        private const val HOME_URL = "https://grabdot.app/?app=1"
        private const val CREATOR_URL = "https://t.me/bedrockarzrp"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(8, 7, 13)
        window.navigationBarColor = Color.BLACK

        root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }

        webView = createWebView()
        root.addView(
            webView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        errorPanel = createErrorPanel()
        root.addView(
            errorPanel,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        snowView = SnowfallView(this).apply {
            visibility = if (preferences.getBoolean("grabSnowEnabled", true)) View.VISIBLE else View.GONE
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        root.addView(
            snowView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        progress = ProgressBar(this).apply {
            isIndeterminate = true
            indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
        }
        root.addView(
            progress,
            FrameLayout.LayoutParams(dp(46), dp(46), Gravity.CENTER)
        )

        val settingsButton = TextView(this).apply {
            text = "⚙"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xB3221B35.toInt())
                setStroke(dp(1), 0x55FFFFFF)
            }
            elevation = dp(6).toFloat()
            contentDescription = "Настройки Grab"
            setOnClickListener { showSettings() }
        }
        root.addView(
            settingsButton,
            FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.END).apply {
                topMargin = dp(12)
                rightMargin = dp(14)
            }
        )

        setContentView(root)
        webView.loadUrl(HOME_URL)

        if (!preferences.getBoolean("didShowCreatorWelcomeV2", false)) {
            root.post { showCreatorWelcome() }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(): WebView {
        return WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.setSupportMultipleWindows(true)
            settings.loadsImagesAutomatically = true
            settings.allowFileAccess = false
            settings.allowContentAccess = true
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW

            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    this@MainActivity.progress.visibility = View.VISIBLE
                    errorPanel.visibility = View.GONE
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    this@MainActivity.progress.visibility = View.GONE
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
                ): Boolean = handleNavigation(request.url)

                @Suppress("DEPRECATION")
                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                    return url?.let { handleNavigation(Uri.parse(it)) } ?: false
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    this@MainActivity.progress.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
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

    private fun handleNavigation(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase()
        if (scheme == "http" || scheme == "https") {
            val host = uri.host?.lowercase().orEmpty()
            if (host == "grabdot.app" || host.endsWith(".grabdot.app")) return false
            openExternal(uri)
            return true
        }

        if (scheme == null || scheme == "about" || scheme == "blob" || scheme == "data" || scheme == "javascript") {
            return false
        }

        openExternal(uri)
        return true
    }

    private fun openPopupUrl(url: String?) {
        if (url.isNullOrBlank() || url == "about:blank") return
        val uri = Uri.parse(url)
        val host = uri.host?.lowercase().orEmpty()
        if (host == "grabdot.app" || host.endsWith(".grabdot.app")) {
            webView.loadUrl(url)
        } else {
            openExternal(uri)
        }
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

    private fun createErrorPanel(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(28), dp(28), dp(28))
            visibility = View.GONE
            background = GradientDrawable().apply {
                setColor(0xFF15111F.toInt())
                cornerRadius = dp(24).toFloat()
            }

            addView(TextView(this@MainActivity).apply {
                text = "Не удалось загрузить Grab"
                textSize = 21f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
            })

            addView(TextView(this@MainActivity).apply {
                text = "Проверь подключение к интернету и попробуй ещё раз."
                textSize = 14f
                setTextColor(0xFFBEB9C9.toInt())
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, dp(20))
            })

            addView(Button(this@MainActivity).apply {
                text = "Повторить"
                setOnClickListener {
                    errorPanel.visibility = View.GONE
                    webView.loadUrl(HOME_URL)
                }
            })
        }
    }

    private fun showLoadError() {
        this@MainActivity.progress.visibility = View.GONE
        errorPanel.visibility = View.VISIBLE
    }

    private fun showSettings() {
        val snowSwitch = CheckBox(this).apply {
            text = "Снегопад"
            textSize = 16f
            setTextColor(Color.WHITE)
            isChecked = snowView.visibility == View.VISIBLE
            setPadding(dp(8), dp(18), dp(8), dp(18))
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), 0, dp(22), 0)
            addView(snowSwitch)
            addView(TextView(this@MainActivity).apply {
                text = "Падающие снежинки поверх сайта"
                textSize = 13f
                setTextColor(0xFFBEB9C9.toInt())
                setPadding(dp(8), 0, dp(8), dp(8))
            })
        }

        AlertDialog.Builder(this)
            .setTitle("Настройки Grab")
            .setView(container)
            .setPositiveButton("Сохранить") { _, _ ->
                val enabled = snowSwitch.isChecked
                preferences.edit().putBoolean("grabSnowEnabled", enabled).apply()
                snowView.visibility = if (enabled) View.VISIBLE else View.GONE
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showCreatorWelcome() {
        if (isFinishing || isDestroyed) return

        AlertDialog.Builder(this)
            .setTitle("Небольшое сообщение")
            .setMessage("Это приложение адаптировал bloggervat. Если ты хочешь следить за обновлением приложения или за моей жизнью, подпишись на мой тгк:)")
            .setPositiveButton("Подписаться") { _, _ ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(CREATOR_URL)))
                    preferences.edit().putBoolean("didShowCreatorWelcomeV2", true).apply()
                } catch (_: Exception) {
                    Toast.makeText(this, "Не удалось открыть Telegram", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Та не, спасибо") { _, _ ->
                preferences.edit().putBoolean("didShowCreatorWelcomeV2", true).apply()
            }
            .setCancelable(false)
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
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
        alpha = 150
    }
    private var lastFrameTime = 0L
    private val flakes = (0 until 44).map { index ->
        Flake(
            x = ((index * 37 + 13) % 100) / 100f,
            y = ((index * 61 + 7) % 100) / 100f,
            radius = (index % 4 + 1).toFloat(),
            speed = (22 + index % 5 * 9).toFloat(),
            drift = ((index % 7) - 3) * 7f
        )
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        val now = SystemClock.uptimeMillis()
        val delta = if (lastFrameTime == 0L) 0f else ((now - lastFrameTime) / 1000f).coerceIn(0f, 0.05f)
        lastFrameTime = now

        flakes.forEachIndexed { index, flake ->
            flake.y += flake.speed * delta
            flake.x += (
                sin(now / 900.0 + index) * flake.drift.toDouble() * delta.toDouble() / width.toDouble()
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
