package com.example.domain.spreadsheet

import android.util.Log
import com.example.domain.model.IncomingMessage
import com.example.utils.TextNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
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
    val mappingUsed: SpreadsheetMapping? = null,
    val isAmbiguous: Boolean = false,
    val ambiguousQuery: String? = null,
    val ambiguousCandidates: List<SpreadsheetLookupResult> = emptyList()
)

data class KnowledgeSpreadsheetStatus(
    val urlOrSource: String,
    val success: Boolean,
    val name: String? = null,
    val rowCount: Int = 0,
    val headers: List<String> = emptyList(),
    val errorMessage: String? = null
)

object SpreadsheetLookupService {

    private data class CachedSheet(
        val csvContent: String,
        val fetchedAtMs: Long,
        val sheetName: String? = null
    )

    private val multiSheetCache = ConcurrentHashMap<String, CachedSheet>()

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
        multiSheetCache.clear()
    }

    fun resolveGoogleSheetsCsvUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (!trimmed.contains("docs.google.com/spreadsheets")) return trimmed
        if (trimmed.contains("pub?output=csv") || trimmed.contains("export?format=csv")) return trimmed

        val sheetIdRegex = Regex("/d/([a-zA-Z0-9-_]+)")
        val match = sheetIdRegex.find(trimmed) ?: return trimmed
        val sheetId = match.groupValues[1]
        val gidMatch = Regex("[?&#]gid=(\\d+)").find(trimmed)
        val gidSuffix = if (gidMatch != null) "&gid=${gidMatch.groupValues[1]}" else ""
        return "https://docs.google.com/spreadsheets/d/$sheetId/export?format=csv$gidSuffix"
    }

    fun getCachedSpreadsheetName(urlOrSource: String): String? {
        val trimmed = urlOrSource.trim()
        if (trimmed.isBlank()) return null
        val fetchUrl = resolveGoogleSheetsCsvUrl(trimmed)
        return multiSheetCache[fetchUrl]?.sheetName
            ?: extractFilenameFromUrl(trimmed)
    }

    internal fun parseSpreadsheetNameFromContentDisposition(contentDisposition: String?): String? {
        if (contentDisposition.isNullOrBlank()) return null

        val utf8Match = Regex("""filename\*\s*=\s*(?:UTF-8|utf-8)''([^;\r\n]+)""")
            .find(contentDisposition)
        val rawName = if (utf8Match != null) {
            runCatching {
                java.net.URLDecoder.decode(utf8Match.groupValues[1].trim().removeSurrounding("\""), "UTF-8")
            }.getOrNull()
        } else {
            val quotedMatch = Regex("""filename\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
                .find(contentDisposition)
            val plainMatch = Regex("""filename\s*=\s*([^;\r\n]+)""", RegexOption.IGNORE_CASE)
                .find(contentDisposition)
            (quotedMatch?.groupValues?.get(1) ?: plainMatch?.groupValues?.get(1))?.trim()?.removeSurrounding("\"")
        }

        return cleanExtractedSpreadsheetName(rawName)
    }

    internal fun extractFilenameFromUrl(url: String): String? {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
            return null
        }
        return runCatching {
            val uri = java.net.URI(trimmed)
            val path = uri.path.orEmpty()
            val lastSegment = path.substringAfterLast('/').trim()
            if (lastSegment.endsWith(".csv", ignoreCase = true) ||
                lastSegment.endsWith(".tsv", ignoreCase = true) ||
                lastSegment.endsWith(".txt", ignoreCase = true)
            ) {
                val decoded = java.net.URLDecoder.decode(lastSegment, "UTF-8")
                cleanExtractedSpreadsheetName(decoded)
            } else {
                null
            }
        }.getOrNull()
    }

    internal fun parseTitleFromHtml(html: String?): String? {
        if (html.isNullOrBlank()) return null
        val match = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html) ?: return null
        val rawTitle = match.groupValues[1]
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("""&#(\d+);""")) { m ->
                m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
            }
            .replace(Regex("""\s+"""), " ")
            .trim()
        val stripped = rawTitle
            .replace(Regex("""\s*[-–—]\s*(?:Planilhas Google|Google Sheets|Google Drive)\s*$""", RegexOption.IGNORE_CASE), "")
            .trim()
        val lower = stripped.lowercase()
        if (stripped.isBlank() ||
            lower in setOf("google sheets", "planilhas google", "google drive", "sign in", "fazer login", "error", "erro")
        ) {
            return null
        }
        return stripped
    }

    internal fun cleanExtractedSpreadsheetName(rawName: String?): String? {
        if (rawName.isNullOrBlank()) return null
        var cleaned = rawName.trim()
            .replace(Regex("""\.(?:csv|tsv|txt)$""", RegexOption.IGNORE_CASE), "")
            .trim()

        // Remove sufixo padrão de aba (" - Página1" / " - Sheet1") preservando nomes customizados de abas
        val withoutDefaultTab = cleaned
            .replace(Regex("""\s+-\s+(?:P[áa]gina|Sheet)\s*1$""", RegexOption.IGNORE_CASE), "")
            .trim()
        if (withoutDefaultTab.isNotBlank()) {
            cleaned = withoutDefaultTab
        }

        val lower = cleaned.lowercase()
        if (cleaned.isBlank() || lower in setOf("export", "pub", "download", "spreadsheet", "sheet")) {
            return null
        }
        return cleaned
    }

    private fun fetchGoogleSheetsHtmlTitle(rawUrl: String): String? {
        if (!rawUrl.contains("docs.google.com/spreadsheets", ignoreCase = true)) return null
        val metadataUrl = when {
            rawUrl.contains("/spreadsheets/d/e/", ignoreCase = true) -> {
                rawUrl.replace(Regex("""pub\?.*$""", RegexOption.IGNORE_CASE), "pubhtml")
            }
            else -> {
                val sheetId = Regex("""/d/([a-zA-Z0-9-_]+)""").find(rawUrl)?.groupValues?.get(1) ?: return null
                "https://docs.google.com/spreadsheets/d/$sheetId/edit"
            }
        }
        return runCatching {
            val req = Request.Builder()
                .url(metadataUrl)
                .header("User-Agent", "WhatsBot-Android/1.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val html = resp.body?.string()?.take(16_384) ?: return@use null
                parseTitleFromHtml(html)
            }
        }.getOrNull()
    }

    suspend fun fetchSpreadsheetCsvStrict(
        urlOrContent: String,
        forceRefresh: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmed = urlOrContent.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Link da planilha vazio."))
        }

        // Raw CSV pasted directly
        if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
            if (trimmed.contains(",") || trimmed.contains(";") || trimmed.contains("\t") || trimmed.lines().size >= 2) {
                return@withContext Result.success(trimmed)
            }
            return@withContext Result.failure(IllegalArgumentException("Informe uma URL válida (https://...) ou cole o conteúdo CSV."))
        }

        val fetchUrl = resolveGoogleSheetsCsvUrl(trimmed)
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            val cached = multiSheetCache[fetchUrl]
            if (cached != null && (now - cached.fetchedAtMs < 45_000L)) {
                return@withContext Result.success(cached.csvContent)
            }
        }

        try {
            val request = Request.Builder()
                .url(fetchUrl)
                .header("User-Agent", "WhatsBot-Android/1.0")
                .build()
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        Exception("Erro HTTP ${response.code} ao acessar planilha. Verifique se o link está compartilhado como público.")
                    )
                }
                val lowerHead = body.take(400).lowercase()
                if (lowerHead.contains("<!doctype html") || lowerHead.contains("<html") || lowerHead.contains("accounts.google.com")) {
                    return@withContext Result.failure(
                        Exception("A planilha retornou uma página HTML/login. No Google Sheets, compartilhe como \"Qualquer pessoa com o link pode ver\".")
                    )
                }
                if (body.isBlank()) {
                    return@withContext Result.failure(Exception("A planilha retornou conteúdo vazio."))
                }
                val previousName = multiSheetCache[fetchUrl]?.sheetName
                val resolvedName = parseSpreadsheetNameFromContentDisposition(response.header("Content-Disposition"))
                    ?: previousName
                    ?: fetchGoogleSheetsHtmlTitle(trimmed)
                    ?: extractFilenameFromUrl(trimmed)
                multiSheetCache[fetchUrl] = CachedSheet(body, now, resolvedName)
                Result.success(body)
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Falha de rede ao buscar planilha.", e))
        }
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
        val fetchUrl = resolveGoogleSheetsCsvUrl(targetUrl)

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
                val lowerHead = body.take(300).lowercase()
                if (body.isNotBlank() && !lowerHead.contains("<html") && (body.contains(",") || body.contains(";"))) {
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

        // Prepara consultas candidatas: prioriza nome explicitamente pedido na mensagem antes do remetente
        val cleanedMessage = messageText
            .replace(Regex("(?i)qual\\s+(?:é|e)?\\s*(?:o\\s+|a\\s+|meu\\s+|minha\\s+)?(?:pin|c[oó]digo|id)(\\s+(?:de|do|da|dos|das))?"), "")
            .replace(Regex("(?i)\\b(?:meu|minha|ver|pegar|quero|preciso|manda|envia|qual)\\b"), "")
            .replace(Regex("(?i)\\b(?:pin|c[oó]digo|codigo)\\b"), "")
            .replace(Regex("[?!.,;:]+"), " ")
            .trim()
            .replace(Regex("(?i)^(?:de|do|da|dos|das|para|pra|o|a)\\s+"), "")
            .trim()

        val genericStopWords = setOf(
            "meu", "minha", "pin", "codigo", "id", "congregacao", "oi", "ola", "bom", "dia",
            "boa", "tarde", "noite", "favor", "por", "ajuda", "obrigado", "obrigada"
        )
        val cleanedNorm = TextNormalizer.normalize(cleanedMessage)
        val hasExplicitQueryInMsg = cleanedMessage.length >= 2 && cleanedNorm !in genericStopWords

        val candidateQueries = mutableListOf<String>()
        if (hasExplicitQueryInMsg) {
            candidateQueries.add(cleanedMessage)
        }
        if (senderName.isNotBlank() && !candidateQueries.any { it.equals(senderName.trim(), ignoreCase = true) }) {
            candidateQueries.add(senderName.trim())
        }
        if (messageText.isNotBlank() && !candidateQueries.any { it.equals(messageText.trim(), ignoreCase = true) }) {
            candidateQueries.add(messageText.trim())
        }

        val mappings = parseMappings(idColumn, resultColumn)

        fun buildMappingResult(m: MemberRow, mapping: SpreadsheetMapping): SpreadsheetLookupResult {
            val resultValues = mutableListOf<String>()
            for (tok in parseResultColumnList(mapping.resultColumns)) {
                val rIdx = getColumnIndex(tok, headers)
                if (rIdx != null) {
                    val rVal = m.parts.getOrNull(rIdx) ?: ""
                    if (rVal.isNotBlank() && !resultValues.contains(rVal)) resultValues.add(rVal)
                }
            }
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
            val cellVal = getColumnIndex(mapping.searchColumn, headers)
                ?.let { m.parts.getOrNull(it) }
                .orEmpty()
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

        fun findExactFullNameMatches(query: String): List<MemberRow> {
            val normQ = TextNormalizer.normalize(query)
            if (normQ.length < 3) return emptyList()
            return members.filter { m ->
                val normFull = TextNormalizer.normalize(m.fullName)
                val normInverted = TextNormalizer.normalize("${m.lastName} ${m.firstName}")
                val normComma = TextNormalizer.normalize("${m.lastName}, ${m.firstName}")
                normFull.isNotBlank() && (
                    normFull == normQ ||
                        normInverted == normQ ||
                        normComma == normQ ||
                        (normFull.contains(" ") && normQ.contains(normFull))
                    )
            }
        }

        // PRIORITY 1: Check user's configured search mappings (sem adivinhar quando houver múltiplos homônimos)
        for (query in candidateQueries) {
            val exactFull = findExactFullNameMatches(query)
            if (exactFull.size == 1) {
                val primaryMap = mappings.firstOrNull()
                return if (primaryMap != null) {
                    buildMappingResult(exactFull.first(), primaryMap)
                } else {
                    SpreadsheetLookupResult(found = false, congregacaoId = congregacaoId, pinCongregacao = pinCongregacao)
                }
            } else if (exactFull.size > 1) {
                val primaryMap = mappings.firstOrNull()
                val candidates = if (primaryMap != null) {
                    exactFull.map { buildMappingResult(it, primaryMap) }
                } else {
                    emptyList()
                }
                return SpreadsheetLookupResult(
                    found = false,
                    congregacaoId = congregacaoId,
                    pinCongregacao = pinCongregacao,
                    isAmbiguous = true,
                    ambiguousQuery = query,
                    ambiguousCandidates = candidates,
                    mappingUsed = primaryMap
                )
            }

            for (mapping in mappings) {
                if (mapping.searchColumn.isBlank()) continue
                val searchColIdx = getColumnIndex(mapping.searchColumn, headers) ?: continue

                val normQ = TextNormalizer.normalize(query)
                val digitsQ = query.filter { it.isDigit() }
                if (normQ.isBlank() && digitsQ.isBlank()) continue

                val exactCellMatches = mutableListOf<MemberRow>()
                val partialCellMatches = mutableListOf<MemberRow>()

                for (m in members) {
                    val cellVal = m.parts.getOrNull(searchColIdx) ?: ""
                    if (cellVal.isBlank()) continue

                    val normCell = TextNormalizer.normalize(cellVal)
                    val digitsCell = cellVal.filter { it.isDigit() }

                    val isExact = normCell.equals(normQ, ignoreCase = true) ||
                        (digitsCell.length >= 3 && digitsCell == digitsQ)
                    val isPartial = !isExact && (
                        (normQ.length >= 2 && normCell.contains(normQ)) ||
                            (normCell.length >= 3 && normQ.contains(normCell)) ||
                            (normCell.length >= 3 && normQ.split(" ").any { it == normCell })
                        )

                    if (isExact) {
                        exactCellMatches.add(m)
                    } else if (isPartial) {
                        partialCellMatches.add(m)
                    }
                }

                val effectiveMatches = if (exactCellMatches.isNotEmpty()) exactCellMatches else partialCellMatches
                if (effectiveMatches.size == 1) {
                    return buildMappingResult(effectiveMatches.first(), mapping)
                } else if (effectiveMatches.size > 1) {
                    return SpreadsheetLookupResult(
                        found = false,
                        congregacaoId = congregacaoId,
                        pinCongregacao = pinCongregacao,
                        isAmbiguous = true,
                        ambiguousQuery = query,
                        ambiguousCandidates = effectiveMatches.map { buildMappingResult(it, mapping) },
                        mappingUsed = mapping
                    )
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
        val exactFullSenderOrMsg = members.filter { m ->
            val normFull = TextNormalizer.normalize(m.fullName)
            val normInverted = TextNormalizer.normalize("${m.lastName} ${m.firstName}")
            val normComma = TextNormalizer.normalize("${m.lastName}, ${m.firstName}")

            (normFull.isNotBlank() && (normFull == normalizedSender || normalizedSender.contains(normFull) || normInverted == normalizedSender || normComma == normalizedSender)) ||
                (normFull.length > 3 && normalizedMsg.contains(normFull))
        }
        if (exactFullSenderOrMsg.size == 1) {
            return buildResult(exactFullSenderOrMsg.first(), "Correspondência exata por nome: ${exactFullSenderOrMsg.first().fullName}")
        } else if (exactFullSenderOrMsg.size > 1) {
            return SpreadsheetLookupResult(
                found = false,
                congregacaoId = congregacaoId,
                pinCongregacao = pinCongregacao,
                isAmbiguous = true,
                ambiguousQuery = senderName.ifBlank { messageText },
                ambiguousCandidates = exactFullSenderOrMsg.map { buildResult(it, "Múltiplas correspondências exatas") },
                mappingUsed = mappings.firstOrNull()
            )
        }

        // Match by First Name + Partial Last Name (sem adivinhar quando houver múltiplos homônimos)
        for (query in candidateQueries) {
            val normQuery = TextNormalizer.normalize(query)
            if (normQuery.length < 2) continue

            val exactFirstMatches = members.filter { m ->
                val normFirst = TextNormalizer.normalize(m.firstName)
                normFirst.length >= 2 && (normFirst == normQuery || normQuery.split(" ").any { it == normFirst })
            }
            if (exactFirstMatches.size == 1) {
                val best = exactFirstMatches.first()
                return buildResult(best, "Correspondência por primeiro nome: ${best.fullName}")
            } else if (exactFirstMatches.size > 1) {
                return SpreadsheetLookupResult(
                    found = false,
                    congregacaoId = congregacaoId,
                    pinCongregacao = pinCongregacao,
                    isAmbiguous = true,
                    ambiguousQuery = query,
                    ambiguousCandidates = exactFirstMatches.map { buildResult(it, "Homônimo: ${it.fullName}") },
                    mappingUsed = mappings.firstOrNull()
                )
            }

            val matchingMembers = members.filter { m ->
                val normFirst = TextNormalizer.normalize(m.firstName)
                val normLast = TextNormalizer.normalize(m.lastName)
                val normFull = TextNormalizer.normalize(m.fullName)

                normFull.contains(normQuery) || normQuery.contains(normFull) ||
                    (normFirst.length >= 3 && normQuery.contains(normFirst) && (normLast.isBlank() || normQuery.contains(normLast)))
            }

            if (matchingMembers.size == 1) {
                val best = matchingMembers.first()
                return buildResult(best, "Correspondência por aproximação: ${best.fullName}")
            } else if (matchingMembers.size > 1) {
                return SpreadsheetLookupResult(
                    found = false,
                    congregacaoId = congregacaoId,
                    pinCongregacao = pinCongregacao,
                    isAmbiguous = true,
                    ambiguousQuery = query,
                    ambiguousCandidates = matchingMembers.map { buildResult(it, "Homônimo: ${it.fullName}") },
                    mappingUsed = mappings.firstOrNull()
                )
            }
        }

        return SpreadsheetLookupResult(
            found = false,
            congregacaoId = congregacaoId,
            pinCongregacao = pinCongregacao,
            fullName = senderName.ifBlank { null }
        )
    }

    fun formatDisambiguationMessage(candidates: List<SpreadsheetLookupResult>): String {
        val listText = candidates.take(25).mapIndexed { index, item ->
            val displayName = item.fullName?.takeIf { it.isNotBlank() }
                ?: listOfNotNull(item.firstName, item.lastName)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .trim()
                    .ifBlank { "Opção ${index + 1}" }
            "${index + 1} - $displayName"
        }.joinToString("\n")
        return "Encontrei mais de uma pessoa com esse nome:\n\n$listText\n\nDigite o número correspondente à pessoa desejada."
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

    private fun detectCsvSeparator(csvText: String): Char {
        var inQuotes = false
        var tabs = 0
        var semis = 0
        var commas = 0
        val limit = minOf(csvText.length, 4000)
        var i = 0
        while (i < limit) {
            val ch = csvText[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < limit && csvText[i + 1] == '"') {
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                !inQuotes && ch == '\t' -> tabs++
                !inQuotes && ch == ';' -> semis++
                !inQuotes && ch == ',' -> commas++
            }
            i++
        }
        return when {
            tabs > semis && tabs > commas -> '\t'
            semis > commas -> ';'
            else -> ','
        }
    }

    private fun parseAllCsvRows(csvText: String, separator: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val currentCell = StringBuilder()
        var inQuotes = false
        var i = 0
        val len = csvText.length

        while (i < len) {
            val ch = csvText[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < len && csvText[i + 1] == '"') {
                        currentCell.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == separator && !inQuotes -> {
                    currentRow.add(currentCell.toString().trim())
                    currentCell.clear()
                }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (ch == '\r' && i + 1 < len && csvText[i + 1] == '\n') {
                        i++
                    }
                    currentRow.add(currentCell.toString().trim())
                    currentCell.clear()
                    if (currentRow.any { it.isNotBlank() }) {
                        rows.add(currentRow)
                    }
                    currentRow = mutableListOf()
                }
                else -> currentCell.append(ch)
            }
            i++
        }

        if (currentCell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentCell.toString().trim())
            if (currentRow.any { it.isNotBlank() }) {
                rows.add(currentRow)
            }
        }

        return rows
    }

    private fun parseTableRowsWithMetadata(csvText: String): Triple<List<String>, List<List<String>>, List<String>> {
        if (csvText.isBlank()) return Triple(emptyList(), emptyList(), emptyList())
        val sep = detectCsvSeparator(csvText)
        val parsed = parseAllCsvRows(csvText, sep)
        if (parsed.isEmpty()) return Triple(emptyList(), emptyList(), emptyList())

        var headerIdx = 0
        val firstRowNorm = TextNormalizer.normalize(parsed[0].joinToString(" "))
        val startsWithMetadata = firstRowNorm.contains("congregacao id") ||
            firstRowNorm.contains("pin da congregacao") ||
            firstRowNorm.contains("todos os grupos")

        if (startsWithMetadata) {
            for (i in 1 until minOf(parsed.size, 10)) {
                val hasHeaderCell = parsed[i].any { cell ->
                    val nc = TextNormalizer.normalize(cell).trim()
                    nc == "sobrenome" || nc == "primeiro nome"
                }
                if (hasHeaderCell) {
                    headerIdx = i
                    break
                }
            }
        }

        val metadataLines = if (headerIdx > 0) {
            parsed.take(headerIdx).mapNotNull { row ->
                val nonEmpty = row.map { it.trim() }.filter { it.isNotBlank() }
                if (nonEmpty.isEmpty()) null else nonEmpty.joinToString(": ")
            }
        } else {
            emptyList()
        }

        val headers = parsed[headerIdx].mapIndexed { idx, h -> h.ifBlank { "Coluna_${getColumnLetter(idx)}" } }
        val rows = parsed.drop(headerIdx + 1)
        return Triple(headers, rows, metadataLines)
    }

    private fun parseTableRows(csvText: String): Pair<List<String>, List<List<String>>> {
        val (headers, rows, _) = parseTableRowsWithMetadata(csvText)
        return headers to rows
    }

    suspend fun inspectKnowledgeSpreadsheets(urls: List<String>): List<KnowledgeSpreadsheetStatus> = withContext(Dispatchers.IO) {
        urls.map { it.trim() }.filter { it.isNotBlank() }.distinct().mapIndexed { index, url ->
            val res = fetchSpreadsheetCsvStrict(url, forceRefresh = true)
            res.fold(
                onSuccess = { csv ->
                    val (headers, rows) = parseTableRows(csv)
                    val resolvedName = getCachedSpreadsheetName(url)
                    KnowledgeSpreadsheetStatus(
                        urlOrSource = url,
                        success = true,
                        name = resolvedName,
                        rowCount = rows.size,
                        headers = headers.filter { it.isNotBlank() }
                    )
                },
                onFailure = { err ->
                    KnowledgeSpreadsheetStatus(
                        urlOrSource = url,
                        success = false,
                        name = getCachedSpreadsheetName(url),
                        errorMessage = err.localizedMessage ?: "Erro ao ler planilha."
                    )
                }
            )
        }
    }

    /**
     * Builds a compact, query-prioritized knowledge block from one or more configured spreadsheets
     * so the AI can answer using the user's main answers/FAQ tables.
     */
    suspend fun buildKnowledgeContextForAi(
        urls: List<String>,
        messageText: String,
        senderName: String? = null,
        extraSearchHint: String = ""
    ): String = withContext(Dispatchers.IO) {
        val cleanUrls = urls.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanUrls.isEmpty()) return@withContext ""

        val combinedQuery = listOf(messageText, senderName.orEmpty(), extraSearchHint)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        val queryTokens = TextNormalizer.normalize(combinedQuery)
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.length >= 3 }
            .distinct()

        val msgNorm = TextNormalizer.normalize(messageText)
        val msgTokens = msgNorm.split(Regex("\\s+")).map { it.trim() }.filter { it.length >= 2 }

        val sb = StringBuilder()
        sb.appendLine("PLANILHAS COM AS RESPOSTAS PRINCIPAIS (use estas informações como base principal e fiel ao responder):")

        var loadedCount = 0
        for ((index, url) in cleanUrls.withIndex()) {
            val csvRes = fetchSpreadsheetCsvStrict(url, forceRefresh = false)
            val csvText = csvRes.getOrNull() ?: continue
            val (headers, rows, metadataLines) = parseTableRowsWithMetadata(csvText)
            if (headers.isEmpty() && rows.isEmpty()) continue

            loadedCount++
            val sheetTitle = getCachedSpreadsheetName(url)?.takeIf { it.isNotBlank() } ?: "Planilha ${index + 1}"
            sb.appendLine()
            sb.appendLine("=== $sheetTitle (${headers.joinToString(" | ")}) ===")
            metadataLines.forEach { meta -> sb.appendLine(meta) }

            // Detecta se a mensagem pediu um primeiro nome que aparece repetido nesta planilha
            val firstNameColIdx = headers.indexOfFirst {
                val nh = TextNormalizer.normalize(it)
                nh.contains("primeiro") || nh == "nome"
            }
            val lastNameColIdx = headers.indexOfFirst {
                TextNormalizer.normalize(it).contains("sobrenome")
            }

            val duplicateAlertRows = mutableListOf<List<String>>()
            if (firstNameColIdx >= 0 && msgTokens.isNotEmpty()) {
                val matchedFullNames = mutableListOf<String>()
                var matchedTokenForAlert: String? = null

                for (token in msgTokens) {
                    if (token.length < 3 || token in setOf("pin", "qual", "para", "com", "nome", "codigo", "entrar", "quero", "preciso")) continue
                    val rowsWithFirstName = rows.filter { cells ->
                        val fn = TextNormalizer.normalize(cells.getOrNull(firstNameColIdx).orEmpty())
                        fn == token
                    }
                    if (rowsWithFirstName.size > 1) {
                        // Verifica se o usuário já especificou o sobrenome junto na mensagem
                        val narrowByFull = rowsWithFirstName.filter { cells ->
                            val fn = cells.getOrNull(firstNameColIdx).orEmpty().trim()
                            val ln = if (lastNameColIdx >= 0) cells.getOrNull(lastNameColIdx).orEmpty().trim() else ""
                            val normLn = TextNormalizer.normalize(ln)
                            normLn.isNotBlank() && msgNorm.contains(normLn)
                        }
                        if (narrowByFull.isEmpty()) {
                            matchedTokenForAlert = rowsWithFirstName.first().getOrNull(firstNameColIdx)?.trim() ?: token
                            duplicateAlertRows.addAll(rowsWithFirstName)
                            rowsWithFirstName.forEach { cells ->
                                val fn = cells.getOrNull(firstNameColIdx).orEmpty().trim()
                                val ln = if (lastNameColIdx >= 0) cells.getOrNull(lastNameColIdx).orEmpty().trim() else ""
                                val full = "$fn $ln".trim()
                                if (full.isNotBlank() && !matchedFullNames.contains(full)) {
                                    matchedFullNames.add(full)
                                }
                            }
                            break
                        }
                    }
                }

                if (matchedFullNames.size > 1 && matchedTokenForAlert != null) {
                    val numberedList = matchedFullNames.take(25).mapIndexed { i, n -> "${i + 1} - $n" }.joinToString("\n")
                    sb.appendLine("⚠️ ALERTA DE NOME REPETIDO PARA \"$matchedTokenForAlert\" (NÃO ADIVINHE!):")
                    sb.appendLine("Há ${matchedFullNames.size} pessoas com esse primeiro nome nesta planilha:")
                    sb.appendLine(numberedList)
                    sb.appendLine("OBRIGATÓRIO: Responda listando esses nomes completos numerados e peça para escolher o número correspondente, exatamente assim:")
                    sb.appendLine("Encontrei mais de uma pessoa com esse nome:\n$numberedList\nDigite o número correspondente à pessoa desejada.")
                }
            }

            // Score rows by keyword relevance so even large sheets surface exact matching answers
            val scoredRows = rows.mapIndexed { rowIdx, cells ->
                val joined = cells.joinToString(" ")
                val normRow = TextNormalizer.normalize(joined)
                val hits = queryTokens.count { token -> normRow.contains(token) }
                Triple(rowIdx, hits, cells)
            }

            val relevantRows = (duplicateAlertRows + scoredRows.filter { it.second > 0 }
                .sortedByDescending { it.second }
                .take(35)
                .map { it.third }).distinct()

            val topRows = if (relevantRows.size < 60) {
                val remainingQuota = 60 - relevantRows.size
                val relevantSet = relevantRows.toSet()
                rows.filterNot { it in relevantSet }.take(remainingQuota)
            } else {
                emptyList()
            }

            val selectedRows = relevantRows + topRows
            var charBudget = 6000
            for (cells in selectedRows) {
                val formattedPairs = cells.mapIndexedNotNull { colIdx, cell ->
                    val valTrim = cell.trim()
                    if (valTrim.isBlank()) null
                    else {
                        val h = headers.getOrElse(colIdx) { getColumnLetter(colIdx) }
                        "$h: $valTrim"
                    }
                }.joinToString(" | ")
                if (formattedPairs.isBlank()) continue
                if (charBudget - formattedPairs.length < 0) break
                sb.appendLine("- $formattedPairs")
                charBudget -= (formattedPairs.length + 3)
            }
            if (sb.length > 13_000) break
        }

        if (loadedCount == 0) "" else sb.toString().trim()
    }

    /**
     * Tries to resolve a person's real name from configured spreadsheets (or default directory)
     * when the incoming senderName is blank or just a phone number.
     */
    suspend fun resolvePersonNameFromSpreadsheets(
        senderName: String?,
        senderPhone: String?,
        urls: List<String>
    ): String? = withContext(Dispatchers.IO) {
        val rawDigits = listOfNotNull(senderPhone, senderName)
            .map { it.filter { ch -> ch.isDigit() } }
            .firstOrNull { it.length >= 8 }
            ?: return@withContext null

        val targetTail = rawDigits.takeLast(8)

        // Check user-configured spreadsheets first
        for (url in urls.map { it.trim() }.filter { it.isNotBlank() }.distinct()) {
            val csv = fetchSpreadsheetCsvStrict(url, forceRefresh = false).getOrNull() ?: continue
            val members = parseMembersFromCsv(csv)
            val found = findMemberByPhone(members, rawDigits)
            if (found != null && found.firstName.isNotBlank()) {
                return@withContext found.fullName.ifBlank { found.firstName }
            }
            val (headers, rows) = parseTableRows(csv)
            val nameColIdx = headers.indexOfFirst {
                val n = TextNormalizer.normalize(it)
                n == "nome" || n.contains("primeiro nome") || n.contains("nome completo")
            }
            if (nameColIdx >= 0) {
                for (row in rows) {
                    val rowDigitsMatch = row.any { cell ->
                        val d = cell.filter { it.isDigit() }
                        d.length >= 8 && d.endsWith(targetTail)
                    }
                    if (rowDigitsMatch) {
                        val resolved = row.getOrNull(nameColIdx)?.trim()
                        if (!resolved.isNullOrBlank()) return@withContext resolved
                    }
                }
            }
        }

        // Also check built-in member list by phone
        val defaultMembers = parseMembersFromCsv(DEFAULT_CONGREGATION_CSV)
        val defaultFound = findMemberByPhone(defaultMembers, rawDigits)
        if (defaultFound != null && defaultFound.firstName.isNotBlank()) {
            return@withContext defaultFound.fullName.ifBlank { defaultFound.firstName }
        }

        null
    }
}

