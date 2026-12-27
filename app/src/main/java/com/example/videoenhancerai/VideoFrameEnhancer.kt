package com.example.videoenhancerai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import java.nio.FloatBuffer
import java.util.Collections

class VideoFrameEnhancer(context: Context, modelName: String = "realesrgan_lite.onnx") {

    private var ortEnv: OrtEnvironment? = null
    private var ortSession: OrtSession? = null
    private var isModelLoaded = false

    init {
        try {
            val modelBytes = context.assets.open(modelName).readBytes()
            ortEnv = OrtEnvironment.getEnvironment()
            val sessionOptions = OrtSession.SessionOptions().apply {
                addNnapi()
            }
            ortSession = ortEnv?.createSession(modelBytes, sessionOptions)
            isModelLoaded = true
        } catch (e: Exception) {
            e.printStackTrace()
            isModelLoaded = false
        }
    }

    fun enhanceFrame(inputBitmap: Bitmap): Bitmap {
        if (!isModelLoaded || ortEnv == null || ortSession == null) {
            return inputBitmap.copy(Bitmap.Config.ARGB_8888, true)
        }

        val width = inputBitmap.width
        val height = inputBitmap.height

        val floatBuffer = FloatBuffer.allocate(1 * 3 * height * width)
        val pixels = IntArray(width * height)
        inputBitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        for (i in 0 until height * width) {
            val pixel = pixels[i]
            floatBuffer.put(i, Color.red(pixel) / 255.0f)
            floatBuffer.put(height * width + i, Color.green(pixel) / 255.0f)
            floatBuffer.put(2 * height * width + i, Color.blue(pixel) / 255.0f)
        }

        val inputName = ortSession!!.inputNames.iterator().next()
        val shape = longArrayOf(1, 3, height.toLong(), width.toLong())
        val inputTensor = OnnxTensor.createTensor(ortEnv, floatBuffer, shape)

        val results = ortSession!!.run(Collections.singletonMap(inputName, inputTensor))
        @Suppress("UNCHECKED_CAST")
        val outputTensor = results[0].value as Array<Array<Array<FloatArray>>>

        val outHeight = outputTensor[0][0].size
        val outWidth = outputTensor[0][0][0].size
        val outPixels = IntArray(outHeight * outWidth)

        for (y in 0 until outHeight) {
            for (x in 0 until outWidth) {
                val r = (outputTensor[0][0][y][x].coerceIn(0f, 1f) * 255).toInt()
                val g = (outputTensor[0][1][y][x].coerceIn(0f, 1f) * 255).toInt()
                val b = (outputTensor[0][2][y][x].coerceIn(0f, 1f) * 255).toInt()
                outPixels[y * outWidth + x] = Color.rgb(r, g, b)
            }
        }

        inputTensor.close()
        results.close()

        val outputBitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        outputBitmap.setPixels(outPixels, 0, outWidth, 0, 0, outWidth, outHeight)
        return outputBitmap
    }

    fun close() {
        ortSession?.close()
        ortEnv?.close()
    }
}
