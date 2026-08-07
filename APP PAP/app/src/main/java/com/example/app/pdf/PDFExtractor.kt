package com.example.app.pdf

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.app.data.Address
import com.example.app.parser.AddressParser
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

class PDFExtractor(private val context: Context) {

    companion object {
        private const val TAG = "PDFExtractor"
    }

    init {
        PDFBoxResourceLoader.init(context)
    }

    suspend fun extractText(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "Starting PDF extraction from URI: $uri")

            val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
            if (inputStream == null) {
                Log.e(TAG, "Failed to open input stream")
                return@withContext Result.failure(Exception("Não foi possível abrir o arquivo PDF"))
            }

            val tempFile = File(context.cacheDir, "temp_pdf_${System.currentTimeMillis()}.pdf")

            inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            }

            Log.d(TAG, "Temp file created: ${tempFile.absolutePath}")

            val text = PDDocument.load(tempFile).use { document ->
                Log.d(TAG, "PDF loaded successfully. Pages: ${document.numberOfPages}")
                val stripper = PDFTextStripper()
                stripper.getText(document)
            }

            tempFile.delete()
            Log.d(TAG, "Extraction completed. Text length: ${text.length}")

            Result.success(text)
        } catch (e: Exception) {
            Log.e(TAG, "Error extracting PDF", e)
            Result.failure(Exception("Erro ao processar PDF: ${e.message}"))
        }
    }

    suspend fun extractTextByPage(uri: Uri): Result<List<String>> = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "Starting page-by-page extraction from URI: $uri")

            val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
            if (inputStream == null) {
                return@withContext Result.failure(Exception("Não foi possível abrir o arquivo PDF"))
            }

            val tempFile = File(context.cacheDir, "temp_pdf_${System.currentTimeMillis()}.pdf")

            inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            }

            val pages = PDDocument.load(tempFile).use { document ->
                val pagesList = mutableListOf<String>()
                val stripper = PDFTextStripper()

                for (pageNum in 1..document.numberOfPages) {
                    stripper.startPage = pageNum
                    stripper.endPage = pageNum
                    pagesList.add(stripper.getText(document))
                }

                pagesList
            }

            tempFile.delete()
            Log.d(TAG, "Page extraction completed. Total pages: ${pages.size}")

            Result.success(pages)
        } catch (e: Exception) {
            Log.e(TAG, "Error extracting PDF pages", e)
            Result.failure(Exception("Erro ao processar PDF: ${e.message}"))
        }
    }

    /** ✅ NOVO: extrai os Address com ordem + wiseLink via AddressParser */
    suspend fun extractAddresses(uri: Uri, sourceName: String): Result<List<Address>> =
        withContext(Dispatchers.IO) {
            try {
                val textResult = extractText(uri)
                if (textResult.isFailure) {
                    return@withContext Result.failure(
                        textResult.exceptionOrNull() ?: Exception("Erro ao ler PDF")
                    )
                }

                val parser = AddressParser()
                val addresses = parser.parseAddresses(
                    text = textResult.getOrThrow(),
                    source = sourceName
                )

                if (addresses.isEmpty()) {
                    Result.failure(Exception("Nenhum endereço encontrado no PDF"))
                } else {
                    Result.success(addresses.sortedBy { it.order })
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao extrair endereços do PDF", e)
                Result.failure(Exception("Erro ao extrair endereços: ${e.message}"))
            }
        }
}
