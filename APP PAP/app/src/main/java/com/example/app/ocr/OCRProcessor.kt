package com.example.app.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine
import kotlin.math.max
import kotlin.math.min

class OCRProcessor(private val context: Context) {

    companion object {
        private const val TAG = "OCRProcessor"
    }

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    private suspend fun processImage(image: InputImage): Text = suspendCoroutine { cont ->
        recognizer.process(image)
            .addOnSuccessListener { result -> cont.resume(result) }
            .addOnFailureListener { e -> cont.resumeWithException(e) }
    }

    suspend fun extractTextFromImage(bitmap: Bitmap): Result<String> {
        return try {
            Log.d(TAG, "Starting OCR processing (Bitmap)")

            // ✅ pré-processamento para etiquetas (tipo tua foto)
            val cropped = cropShipToArea(bitmap)
            val clean = enhanceForOcr(cropped)

            val image = InputImage.fromBitmap(clean, 0)
            val result = processImage(image)
            val text = result.text

            Log.d(TAG, "OCR completed. Text length: ${text.length}")

            if (text.isBlank()) Result.failure(Exception("Nenhum texto encontrado na imagem"))
            else Result.success(text)
        } catch (e: Exception) {
            Log.e(TAG, "OCR error (Bitmap)", e)
            Result.failure(Exception("Erro ao processar imagem: ${e.message}"))
        }
    }

    suspend fun extractTextFromUri(uri: Uri): Result<String> {
        return try {
            Log.d(TAG, "Starting OCR from URI: $uri")

            val bmp = loadBitmapFromUri(uri)
                ?: return Result.failure(Exception("Não consegui carregar a imagem."))

            extractTextFromImage(bmp)
        } catch (e: IOException) {
            Log.e(TAG, "Failed to load image", e)
            Result.failure(Exception("Erro ao carregar imagem: ${e.message}"))
        } catch (e: Exception) {
            Log.e(TAG, "OCR error (Uri)", e)
            Result.failure(Exception("Erro ao processar imagem: ${e.message}"))
        }
    }

    private fun loadBitmapFromUri(uri: Uri): Bitmap? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input)
            }
        } catch (e: Exception) {
            Log.e(TAG, "loadBitmapFromUri error", e)
            null
        }
    }

    /**
     * Crop aproximado do topo-esquerda onde geralmente está o "SHIP TO".
     * Ajuste se o teu enquadramento for diferente.
     */
    private fun cropShipToArea(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height

        val left = 0
        val top = 0
        val right = (w * 0.72).toInt()
        val bottom = (h * 0.55).toInt()

        val cw = max(1, right - left)
        val ch = max(1, bottom - top)
        return Bitmap.createBitmap(src, left, top, cw, ch)
    }

    /**
     * Grayscale + contraste + binarização simples.
     */
    private fun enhanceForOcr(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)

        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)

        var gMin = 255
        var gMax = 0
        val gVals = IntArray(px.size)

        for (i in px.indices) {
            val c = px[i]
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            val v = (0.299 * r + 0.587 * g + 0.114 * b).toInt().coerceIn(0, 255)
            gVals[i] = v
            if (v < gMin) gMin = v
            if (v > gMax) gMax = v
        }

        val range = max(1, gMax - gMin)
        val threshold = min(200, max(110, gMin + (range * 0.55).toInt()))

        val outPx = IntArray(w * h)
        for (i in gVals.indices) {
            val v = ((gVals[i] - gMin) * 255 / range).coerceIn(0, 255)
            val bw = if (v < threshold) 0 else 255
            outPx[i] = Color.rgb(bw, bw, bw)
        }

        out.setPixels(outPx, 0, w, 0, 0, w, h)
        return out
    }

    fun close() {
        recognizer.close()
    }
}