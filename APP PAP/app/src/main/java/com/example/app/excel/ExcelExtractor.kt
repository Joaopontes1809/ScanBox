package com.example.app.excel

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.app.data.entity.AddressEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

class ExcelExtractor(private val context: Context) {

    companion object {
        private const val TAG = "ExcelExtractor"
    }

    suspend fun extractAddresses(uri: Uri, sourceName: String): Result<List<AddressEntity>> =
        withContext(Dispatchers.IO) {
            try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: return@withContext Result.failure(Exception("Não foi possível abrir o Excel"))

                val tempFile = File(context.cacheDir, "temp_${System.currentTimeMillis()}.xlsx")
                input.use { inp ->
                    FileOutputStream(tempFile).use { out -> inp.copyTo(out) }
                }

                val zip = ZipFile(tempFile)
                val sharedStrings = readSharedStrings(zip)

                val sheetEntry = zip.getEntry("xl/worksheets/sheet1.xml")
                    ?: run {
                        zip.close()
                        tempFile.delete()
                        return@withContext Result.failure(Exception("sheet1.xml não encontrado"))
                    }

                val parser = XmlPullParserFactory.newInstance().newPullParser()
                parser.setInput(zip.getInputStream(sheetEntry), null)

                var event = parser.eventType
                var rowIndex = 0

                // colIndex -> valor
                val rowMap = mutableMapOf<Int, String>()

                // colunas achadas pelo header
                var colPreDriver = -1
                var colLabel = -1
                var colBarcode = -1
                var colCompany = -1
                var colAddressClaim = -1
                var colLastmilePostal = -1
                var colLocationLast = -1
                var colOrderStatus = -1

                val results = mutableListOf<AddressEntity>()
                var orderCounter = 1

                // leitura de célula
                var currentCellCol = -1
                var currentCellType: String? = null
                var readingV = false
                var readingInlineT = false
                var cellRawValue = ""

                fun normHeader(s: String): String =
                    s.lowercase()
                        .replace(Regex("""[^a-z0-9]+"""), " ")
                        .trim()
                        .replace(Regex("\\s+"), " ")

                fun normalizeText(s: String): String =
                    s.replace("\n", " ")
                        .replace(Regex("\\s+"), " ")
                        .trim()

                fun parseLatLng(input: String): Pair<Double?, Double?> {
                    val t = normalizeText(input)
                    if (t.isBlank()) return null to null

                    val nums = Regex("""-?\d+(?:[.,]\d+)?""")
                        .findAll(t)
                        .map { it.value.replace(',', '.').toDoubleOrNull() }
                        .filterNotNull()
                        .toList()

                    val lat = nums.getOrNull(0)?.takeIf { it in -90.0..90.0 }
                    val lng = nums.getOrNull(1)?.takeIf { it in -180.0..180.0 }
                    return lat to lng
                }

                fun stableId(vararg parts: String): String {
                    val raw = parts.joinToString("|") { normalizeText(it) }
                    val digest = MessageDigest.getInstance("SHA-256")
                        .digest(raw.toByteArray(Charsets.UTF_8))
                    return digest.joinToString("") { "%02x".format(it) }
                }

                fun findCol(headers: Map<Int, String>, vararg candidates: String): Int {
                    val cands = candidates.map { normHeader(it) }
                    return headers.entries.firstOrNull { (_, h) ->
                        cands.any { cand -> h == cand || h.startsWith(cand) || h.contains(cand) }
                    }?.key ?: -1
                }

                fun parseCxNumber(labelValue: String): Int {
                    // No print: Label = 1,2,3...
                    return normalizeText(labelValue).toIntOrNull() ?: 0
                }

                fun finalizeRow() {
                    if (rowIndex == 1) {
                        val headers = rowMap.entries.associate { (col, value) -> col to normHeader(value) }

                        colPreDriver = findCol(headers, "Pre Driver", "Driver", "PreDriver")
                        colLabel = findCol(headers, "Label")
                        colBarcode = findCol(headers, "Barcode")
                        colCompany = findCol(headers, "Company")
                        colAddressClaim = findCol(headers, "Address Claim", "Address Claims", "Address")
                        colLastmilePostal = findCol(headers, "Lastmile Postal", "Lastmile Postal Code", "Postal", "Postal Code")
                        colLocationLast = findCol(headers, "Location - Last", "Location Last", "Location")
                        colOrderStatus = findCol(headers, "Order Status", "Status")

                        if (colAddressClaim == -1 || colLastmilePostal == -1) {
                            throw Exception("Não encontrei as colunas 'Address Claim' e/ou 'Lastmile Postal'.")
                        }
                    } else if (rowIndex > 1) {
                        val preDriver = if (colPreDriver >= 0) normalizeText(rowMap[colPreDriver].orEmpty()) else ""
                        val label = if (colLabel >= 0) normalizeText(rowMap[colLabel].orEmpty()) else ""
                        val barcode = if (colBarcode >= 0) normalizeText(rowMap[colBarcode].orEmpty()) else ""
                        val company = if (colCompany >= 0) normalizeText(rowMap[colCompany].orEmpty()) else ""
                        val street = normalizeText(rowMap[colAddressClaim].orEmpty())
                        val postal = normalizeText(rowMap[colLastmilePostal].orEmpty())
                        val loc = if (colLocationLast >= 0) normalizeText(rowMap[colLocationLast].orEmpty()) else ""
                        val statusRaw = if (colOrderStatus >= 0) normalizeText(rowMap[colOrderStatus].orEmpty()) else ""

                        if (street.isBlank()) {
                            rowMap.clear()
                            return
                        }

                        val (lat, lng) = parseLatLng(loc)

                        val cxNumber = parseCxNumber(label)
                        val name = company.ifBlank { preDriver.ifBlank { "Sem nome" } }
                        val status = statusRaw.ifBlank { "pending" }

                        // ID estável (evita duplicar se importar o mesmo excel de novo)
                        val id = stableId(barcode, label, postal, street)

                        results.add(
                            AddressEntity(
                                id = id,
                                cxNumber = cxNumber,
                                name = name,
                                street = street,
                                postalCode = postal,
                                city = "",          // teu excel não tem city separada
                                phone = null,
                                email = null,
                                lat = lat,
                                lng = lng,
                                status = status,
                                order = orderCounter++,
                                extractedFrom = sourceName,
                                deliveryDate = null
                                // createdAt vai automático
                            )
                        )
                    }

                    rowMap.clear()
                }

                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> {
                            when (parser.name) {
                                "row" -> {
                                    rowIndex++
                                    rowMap.clear()
                                }

                                "c" -> {
                                    val ref = parser.getAttributeValue(null, "r") ?: ""
                                    currentCellCol = colIndexFromRef(ref)
                                    currentCellType = parser.getAttributeValue(null, "t")
                                    cellRawValue = ""
                                    readingV = false
                                    readingInlineT = false
                                }

                                "v" -> readingV = true

                                "t" -> if (currentCellType == "inlineStr") readingInlineT = true
                            }
                        }

                        XmlPullParser.TEXT -> {
                            if (readingV || readingInlineT) cellRawValue += parser.text ?: ""
                        }

                        XmlPullParser.END_TAG -> {
                            when (parser.name) {
                                "v" -> readingV = false
                                "t" -> readingInlineT = false

                                "c" -> {
                                    val value = decodeCellValue(
                                        raw = cellRawValue.trim(),
                                        type = currentCellType,
                                        sharedStrings = sharedStrings
                                    )
                                    if (currentCellCol >= 0) rowMap[currentCellCol] = value

                                    currentCellCol = -1
                                    currentCellType = null
                                    cellRawValue = ""
                                }

                                "row" -> finalizeRow()
                            }
                        }
                    }
                    event = parser.next()
                }

                zip.close()
                tempFile.delete()

                val deduped = results.distinctBy { it.id }
                if (deduped.isEmpty()) Result.failure(Exception("Nenhum endereço encontrado no Excel"))
                else Result.success(deduped)

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao processar Excel", e)
                Result.failure(Exception("Erro ao processar Excel: ${e.message}"))
            }
        }

    private fun readSharedStrings(zip: ZipFile): List<String> {
        val entry = zip.getEntry("xl/sharedStrings.xml") ?: return emptyList()

        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(zip.getInputStream(entry), null)

        val list = mutableListOf<String>()
        var event = parser.eventType
        var inT = false
        var current = StringBuilder()

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "si") current = StringBuilder()
                    if (parser.name == "t") inT = true
                }

                XmlPullParser.TEXT -> if (inT) current.append(parser.text ?: "")

                XmlPullParser.END_TAG -> {
                    if (parser.name == "t") inT = false
                    if (parser.name == "si") list.add(current.toString())
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun decodeCellValue(raw: String, type: String?, sharedStrings: List<String>): String {
        if (raw.isEmpty()) return ""
        return when (type) {
            "s" -> {
                val idx = raw.toIntOrNull()
                if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else raw
            }
            "inlineStr" -> raw
            else -> raw
        }
    }

    // Ex: "C12" -> 2 ; "AA5" -> 26
    private fun colIndexFromRef(ref: String): Int {
        if (ref.isBlank()) return -1
        val letters = ref.takeWhile { it.isLetter() }.uppercase()
        if (letters.isBlank()) return -1

        var result = 0
        for (ch in letters) result = result * 26 + (ch - 'A' + 1)
        return result - 1
    }
}
