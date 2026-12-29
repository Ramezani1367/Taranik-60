package com.tranik.app.data.util

/**
 * بررسی کیفیت متن تگ‌ها (تشخیص تگ‌های «کثیف» که تبلیغ/لینک/برچسب نرم‌افزار رایت دارند).
 *
 * منطق به‌صورت مشترک بین شناساگر تگ‌های ID3 و لیست کتابخانه استفاده می‌شود تا
 * نتیجه‌ی «تمیز/کثیف» در همه‌جا یکسان باشد.
 */
object TextQuality {

    /** الگوهای نامطلوب؛ هر کدام فقط بخش مزاحم را حذف می‌کند. */
    private val patterns: List<Regex> = listOf(
        Regex("""\[[^\[\]]*\]"""),
        Regex("""\([^()]*\)"""),
        Regex("""https?://\S+""", RegexOption.IGNORE_CASE),
        Regex("""www\.\S+""", RegexOption.IGNORE_CASE),
        Regex("""\b\S+\.(?:com|net|org|ir|info|biz)\b""", RegexOption.IGNORE_CASE),
        Regex("""<[^<>]+>"""),
        Regex("""(?i)\b(?:added by|tagged by|ripped by|uploaded by)\b[^,;]*"""),
    )

    private val multiSpace = Regex("""\s{2,}""")

    /**
     * اگر متن الگوی نامطلوب داشت، نسخه‌ی پاک‌سازی‌شده برگردانده می‌شود؛
     * در غیر این صورت null (یعنی متن تمیز است).
     */
    fun cleanedIfDirty(value: String): String? {
        if (value.isBlank()) return null
        var cleaned = value
        var matched = false
        patterns.forEach { pattern ->
            if (pattern.containsMatchIn(cleaned)) {
                cleaned = pattern.replace(cleaned, " ")
                matched = true
            }
        }
        if (!matched) return null
        cleaned = multiSpace.replace(cleaned, " ").trim()
        return if (cleaned.isNotBlank() && cleaned != value) cleaned else null
    }

    /** آیا هیچ‌یک از مقادیر داده‌شده کثیف است؟ */
    fun isDirty(vararg values: String): Boolean =
        values.any { cleanedIfDirty(it) != null }
}
