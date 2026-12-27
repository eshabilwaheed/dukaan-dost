package com.example.util

import kotlin.math.round

/**
 * Moving weighted-average inventory costing helper for Dukaan Dost.
 *
 * When new stock is received, the unit cost is recalculated from the value of
 * existing on-hand inventory plus the value of the newly received stock:
 *
 *   newAvgCost = ((existingQty * existingUnitCost) + (addedQty * purchaseUnitCost))
 *                / (existingQty + addedQty)
 *
 * If existing on-hand stock is zero (or negative), there is no remaining positive
 * cost basis, so the average cost resets to [purchaseUnitCost].
 */
object InventoryCosting {
    private const val PRECISION_SCALE = 10_000.0

    fun calculateWeightedAverageCost(
        existingQty: Int,
        existingUnitCostPkr: Double,
        addedQty: Int,
        purchaseUnitCostPkr: Double
    ): Double {
        require(addedQty > 0) { "Purchased quantity must be greater than zero." }
        require(purchaseUnitCostPkr.isFinite() && purchaseUnitCostPkr >= 0.0) {
            "Purchase unit cost cannot be negative."
        }

        val safeExistingQty = existingQty.coerceAtLeast(0)
        val safeExistingCost = if (existingUnitCostPkr.isFinite() && existingUnitCostPkr >= 0.0) {
            existingUnitCostPkr
        } else {
            0.0
        }

        if (safeExistingQty == 0) {
            return roundCost(purchaseUnitCostPkr)
        }

        val totalQty = safeExistingQty.toLong() + addedQty.toLong()
        val totalValue = (safeExistingQty * safeExistingCost) + (addedQty * purchaseUnitCostPkr)
        return roundCost(totalValue / totalQty.toDouble())
    }

    private fun roundCost(value: Double): Double = round(value * PRECISION_SCALE) / PRECISION_SCALE
}
