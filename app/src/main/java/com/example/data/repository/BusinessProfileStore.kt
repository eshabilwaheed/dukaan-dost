package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BusinessProfile
import com.example.data.model.BusinessType
import com.example.data.model.SupportedCurrency
import com.example.util.AppLanguage
import com.example.util.LocaleHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

private val Context.businessProfileDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "business_profile_prefs"
)

interface BusinessProfileStore {
    val profile: Flow<BusinessProfile>

    suspend fun saveProfile(
        ownerName: String,
        businessName: String,
        businessType: BusinessType,
        phoneNumber: String,
        address: String,
        currencyCode: String,
        languageCode: String? = null
    ): Result<String>

    suspend fun setLanguage(language: AppLanguage)

    suspend fun setDarkMode(enabled: Boolean)
}

/**
 * Persistent DataStore-backed implementation so business setup details,
 * language selection (English/Urdu), and theme preference survive app restart.
 */
class DataStoreBusinessProfileStore(
    private val context: Context
) : BusinessProfileStore {

    private object Keys {
        val OWNER_NAME = stringPreferencesKey("owner_name")
        val BUSINESS_NAME = stringPreferencesKey("business_name")
        val BUSINESS_TYPE = stringPreferencesKey("business_type")
        val PHONE_NUMBER = stringPreferencesKey("phone_number")
        val ADDRESS = stringPreferencesKey("address")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
    }

    override val profile: Flow<BusinessProfile> = context.businessProfileDataStore.data.map { prefs ->
        val storedLang = prefs[Keys.LANGUAGE_CODE]
        val resolvedLang = if (!storedLang.isNullOrBlank()) {
            AppLanguage.fromCode(storedLang)
        } else {
            LocaleHelper.readSystemPerAppLocale(context) ?: AppLanguage.ENGLISH
        }
        BusinessProfile(
            ownerName = prefs[Keys.OWNER_NAME].orEmpty(),
            businessName = prefs[Keys.BUSINESS_NAME].orEmpty(),
            businessType = BusinessType.fromStored(prefs[Keys.BUSINESS_TYPE]),
            phoneNumber = prefs[Keys.PHONE_NUMBER].orEmpty(),
            address = prefs[Keys.ADDRESS].orEmpty(),
            currencyCode = SupportedCurrency.fromCode(prefs[Keys.CURRENCY_CODE]).code,
            languageCode = resolvedLang.code,
            isSetupCompleted = prefs[Keys.SETUP_COMPLETED] ?: false,
            isDarkMode = prefs[Keys.DARK_MODE] ?: false
        )
    }

    override suspend fun saveProfile(
        ownerName: String,
        businessName: String,
        businessType: BusinessType,
        phoneNumber: String,
        address: String,
        currencyCode: String,
        languageCode: String?
    ): Result<String> {
        val cleanOwner = ownerName.trim()
        val cleanBusiness = businessName.trim()
        if (cleanOwner.isEmpty()) {
            return Result.failure(IllegalArgumentException("Owner name is required."))
        }
        if (cleanBusiness.isEmpty()) {
            return Result.failure(IllegalArgumentException("Business or shop name is required."))
        }
        val normalizedCurrency = SupportedCurrency.fromCode(currencyCode).code

        val langToSync = languageCode?.let { AppLanguage.fromCode(it) }
        context.businessProfileDataStore.edit { prefs ->
            prefs[Keys.OWNER_NAME] = cleanOwner
            prefs[Keys.BUSINESS_NAME] = cleanBusiness
            prefs[Keys.BUSINESS_TYPE] = businessType.name
            prefs[Keys.PHONE_NUMBER] = phoneNumber.trim()
            prefs[Keys.ADDRESS] = address.trim()
            prefs[Keys.CURRENCY_CODE] = normalizedCurrency
            if (langToSync != null) {
                prefs[Keys.LANGUAGE_CODE] = langToSync.code
            }
            prefs[Keys.SETUP_COMPLETED] = true
        }
        if (langToSync != null) {
            LocaleHelper.syncSystemPerAppLocale(context, langToSync)
        }
        return Result.success("Business profile saved.")
    }

    override suspend fun setLanguage(language: AppLanguage) {
        context.businessProfileDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE_CODE] = language.code
        }
        LocaleHelper.syncSystemPerAppLocale(context, language)
    }

    override suspend fun setDarkMode(enabled: Boolean) {
        context.businessProfileDataStore.edit { prefs ->
            prefs[Keys.DARK_MODE] = enabled
        }
    }
}

/**
 * In-memory fallback used for previews or unit tests without Android Context.
 */
class InMemoryBusinessProfileStore(
    initial: BusinessProfile = BusinessProfile()
) : BusinessProfileStore {
    private val state = MutableStateFlow(initial)
    override val profile: Flow<BusinessProfile> = state.asStateFlow()

    override suspend fun saveProfile(
        ownerName: String,
        businessName: String,
        businessType: BusinessType,
        phoneNumber: String,
        address: String,
        currencyCode: String,
        languageCode: String?
    ): Result<String> {
        val cleanOwner = ownerName.trim()
        val cleanBusiness = businessName.trim()
        if (cleanOwner.isEmpty()) return Result.failure(IllegalArgumentException("Owner name is required."))
        if (cleanBusiness.isEmpty()) return Result.failure(IllegalArgumentException("Business or shop name is required."))
        state.value = state.value.copy(
            ownerName = cleanOwner,
            businessName = cleanBusiness,
            businessType = businessType,
            phoneNumber = phoneNumber.trim(),
            address = address.trim(),
            currencyCode = SupportedCurrency.fromCode(currencyCode).code,
            languageCode = languageCode?.let { AppLanguage.fromCode(it).code } ?: state.value.languageCode,
            isSetupCompleted = true
        )
        return Result.success("Business profile saved.")
    }

    override suspend fun setLanguage(language: AppLanguage) {
        state.value = state.value.copy(languageCode = language.code)
    }

    override suspend fun setDarkMode(enabled: Boolean) {
        state.value = state.value.copy(isDarkMode = enabled)
    }
}
