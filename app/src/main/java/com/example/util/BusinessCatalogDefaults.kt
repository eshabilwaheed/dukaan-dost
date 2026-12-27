package com.example.util

import com.example.data.model.BusinessType

/**
 * Provides optional category and unit quick-pick suggestions tailored to the
 * owner's selected business type. Owners can always type custom values.
 */
object BusinessCatalogDefaults {

    fun suggestedCategories(businessType: BusinessType): List<String> = when (businessType) {
        BusinessType.GROCERY -> listOf("Staples", "Beverages", "Dairy", "Snacks", "Household", "Personal Care")
        BusinessType.GENERAL_STORE -> listOf("Daily Essentials", "Personal Care", "Household", "Snacks", "Beverages", "General")
        BusinessType.CLOTHING -> listOf("Menswear", "Womenswear", "Kidswear", "Footwear", "Accessories", "Fabrics")
        BusinessType.ELECTRONICS -> listOf("Devices", "Accessories", "Cables & Chargers", "Audio", "Home Appliances", "Spare Parts")
        BusinessType.STATIONERY -> listOf("Notebooks", "Writing Instruments", "Office Supplies", "School Items", "Art & Craft", "Printing")
        BusinessType.WHOLESALE -> listOf("Bulk Goods", "Carton Packs", "Raw Material", "Consumables", "Packaging", "General")
        BusinessType.OTHER -> listOf("General", "Supplies", "Equipment", "Accessories", "Services")
    }

    fun suggestedUnits(businessType: BusinessType): List<String> = when (businessType) {
        BusinessType.GROCERY -> listOf("kg", "g", "ltr", "pack", "box", "bag", "pcs")
        BusinessType.GENERAL_STORE -> listOf("pcs", "pack", "box", "bottle", "dozen", "kg")
        BusinessType.CLOTHING -> listOf("pcs", "pair", "set", "suit", "meter", "box")
        BusinessType.ELECTRONICS -> listOf("pcs", "unit", "box", "set", "pack")
        BusinessType.STATIONERY -> listOf("pcs", "pack", "box", "dozen", "ream", "set")
        BusinessType.WHOLESALE -> listOf("carton", "box", "dozen", "bag", "bundle", "kg", "pcs")
        BusinessType.OTHER -> listOf("pcs", "unit", "box", "set", "pack", "kg", "hour")
    }
}
