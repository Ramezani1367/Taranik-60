package com.tranik.app.util

import android.content.Context
import android.content.res.Configuration
import com.tranik.app.data.source.LanguageStore
import java.util.Locale

/** اعمال زبان اپ روی Context (بدون نیاز به AppCompat). */
object LocaleHelper {

    /**
     * کانتکستی با Locale خواسته‌شده می‌سازد تا `stringResource` منابع
     * `values-en` یا `values` (فارسی) را انتخاب کند.
     */
    fun wrap(base: Context, code: String): Context {
        val locale = Locale(if (code.isBlank()) LanguageStore.DEFAULT else code)
        Locale.setDefault(locale)

        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }

    fun wrap(base: Context): Context = wrap(base, LanguageStore.read(base))
}
