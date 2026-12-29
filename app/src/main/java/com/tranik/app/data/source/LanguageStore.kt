package com.tranik.app.data.source

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * زبان اپ.
 *
 * برخلاف بقیه‌ی تنظیمات در SharedPreferences ذخیره می‌شود، چون باید در
 * `attachBaseContext` (قبل از ساخته شدن UI و به‌صورت همگام) خوانده شود و
 * DataStore فقط async قابل خواندن است. این فایل تنها منبع «زبان» است.
 */
@Singleton
class LanguageStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    var code: String
        get() = read(context)
        set(value) = write(context, value)

    companion object {
        private const val PREFS = "taranik_locale"
        private const val KEY_LANGUAGE = "language"
        const val DEFAULT = "fa"

        fun read(context: Context): String =
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_LANGUAGE, DEFAULT) ?: DEFAULT

        fun write(context: Context, code: String) {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LANGUAGE, code)
                .apply()
        }
    }
}
