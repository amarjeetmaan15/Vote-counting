package com.example.ui.screens

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

private const val ECI_ROLL_URL = "https://voters.eci.gov.in/?content_type=cms&language=1"
private const val RAJASTHAN_CEO_URL = "https://election.rajasthan.gov.in/"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EciVoterListsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var selectedPortal by remember { mutableStateOf("eci") }
    var loading by remember { mutableStateOf(true) }
    var progress by remember { mutableIntStateOf(0) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var pageError by remember { mutableStateOf<String?>(null) }

    val startUrl = if (selectedPortal == "eci") ECI_ROLL_URL else RAJASTHAN_CEO_URL

    DisposableEffect(Unit) {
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
                        if (selectedPortal != "rajasthan") {
                            selectedPortal = "rajasthan"
                            loading = true
                            pageError = null
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = selectedPortal != "rajasthan"
                ) { Text("राजस्थान CEO") }
            }

            Text(
                text = if (selectedPortal == "eci")
                    "भारत निर्वाचन आयोग की आधिकारिक वेबसाइट से Electoral Roll PDF खोजें।"
                else
                    "राजस्थान के मुख्य निर्वाचन अधिकारी की आधिकारिक वेबसाइट से मतदाता सूची खोजें।",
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
                                progress = newProgress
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
                                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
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
                    if (view.url != startUrl && (view.url == null || (selectedPortal == "eci" && !view.url!!.startsWith("https://voters.eci.gov.in")) || (selectedPortal == "rajasthan" && !view.url!!.startsWith("https://election.rajasthan.gov.in")))) {
                        view.loadUrl(startUrl)
                    }
                }
            )
            Text(
                text = "PDF डाउनलोड होने पर Android के Downloads फोल्डर में सेव होगी। अभी ऐप केवल आधिकारिक पोर्टल से खोज/डाउनलोड करता है; वोटर डेटा पढ़ना अगला चरण है।",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}
