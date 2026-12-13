package com.thu.fullsnap

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.webkit.*
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var logView: TextView
    private val records = JSONArray()
    private var capturing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(12, 16, 25)
        window.navigationBarColor = Color.rgb(12, 16, 25)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 8)
            setBackgroundColor(Color.rgb(12, 16, 25))
        }
        val title = TextView(this).apply {
            text = "FULLSNAP  •  ANDROID"
            textSize = 20f; setTextColor(Color.WHITE); setPadding(0, 4, 0, 12)
        }
        root.addView(title)
        val url = EditText(this).apply {
            hint = "https://example.com"; setSingleLine(true)
            setTextColor(Color.WHITE); setHintTextColor(0xff8993a4.toInt())
            setBackgroundColor(0xff202938.toInt())
        }
        root.addView(url, LinearLayout.LayoutParams(-1, 52))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun button(label: String, action: () -> Unit) {
            val b = Button(this).apply { text = label; setOnClickListener { action() } }
            actions.addView(b, LinearLayout.LayoutParams(0, 52, 1f))
        }
        button("OPEN") {
            val value = url.text.toString().trim()
            if (value.startsWith("https://") || value.startsWith("http://")) web.loadUrl(value)
            else Toast.makeText(this, "Nhập URL http:// hoặc https://", Toast.LENGTH_SHORT).show()
        }
        button("CAPTURE") {
            capturing = !capturing
            Toast.makeText(this, if (capturing) "Đã bật ghi nhận trong WebView" else "Đã dừng ghi nhận", Toast.LENGTH_SHORT).show()
        }
        button("EXPORT") { exportCapture() }
        root.addView(actions)
        logView = TextView(this).apply {
            text = "Sẵn sàng • Chỉ ghi nhận hoạt động trong WebView tích hợp."
            textSize = 12f; setTextColor(0xffaab6c8.toInt()); setPadding(0, 8, 0, 8)
        }
        root.addView(logView)
        web = WebView(this).apply {
            setBackgroundColor(Color.WHITE)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): android.webkit.WebResourceResponse? {
                    request?.let {
                        if (capturing) {
                            val item = JSONObject()
                            item.put("time", System.currentTimeMillis())
                            item.put("url", it.url.toString())
                            item.put("method", it.method)
                            val headers = JSONObject()
                            it.requestHeaders.forEach { (k, v) ->
                                if (!k.equals("cookie", true) && !k.equals("authorization", true) && !k.equals("proxy-authorization", true)) headers.put(k, v)
                            }
                            item.put("headers_redacted", headers)
                            item.put("note", "WebView request metadata only; response body is not captured.")
                            synchronized(records) { records.put(item) }
                            runOnUiThread { logView.text = "Đã ghi nhận: ${records.length()} request • ${it.url.host ?: ""}" }
                        }
                    }
                    return super.shouldInterceptRequest(view, request)
                }
                override fun onPageFinished(view: WebView?, urlNow: String?) {
                    if (capturing) {
                        val item = JSONObject().put("time", System.currentTimeMillis())
                            .put("type", "page_loaded").put("url", urlNow ?: "")
                        synchronized(records) { records.put(item) }
                    }
                }
            }
        }
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        val note = TextView(this).apply {
            text = "Lưu ý: HTTPS vẫn được mã hóa. Không thu thập cookie/token/mật khẩu. Không giám sát ứng dụng khác."
            textSize = 11f; setTextColor(0xffffc66d.toInt()); setPadding(0, 8, 0, 4)
        }
        root.addView(note)
        setContentView(root)
    }

    private fun exportCapture() {
        try {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = java.io.File(getExternalFilesDir(null), "FullSnap_$stamp.json")
            val payload = JSONObject().put("app", "FullSnapAndroid")
                .put("exported_at", System.currentTimeMillis())
                .put("scope", "Embedded WebView only")
                .put("records", records)
            file.writeText(payload.toString(2))
            Toast.makeText(this, "Đã lưu: ${file.absolutePath}", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Export lỗi: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
