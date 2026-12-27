package com.example.data.model

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.example.R
import com.example.util.AppLanguage

enum class BusinessType(
    val label: String,
    @StringRes val labelRes: Int,
    val defaultCategory: String
) {
    GROCERY("Grocery", R.string.type_grocery, "Groceries"),
    GENERAL_STORE("General Store", R.string.type_general_store, "Daily Essentials"),
    CLOTHING("Clothing", R.string.type_clothing, "Apparel"),
    ELECTRONICS("Electronics", R.string.type_electronics, "Devices & Accessories"),
    STATIONERY("Stationery", R.string.type_stationery, "Office & School"),
    WHOLESALE("Wholesale", R.string.type_wholesale, "Bulk Goods"),
    OTHER("Other", R.string.type_other, "General");

    companion object {
        fun fromStored(value: String?): BusinessType =
            entries.firstOrNull { it.name == value || it.label.equals(value, ignoreCase = true) }
                ?: GENERAL_STORE
    }
}

enum class SupportedCurrency(
    val code: String,
    val displayName: String,
    val symbol: String
) {
    PKR("PKR", "Pakistani Rupee (PKR)", "Rs."),
    USD("USD", "US Dollar (USD)", "$"),
    GBP("GBP", "British Pound (GBP)", "£"),
    EUR("EUR", "Euro (EUR)", "€"),
    AED("AED", "UAE Dirham (AED)", "AED"),
    SAR("SAR", "Saudi Riyal (SAR)", "SAR"),
    INR("INR", "Indian Rupee (INR)", "₹");

    companion object {
        fun fromCode(code: String?): SupportedCurrency =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PKR
    }
}

/**
 * Editable business profile and app preferences persisted via Jetpack DataStore.
 * No owner or shop names are hardcoded in UI screens.
 */
@Immutable
data class BusinessProfile(
    val ownerName: String = "",
    val businessName: String = "",
    val businessType: BusinessType = BusinessType.GENERAL_STORE,
    val phoneNumber: String = "",
    val address: String = "",
    val currencyCode: String = SupportedCurrency.PKR.code,
    val languageCode: String = AppLanguage.ENGLISH.code,
    val isSetupCompleted: Boolean = false,
    val isDarkMode: Boolean = false
) {
    val currency: SupportedCurrency
        get() = SupportedCurrency.fromCode(currencyCode)

    val language: AppLanguage
        get() = AppLanguage.fromCode(languageCode)
}
