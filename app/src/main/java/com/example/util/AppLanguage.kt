package com.example.util

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale

enum class AppLanguage(
    val code: String,
    val englishName: String,
    val nativeName: String,
    val isRtl: Boolean
) {
    ENGLISH("en", "English", "English", isRtl = false),
    URDU("ur", "Urdu", "اردو", isRtl = true);

    val locale: Locale
        get() = Locale.forLanguageTag(code)

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

object LocaleHelper {
    // Unicode Left-to-Right Isolate markers keep prices, SKUs, invoice codes, and phone numbers
    // strictly readable inside Right-to-Left Urdu sentences and tables.
    private const val LRI = "\u2066"
    private const val PDI = "\u2069"

    fun ltr(value: String): String = if (value.isEmpty()) value else "$LRI$value$PDI"

    /**
     * Syncs the selected language with Android 13+ (API 33) system per-app language settings
     * without requiring AppCompatActivity or extra dependencies.
     */
    fun syncSystemPerAppLocale(context: Context, language: AppLanguage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            if (localeManager != null) {
                val target = LocaleList.forLanguageTags(language.code)
                if (localeManager.applicationLocales.toLanguageTags() != target.toLanguageTags()) {
                    localeManager.applicationLocales = target
                }
            }
        }
    }

    /**
     * Reads Android 13+ OS per-app locale if the user changed it in Android Settings.
     */
    fun readSystemPerAppLocale(context: Context): AppLanguage? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val tags = localeManager?.applicationLocales?.toLanguageTags().orEmpty()
            if (tags.startsWith("ur")) return AppLanguage.URDU
            if (tags.startsWith("en")) return AppLanguage.ENGLISH
        }
        return null
    }

    fun createLocalizedContext(base: Context, language: AppLanguage): Context {
        val locale = language.locale
        val config = Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        return base.createConfigurationContext(config)
    }
}

/**
 * Provides localized Context, Configuration, and LayoutDirection (LTR/RTL)
 * immediately to the entire Compose hierarchy on API 24–37+.
 */
@Composable
fun ProvideAppLanguage(
    language: AppLanguage,
    content: @Composable () -> Unit
) {
    val baseContext = LocalContext.current
    val localizedContext = remember(baseContext, language) {
        LocaleHelper.createLocalizedContext(baseContext, language)
    }
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedContext.resources.configuration,
        LocalLayoutDirection provides layoutDirection,
        content = content
    )
}
