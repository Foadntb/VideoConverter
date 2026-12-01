package com.example.videoconverter

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.arthenica.ffmpegkit.FFmpegKit

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                HomeScreen()
            }
        }
    }
}

@Composable
fun HomeScreen() {
    val context = LocalContext.current

    var inputUri by remember { mutableStateOf<Uri?>(null) }
    var inputName by remember { mutableStateOf<String?>(null) }
    var formatIndex by remember { mutableIntStateOf(0) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var status by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }

    val format = FORMATS[formatIndex]

    val pickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            inputUri = uri
            inputName = queryDisplayName(context, uri)
            status = ""
        }
    }

    val saveContract = remember(format.mime) {
        ActivityResultContracts.CreateDocument(format.mime)
    }
    val saveLauncher = rememberLauncherForActivityResult(saveContract) { outUri: Uri? ->
        val inUri = inputUri
        if (outUri != null && inUri != null) {
            running = true
            progress = null
            status = "Converting..."
            Converter.convert(
                context = context,
                input = inUri,
                output = outUri,
                format = format,
                onProgress = { p -> progress = p },
                onDone = { msg ->
                    running = false
                    progress = null
                    status = msg
                }
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.Start
    ) {
        Text("Video Converter", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(24.dp))

        Button(onClick = { pickLauncher.launch("video/*") }, enabled = !running) {
            Text("Select video")
        }
        inputName?.let {
            Text("Selected: $it", modifier = Modifier.padding(top = 8.dp))
        }

        Spacer(Modifier.height(24.dp))
        Text("Output format", style = MaterialTheme.typography.titleMedium)
        FORMATS.forEachIndexed { i, f ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !running) { formatIndex = i },
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = i == formatIndex,
                    onClick = { formatIndex = i },
                    enabled = !running
                )
                Text(f.label)
            }
        }

        Spacer(Modifier.height(24.dp))
        val suggestedName = (inputName ?: "video").substringBeforeLast('.') + "_converted." + format.ext
        Button(
            onClick = { saveLauncher.launch(suggestedName) },
            enabled = inputUri != null && !running
        ) {
            Text("Convert")
        }

        if (running) {
            Spacer(Modifier.height(16.dp))
            val p = progress
            if (p != null) {
                LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { FFmpegKit.cancel() }) {
                Text("Cancel")
            }
        }

        if (status.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(status)
        }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String {
    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && c.moveToFirst()) return c.getString(idx)
    }
    return uri.lastPathSegment ?: "video"
}
