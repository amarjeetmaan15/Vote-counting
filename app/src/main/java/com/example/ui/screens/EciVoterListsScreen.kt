package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

private data class EciPdfItem(val uri: String, val name: String)
private data class EciVillageFolder(val id: String, val name: String, val pdfs: List<EciPdfItem>)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EciVoterListsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val folders = remember { mutableStateListOf<EciVillageFolder>() }
    var currentFolderId by remember { mutableStateOf<String?>(null) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var folderName by remember { mutableStateOf("") }
    var selectedPdf by remember { mutableStateOf<EciPdfItem?>(null) }

    LaunchedEffect(Unit) {
        folders.clear()
        folders.addAll(readFolders(context))
    }

    fun persist() = writeFolders(context, folders.toList())
    val currentFolder = folders.firstOrNull { it.id == currentFolderId }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { selected ->
        val folderId = currentFolderId
        if (selected.isNotEmpty() && folderId != null) {
            selected.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            val index = folders.indexOfFirst { it.id == folderId }
            if (index >= 0) {
                val folder = folders[index]
                val knownUris = folder.pdfs.map { it.uri }.toSet()
                val additions = selected.filterNot { it.toString() in knownUris }
                    .map { uri -> EciPdfItem(uri.toString(), displayName(context, uri)) }
                folders[index] = folder.copy(pdfs = folder.pdfs + additions)
                persist()
            }
        }
    }

    if (selectedPdf != null) {
        EciPdfReaderScreen(
            uriString = selectedPdf!!.uri,
            title = selectedPdf!!.name,
            onBack = { selectedPdf = null }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(currentFolder?.name ?: "ECI वोटर लिस्ट") },
                navigationIcon = {
                    IconButton(onClick = {
                        if (currentFolderId != null) currentFolderId = null else onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (currentFolder == null) {
                Text(
                    "हर गाँव का अपना फोल्डर बनाएँ। उस फोल्डर के अंदर उस गाँव की सभी वोटर लिस्ट PDF रहेंगी।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = { folderName = ""; showCreateFolder = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("नया गाँव फोल्डर बनाएँ")
                }
                if (folders.isEmpty()) {
                    Text("अभी कोई फोल्डर नहीं है। शुरू करने के लिए नया गाँव फोल्डर बनाएँ।")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(folders, key = { it.id }) { folder ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { currentFolderId = folder.id },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                                    Spacer(Modifier.size(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(folder.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${folder.pdfs.size} PDF लिस्ट", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Icon(Icons.Default.FolderOpen, contentDescription = "फोल्डर खोलें", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    "इस गाँव की सभी PDF यहाँ रहेंगी। नई वोटर लिस्ट जोड़ने के लिए नीचे टैप करें।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("इस फोल्डर में PDF जोड़ें")
                }
                if (currentFolder.pdfs.isEmpty()) {
                    Text("यह फोल्डर अभी खाली है। इसमें एक या अधिक PDF जोड़ें।")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(currentFolder.pdfs, key = { it.uri }) { pdf ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { selectedPdf = pdf },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                                    Spacer(Modifier.size(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(pdf.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text("PDF खोलने के लिए टैप करें", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolder) {
        AlertDialog(
            onDismissRequest = { showCreateFolder = false },
            title = { Text("नया गाँव फोल्डर") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("गाँव का नाम") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    enabled = folderName.isNotBlank() && folders.none { it.name.equals(folderName.trim(), true) },
                    onClick = {
                        val newFolder = EciVillageFolder(
                            id = java.util.UUID.randomUUID().toString(),
                            name = folderName.trim(),
                            pdfs = emptyList()
                        )
                        folders.add(newFolder)
                        persist()
                        currentFolderId = newFolder.id
                        showCreateFolder = false
                    }
                ) { Text("फोल्डर बनाएँ") }
            },
            dismissButton = { TextButton(onClick = { showCreateFolder = false }) { Text("रद्द करें") } }
        )
    }
}

private fun displayName(context: Context, uri: Uri): String {
    var name = uri.lastPathSegment ?: "Voter list PDF"
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) name = cursor.getString(index) ?: name
        }
    }
    return name
}

private fun readFolders(context: Context): List<EciVillageFolder> {
    val raw = context.getSharedPreferences("eci_voter_pdf_groups", Context.MODE_PRIVATE)
        .getString("groups", null) ?: return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).map { i ->
            val obj = array.getJSONObject(i)
            val pdfArray = obj.optJSONArray("pdfs") ?: JSONArray()
            val pdfs = (0 until pdfArray.length()).map { j ->
                val pdf = pdfArray.getJSONObject(j)
                EciPdfItem(pdf.getString("uri"), pdf.getString("name"))
            }
            EciVillageFolder(
                id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                name = obj.getString("name"),
                pdfs = pdfs
            )
        }
    }.getOrDefault(emptyList())
}

private fun writeFolders(context: Context, folders: List<EciVillageFolder>) {
    val array = JSONArray()
    folders.forEach { folder ->
        val pdfs = JSONArray()
        folder.pdfs.forEach { pdf ->
            pdfs.put(JSONObject().put("uri", pdf.uri).put("name", pdf.name))
        }
        array.put(
            JSONObject()
                .put("id", folder.id)
                .put("name", folder.name)
                .put("pdfs", pdfs)
        )
    }
    context.getSharedPreferences("eci_voter_pdf_groups", Context.MODE_PRIVATE)
        .edit().putString("groups", array.toString()).apply()
}
