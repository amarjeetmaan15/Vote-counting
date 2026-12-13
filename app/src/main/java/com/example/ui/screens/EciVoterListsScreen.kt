package com.example.ui.screens

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat

private const val ECI_ROLL_URL = "https://voters.eci.gov.in/download-eroll"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EciVoterListsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val downloadManager = remember(context) {
        context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    }
    var loading by remember { mutableStateOf(true) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var downloadMessage by remember {
        mutableStateOf("ECI पोर्टल में State → District → Assembly Constituency → Part चुनें।")
    }
    var downloadId by remember { mutableStateOf<Long?>(null) }
    val currentDownloadId by rememberUpdatedState(downloadId)
    var completedDownloadId by remember { mutableStateOf<Long?>(null) }
    var readingPdf by remember { mutableStateOf(false) }
    var readProgress by remember { mutableStateOf(0f) }
    var extractedText by remember { mutableStateOf<String?>(null) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                val id = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) ?: -1L
                if (id > 0L && id == currentDownloadId) completedDownloadId = id
            }
        }
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    DisposableEffect(webView) {
        onDispose {
            webView?.apply { stopLoading(); destroy() }
            webView = null
        }
    }

    LaunchedEffect(completedDownloadId) {
        val id = completedDownloadId ?: return@LaunchedEffect
        readingPdf = true
        readProgress = 0f
        extractedText = null
        downloadMessage = "PDF डाउनलोड हो गई। ऐप अब हिंदी और अंग्रेज़ी OCR से पढ़ रहा है…"
        try {
            extractedText = EciPdfOcrProcessor.readDownloadedPdf(context, downloadManager, id) { page, total ->
                readProgress = page.toFloat() / total.coerceAtLeast(1)
                downloadMessage = "PDF पढ़ी जा रही है: पेज $page / $total"
            }
            downloadMessage = "PDF डाउनलोड और पढ़ना पूरा हुआ। निकाला गया टेक्स्ट नीचे है।"
        } catch (error: Exception) {
            downloadMessage = "PDF डाउनलोड हुई, लेकिन पढ़ने में समस्या आई: ${error.message ?: "अज्ञात त्रुटि"}"
        } finally {
            readingPdf = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ECI वोटर लिस्ट") },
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
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                "भारत निर्वाचन आयोग के आधिकारिक Electoral Roll डाउनलोड पेज से सूची चुनें। State, District, Assembly Constituency और Part/Polling Station चुनकर PDF डाउनलोड करें।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            if (loading) {
                Row(
                    Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator()
                    Text(" सरकारी ECI पोर्टल खुल रहा है…", Modifier.padding(start = 10.dp))
                }
            }
            pageError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp))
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
                            override fun onPageFinished(view: WebView?, url: String?) { loading = false }
                            override fun onReceivedError(
                                view: WebView?, request: android.webkit.WebResourceRequest?,
                                error: android.webkit.WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    loading = false
                                    pageError = "ECI पेज लोड नहीं हुआ: \${error?.description ?: "नेटवर्क त्रुटि"}"
                                }
                            }

                            override fun onReceivedHttpError(
                                view: WebView?, request: android.webkit.WebResourceRequest?,
                                errorResponse: android.webkit.WebResourceResponse?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    loading = false
                                    pageError = "ECI सर्वर ने HTTP \${errorResponse?.statusCode ?: "त्रुटि"} लौटाया। रीफ्रेश करें।"
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?, detail: android.webkit.RenderProcessGoneDetail?
                            ): Boolean {
                                loading = false
                                pageError = "ECI पेज का WebView प्रोसेस बंद हो गया। रीफ्रेश करके दोबारा खोलें।"
                                return true
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loading = newProgress < 100
                            }

                            override fun onConsoleMessage(message: android.webkit.ConsoleMessage?): Boolean {
                                if (message?.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR) {
                                    pageError = "ECI वेबसाइट की JavaScript त्रुटि: \${message.message().take(180)}"
                                }
                                return true
                            }
                        }
                        setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                            try {
                                val uri = Uri.parse(url)
                                if (uri.scheme != "https" && uri.scheme != "http") {
                                    Toast.makeText(ctx, "ECI का यह डाउनलोड लिंक समर्थित नहीं है।", Toast.LENGTH_LONG).show()
                                    return@DownloadListener
                                }
                                var name = URLUtil.guessFileName(url, contentDisposition, mimeType)
                                    .substringAfterLast('/')
                                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                                    .take(120)
                                    .ifBlank { "ECI_Electoral_Roll.pdf" }
                                if (!name.endsWith(".pdf", ignoreCase = true)) name += ".pdf"
                                val request = DownloadManager.Request(uri).apply {
                                    setMimeType(mimeType?.takeIf { it.isNotBlank() } ?: "application/pdf")
                                    CookieManager.getInstance().getCookie(url)?.takeIf { it.isNotBlank() }?.let {
                                        addRequestHeader("Cookie", it)
                                    }
                                    addRequestHeader("User-Agent", userAgent ?: settings.userAgentString)
                                    setTitle(name)
                                    setDescription("ECI Electoral Roll PDF डाउनलोड हो रही है")
                                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                    setDestinationInExternalFilesDir(ctx, Environment.DIRECTORY_DOCUMENTS, name)
                                    setAllowedOverMetered(true)
                                    setAllowedOverRoaming(false)
                                }
                                downloadId = downloadManager.enqueue(request)
                                completedDownloadId = null
                                extractedText = null
                                downloadMessage = "डाउनलोड शुरू: $name"
                                Toast.makeText(ctx, "PDF डाउनलोड शुरू हो गई। पूरी होते ही ऐप उसे पढ़ेगा।", Toast.LENGTH_LONG).show()
                            } catch (error: Exception) {
                                downloadMessage = "डाउनलोड शुरू नहीं हो सका: ${error.message ?: "त्रुटि"}"
                                Toast.makeText(ctx, downloadMessage, Toast.LENGTH_LONG).show()
                            }
                        })
                        loadUrl(ECI_ROLL_URL)
                    }
                },
                update = { if (it.url == null) it.loadUrl(ECI_ROLL_URL) }
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(downloadMessage, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
            }
            if (readingPdf) LinearProgressIndicator(progress = { readProgress }, modifier = Modifier.fillMaxWidth())
            extractedText?.let { result ->
                Card(Modifier.fillMaxWidth().heightIn(max = 260.dp).padding(8.dp)) {
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp)) {
                        Text("PDF से निकाला गया टेक्स्ट", style = MaterialTheme.typography.titleSmall)
                        Text(result, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
    }
}
