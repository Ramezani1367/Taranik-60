package com.tranik.app.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.tranik.app.data.model.LyricLine
import com.tranik.app.data.repository.LyricsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject

/** سرویس ترجمه‌ی قابل‌انتخاب (هر دو بدون نیاز به خرید API). */
enum class TranslationProvider(val id: String, val needsKey: Boolean) {
    MYMEMORY("mymemory", false),
    GOOGLE("google", false);

    companion object {
        fun fromId(id: String): TranslationProvider = entries.firstOrNull { it.id == id } ?: MYMEMORY
    }
}

data class TranslateState(
    val inputText: String = "",
    val result: String? = null,
    val sourceLang: String = "en",
    val targetLang: String = "fa",
    val isLoading: Boolean = false,
    /** پیشرفت ترجمه‌ی خط‌به‌خط (عدد ۰ تا ۱۰۰). */
    val progress: Int = 0,
    val error: String? = null,
    val history: List<TranslationEntry> = emptyList(),
    /** نتیجه‌ی ترجمه‌ی لیریک با حفظ زمان‌بندی (برای ذخیره به‌عنوان ترجمه). */
    val translatedLines: List<LyricLine> = emptyList(),
    val isSavingTranslation: Boolean = false,
    /** پیام نتیجهٔ ذخیرهٔ ترجمه (موفق یا خطا) — خالی یعنی کاری انجام نشده. */
    val translationSaveMessage: String? = null,
    val translationSaveOk: Boolean = false,
    /** کلید اختیاری سرویس ترجمه (از تنظیمات ذخیره می‌شود). */
    val apiKey: String = "",
    val apiKeyMessage: String? = null,
    val provider: TranslationProvider = TranslationProvider.MYMEMORY
)

data class TranslationEntry(
    val sourceText: String,
    val translatedText: String,
    val sourceLang: String,
    val targetLang: String,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * ترجمه از طریق سرویس MyMemory (بدون نیاز به کلید API).
 *
 * توجه: این سرویس هوش مصنوعی نیست و محدودیت تعداد کاراکتر در هر درخواست دارد؛
 * به همین دلیل متن طولانی/لیریک به‌صورت خط‌به‌خط ترجمه و زمان‌بندی آن حفظ می‌شود.
 */
@HiltViewModel
class TranslateViewModel @Inject constructor(
    private val lyricsRepository: LyricsRepository,
    private val gateway: com.tranik.app.data.util.MediaWriteGateway,
    private val settingsRepository: com.tranik.app.data.repository.SettingsRepository
) : BaseViewModel() {

    companion object {
        /** سقف امن کاراکتر برای هر درخواست (محدودیت MyMemory حدود ۵۰۰ است). */
        private const val MAX_CHUNK_CHARS = 450
        private const val MAX_LINES_PER_REQUEST = 500
    }

    private val _state = MutableStateFlow(TranslateState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            _state.update {
                it.copy(
                    apiKey = settings.translateApiKey,
                    provider = TranslationProvider.fromId(settings.translateProvider)
                )
            }
        }
    }

    fun setProvider(provider: TranslationProvider) {
        _state.update { it.copy(provider = provider, apiKeyMessage = null) }
        viewModelScope.launch { settingsRepository.saveTranslateProvider(provider.id) }
    }

    fun setApiKey(value: String) {
        _state.update { it.copy(apiKey = value, apiKeyMessage = null) }
    }

    /** ذخیرهٔ کلید (خالی = حذف). کلید اختیاری است؛ بدون آن هم ترجمه کار می‌کند. */
    fun saveApiKey() {
        val key = _state.value.apiKey.trim()
        viewModelScope.launch {
            settingsRepository.saveTranslateApiKey(key)
            _state.update {
                it.copy(
                    apiKey = key,
                    apiKeyMessage = if (key.isBlank()) "کلید حذف شد — ترجمه با سهمیهٔ مهمان ادامه می‌دهد." else "کلید ذخیره شد ✓"
                )
            }
        }
    }

    fun setInputText(text: String) {
        _state.update { it.copy(inputText = text, result = null, translatedLines = emptyList()) }
    }

    fun setSourceLang(lang: String) {
        _state.update { it.copy(sourceLang = lang) }
    }

    fun setTargetLang(lang: String) {
        _state.update { it.copy(targetLang = lang) }
    }

    fun swapLanguages() {
        _state.update {
            it.copy(
                sourceLang = it.targetLang,
                targetLang = it.sourceLang,
                result = null,
                translatedLines = emptyList(),
                inputText = it.result ?: it.inputText
            )
        }
    }

    fun clearResult() {
        _state.update { it.copy(result = null, translatedLines = emptyList(), progress = 0) }
    }

    fun translate() {
        val text = _state.value.inputText
        if (text.isBlank()) return

        val source = _state.value.sourceLang
        val target = _state.value.targetLang
        _state.update {
            it.copy(isLoading = true, error = null, result = null, progress = 0, translatedLines = emptyList())
        }

        viewModelScope.launch {
            try {
                val lrcLines = lyricsRepository.parseLrcText(text)
                val outcome = if (lrcLines.isNotEmpty()) {
                    // لیریک: هر خط جدا ترجمه می‌شود تا برچسب‌های زمانی حفظ شوند
                    translateLines(lrcLines.map { it.text }, source, target).let { translated ->
                        val lines = lrcLines.mapIndexed { i, line ->
                            line.withTranslation(translated.getOrElse(i) { "" })
                        }
                        val body = lines.joinToString("\n") { "[${it.lrcTimeTag}]${it.translation ?: it.text}" }
                        body to lines
                    }
                } else {
                    translateChunks(text, source, target).let { it to emptyList<LyricLine>() }
                }

                val (result, lines) = outcome
                _state.update {
                    it.copy(
                        isLoading = false,
                        progress = 100,
                        result = result,
                        translatedLines = lines,
                        history = listOf(
                            TranslationEntry(
                                sourceText = text.take(200),
                                translatedText = result.take(200),
                                sourceLang = source,
                                targetLang = target
                            )
                        ) + it.history.take(19)
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        progress = 0,
                        error = when (e) {
                            is java.io.IOException -> "خطا در اتصال اینترنت. اتصال خود را بررسی کنید."
                            else -> e.message ?: "خطا در ترجمه"
                        }
                    )
                }
            }
        }
    }

    /**
     * ذخیرهٔ ترجمه‌ها در فایل کمکی `name.tr.lrc` کنار آهنگ.
     * پلیر و کتابخانه همین فایل را می‌خوانند (جدا از LRC اصلی، تا فرمت استاندارد
     * خراب نشود). اگر اجازه لازم باشد پیام روشن می‌دهد.
     */
    fun saveTranslations(trackFilePath: String) {
        val lines = _state.value.translatedLines
        if (lines.isEmpty()) {
            _state.update { it.copy(translationSaveMessage = "اول متن لیریک‌دار را ترجمه کن.", translationSaveOk = false) }
            return
        }
        val content = lyricsRepository.buildTranslationContent(lines)
        if (content.isBlank()) {
            _state.update { it.copy(translationSaveMessage = "هیچ خط ترجمه‌شده‌ای برای ذخیره وجود ندارد.", translationSaveOk = false) }
            return
        }
        _state.update { it.copy(isSavingTranslation = true, translationSaveMessage = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val path = lyricsRepository.translationPath(trackFilePath)
            val message = when (val result = gateway.writeTextFile(path, content)) {
                is com.tranik.app.data.util.MediaWriteResult.Success -> "ترجمه ذخیره شد ✓ (${content.lines().size} خط)"
                is com.tranik.app.data.util.MediaWriteResult.NeedsConsent -> "اندروید اجازهٔ نوشتن روی این فایل را خواست؛ از صفحهٔ لایریک ذخیره کن تا اجازه بدهی."
                is com.tranik.app.data.util.MediaWriteResult.NeedsAllFilesAccess -> "برای نوشتن کنار این فایل، دسترسی «مدیریت همه فایل‌ها» لازم است."
                is com.tranik.app.data.util.MediaWriteResult.Failed -> "ذخیرهٔ ترجمه نشد: ${result.message}"
            }
            val ok = message.startsWith("ترجمه ذخیره شد")
            _state.update { it.copy(isSavingTranslation = false, translationSaveMessage = message, translationSaveOk = ok) }
        }
    }

    /** ترجمه‌ی خط‌به‌خط با گزارش پیشرفت. */
    private suspend fun translateLines(
        lines: List<String>,
        source: String,
        target: String
    ): List<String> {
        val limited = lines.take(MAX_LINES_PER_REQUEST)
        val out = mutableListOf<String>()
        limited.forEachIndexed { index, line ->
            if (line.isBlank()) {
                out += line
            } else {
                out += requestTranslation(line, source, target)
            }
            _state.update { it.copy(progress = ((index + 1) * 100) / limited.size) }
        }
        return out
    }

    /** ترجمه‌ی متن طولانی با تکه‌تکه کردن بر اساس سقف کاراکتر سرویس. */
    private suspend fun translateChunks(text: String, source: String, target: String): String {
        if (text.length <= MAX_CHUNK_CHARS) return requestTranslation(text, source, target)

        val chunks = splitIntoChunks(text, MAX_CHUNK_CHARS)
        val out = StringBuilder()
        chunks.forEachIndexed { index, chunk ->
            out.append(requestTranslation(chunk, source, target))
            if (index != chunks.lastIndex) out.append("\n")
            _state.update { it.copy(progress = ((index + 1) * 100) / chunks.size) }
        }
        return out.toString()
    }

    private fun splitIntoChunks(text: String, limit: Int): List<String> {
        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        text.lineSequence().forEach { line ->
            if (current.length + line.length + 1 > limit && current.isNotEmpty()) {
                chunks += current.toString()
                current.setLength(0)
            }
            current.append(line).append('\n')
        }
        if (current.isNotBlank()) chunks += current.toString().trimEnd()
        return chunks.ifEmpty { listOf(text) }
    }

    private suspend fun requestTranslation(text: String, source: String, target: String): String =
        withContext(Dispatchers.IO) {
            val query = URLEncoder.encode(text, "UTF-8")
            val pair = "$source|$target"
            val key = _state.value.apiKey.trim()
            val useGoogle = _state.value.provider == TranslationProvider.GOOGLE
            val url = if (useGoogle) {
                // پاسخ Google Translate وب (آرایه‌ی تودرتو) — بدون کلید
                URL("https://translate.googleapis.com/translate_a/single?client=gtx&sl=$source&tl=$target&dt=t&q=$query")
            } else {
                val keyParam = if (key.isNotBlank()) "&key=${URLEncoder.encode(key, "UTF-8")}" else ""
                URL("https://api.mymemory.translated.net/get?q=$query&langpair=$pair$keyParam")
            }
            val connection = url.openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = 10_000
                connection.readTimeout = 15_000
                connection.setRequestProperty("Accept", "application/json")

                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()

                if (code !in 200..299) {
                    throw java.io.IOException("خطای سرور: $code")
                }
                if (useGoogle) parseGoogleResponse(body) else parseTranslationResponse(body)
            } finally {
                connection.disconnect()
            }
        }

    /**
     * پاسخ سرویس وب گوگل: [[["سلام","hello",null,null,10]],null,"en",...]
     * همه‌ی قطعات ترجمه از آرایه‌ی اول به هم چسبانده می‌شوند.
     */
    private fun parseGoogleResponse(json: String): String {
        val root = org.json.JSONArray(json)
        val segments = root.optJSONArray(0) ?: throw IllegalStateException("پاسخ سرویس گوگل غیرمنتظره بود")
        val out = StringBuilder()
        for (i in 0 until segments.length()) {
            val part = segments.optJSONArray(i)?.optString(0).orEmpty()
            out.append(part)
        }
        val translated = out.toString().trim()
        if (translated.isBlank()) throw IllegalStateException("سرویس متن ترجمه‌شده را برنگرداند")
        return cleanMimeQuotedPrintable(translated)
    }

    /** پاسخ MyMemory: {"responseData":{"translatedText":"..."},"responseStatus":200} */
    private fun parseTranslationResponse(json: String): String {
        val root = JSONObject(json)
        val status = root.optInt("responseStatus", -1)
        if (status != -1 && status != 200) {
            throw IllegalStateException("پاسخ نامعتبر سرویس (status=$status)")
        }
        val translated = root.optJSONObject("responseData")?.optString("translatedText").orEmpty()
        if (translated.isBlank()) {
            throw IllegalStateException("سرویس متن ترجمه‌شده را برنگرداند")
        }
        // MyMemory گاهی متن را به‌صورت quoted-printable با برچسب MIME بازمی‌گرداند
        return cleanMimeQuotedPrintable(translated)
    }

    private fun cleanMimeQuotedPrintable(value: String): String {
        var text = value
        val matcher = Regex("""=\?UTF-8\?Q\?(.*?)\?=""", RegexOption.IGNORE_CASE).find(text)
        if (matcher != null) {
            val inner = matcher.groupValues[1]
                .replace("_", " ")
                .replace(Regex("""=([0-9A-Fa-f]{2})""")) { m ->
                    m.groupValues[1].toInt(16).toChar().toString()
                }
            text = text.replace(matcher.value, inner)
        }
        return text
    }

    override fun clearError() {
        _state.update { it.copy(error = null) }
    }
}
