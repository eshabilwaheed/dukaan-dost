package com.example.util

import android.content.Context
import com.example.R

/**
 * Maps repository/ViewModel status and validation messages to localized
 * Android string resources (English / Urdu) without altering business logic.
 */
object MessageLocalizer {
    private val stockRegex = Regex("^Only (\\d+) (.+) left in stock\\.$")
    private val saleSavedRegex = Regex("^Sale (.+) saved\\.$")
    private val itemAddedRegex = Regex("^(.+) added\\.$")
    private val itemUpdatedRegex = Regex("^(.+) updated\\.$")
    private val paymentReceivedRegex = Regex("^Payment received from (.+)\\.$")
    private val purchaseSavedRegex = Regex("^Purchase (.+) saved\\.$")
    private val purchaseReceivedRegex = Regex("^Purchase (.+) received\\.$")
    private val supplierPaidRegex = Regex("^Payment sent to (.+)\\.$")
    private val returnSavedRegex = Regex("^Sales return saved for (.+)\\.$")
    private val returnQtyExceededRegex = Regex("^Only (\\d+) item\\(s\\) remain returnable for this sale\\.$")

    fun localize(context: Context, raw: String?): String {
        if (raw.isNullOrBlank()) return ""

        stockRegex.matchEntire(raw)?.let { m ->
            return context.getString(
                R.string.msg_insufficient_stock,
                LocaleHelper.ltr(m.groupValues[1]),
                m.groupValues[2]
            )
        }
        saleSavedRegex.matchEntire(raw)?.let { m ->
            return context.getString(
                R.string.msg_sale_saved,
                LocaleHelper.ltr(m.groupValues[1])
            )
        }
        itemAddedRegex.matchEntire(raw)?.let { m ->
            return context.getString(R.string.msg_item_added, m.groupValues[1])
        }
        itemUpdatedRegex.matchEntire(raw)?.let { m ->
            return context.getString(R.string.msg_item_updated, m.groupValues[1])
        }
        paymentReceivedRegex.matchEntire(raw)?.let { m ->
            return context.getString(R.string.msg_payment_received, m.groupValues[1])
        }
        purchaseSavedRegex.matchEntire(raw)?.let { m ->
            return context.getString(R.string.msg_purchase_saved, LocaleHelper.ltr(m.groupValues[1]))
        }
        purchaseReceivedRegex.matchEntire(raw)?.let { m ->
            return context.getString(R.string.msg_purchase_received, LocaleHelper.ltr(m.groupValues[1]))
        }
        supplierPaidRegex.matchEntire(raw)?.let { m ->
            return context.getString(R.string.msg_supplier_paid, m.groupValues[1])
        }
        returnSavedRegex.matchEntire(raw)?.let { m ->
            return context.getString(R.string.msg_return_saved, LocaleHelper.ltr(m.groupValues[1]))
        }
        returnQtyExceededRegex.matchEntire(raw)?.let { m ->
            return context.getString(R.string.msg_return_qty_exceeded, LocaleHelper.ltr(m.groupValues[1]))
        }

        return when (raw) {
            "Owner name is required." -> context.getString(R.string.msg_owner_required)
            "Business or shop name is required." -> context.getString(R.string.msg_business_required)
            "Business profile saved." -> context.getString(R.string.msg_profile_saved)
            "Unable to save business profile." -> context.getString(R.string.msg_profile_save_failed)
            "Quantity must be at least 1." -> context.getString(R.string.msg_qty_min)
            "Please select a valid product." -> context.getString(R.string.msg_select_valid_product)
            "Please select a customer for credit (Udhaar) sales." ->
                context.getString(R.string.msg_credit_customer_required)
            "Unable to save sale." -> context.getString(R.string.msg_sale_save_failed)
            "Enter a short expense description." -> context.getString(R.string.msg_expense_desc_required)
            "Amount must be greater than zero." -> context.getString(R.string.msg_amount_positive)
            "Expense logged." -> context.getString(R.string.msg_expense_saved)
            "Unable to log expense." -> context.getString(R.string.msg_expense_save_failed)
            "Product name is required." -> context.getString(R.string.msg_product_name_required)
            "SKU code is required." -> context.getString(R.string.msg_sku_required)
            "Enter valid cost and sale prices." -> context.getString(R.string.msg_valid_prices_required)
            "Stock quantities cannot be negative." -> context.getString(R.string.msg_non_negative_stock)
            "Product not found." -> context.getString(R.string.msg_product_not_found)
            "Product deleted." -> context.getString(R.string.msg_product_deleted)
            "Unable to save product." -> context.getString(R.string.msg_product_save_failed)
            "Customer name is required." -> context.getString(R.string.msg_customer_name_required)
            "Balance cannot be negative." -> context.getString(R.string.msg_balance_non_negative)
            "Customer not found." -> context.getString(R.string.msg_customer_not_found)
            "Customer deleted." -> context.getString(R.string.msg_customer_deleted)
            "Unable to save customer." -> context.getString(R.string.msg_customer_save_failed)
            "Supplier name is required." -> context.getString(R.string.msg_supplier_name_required)
            "Payable balance cannot be negative." -> context.getString(R.string.msg_payable_non_negative)
            "Supplier not found." -> context.getString(R.string.msg_supplier_not_found)
            "Supplier deleted." -> context.getString(R.string.msg_supplier_deleted)
            "Unable to save supplier." -> context.getString(R.string.msg_supplier_save_failed)
            "Unable to delete record." -> context.getString(R.string.msg_delete_failed)
            "Payment amount must be greater than zero." -> context.getString(R.string.msg_payment_amount_positive)
            "Select a valid cash, bank, or wallet account." -> context.getString(R.string.msg_payment_invalid_account)
            "Select a valid payment date." -> context.getString(R.string.msg_payment_invalid_date)
            "This customer has no outstanding balance." -> context.getString(R.string.msg_payment_no_balance)
            "Payment cannot exceed the outstanding balance." -> context.getString(R.string.msg_payment_exceeds_balance)
            "Unable to record payment. No balances were changed." -> context.getString(R.string.msg_payment_save_failed)
            "Discount cannot be negative." -> context.getString(R.string.msg_discount_negative)
            "Discount cannot exceed the sale subtotal." -> context.getString(R.string.msg_discount_exceeds)
            "Select a valid date." -> context.getString(R.string.msg_valid_date)
            "Select a valid received date." -> context.getString(R.string.msg_valid_received_date)
            "Purchase unit cost cannot be negative." -> context.getString(R.string.msg_purchase_cost_negative)
            "Please select a supplier for credit purchases." -> context.getString(R.string.msg_purchase_credit_supplier)
            "Purchase order not found." -> context.getString(R.string.msg_purchase_not_found)
            "This purchase has already been received." -> context.getString(R.string.msg_purchase_already_received)
            "Unable to record purchase. No balances or stock were changed." -> context.getString(R.string.msg_purchase_save_failed)
            "Unable to receive purchase. No stock was changed." -> context.getString(R.string.msg_receive_save_failed)
            "This supplier has no payable balance." -> context.getString(R.string.msg_supplier_no_payable)
            "Payment cannot exceed the payable balance." -> context.getString(R.string.msg_supplier_overpay)
            "Unable to record supplier payment. No balances were changed." -> context.getString(R.string.msg_supplier_pay_failed)
            "Sale record not found." -> context.getString(R.string.msg_return_sale_missing)
            "Refund amount cannot be negative." -> context.getString(R.string.msg_return_refund_negative)
            "Refund cannot exceed the original sale total." -> context.getString(R.string.msg_return_refund_exceeds)
            "Customer credit refund requires a linked customer." -> context.getString(R.string.msg_return_credit_customer)
            "Unable to record sales return. No balances or stock were changed." -> context.getString(R.string.msg_return_save_failed)
            "Enter a short income description." -> context.getString(R.string.msg_income_desc_required)
            "Other income saved." -> context.getString(R.string.msg_income_saved)
            "Unable to save income. No balances were changed." -> context.getString(R.string.msg_income_save_failed)
            "Account entry saved." -> context.getString(R.string.msg_account_tx_saved)
            "Unable to save account entry. No balances were changed." -> context.getString(R.string.msg_account_tx_failed)
            "Select a destination account." -> context.getString(R.string.msg_account_dest_required)
            "Select a source account." -> context.getString(R.string.msg_account_src_required)
            "Select both source and destination accounts." -> context.getString(R.string.msg_account_both_required)
            "Source and destination accounts must be different." -> context.getString(R.string.msg_account_same)
            "Select one account to increase or decrease." -> context.getString(R.string.msg_account_one_required)
            else -> raw
        }
    }
}
