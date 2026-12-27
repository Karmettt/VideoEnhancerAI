package com.example.videoenhancerai

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var enhancer: VideoFrameEnhancer
    private lateinit var processor: VideoProcessor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enhancer = VideoFrameEnhancer(this)
        processor = VideoProcessor(this, enhancer)

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    VideoEnhancerScreen(processor)
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        enhancer.close()
    }
}

@Composable
fun VideoEnhancerScreen(processor: VideoProcessor) {
    var selectedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var statusText by remember { mutableStateOf("Pilih video untuk dijernihkan") }
    var resultPath by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        selectedVideoUri = uri
        resultPath = null
        statusText = if (uri != null) "Video siap diproses" else "Belum ada video dipilih"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = "AI Video Enhancer & Deblur", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = { videoPickerLauncher.launch("video/*") },
            enabled = !isProcessing
        ) {
            Text("Pilih Video dari Galeri")
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (selectedVideoUri != null) {
            Button(
                onClick = {
                    isProcessing = true
                    progress = 0f
                    scope.launch {
                        val result = processor.processVideoUri(
                            inputUri = selectedVideoUri!!,
                            onStatus = { status -> statusText = status },
                            onProgress = { p -> progress = p }
                        )
                        isProcessing = false
                        result.onSuccess { file ->
                            resultPath = file.absolutePath
                        }.onFailure { err ->
                            statusText = "Error: ${err.message}"
                        }
                    }
                },
                enabled = !isProcessing
            ) {
                Text("Mulai Jernihkan Video")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (isProcessing) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        Text(text = statusText)

        if (resultPath != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Disimpan di:\n$resultPath",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
