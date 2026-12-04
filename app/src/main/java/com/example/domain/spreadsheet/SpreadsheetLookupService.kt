package com.example.domain.spreadsheet

import android.util.Log
import com.example.domain.model.IncomingMessage
import com.example.utils.TextNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class SpreadsheetMapping(
    val searchColumn: String = "B",
    val resultColumns: String = "C, B"
)

data class SpreadsheetLookupResult(
    val found: Boolean,
    val matchedRow: Map<String, String>? = null,
    val pin: String? = null,
    val congregacaoId: String = "690-273-770",
    val pinCongregacao: String = "87825641",
    val firstName: String? = null,
    val lastName: String? = null,
    val fullName: String? = null,
    val rawDetails: String = "",
    val resultValue: String? = null,
    val columnValues: Map<String, String> = emptyMap(),
    val multipleResults: List<String> = emptyList(),
    val mappingUsed: SpreadsheetMapping? = null
)

object SpreadsheetLookupService {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    const val DEFAULT_SPREADSHEET_URL = "https://docs.google.com/spreadsheets/d/1CX18pTEcEnfw7MDV9xtfSnR9CgvmBl-B6jU5ow9_4Ro/edit?usp=drivesdk"

    // Default Congregation PIN CSV data provided by user (Sobrenome, Primeiro nome, PIN, Telefone)
    val DEFAULT_CONGREGATION_CSV = """
Congregação ID,690-273-770,,
PIN da congregação,87825641,,
Todos os grupos - Todos,,,
Sobrenome,Primeiro nome,PIN,Telefone
de Jesus,Alexandre,5437-0912,11 98524-2190
Bandeira,Aline,6741-1784,35 9155-1209
dos Santos,Ana Cristine,3699-9245,-
Avelar,Ana Paula,1968-5457,35 9157-5199
Hortolani,Ana Paula,7654-1983,35 9191-1812
Horácio,Antônio Carlos,9980-7325,35 9108-9435
Putini,Arlete,2313-0079,11 97731-5219
Dias,Averton,6047-6044,35991210466
Oliveira,Bianca,8532-4960,35 9915-1161
Batista,Carlos Eduardo,3417-3183,35 9113-3556
Santos,Celma,1213-4028,35 91003-8156
Moreira,Cibele,4978-0418,35 9961-2503
Bracchi,Claudia,7060-3323,35 9813-3755
Suéli,Claudinei,4661-9927,35 9167-7976
Nogueira,Clezia,3539-5463,35 9886-4483
Claudino,Conceição,2934-8969,35 9148-0304
dos Santos,Cristian,4683-3278,-
Claudino,Daiany,5200-5311,35 9741-8337
Araújo,Danilo,1839-3741,35 9131-6162
Dias,Denise,4256-7602,-
da Cruz,Diomar,8501-4808,11 97710-3139
Boiane,Divino,5414-6877,35 92002-9759
Cruz,Edson,5568-5991,35 9133-8235
Menge,Erik,9420-9594,-
Rocha,Fabio,6026-0072,35 9115-6461
Bandeira,Francisco,2674-3271,35 92002-3243
Divino,Gabriel,2524-7988,35 9230-5969
Ribeiro,Igor,7631-3253,35 9277-8987
Loguercio,Ivany,4143-8342,-
Beltran,Jani,1577-5085,-
Oliveira,João Lucas,4439-1019,-
Oliveira,Joel,8858-2654,35 91001-4246
Hortolani,José,9940-1649,-
Oliveira,José,9838-2702,-
Horácio,José,2152-1816,35 9236-7113
Lúcio,Josué,2616-6655,35 9215-8030
Oliveira,Juliano,9926-8799,35 9779-0920
Júnior,Juliano,7636-2350,35 9229-6281
Marangoni,Juliano,5063-6929,35 9203-9105
Silva,Lauan,9921-9901,-
da Silva,Leandra,5648-5938,-
da Silva,Leandro,7603-7656,19 99764-6014
Oliveira,Leonice,2355-8719,35 9190-3111
Suéli,Lilian,7831-8731,35 9936-6726
Silva,Lorena,9172-9213,-
Menge,Lourdes,6369-4218,35 9734-2453
de Andrade,Lucas,5382-1749,35 9116-4170
Menge,Luiz,5443-0578,35 9878-1577
Bandeira,Magna,8326-6588,35 9138-6642
Bracchi,Maniel,7842-1902,35 9991-9414
Cruz,Mara,8785-1957,11 97709-7599
Coimbra,Marcelino,8406-3785,35 9115-2414
Beltran,Marcelo,1135-0454,35 9125-3345
Paulino Silva,Marcia,9945-0637,35 9840-0040
Horácio,Marcia,3666-7610,35 9265-5624
Beltran,Marcia Cristina,7850-1338,35 9879-6959
Reginaldo,Margarete,4309-6625,35 92002-0799
Oliveira,Maria,7341-2943,35 9152-0730
Valério,Maria,6190-0468,35 9964-8273
Fernandes,Maria,5520-9961,-
Loguercio,Maria Cristina,4155-1701,35 9121-7589
Silva,Maria,8242-8767,35 8883-4937
Beltran,Maria Isabel,6901-3313,35 9121-4701
Dias,Maria Isabel,4561-5286,35 9827-5492
Silva,Maria Rosa,2072-2078,35 9196-2706
de Souza,Maria Zumira,4156-4673,35 9155-2031
Santos,Marilda,5449-3222,35 9761-2573
Leite,Marisa,6875-7291,35 9825-3710
Batista,Marlene,6936-5332,35 9167-3032
Menge,Marli,9181-0781,35 9117-3383
Araújo,Marli,1909-8799,35 9207-3006
Souza,Marly De Fátima,4841-0155,35 9153-8060
Suéli,Mercedes,8485-3698,35 9989-6805
Dias,Micaela,7656-0679,35991416521
Lucio,Milene,1447-3571,35 9138-6476
Ribeiro,Murilo,3254-1849,-
Valeriano,Odete,8033-5510,35 9145-9619
Reginaldo,Paola Gabrieli,6858-9763,-
Menge,Pedro,1314-0777,35 9131-4520
Leite,Rafael,7619-8857,35 9705-1094
Vasconcelo,Reginaldo,9950-8994,35 9131-5885
Souza,Rita de Cassia,9926-1106,35 9121-0915
Santos,Rita,4595-2118,-
dos Santos,Robson,9969-1473,35 9719-9099
Silva,Rogério,6482-8328,35 9165-6764
Horácio,Roseli,3814-9958,35 9 9275 3490
Oliveira,Samuel,4503-7438,35 9107-6929
Fernandes,Sandro,8460-8947,35 9765-3844
Almeida,Santina,3315-0704,-
Crescêncio,Sebastião,4488-7585,35 9272-8154
Horácio,Sebastião,5343-2036,35 9149-8557
Galdino,Sueli,4154-7178,35 9259-7820
Rocha,Susane,9278-4005,35 8851-2618
Castro,Suzete,4039-3216,34 9733-1874
Castro,Taciana,4044-4590,35 9929-5271
Dantas,Teresa Cristina,6265-2526,35 9989-2160
Machado,Teresa,5050-0118,-
Cruz,Thauane,7019-6796,35 91014-0198
Silva,Valeria,2557-6686,35 9708-3331
de Jesus,Vanira,6740-3938,11 99827-5778
Horácio,Viviane,1987-8468,35 9894-4178
Castro,Wagner,1283-2133,35 9177-4008
Ferreira,Abadia,8346-7108,-
Claudino,Adriano,9521-8741,35 9983-1917
Cunha,Amilton,9957-7046,35 9151-1735
Araújo,Célio,8601-9444,-
Avelino,Cleidiane,6704-9272,-
Moraes,Cristiano,4325-8168,35 9995-9977
Claudino,Eduardo,3179-9964,-
Moraes,Eliana,1343-4886,35 9809-7877
Fernandes,Emily,8540-7867,-
Batista,João Carlos,9706-6816,-
Marangoni,Lorena,8966-2044,5535984110114
Andrade,Rosálina,4679-6209,-
    """.trimIndent()

    private var cachedUrl: String = ""
    private var cachedCsvContent: String = ""
    private var lastFetchTime: Long = 0L

    fun invalidateCache() {
        cachedUrl = ""
        cachedCsvContent = ""
        lastFetchTime = 0L
    }

    /**
     * Resolves spreadsheet content from URL (or uses default congregation CSV)
     */
    suspend fun getSpreadsheetContent(urlOrContent: String): String = withContext(Dispatchers.IO) {
        val trimmed = urlOrContent.trim()
        val targetUrl = if (trimmed.isBlank() || trimmed.equals("DEFAULT", ignoreCase = true) || trimmed.contains("CONGREGAÇÃO") || trimmed.contains("CONGREGACAO")) {
            DEFAULT_SPREADSHEET_URL
        } else {
            trimmed
        }

        // Check if raw CSV text was pasted directly
        if (targetUrl.contains(",") || targetUrl.contains(";") || targetUrl.lines().size > 2) {
            if (!targetUrl.startsWith("http://", ignoreCase = true) && !targetUrl.startsWith("https://", ignoreCase = true)) {
                return@withContext targetUrl
            }
        }

        // It's a URL (Google Sheets or CSV)
        var fetchUrl = targetUrl
        if (fetchUrl.contains("docs.google.com/spreadsheets") && !fetchUrl.contains("pub?output=csv") && !fetchUrl.contains("export?format=csv")) {
            // Convert standard Google Sheets URL to CSV export link
            val sheetIdRegex = Regex("/d/([a-zA-Z0-9-_]+)")
            val match = sheetIdRegex.find(fetchUrl)
            if (match != null) {
                val sheetId = match.groupValues[1]
                fetchUrl = "https://docs.google.com/spreadsheets/d/$sheetId/export?format=csv"
            }
        }

        val now = System.currentTimeMillis()
        // Cache curto de 15 segundos para refletir alterações na planilha quase em tempo real
        if (fetchUrl == cachedUrl && cachedCsvContent.isNotBlank() && (now - lastFetchTime < 15_000)) {
            return@withContext cachedCsvContent
        }

        try {
            val request = Request.Builder().url(fetchUrl).build()
            val response = httpClient.newCall(request).execute()
            if (response.isSuccessful) {
                val body = response.body?.string() ?: ""
                if (body.isNotBlank() && (body.contains(",") || body.contains(";"))) {
                    cachedUrl = fetchUrl
                    cachedCsvContent = body
                    lastFetchTime = now
                    return@withContext body
                }
            }
        } catch (e: Exception) {
            Log.w("SpreadsheetLookup", "Falha ao buscar planilha online em $fetchUrl: ${e.message}. Usando dados de contingência.")
        }

        return@withContext DEFAULT_CONGREGATION_CSV
    }

    suspend fun getHeaders(urlOrContent: String): List<String> = withContext(Dispatchers.IO) {
        val csv = getSpreadsheetContent(urlOrContent)
        val lines = csv.lines().map { it.trim() }.filter { it.isNotBlank() }

        // Find the actual table header line (e.g. Sobrenome, Primeiro nome, PIN)
        for (i in lines.indices) {
            val line = lines[i]
            val normalized = TextNormalizer.normalize(line)
            // Skip metadata rows like Congregação ID or PIN da congregação
            if (normalized.startsWith("congregacao id") || normalized.startsWith("pin da congregacao") || normalized.startsWith("todos os grupos")) {
                continue
            }
            if ((normalized.contains("sobrenome") || normalized.contains("primeiro nome")) && (line.contains(",") || line.contains(";"))) {
                val separator = if (line.contains(";")) ";" else ","
                val headers = line.split(separator).map { it.trim().removeSurrounding("\"") }.filter { it.isNotBlank() }
                if (headers.isNotEmpty()) return@withContext headers
            }
        }
        // Fallback: look for line with multiple valid column names
        for (i in lines.indices) {
            val line = lines[i]
            val normalized = TextNormalizer.normalize(line)
            if (normalized.startsWith("congregacao id") || normalized.startsWith("pin da congregacao") || normalized.startsWith("todos os grupos")) {
                continue
            }
            if (line.contains(",") || line.contains(";")) {
                val separator = if (line.contains(";")) ";" else ","
                val headers = line.split(separator).map { it.trim().removeSurrounding("\"") }.filter { it.isNotBlank() }
                if (headers.size >= 2) return@withContext headers
            }
        }
        listOf("Sobrenome", "Primeiro nome", "PIN")
    }

    fun getColumnLetter(index: Int): String {
        var num = index + 1
        var result = ""
        while (num > 0) {
            val rem = (num - 1) % 26
            result = ('A'.code + rem).toChar() + result
            num = (num - 1) / 26
        }
        return result
    }

    fun parseColumnIndex(colIdentifier: String): Int? {
        val trimmed = colIdentifier.trim()
        if (trimmed.isEmpty()) return null
        val cleanLetter = trimmed.replace(Regex("(?i)^coluna\\s+|^col\\s+"), "").trim().uppercase()
        if (cleanLetter.isNotEmpty() && cleanLetter.all { it in 'A'..'Z' }) {
            var idx = 0
            for (char in cleanLetter) {
                idx = idx * 26 + (char - 'A' + 1)
            }
            return idx - 1
        }
        val num = cleanLetter.toIntOrNull()
        if (num != null && num >= 1) {
            return num - 1
        }
        return null
    }

    fun getColumnIndex(colIdentifier: String, headers: List<String>): Int? {
        val parsedLetterIdx = parseColumnIndex(colIdentifier)
        if (parsedLetterIdx != null) return parsedLetterIdx

        val trimmed = colIdentifier.trim()
        if (trimmed.isEmpty()) return null
        val normTarget = TextNormalizer.normalize(trimmed)
        for (i in headers.indices) {
            val normHeader = TextNormalizer.normalize(headers[i])
            if (normHeader.equals(normTarget, ignoreCase = true) ||
                normHeader.contains(normTarget) ||
                normTarget.contains(normHeader)) {
                return i
            }
        }
        return null
    }

    fun parseResultColumnList(resultColsStr: String): List<String> {
        return resultColsStr.split(Regex("[,;]|\\s+e\\s+|\\s+and\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    fun parseMappings(idColumnStr: String, resultColumnStr: String): List<SpreadsheetMapping> {
        val trimmedId = idColumnStr.trim()
        if (trimmedId.startsWith("[") && trimmedId.endsWith("]")) {
            try {
                val jsonArray = org.json.JSONArray(trimmedId)
                val list = mutableListOf<SpreadsheetMapping>()
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    list.add(
                        SpreadsheetMapping(
                            searchColumn = obj.optString("searchColumn", ""),
                            resultColumns = obj.optString("resultColumns", "")
                        )
                    )
                }
                if (list.isNotEmpty()) return list
            } catch (e: Exception) {
                // fallback
            }
        }

        if (trimmedId.contains("|")) {
            val searchCols = trimmedId.split("|").map { it.trim() }
            val resCols = resultColumnStr.split("|").map { it.trim() }
            return searchCols.mapIndexed { idx, sCol ->
                SpreadsheetMapping(
                    searchColumn = sCol,
                    resultColumns = resCols.getOrNull(idx) ?: ""
                )
            }
        }

        return listOf(
            SpreadsheetMapping(
                searchColumn = if (trimmedId.isNotBlank()) trimmedId else "B",
                resultColumns = if (resultColumnStr.isNotBlank()) resultColumnStr else "C, B"
            )
        )
    }

    fun encodeMappings(mappings: List<SpreadsheetMapping>): String {
        val jsonArray = org.json.JSONArray()
        for (m in mappings) {
            val obj = org.json.JSONObject()
            obj.put("searchColumn", m.searchColumn.trim())
            obj.put("resultColumns", m.resultColumns.trim())
            jsonArray.put(obj)
        }
        return jsonArray.toString()
    }

    /**
     * Looks up a contact in the spreadsheet data by sender name or query text.
     */
    suspend fun lookupMember(
        message: IncomingMessage,
        urlOrContent: String,
        idColumn: String = "",
        resultColumn: String = ""
    ): SpreadsheetLookupResult {
        val csv = getSpreadsheetContent(urlOrContent)
        return parseAndSearch(csv, message.senderName ?: "", message.text, idColumn, resultColumn)
    }

    /**
     * Parses CSV and searches for matching member record.
     */
    fun parseAndSearch(
        csvText: String,
        senderName: String,
        messageText: String,
        idColumn: String = "",
        resultColumn: String = ""
    ): SpreadsheetLookupResult {
        val lines = csvText.lines().map { it.trim() }.filter { it.isNotBlank() }

        var congregacaoId = "690-273-770"
        var pinCongregacao = "87825641"

        // Look for metadata rows
        for (line in lines.take(10)) {
            val normalized = TextNormalizer.normalize(line)
            if (normalized.contains("congregacao id")) {
                val parts = line.split(Regex("[,;\\t]")).map { it.trim() }.filter { it.isNotBlank() }
                for (part in parts) {
                    val idMatch = Regex("\\d{3}-\\d{3}-\\d{3}|\\d{6,12}").find(part)
                    if (idMatch != null) {
                        congregacaoId = idMatch.value
                    }
                }
            }
            if (normalized.contains("pin da congregacao") || normalized.contains("pin congregacao")) {
                val parts = line.split(Regex("[,;\\t]")).map { it.trim() }.filter { it.isNotBlank() }
                for (part in parts) {
                    val pinMatch = Regex("\\d{6,10}").find(part)
                    if (pinMatch != null) {
                        pinCongregacao = pinMatch.value
                    }
                }
            }
        }

        // Find header row (skipping metadata rows)
        var headerIndex = -1
        var headers: List<String> = emptyList()

        for (i in lines.indices) {
            val line = lines[i]
            val normalized = TextNormalizer.normalize(line)
            // Skip metadata rows
            if (normalized.startsWith("congregacao id") || normalized.startsWith("pin da congregacao") || normalized.startsWith("todos os grupos")) {
                continue
            }
            if ((normalized.contains("sobrenome") || normalized.contains("primeiro nome")) && (line.contains(",") || line.contains(";"))) {
                headerIndex = i
                val separator = if (line.contains(";")) ";" else ","
                headers = line.split(separator).map { it.trim().removeSurrounding("\"") }
                break
            }
        }

        if (headerIndex == -1) {
            for (i in lines.indices) {
                val line = lines[i]
                val normalized = TextNormalizer.normalize(line)
                if (normalized.startsWith("congregacao id") || normalized.startsWith("pin da congregacao") || normalized.startsWith("todos os grupos")) {
                    continue
                }
                if (line.contains(",") || line.contains(";")) {
                    headerIndex = i
                    val separator = if (line.contains(";")) ";" else ","
                    headers = line.split(separator).map { it.trim().removeSurrounding("\"") }
                    break
                }
            }
        }

        if (headerIndex == -1) {
            headers = listOf("Sobrenome", "Primeiro nome", "PIN")
            headerIndex = 0
        }

        data class MemberRow(
            val parts: List<String>,
            val lastName: String,
            val firstName: String,
            val pin: String,
            val byHeader: Map<String, String>,
            val byLetter: Map<String, String>,
            val fullName: String = "$firstName $lastName".trim()
        )

        val members = mutableListOf<MemberRow>()
        val separatorRegex = Regex("[,;\\t]")

        for (i in (headerIndex + 1) until lines.size) {
            val line = lines[i]
            val parts = line.split(separatorRegex).map { it.trim().removeSurrounding("\"") }
            if (parts.isNotEmpty()) {
                var lastName = ""
                var firstName = ""
                var pin = ""
                val headerMap = mutableMapOf<String, String>()
                val letterMap = mutableMapOf<String, String>()

                parts.forEachIndexed { idx, p ->
                    val letter = getColumnLetter(idx)
                    letterMap[letter] = p
                    val rawHName = headers.getOrNull(idx)?.trim()?.removeSurrounding("\"") ?: ""
                    val hName = if (rawHName.isNotBlank()) rawHName else "Coluna_$letter"
                    headerMap[hName] = p

                    val normH = TextNormalizer.normalize(hName)
                    when {
                        normH.contains("sobrenome") -> lastName = p
                        normH.contains("primeiro") || normH == "nome" -> firstName = p
                        normH.contains("pin") && !normH.contains("congregacao") -> pin = p
                    }
                }

                if (pin.isBlank() && parts.size >= 3) pin = parts[2]
                if (lastName.isBlank() && parts.isNotEmpty()) lastName = parts[0]
                if (firstName.isBlank() && parts.size > 1) firstName = parts[1]

                members.add(MemberRow(parts, lastName, firstName, pin, headerMap, letterMap))
            }
        }

        // Search candidate queries
        val candidateQueries = mutableListOf<String>()
        if (senderName.isNotBlank()) candidateQueries.add(senderName.trim())

        val cleanedMessage = messageText
            .replace(Regex("(?i)qual\\s+(é\\s+|e\\s+)?(o\\s+|meu\\s+)?pin(\\s+de|\\s+do|\\s+da)?"), "")
            .replace(Regex("(?i)meu\\s+pin"), "")
            .replace(Regex("(?i)ver\\s+pin"), "")
            .replace(Regex("(?i)pin"), "")
            .trim()

        if (cleanedMessage.isNotBlank()) candidateQueries.add(cleanedMessage)
        if (messageText.isNotBlank() && !candidateQueries.contains(messageText.trim())) {
            candidateQueries.add(messageText.trim())
        }

        val mappings = parseMappings(idColumn, resultColumn)

        // PRIORITY 1: Check user's configured search mappings (e.g. Busca B -> Resultado C e B; Busca A -> Resultado B)
        for (mapping in mappings) {
            if (mapping.searchColumn.isNotBlank()) {
                val searchColIdx = getColumnIndex(mapping.searchColumn, headers)
                if (searchColIdx != null) {
                    for (m in members) {
                        val cellVal = m.parts.getOrNull(searchColIdx) ?: ""
                        if (cellVal.isBlank()) continue

                        val normCell = TextNormalizer.normalize(cellVal)
                        val digitsCell = cellVal.filter { it.isDigit() }

                        val isMatch = candidateQueries.any { query ->
                            val normQ = TextNormalizer.normalize(query)
                            val digitsQ = query.filter { it.isDigit() }

                            normCell.equals(normQ, ignoreCase = true) ||
                            normCell.contains(normQ) ||
                            normQ.contains(normCell) ||
                            (digitsCell.length >= 3 && digitsCell == digitsQ) ||
                            (normCell.length >= 3 && normQ.split(" ").any { it == normCell })
                        }

                        if (isMatch) {
                            val resultValues = mutableListOf<String>()
                            // Collect from matched mapping
                            for (tok in parseResultColumnList(mapping.resultColumns)) {
                                val rIdx = getColumnIndex(tok, headers)
                                if (rIdx != null) {
                                    val rVal = m.parts.getOrNull(rIdx) ?: ""
                                    if (rVal.isNotBlank() && !resultValues.contains(rVal)) resultValues.add(rVal)
                                }
                            }
                            // Also collect from other configured mappings if present
                            for (otherMap in mappings) {
                                if (otherMap != mapping && otherMap.resultColumns.isNotBlank()) {
                                    for (tok in parseResultColumnList(otherMap.resultColumns)) {
                                        val rIdx = getColumnIndex(tok, headers)
                                        if (rIdx != null) {
                                            val rVal = m.parts.getOrNull(rIdx) ?: ""
                                            if (rVal.isNotBlank() && !resultValues.contains(rVal)) resultValues.add(rVal)
                                        }
                                    }
                                }
                            }

                            val combinedResult = if (resultValues.isNotEmpty()) {
                                resultValues.joinToString(", ")
                            } else {
                                cellVal
                            }

                            return SpreadsheetLookupResult(
                                found = true,
                                matchedRow = m.byHeader,
                                columnValues = m.byLetter,
                                multipleResults = resultValues,
                                resultValue = combinedResult,
                                pin = m.pin.ifBlank { combinedResult },
                                congregacaoId = congregacaoId,
                                pinCongregacao = pinCongregacao,
                                firstName = m.firstName,
                                lastName = m.lastName,
                                fullName = m.fullName.ifBlank { cellVal },
                                rawDetails = "Busca coluna ${mapping.searchColumn}: $combinedResult",
                                mappingUsed = mapping
                            )
                        }
                    }
                }
            }
        }

        // PRIORITY 2: Fallback to smart standard member lookup by name or PIN
        val normalizedSender = TextNormalizer.normalize(senderName)
        val normalizedMsg = TextNormalizer.normalize(messageText)

        fun buildResult(m: MemberRow, details: String): SpreadsheetLookupResult {
            val resultValues = mutableListOf<String>()
            for (map in mappings) {
                if (map.resultColumns.isNotBlank()) {
                    for (tok in parseResultColumnList(map.resultColumns)) {
                        val rIdx = getColumnIndex(tok, headers)
                        if (rIdx != null) {
                            val rVal = m.parts.getOrNull(rIdx) ?: ""
                            if (rVal.isNotBlank() && !resultValues.contains(rVal)) {
                                resultValues.add(rVal)
                            }
                        }
                    }
                }
            }

            val finalResultVal = if (resultValues.isNotEmpty()) {
                resultValues.joinToString(", ")
            } else if (resultColumn.isNotBlank() && m.byHeader.containsKey(resultColumn)) {
                m.byHeader[resultColumn] ?: m.pin
            } else {
                m.pin
            }

            return SpreadsheetLookupResult(
                found = true,
                matchedRow = m.byHeader,
                columnValues = m.byLetter,
                multipleResults = resultValues,
                pin = m.pin,
                congregacaoId = congregacaoId,
                pinCongregacao = pinCongregacao,
                firstName = m.firstName,
                lastName = m.lastName,
                fullName = m.fullName,
                rawDetails = details,
                resultValue = finalResultVal,
                mappingUsed = mappings.firstOrNull()
            )
        }

        // Exact match by Full Name or "LastName, FirstName"
        for (m in members) {
            val normFull = TextNormalizer.normalize(m.fullName)
            val normInverted = TextNormalizer.normalize("${m.lastName} ${m.firstName}")
            val normComma = TextNormalizer.normalize("${m.lastName}, ${m.firstName}")

            if (normFull.isNotBlank() && (normFull == normalizedSender || normalizedSender.contains(normFull) || normInverted == normalizedSender || normComma == normalizedSender)) {
                return buildResult(m, "Correspondência exata por nome: ${m.fullName}")
            }
        }

        // Search if member name is explicitly mentioned in message text
        for (m in members) {
            val normFull = TextNormalizer.normalize(m.fullName)
            if (normFull.length > 3 && normalizedMsg.contains(normFull)) {
                return buildResult(m, "Correspondência no texto da mensagem: ${m.fullName}")
            }
        }

        // Match by First Name + Partial Last Name
        for (query in candidateQueries) {
            val normQuery = TextNormalizer.normalize(query)
            val matchingMembers = members.filter { m ->
                val normFirst = TextNormalizer.normalize(m.firstName)
                val normLast = TextNormalizer.normalize(m.lastName)
                val normFull = TextNormalizer.normalize(m.fullName)

                normFull.contains(normQuery) || normQuery.contains(normFull) ||
                    (normFirst.length >= 3 && normQuery.contains(normFirst) && (normLast.isBlank() || normQuery.contains(normLast))) ||
                    (normFirst.length >= 3 && normQuery.split(" ").any { it == normFirst })
            }

            if (matchingMembers.isNotEmpty()) {
                val best = matchingMembers.first()
                return buildResult(best, "Correspondência por aproximação: ${best.fullName}")
            }
        }

        return SpreadsheetLookupResult(
            found = false,
            congregacaoId = congregacaoId,
            pinCongregacao = pinCongregacao,
            fullName = senderName.ifBlank { null }
        )
    }

    /**
     * Parses the CSV into a list of MemberRecords with Sobrenome, Primeiro nome, PIN, Telefone.
     */
    suspend fun parseAllMembers(urlOrContent: String): List<MemberRecord> {
        val csvText = getSpreadsheetContent(urlOrContent)
        return parseMembersFromCsv(csvText)
    }

    fun parseMembersFromCsv(csvText: String): List<MemberRecord> {
        val lines = csvText.lines().map { it.trim() }.filter { it.isNotBlank() }
        var congregacaoId = "ABC123"
        var pinCongregacao = "789456"

        for (line in lines.take(10)) {
            val normalized = TextNormalizer.normalize(line)
            if (normalized.contains("congregacao id")) {
                val parts = line.split(Regex("[,;\\t]")).map { it.trim() }.filter { it.isNotBlank() }
                for (part in parts) {
                    val idMatch = Regex("[a-zA-Z0-9]{3,}-[a-zA-Z0-9-]*|[a-zA-Z0-9]{5,}").find(part)
                    if (idMatch != null && !TextNormalizer.normalize(idMatch.value).contains("congregacao")) {
                        congregacaoId = idMatch.value
                    }
                }
            }
            if (normalized.contains("pin da congregacao") || normalized.contains("pin congregacao")) {
                val parts = line.split(Regex("[,;\\t]")).map { it.trim() }.filter { it.isNotBlank() }
                for (part in parts) {
                    val pinMatch = Regex("\\d{4,10}").find(part)
                    if (pinMatch != null) {
                        pinCongregacao = pinMatch.value
                    }
                }
            }
        }

        var headerIndex = -1
        var headers: List<String> = emptyList()

        for (i in lines.indices) {
            val line = lines[i]
            val normalized = TextNormalizer.normalize(line)
            if (normalized.startsWith("congregacao id") || normalized.startsWith("pin da congregacao") || normalized.startsWith("todos os grupos")) {
                continue
            }
            if ((normalized.contains("sobrenome") || normalized.contains("primeiro nome")) && (line.contains(",") || line.contains(";"))) {
                headerIndex = i
                val separator = if (line.contains(";")) ";" else ","
                headers = line.split(separator).map { it.trim().removeSurrounding("\"") }
                break
            }
        }

        if (headerIndex == -1) {
            headers = listOf("Sobrenome", "Primeiro nome", "PIN", "Telefone")
            headerIndex = 0
        }

        val separatorRegex = Regex("[,;\\t]")
        val result = mutableListOf<MemberRecord>()

        var lastNameIdx = -1
        var firstNameIdx = -1
        var pinIdx = -1
        var phoneIdx = -1

        headers.forEachIndexed { idx, h ->
            val norm = TextNormalizer.normalize(h)
            when {
                norm.contains("sobrenome") -> lastNameIdx = idx
                norm.contains("primeiro") || norm == "nome" -> firstNameIdx = idx
                norm.contains("pin") && !norm.contains("congregacao") -> pinIdx = idx
                norm.contains("telefone") || norm.contains("celular") || norm.contains("fone") || norm.contains("contato") -> phoneIdx = idx
            }
        }

        if (lastNameIdx == -1 && headers.isNotEmpty()) lastNameIdx = 0
        if (firstNameIdx == -1 && headers.size > 1) firstNameIdx = 1
        if (pinIdx == -1 && headers.size > 2) pinIdx = 2
        if (phoneIdx == -1 && headers.size > 3) phoneIdx = 3

        for (i in (headerIndex + 1) until lines.size) {
            val line = lines[i]
            val parts = line.split(separatorRegex).map { it.trim().removeSurrounding("\"") }
            if (parts.isNotEmpty()) {
                val lastName = parts.getOrNull(lastNameIdx)?.trim() ?: ""
                val firstName = parts.getOrNull(firstNameIdx)?.trim() ?: ""
                val pin = parts.getOrNull(pinIdx)?.trim() ?: ""
                val phone = parts.getOrNull(phoneIdx)?.trim() ?: ""

                if (firstName.isNotBlank() || lastName.isNotBlank() || pin.isNotBlank() || phone.isNotBlank()) {
                    result.add(
                        MemberRecord(
                            lastName = lastName,
                            firstName = firstName,
                            pin = pin,
                            phone = phone,
                            congregacaoId = congregacaoId,
                            pinCongregacao = pinCongregacao
                        )
                    )
                }
            }
        }

        return result
    }

    /**
     * Finds a member by phone number (matches digits with or without country code 55).
     */
    fun findMemberByPhone(members: List<MemberRecord>, rawPhone: String): MemberRecord? {
        val targetDigits = rawPhone.filter { it.isDigit() }
        if (targetDigits.isBlank()) return null

        // Try exact digits match
        val exact = members.find {
            val d = it.phone.filter { char -> char.isDigit() }
            d.isNotBlank() && d == targetDigits
        }
        if (exact != null) return exact

        // Try matching with/without Brazilian country code (55)
        val targetWithout55 = if (targetDigits.startsWith("55") && targetDigits.length >= 12) targetDigits.substring(2) else targetDigits
        val targetWith55 = if (!targetDigits.startsWith("55")) "55$targetDigits" else targetDigits

        return members.find { member ->
            val memberDigits = member.phone.filter { it.isDigit() }
            if (memberDigits.isBlank()) false
            else {
                val memberWithout55 = if (memberDigits.startsWith("55") && memberDigits.length >= 12) memberDigits.substring(2) else memberDigits
                val memberWith55 = if (!memberDigits.startsWith("55")) "55$memberDigits" else memberDigits

                if (memberDigits == targetDigits ||
                    memberWithout55 == targetWithout55 ||
                    memberWith55 == targetWith55) {
                    return@find true
                }

                // Compatibilidade com números com e sem 9º dígito no Brasil:
                // Compara os últimos 8 dígitos quando o DDD é compatível
                if (memberWithout55.length >= 8 && targetWithout55.length >= 8) {
                    val m8 = memberWithout55.takeLast(8)
                    val t8 = targetWithout55.takeLast(8)
                    if (m8 == t8) {
                        val mDdd = if (memberWithout55.length >= 10) memberWithout55.substring(0, 2) else ""
                        val tDdd = if (targetWithout55.length >= 10) targetWithout55.substring(0, 2) else ""
                        if (mDdd.isNotBlank() && tDdd.isNotBlank()) {
                            if (mDdd == tDdd) return@find true
                        } else {
                            return@find true
                        }
                    }
                }

                (targetWithout55.length >= 8 && memberWithout55.endsWith(targetWithout55)) ||
                (memberWithout55.length >= 8 && targetWithout55.endsWith(memberWithout55))
            }
        }
    }

    /**
     * Searches members by name (First Name or Full Name or Last Name).
     */
    fun searchMembersByName(members: List<MemberRecord>, nameQuery: String): List<MemberRecord> {
        val queryNorm = TextNormalizer.normalize(nameQuery).trim()
        if (queryNorm.isBlank()) return emptyList()

        val exactMatches = members.filter {
            val firstNorm = TextNormalizer.normalize(it.firstName)
            val fullNorm = TextNormalizer.normalize(it.fullName)
            firstNorm.equals(queryNorm, ignoreCase = true) || fullNorm.equals(queryNorm, ignoreCase = true)
        }
        if (exactMatches.isNotEmpty()) return exactMatches

        val partialMatches = members.filter {
            val firstNorm = TextNormalizer.normalize(it.firstName)
            val lastNorm = TextNormalizer.normalize(it.lastName)
            val fullNorm = TextNormalizer.normalize(it.fullName)

            firstNorm.contains(queryNorm) ||
            fullNorm.contains(queryNorm) ||
            queryNorm.contains(firstNorm) ||
            (lastNorm.isNotBlank() && lastNorm.contains(queryNorm))
        }
        return partialMatches
    }
}

