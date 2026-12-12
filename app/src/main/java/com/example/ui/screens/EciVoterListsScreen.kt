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
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private const val ECI_ROLL_URL = "https://voters.eci.gov.in/"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EciVoterListsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var downloadMessage by remember { mutableStateOf("PDF डाउनलोड होने पर फोन के Downloads फ़ोल्डर में मिलेगी।") }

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
                title = { Text("ECI वोटर लिस्ट डाउनलोड") },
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
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Text(
                text = "भारत निर्वाचन आयोग के आधिकारिक पोर्टल से Electoral Roll PDF खोलें। वहाँ उपलब्ध राज्य/क्षेत्र चुनें; यदि आधिकारिक प्रक्रिया राज्य CEO वेबसाइट पर ले जाए, तो उसी सरकारी डाउनलोड प्रक्रिया को जारी रखें।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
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

            pageError?.let {
                Text(
                    text = it,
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
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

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
                                    pageError = "ECI पोर्टल अभी नहीं खुल रहा। इंटरनेट जाँचकर रीफ्रेश करें।"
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
                                val parsedUri = Uri.parse(url)
                                if (parsedUri.scheme != "https" && parsedUri.scheme != "http") {
                                    Toast.makeText(ctx, "यह डाउनलोड लिंक समर्थित नहीं है। पोर्टल का सामान्य PDF डाउनलोड विकल्प इस्तेमाल करें।", Toast.LENGTH_LONG).show()
                                    return@DownloadListener
                                }

                                var fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                                    .substringAfterLast('/')
                                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                                    .take(120)
                                    .ifBlank { "ECI_Electoral_Roll.pdf" }
                                if (mimeType?.contains("pdf", ignoreCase = true) == true &&
                                    !fileName.endsWith(".pdf", ignoreCase = true)
                                ) {
                                    fileName += ".pdf"
                                }

                                val request = DownloadManager.Request(parsedUri).apply {
                                    if (!mimeType.isNullOrBlank()) setMimeType(mimeType)
                                    CookieManager.getInstance().getCookie(url)?.takeIf { it.isNotBlank() }?.let {
                                        addRequestHeader("Cookie", it)
                                    }
                                    addRequestHeader("User-Agent", userAgent ?: settings.userAgentString)
                                    setTitle(fileName)
                                    setDescription("ECI Electoral Roll PDF डाउनलोड हो रही है")
                                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                                    setAllowedOverMetered(true)
                                    setAllowedOverRoaming(false)
                                }

                                val manager = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                manager.enqueue(request)
                                downloadMessage = "डाउनलोड शुरू हो गया: $fileName — पूरा होने पर Downloads फ़ोल्डर में मिलेगा।"
                                Toast.makeText(ctx, "PDF डाउनलोड शुरू हो गया। नोटिफिकेशन में प्रगति देखें।", Toast.LENGTH_LONG).show()
                            } catch (e: Exception) {
                                downloadMessage = "डाउनलोड शुरू नहीं हो सका। कृपया पोर्टल से दोबारा प्रयास करें।"
                                Toast.makeText(ctx, "डाउनलोड शुरू नहीं हो सका: ${e.message}", Toast.LENGTH_LONG).show()
                            }
                        })

                        loadUrl(ECI_ROLL_URL)
                    }
                },
                update = { view ->
                    if (view.url == null) view.loadUrl(ECI_ROLL_URL)
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = downloadMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}
