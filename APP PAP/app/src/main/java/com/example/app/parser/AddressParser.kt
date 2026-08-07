package com.example.app.parser

import com.example.app.data.Address
import com.example.app.data.Contact
import java.util.UUID
import java.util.regex.Pattern

class AddressParser {

    companion object {
        // Aceita também variações comuns do OCR, vamos normalizar depois
        private val POSTAL_CODE_STRICT = Pattern.compile("\\b\\d{4}-\\d{3}\\b")
        private val POSTAL_CODE_LOOSE = Pattern.compile("\\b\\d{4}[-\\s\\.]?\\d{3}\\b")

        private val PHONE_PATTERNS = listOf(
            Pattern.compile("\\b(\\+351\\s?)?[29]\\d{2}\\s?\\d{3}\\s?\\d{3}\\b"),
            Pattern.compile("\\b(\\+351\\s?)?[29]\\d{8}\\b")
        )

        private val EMAIL_PATTERN = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}")

        private val STREET_KEYWORDS = listOf(
            "Rua", "Avenida", "Av\\.", "Av", "Travessa", "Tv\\.", "Tv",
            "Largo", "Praça", "Estrada", "Calçada", "Alameda",
            "R\\.", "R", "Praceta", "Rotunda", "Urbanização", "Urb\\."
        )

        // Complementos comuns em PT
        private val COMPLEMENT_KEYWORDS = listOf(
            "Nº", "No", "N°", "Nr", "Num", "Número", "Lote", "Lt", "Loteamento",
            "Andar", "Piso", "R/C", "RC", "Rés-do-chão", "Rch",
            "Apto", "Apart", "Apartamento", "Ap\\.", "Ap",
            "Fracção", "Fração", "Fr", "Fr\\.",
            "Bloco", "Bl", "Bl\\.",
            "Porta", "Pta", "Pta\\.",
            "Loja", "Sala", "Edif", "Edif\\.", "Edificio", "Edifício"
        )

        // Linhas que não devem virar "nome"
        private val BAD_NAME_KEYWORDS = listOf(
            "PORTUGAL", "CTT", "CORREIOS", "EXPEDI", "ENCOMENDA", "DESTINAT",
            "REMET", "ORIGEM", "PESO", "CODIGO", "CÓDIGO", "TRACK", "REFER",
            "ENVIO", "ENTREGA", "MORADA", "ADDRESS", "ZIP", "POSTAL"
        )
    }

    fun parseAddresses(text: String, source: String = ""): List<Address> {
        val cleanedLines = text
            .lines()
            .map { normalizeLine(it) }
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val addresses = mutableListOf<Address>()
        var i = 0
        var orderCounter = 1

        while (i < cleanedLines.size) {
            val postalIdx = findPostalCodeLine(cleanedLines, i)
            if (postalIdx != -1) {
                val addr = extractAddress(cleanedLines, postalIdx, source)

                val isValid = addr.postalCode.isNotBlank() && addr.street.isNotBlank()
                if (isValid) {
                    addresses.add(
                        addr.copy(
                            order = orderCounter++,
                            wazeLink = addr.wazeLink.ifBlank { addr.generateWazeLink() }
                        )
                    )
                }
                i = postalIdx + 1
            } else {
                i++
            }
        }

        return addresses
    }

    private fun findPostalCodeLine(lines: List<String>, startIndex: Int): Int {
        val end = minOf(startIndex + 12, lines.size)
        for (i in startIndex until end) {
            if (POSTAL_CODE_LOOSE.matcher(lines[i]).find()) return i
        }
        return -1
    }

    private fun extractAddress(lines: List<String>, postalCodeLine: Int, source: String): Address {
        val startLine = maxOf(0, postalCodeLine - 7)
        val endLine = minOf(lines.size - 1, postalCodeLine + 4)

        var name = ""
        var street = ""
        var postalCode = ""
        var city = ""

        val phones = mutableListOf<String>()
        val emails = mutableListOf<String>()

        // 1) Primeiro: pega postal e cidade
        run {
            val line = lines[postalCodeLine]
            val normalizedPostal = extractPostalFromLine(line)
            if (normalizedPostal != null) {
                postalCode = normalizedPostal
                city = line.replaceFirst(normalizedPostal, "").trim()

                // Se cidade ficou vazia ou curta, tenta próxima linha
                if (city.isBlank() || city.length <= 2) {
                    val next = lines.getOrNull(postalCodeLine + 1)?.trim().orEmpty()
                    if (next.isNotBlank() && !looksLikeStreet(next) && !isContactLine(next) && !POSTAL_CODE_LOOSE.matcher(next).find()) {
                        city = next
                    }
                }
            }
        }

        // 2) Busca rua e nome nas linhas acima
        for (i in startLine..endLine) {
            val line = lines[i].trim()
            if (line.isBlank()) continue

            // telefones/emails em qualquer linha
            PHONE_PATTERNS.forEach { p ->
                val m = p.matcher(line)
                while (m.find()) phones.add(m.group().replace("\\s".toRegex(), ""))
            }
            val em = EMAIL_PATTERN.matcher(line)
            while (em.find()) emails.add(em.group())

            // Nome e rua só antes do postal
            if (i >= postalCodeLine) continue

            // Rua: pega primeira linha que pareça rua e tenta juntar complementos/quebras
            if (street.isBlank() && looksLikeStreet(line)) {
                street = buildStreet(lines, i, postalCodeLine)
                continue
            }

            // Nome: primeira linha "boa" acima do postal, evitando lixo
            if (name.isBlank() && isGoodNameLine(line)) {
                name = line
            }
        }

        // Se não achou rua mas achou algo com número e palavra de via em outra forma
        if (street.isBlank()) {
            street = fallbackStreet(lines, startLine, postalCodeLine)
        }

        // Normaliza cidade (limpa pontuação e excesso)
        city = city.replace(Regex("[^\\p{L}\\s-]"), " ").replace(Regex("\\s{2,}"), " ").trim()

        return Address(
            id = UUID.randomUUID().toString(),
            name = name,
            street = street,
            postalCode = postalCode,
            city = city,
            phone = phones.firstOrNull().orEmpty(),
            email = emails.firstOrNull().orEmpty(),
            extractedFrom = source
        )
    }

    // Junta linha de rua + complementos em 1–3 linhas seguintes (até antes do postal)
    private fun buildStreet(lines: List<String>, streetIdx: Int, postalIdx: Int): String {
        val parts = mutableListOf<String>()
        parts.add(lines[streetIdx].trim())

        // tenta juntar até 2 linhas seguintes
        for (k in 1..2) {
            val idx = streetIdx + k
            if (idx >= postalIdx) break
            val next = lines.getOrNull(idx)?.trim().orEmpty()
            if (next.isBlank()) continue
            if (POSTAL_CODE_LOOSE.matcher(next).find()) break
            if (isContactLine(next)) break

            // Heurísticas pra juntar:
            // - complemento típico (nº, lote, andar, apto...)
            // - linha curta
            // - contém dígitos (porta/número)
            // - começa com "Nº"/"Lote"/"Andar"/etc
            val join =
                looksLikeComplement(next) ||
                        (next.length <= 28) ||
                        next.any { it.isDigit() }

            // Evita juntar se a próxima linha for claramente um "nome" grande
            val avoid = isGoodNameLine(next) && next.length > 18 && !looksLikeComplement(next)

            if (join && !avoid) {
                parts.add(next)
            } else {
                // se não juntou, para cedo pra não puxar coisa errada
                break
            }
        }

        return parts.joinToString(" ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

    // Fallback: se OCR não trouxe palavra-chave de rua, tenta achar linha com número e palavras comuns
    private fun fallbackStreet(lines: List<String>, start: Int, postalIdx: Int): String {
        for (i in postalIdx - 1 downTo start) {
            val line = lines[i].trim()
            if (line.isBlank()) continue
            if (isContactLine(line)) continue
            if (POSTAL_CODE_LOOSE.matcher(line).find()) continue

            // Linha com número e tamanho razoável pode ser rua
            if (line.any { it.isDigit() } && line.length in 6..60) {
                // tenta juntar complemento abaixo (ex: "12" em linha seguinte)
                val maybe = buildStreet(lines, i, postalIdx)
                if (maybe.length >= 6) return maybe
            }
        }
        return ""
    }

    private fun looksLikeStreet(line: String): Boolean {
        return STREET_KEYWORDS.any { kw ->
            // kw pode ter ponto/regex, então usa Regex
            Regex("\\b$kw\\b", RegexOption.IGNORE_CASE).containsMatchIn(line)
        }
    }

    private fun looksLikeComplement(line: String): Boolean {
        val trimmed = line.trim()
        val upper = trimmed.uppercase()

        if (COMPLEMENT_KEYWORDS.any { kw ->
                upper.contains(kw.uppercase())
            }) return true

        // Exemplos: "12", "12A", "RC", "R/C", "3º Dto", "2 ESQ"
        val simpleNumberish = Regex("^\\d{1,4}[A-Za-z]?\$").matches(trimmed)
        val floorDoor = Regex("^(R/C|RC|\\d{1,2}º?\\s*(ESQ|DTO|DT|DIREITO|ESQUERDO)?).*", RegexOption.IGNORE_CASE).matches(trimmed)

        return simpleNumberish || floorDoor
    }

    private fun isContactLine(line: String): Boolean {
        return PHONE_PATTERNS.any { it.matcher(line).find() } || EMAIL_PATTERN.matcher(line).find()
    }

    private fun isGoodNameLine(line: String): Boolean {
        val s = line.trim()
        if (s.length < 3) return false
        if (POSTAL_CODE_LOOSE.matcher(s).find()) return false
        if (looksLikeStreet(s)) return false
        if (isContactLine(s)) return false

        val upper = s.uppercase()
        if (BAD_NAME_KEYWORDS.any { upper.contains(it) }) return false

        // Evita linhas muito numéricas
        val digitCount = s.count { it.isDigit() }
        if (digitCount >= 4) return false

        return true
    }

    // Extrai e normaliza código postal mesmo se OCR vier "2350 483" ou "2350.483"
    private fun extractPostalFromLine(line: String): String? {
        // já normaliza confusões comuns perto de números
        val fixed = fixOcrDigitConfusions(line)

        // primeiro tenta strict
        val strict = POSTAL_CODE_STRICT.matcher(fixed)
        if (strict.find()) return strict.group()

        // tenta loose e converte para xxxx-xxx
        val loose = POSTAL_CODE_LOOSE.matcher(fixed)
        if (loose.find()) {
            val raw = loose.group() // ex: "2350 483" ou "2350.483" ou "2350483"
            val digits = raw.filter { it.isDigit() }
            if (digits.length == 7) {
                return digits.substring(0, 4) + "-" + digits.substring(4, 7)
            }
        }

        // tenta corrigir caso OCR trocou 'B' por '8' etc (já filtrando dígitos)
        val digitsOnly = fixed.filter { it.isDigit() }
        if (digitsOnly.length >= 7) {
            val first7 = digitsOnly.take(7)
            return first7.substring(0, 4) + "-" + first7.substring(4, 7)
        }

        return null
    }

    // Limpa e normaliza linha (sem destruir o conteúdo)
    private fun normalizeLine(line: String): String {
        var s = line

        // remove caracteres muito “sujos” de OCR, mas mantém letras/números básicos
        s = s.replace(Regex("[•·●♦►■]"), " ")
        s = s.replace(Regex("[|]"), " ")
        s = s.replace(Regex("\\s{2,}"), " ")

        // normaliza confusões O/0 e I/1 perto de números
        s = fixOcrDigitConfusions(s)

        // normaliza separadores do postal (mais tarde extraímos)
        s = s.replace(Regex("(\\d{4})[\\s\\.](\\d{3})"), "$1-$2")

        return s.trim()
    }

    // Conserta trocas comuns do OCR, mas só em contexto numérico
    private fun fixOcrDigitConfusions(input: String): String {
        var s = input

        // O -> 0 quando colado em dígitos (ex: "23O0" -> "2300")
        s = s.replace(Regex("(?<=\\d)O(?=\\d)", RegexOption.IGNORE_CASE), "0")

        // I/l -> 1 quando colado em dígitos (ex: "12I" -> "121" ou "1l2" -> "112")
        s = s.replace(Regex("(?<=\\d)[Il](?=\\d)"), "1")

        // B -> 8 quando em meio numérico (às vezes OCR troca)
        s = s.replace(Regex("(?<=\\d)B(?=\\d)", RegexOption.IGNORE_CASE), "8")

        return s
    }

    fun extractContacts(text: String): List<Contact> {
        val contacts = mutableListOf<Contact>()
        val lines = text.lines()

        lines.forEach { line ->
            val norm = normalizeLine(line)

            val phones = mutableListOf<String>()
            val emails = mutableListOf<String>()

            PHONE_PATTERNS.forEach { pattern ->
                val matcher = pattern.matcher(norm)
                while (matcher.find()) {
                    phones.add(matcher.group().replace("\\s".toRegex(), ""))
                }
            }

            val emailMatcher = EMAIL_PATTERN.matcher(norm)
            while (emailMatcher.find()) emails.add(emailMatcher.group())

            if (phones.isNotEmpty() || emails.isNotEmpty()) {
                contacts.add(Contact(phone = phones.firstOrNull().orEmpty(), email = emails.firstOrNull().orEmpty()))
            }
        }

        return contacts.distinctBy { it.phone to it.email }
    }
}