package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EciPdfReaderScreen(
    uriString: String,
    title: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var pageIndex by remember(uriString) { mutableIntStateOf(0) }
    var pageCount by remember(uriString) { mutableIntStateOf(0) }
    var bitmap by remember(uriString) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(uriString) { mutableStateOf(true) }
    var errorMessage by remember(uriString) { mutableStateOf<String?>(null) }

    LaunchedEffect(uriString, pageIndex) {
        loading = true
        errorMessage = null
        bitmap = null
        val result = withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(uriString)
                val descriptor: ParcelFileDescriptor =
                    context.contentResolver.openFileDescriptor(uri, "r")
                        ?: throw IllegalStateException("PDF फाइल नहीं खुल सकी")
                descriptor.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (renderer.pageCount == 0) {
                            throw IllegalStateException("इस PDF में कोई पेज नहीं मिला")
                        }
                        val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                        renderer.openPage(safeIndex).use { page ->
                            val targetWidth = 1400
                            val targetHeight = (targetWidth.toFloat() * page.height / page.width)
                                .toInt().coerceAtLeast(1)
                            val image = Bitmap.createBitmap(
                                targetWidth, targetHeight, Bitmap.Config.ARGB_8888
                            )
                            page.render(image, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            Triple(image, renderer.pageCount, null as String?)
                        }
                    }
                }
            } catch (t: Throwable) {
                Triple(null, 0, t.message ?: "PDF पढ़ने में समस्या आई")
            }
        }
        bitmap = result.first
        if (result.second > 0) pageCount = result.second
        errorMessage = result.third
        loading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस")
                    }
                }
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) {
                    Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = "पिछला पेज")
                }
                Text(if (pageCount > 0) "पेज ${pageIndex + 1} / $pageCount" else "PDF खुल रही है")
                IconButton(
                    onClick = { if (pageCount > 0 && pageIndex < pageCount - 1) pageIndex++ },
                    enabled = pageCount > 0 && pageIndex < pageCount - 1
                ) {
                    Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = "अगला पेज")
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            when {
                loading -> CircularProgressIndicator()
                errorMessage != null -> Text(
                    text = errorMessage ?: "PDF पढ़ने में समस्या आई",
                    modifier = Modifier.padding(24.dp),
                    color = MaterialTheme.colorScheme.error
                )
                bitmap != null -> Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "PDF पेज ${pageIndex + 1}",
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(8.dp),
                    contentScale = ContentScale.FillWidth
                )
            }
        }
    }
}
