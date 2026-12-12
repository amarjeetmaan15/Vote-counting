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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Description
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

private data class EciPdfItem(val uri: String, val name: String)
private data class EciVillageGroup(val name: String, val pdfs: List<EciPdfItem>)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EciVoterListsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val groups = remember { mutableStateListOf<EciVillageGroup>() }
    var showAddDialog by remember { mutableStateOf(false) }
    var villageName by remember { mutableStateOf("") }
    var targetVillage by remember { mutableStateOf("") }
    var selectedPdf by remember { mutableStateOf<EciPdfItem?>(null) }

    LaunchedEffect(Unit) {
        groups.clear()
        groups.addAll(readGroups(context))
    }

    fun saveGroups() = writeGroups(context, groups.toList())

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { selected ->
        if (selected.isNotEmpty()) {
            val name = targetVillage.trim()
            if (name.isNotEmpty()) {
                selected.forEach { uri ->
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(
                            uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                }
                val existing = groups.firstOrNull { it.name.equals(name, ignoreCase = true) }
                val oldUris = existing?.pdfs?.map { it.uri }?.toSet().orEmpty()
                val newItems = selected
                    .filterNot { it.toString() in oldUris }
                    .map { uri -> EciPdfItem(uri.toString(), displayName(context, uri)) }
                val index = groups.indexOfFirst { it.name.equals(name, ignoreCase = true) }
                if (index >= 0) {
                    groups[index] = groups[index].copy(pdfs = groups[index].pdfs + newItems)
                } else {
                    groups.add(EciVillageGroup(name, newItems))
                }
                saveGroups()
            }
        }
    }

    if (selectedPdf != null) {
        EciPdfReaderScreen(
            uriString = selectedPdf!!.uri,
            title = selectedPdf!!.name,
            onBack = { selectedPdf = null }
        )
    } else {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("ECI वोटर लिस्ट PDF") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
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
                Text(
                    "एक गाँव की कई PDF हो सकती हैं। उसी गाँव का नाम देकर PDF जोड़ें; सभी फाइलें उसी समूह में रहेंगी।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = { villageName = ""; showAddDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text("गाँव के लिए PDF जोड़ें")
                }
                if (groups.isEmpty()) {
                    Text("अभी कोई PDF समूह नहीं है। ECI/CEO पोर्टल से डाउनलोड की गई PDF यहाँ चुनें।", style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(groups, key = { it.name.lowercase() }) { group ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(group.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${group.pdfs.size} PDF फाइल", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    group.pdfs.forEach { pdf ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().clickable { selectedPdf = pdf }.padding(vertical = 5.dp),
                                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.padding(horizontal = 4.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(pdf.name, style = MaterialTheme.typography.bodySmall)
                                                Text("खोलने के लिए टैप करें", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }
                                    TextButton(onClick = {
                                        targetVillage = group.name
                                        pdfPicker.launch(arrayOf("application/pdf"))
                                    }) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Text("इसी गाँव में और PDF जोड़ें")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("गाँव का नाम") },
            text = {
                OutlinedTextField(
                    value = villageName,
                    onValueChange = { villageName = it },
                    label = { Text("गाँव / समूह") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    enabled = villageName.isNotBlank(),
                    onClick = {
                        targetVillage = villageName.trim()
                        showAddDialog = false
                        pdfPicker.launch(arrayOf("application/pdf"))
                    }
                ) { Text("PDF चुनें") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("रद्द करें") } }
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

private fun readGroups(context: Context): List<EciVillageGroup> {
    val raw = context.getSharedPreferences("eci_voter_pdf_groups", Context.MODE_PRIVATE).getString("groups", null) ?: return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).map { i ->
            val obj = array.getJSONObject(i)
            val pdfArray = obj.optJSONArray("pdfs") ?: JSONArray()
            val pdfs = (0 until pdfArray.length()).map { j ->
                val pdf = pdfArray.getJSONObject(j)
                EciPdfItem(pdf.getString("uri"), pdf.getString("name"))
            }
            EciVillageGroup(obj.getString("name"), pdfs)
        }
    }.getOrDefault(emptyList())
}

private fun writeGroups(context: Context, groups: List<EciVillageGroup>) {
    val array = JSONArray()
    groups.forEach { group ->
        val pdfs = JSONArray()
        group.pdfs.forEach { pdf ->
            pdfs.put(JSONObject().put("uri", pdf.uri).put("name", pdf.name))
        }
        array.put(JSONObject().put("name", group.name).put("pdfs", pdfs))
    }
    context.getSharedPreferences("eci_voter_pdf_groups", Context.MODE_PRIVATE)
        .edit().putString("groups", array.toString()).apply()
}
