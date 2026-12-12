package com.example.ui.screens

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private const val ECI_ROLL_URL = "https://voters.eci.gov.in/?content_type=cms&language=1"
private const val RAJASTHAN_CEO_URL = "https://election.rajasthan.gov.in/"
private const val RAJASTHAN_SEC_URL = "https://sec.rajasthan.gov.in/"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EciVoterListsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var selectedPortal by remember { mutableStateOf("sec") }
    var loading by remember { mutableStateOf(true) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var pageError by remember { mutableStateOf<String?>(null) }

    val startUrl = when (selectedPortal) {
        "eci" -> ECI_ROLL_URL
        "ceo" -> RAJASTHAN_CEO_URL
        else -> RAJASTHAN_SEC_URL
    }

    DisposableEffect(webView) {
        onDispose {
            webView?.apply {
                stopLoading()
                destroy()
            }
            webView = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("सरकारी वोटर लिस्ट खोजें") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस")
                    }
                },
                actions = {
                    IconButton(onClick = { webView?.reload() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "रीफ्रेश")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (selectedPortal != "eci") {
                            selectedPortal = "eci"
                            loading = true
                            pageError = null
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = selectedPortal != "eci"
                ) { Text("ECI पोर्टल") }
                Button(
                    onClick = {
                        if (selectedPortal != "sec") {
                            selectedPortal = "sec"
                            loading = true
                            pageError = null
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = selectedPortal != "sec"
                ) { Text("राजस्थान SEC") }
                Button(
                    onClick = {
                        if (selectedPortal != "ceo") {
                            selectedPortal = "ceo"
                            loading = true
                            pageError = null
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = selectedPortal != "ceo"
                ) { Text("राजस्थान CEO") }
            }

            Text(
                text = when (selectedPortal) {
                    "eci" -> "लोकसभा और विधानसभा की भाग संख्या (Part) के अनुसार आधिकारिक Electoral Roll PDF खोजें।"
                    "ceo" -> "राजस्थान CEO पोर्टल पर विधानसभा क्षेत्र और मतदान केंद्र की मतदाता सूची देखें।"
                    else -> "नगर निकाय और पंचायत चुनावों की जिला, स्थानीय निकाय/पंचायत समिति और वार्ड-वार सूची के लिए राजस्थान राज्य निर्वाचन आयोग खोलें।"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            if (loading) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator()
                    Text(" सरकारी पोर्टल खुल रहा है…", modifier = Modifier.padding(start = 10.dp))
                }
            }

            if (pageError != null) {
                Text(
                    text = pageError ?: "",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(12.dp)
                )
            }

            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webView = this
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadsImagesAutomatically = true
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.setSupportMultipleWindows(false)
                        CookieManager.getInstance().setAcceptCookie(true)
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                loading = true
                                pageError = null
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                loading = false
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: android.webkit.WebResourceRequest?,
                                error: android.webkit.WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    loading = false
                                    pageError = "सरकारी वेबसाइट अभी नहीं खुल रही। इंटरनेट जाँचकर रीफ्रेश करें।"
                                }
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loading = newProgress < 100
                            }
                        }
                        setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                            try {
                                val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                                    .ifBlank { "ECI_Electoral_Roll.pdf" }
                                val request = DownloadManager.Request(Uri.parse(url)).apply {
                                    setMimeType(mimeType ?: "application/pdf")
                                    addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url) ?: "")
                                    addRequestHeader("User-Agent", userAgent ?: settings.userAgentString)
                                    setTitle(fileName)
                                    setDescription("सरकारी पोर्टल से वोटर लिस्ट डाउनलोड हो रही है")
                                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                    setDestinationInExternalFilesDir(ctx, android.os.Environment.DIRECTORY_DOWNLOADS, fileName)
                                    setAllowedOverMetered(true)
                                    setAllowedOverRoaming(false)
                                }
                                val manager = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                manager.enqueue(request)
                                Toast.makeText(ctx, "डाउनलोड शुरू हो गया। पूरा होने पर Downloads में PDF मिलेगी।", Toast.LENGTH_LONG).show()
                            } catch (e: Exception) {
                                Toast.makeText(ctx, "डाउनलोड शुरू नहीं हो सका: ${e.message}", Toast.LENGTH_LONG).show()
                            }
                        })
                        loadUrl(startUrl)
                    }
                },
                update = { view ->
                    if (view.url != startUrl && (view.url == null || (selectedPortal == "eci" && !view.url!!.startsWith("https://voters.eci.gov.in")) || (selectedPortal == "ceo" && !view.url!!.startsWith("https://election.rajasthan.gov.in")) || (selectedPortal == "sec" && !view.url!!.startsWith("https://sec.rajasthan.gov.in")))) {
                        view.loadUrl(startUrl)
                    }
                }
            )
            Text(
                text = "चुने हुए सरकारी पोर्टल पर जिला/क्षेत्र/वार्ड या भाग चुनकर PDF डाउनलोड करें। डाउनलोड के बाद ऐप में PDF पढ़ने और वोटर डेटा निकालने का अगला चरण जोड़ा जाएगा।",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}
