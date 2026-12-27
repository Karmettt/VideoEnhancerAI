package com.example.videoenhancerai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.arthenica.ffmpegkit.FFmpegKit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class VideoProcessor(private val context: Context, private val enhancer: VideoFrameEnhancer) {

    suspend fun processVideoUri(
        inputUri: Uri,
        onStatus: (String) -> Unit,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val workDir = File(context.cacheDir, "video_work_${System.currentTimeMillis()}").apply { mkdirs() }
            val inputVideoFile = File(workDir, "input.mp4")

            onStatus("Menyiapkan video...")
            context.contentResolver.openInputStream(inputUri)?.use { input ->
                FileOutputStream(inputVideoFile).use { output -> input.copyTo(output) }
            } ?: return@withContext Result.failure(Exception("Gagal membaca file video"))

            val rawFramesDir = File(workDir, "raw_frames").apply { mkdirs() }
            val enhancedFramesDir = File(workDir, "enhanced_frames").apply { mkdirs() }

            onStatus("Mengekstrak frame video...")
            val extractCmd = "-i \"${inputVideoFile.absolutePath}\" \"${rawFramesDir.absolutePath}/frame_%05d.png\""
            FFmpegKit.execute(extractCmd)

            val frameFiles = rawFramesDir.listFiles()?.sortedBy { it.name }
                ?: return@withContext Result.failure(Exception("Tidak ada frame yang ditemukan"))
            val totalFrames = frameFiles.size

            frameFiles.forEachIndexed { index, file ->
                onStatus("Memperjelas frame ${index + 1} / $totalFrames...")
                val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                if (bitmap != null) {
                    val enhanced = enhancer.enhanceFrame(bitmap)
                    val outFile = File(enhancedFramesDir, file.name)
                    FileOutputStream(outFile).use { out ->
                        enhanced.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    bitmap.recycle()
                    enhanced.recycle()
                }
                onProgress((index + 1).toFloat() / totalFrames.toFloat())
            }

            onStatus("Menyusun ulang video...")
            val outputFile = File(context.getExternalFilesDir(null), "Enhanced_${System.currentTimeMillis()}.mp4")
            val mergeCmd = "-framerate 30 -i \"${enhancedFramesDir.absolutePath}/frame_%05d.png\" " +
                    "-i \"${inputVideoFile.absolutePath}\" -map 0:v:0 -map 1:a? " +
                    "-c:v libx264 -pix_fmt yuv420p -c:a copy \"${outputFile.absolutePath}\""
            FFmpegKit.execute(mergeCmd)

            workDir.deleteRecursively()
            onStatus("Selesai!")
            Result.success(outputFile)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
