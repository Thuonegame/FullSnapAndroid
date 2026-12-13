package com.thu.fullsnap

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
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
    private lateinit var selectedAppView: TextView
    private val records = JSONArray()
    private var capturing = false
    private var selectedPackage: String? = null
    private data class AppEntry(val label: String, val packageName: String, val launchIntent: Intent)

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
            text = "FULLSNAP  •  ANDROID INSPECTOR"
            textSize = 19f; setTextColor(Color.WHITE); setPadding(0, 4, 0, 10)
        }
        root.addView(title)

        selectedAppView = TextView(this).apply {
            text = "Ứng dụng mục tiêu: Chưa chọn"
            textSize = 13f; setTextColor(0xffaab6c8.toInt()); setPadding(0, 4, 0, 8)
        }
        root.addView(selectedAppView)

        val appActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun actionButton(parent: LinearLayout, label: String, weight: Float = 1f, action: () -> Unit) {
            val b = Button(this).apply { text = label; setOnClickListener { action() } }
            parent.addView(b, LinearLayout.LayoutParams(0, 48, weight))
        }
        actionButton(appActions, "CHỌN ỨNG DỤNG") { chooseApp() }
        actionButton(appActions, "MỞ ỨNG DỤNG") { launchSelectedApp() }
        root.addView(appActions)

        val url = EditText(this).apply {
            hint = "https://example.com"; setSingleLine(true)
            setTextColor(Color.WHITE); setHintTextColor(0xff8993a4.toInt())
            setBackgroundColor(0xff202938.toInt())
        }
        root.addView(url, LinearLayout.LayoutParams(-1, 50))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actionButton(actions, "OPEN") {
            val value = url.text.toString().trim()
            if (value.startsWith("https://") || value.startsWith("http://")) web.loadUrl(value)
            else Toast.makeText(this, "Nhập URL http:// hoặc https://", Toast.LENGTH_SHORT).show()
        }
        actionButton(actions, "CAPTURE") {
            capturing = !capturing
            Toast.makeText(this, if (capturing) "Đã bật ghi nhận WebView" else "Đã dừng ghi nhận", Toast.LENGTH_SHORT).show()
        }
        actionButton(actions, "EXPORT") { exportCapture() }
        root.addView(actions)

        logView = TextView(this).apply {
            text = "Sẵn sàng • Chưa ghi nhận request nào."
            textSize = 12f; setTextColor(0xffaab6c8.toInt()); setPadding(0, 8, 0, 8)
        }
        root.addView(logView)

        web = WebView(this).apply {
            setBackgroundColor(Color.WHITE)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                    request?.let {
                        if (capturing) {
                            val item = JSONObject()
                            item.put("time", System.currentTimeMillis())
                            item.put("url", it.url.toString())
                            item.put("method", it.method)
                            val headers = JSONObject()
                            it.requestHeaders.forEach { (k, v) ->
                                if (!k.equals("cookie", true) && !k.equals("authorization", true) &&
                                    !k.equals("proxy-authorization", true)) headers.put(k, v)
                            }
                            item.put("headers_redacted", headers)
                            item.put("scope", "embedded_webview")
                            synchronized(records) { records.put(item) }
                            runOnUiThread { logView.text = "WebView: ${records.length()} bản ghi • ${it.url.host ?: ""}" }
                        }
                    }
                    return super.shouldInterceptRequest(view, request)
                }
                override fun onPageFinished(view: WebView?, urlNow: String?) {
                    if (capturing) synchronized(records) {
                        records.put(JSONObject().put("time", System.currentTimeMillis())
                            .put("type", "page_loaded").put("url", urlNow ?: ""))
                    }
                }
            }
        }
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        val note = TextView(this).apply {
            text = "Chọn/Mở ứng dụng chỉ giúp điều hướng. Bản này chưa bắt lưu lượng của app khác. Không thu thập cookie, token hoặc mật khẩu; WebView chỉ ghi metadata."
            textSize = 11f; setTextColor(0xffffc66d.toInt()); setPadding(0, 8, 0, 4)
        }
        root.addView(note)
        setContentView(root)
    }

    private fun findLaunchableApps(): List<AppEntry> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapNotNull { info ->
                val activityInfo = info.activityInfo ?: return@mapNotNull null
                if (activityInfo.packageName == packageName) return@mapNotNull null
                val launch = packageManager.getLaunchIntentForPackage(activityInfo.packageName) ?: return@mapNotNull null
                AppEntry(info.loadLabel(packageManager).toString(), activityInfo.packageName, launch)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    private fun chooseApp() {
        val apps = findLaunchableApps()
        if (apps.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy ứng dụng có thể mở", Toast.LENGTH_SHORT).show()
            return
        }
        val labels = apps.map { "${it.label}  •  ${it.packageName}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Chọn ứng dụng để kiểm thử")
            .setSingleChoiceItems(labels, apps.indexOfFirst { it.packageName == selectedPackage }) { dialog, which ->
                val app = apps[which]
                selectedPackage = app.packageName
                selectedAppView.text = "Ứng dụng đã chọn: ${app.label} (${app.packageName})"
                dialog.dismiss()
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun launchSelectedApp() {
        val pkg = selectedPackage
        if (pkg == null) {
            Toast.makeText(this, "Chọn ứng dụng trước", Toast.LENGTH_SHORT).show()
            return
        }
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch == null) {
            Toast.makeText(this, "Không mở được ứng dụng đã chọn", Toast.LENGTH_SHORT).show()
        } else {
            startActivity(launch)
        }
    }

    private fun exportCapture() {
        try {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = java.io.File(getExternalFilesDir(null), "FullSnap_$stamp.json")
            val payload = JSONObject().put("app", "FullSnapAndroid")
                .put("exported_at", System.currentTimeMillis())
                .put("selected_app_package", selectedPackage ?: JSONObject.NULL)
                .put("scope", "Embedded WebView metadata only; selected app is for navigation")
                .put("records", records)
            file.writeText(payload.toString(2))
            Toast.makeText(this, "Đã lưu: ${file.absolutePath}", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Export lỗi: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
