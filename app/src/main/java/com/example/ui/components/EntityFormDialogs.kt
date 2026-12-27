package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BusinessType
import com.example.data.model.Customer
import com.example.data.model.Product
import com.example.data.model.Supplier
import com.example.data.model.SupportedCurrency
import com.example.util.BusinessCatalogDefaults
import com.example.util.LocaleHelper

@Composable
fun ProductFormDialog(
    initialProduct: Product?,
    currencyCode: String,
    businessType: BusinessType,
    externalError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (
        id: String?,
        name: String,
        sku: String,
        category: String,
        unit: String,
        costPricePkr: Double,
        salePricePkr: Double,
        stockQty: Int,
        reorderLevel: Int
    ) -> Unit
) {
    val suggestedCategories = remember(businessType) { BusinessCatalogDefaults.suggestedCategories(businessType) }
    val suggestedUnits = remember(businessType) { BusinessCatalogDefaults.suggestedUnits(businessType) }
    val defaultUnit = suggestedUnits.firstOrNull() ?: stringResource(R.string.unit_pcs)
    val defaultCategory = suggestedCategories.firstOrNull() ?: businessType.defaultCategory

    var name by remember(initialProduct) { mutableStateOf(initialProduct?.name.orEmpty()) }
    var sku by remember(initialProduct) { mutableStateOf(initialProduct?.sku.orEmpty()) }
    var category by remember(initialProduct, defaultCategory) {
        mutableStateOf(initialProduct?.category ?: defaultCategory)
    }
    var unit by remember(initialProduct, defaultUnit) {
        mutableStateOf(initialProduct?.unit ?: defaultUnit)
    }
    var costText by remember(initialProduct) {
        mutableStateOf(initialProduct?.let { formatEditableNumber(it.costPricePkr) }.orEmpty())
    }
    var saleText by remember(initialProduct) {
        mutableStateOf(initialProduct?.let { formatEditableNumber(it.salePricePkr) }.orEmpty())
    }
    var stockText by remember(initialProduct) {
        mutableStateOf(initialProduct?.stockQty?.toString().orEmpty())
    }
    var reorderText by remember(initialProduct) {
        mutableStateOf(initialProduct?.reorderLevel?.toString() ?: "5")
    }
    val ltrCurrency = LocaleHelper.ltr(currencyCode)
    val isEdit = initialProduct != null

    DukaanFormDialog(
        title = stringResource(if (isEdit) R.string.form_product_edit_title else R.string.form_product_title),
        subtitle = stringResource(R.string.form_product_subtitle, ltrCurrency),
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; onClearError() },
                label = { Text(stringResource(R.string.form_product_name)) },
                placeholder = { Text(stringResource(R.string.form_product_name_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_name_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = sku,
                    onValueChange = { sku = it; onClearError() },
                    label = { Text(stringResource(R.string.form_product_sku)) },
                    placeholder = { Text(LocaleHelper.ltr("SKU-001")) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_sku_input")
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text(stringResource(R.string.form_product_unit)) },
                    placeholder = { Text(stringResource(R.string.form_product_unit_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_unit_input")
                )
            }
            Text(
                text = stringResource(R.string.form_product_suggested_units),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestedUnits.forEach { option ->
                    FilterChip(
                        selected = unit.equals(option, ignoreCase = true),
                        onClick = { unit = option },
                        label = { Text(option) }
                    )
                }
            }

            OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                label = { Text(stringResource(R.string.form_product_category)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_category_input")
            )
            Text(
                text = stringResource(R.string.form_product_suggested_categories),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestedCategories.forEach { option ->
                    FilterChip(
                        selected = category.equals(option, ignoreCase = true),
                        onClick = { category = option },
                        label = { Text(option) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text(stringResource(R.string.form_product_purchase_price, ltrCurrency)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = saleText,
                    onValueChange = { saleText = it.filter { ch -> ch.isDigit() || ch == '.' }; onClearError() },
                    label = { Text(stringResource(R.string.form_product_sale_price, ltrCurrency)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_sale_price_input")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { stockText = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.form_product_qty)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_qty_input")
                )
                OutlinedTextField(
                    value = reorderText,
                    onValueChange = { reorderText = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.form_product_reorder)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!externalError.isNullOrBlank()) {
                Text(
                    text = externalError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Button(
                    onClick = {
                        onSubmit(
                            initialProduct?.id,
                            name,
                            sku,
                            category,
                            unit,
                            costText.toDoubleOrNull() ?: 0.0,
                            saleText.toDoubleOrNull() ?: 0.0,
                            stockText.toIntOrNull() ?: 0,
                            reorderText.toIntOrNull() ?: 5
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("product_submit_button")
                ) {
                    Text(stringResource(if (isEdit) R.string.form_product_update else R.string.form_product_save))
                }
            }
        }
    }
}

@Composable
fun CustomerFormDialog(
    initialCustomer: Customer?,
    currencyCode: String,
    externalError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (
        id: String?,
        name: String,
        phone: String,
        city: String,
        balancePkr: Double
    ) -> Unit
) {
    var name by remember(initialCustomer) { mutableStateOf(initialCustomer?.name.orEmpty()) }
    var phone by remember(initialCustomer) { mutableStateOf(initialCustomer?.phone.orEmpty()) }
    var city by remember(initialCustomer) { mutableStateOf(initialCustomer?.city.orEmpty()) }
    var balanceText by remember(initialCustomer) {
        mutableStateOf(
            if (initialCustomer != null && initialCustomer.khataBalancePkr > 0.0) {
                formatEditableNumber(initialCustomer.khataBalancePkr)
            } else {
                ""
            }
        )
    }
    val ltrCurrency = LocaleHelper.ltr(currencyCode)
    val currencySymbol = LocaleHelper.ltr(SupportedCurrency.fromCode(currencyCode).symbol)
    val isEdit = initialCustomer != null

    DukaanFormDialog(
        title = stringResource(if (isEdit) R.string.form_customer_edit_title else R.string.form_customer_add_title),
        subtitle = stringResource(R.string.form_customer_subtitle),
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; onClearError() },
                label = { Text(stringResource(R.string.form_customer_name)) },
                placeholder = { Text(stringResource(R.string.form_customer_name_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_name_input")
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(stringResource(R.string.form_customer_phone)) },
                placeholder = { Text(stringResource(R.string.hint_phone_optional)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_phone_input")
            )
            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text(stringResource(R.string.form_customer_city)) },
                placeholder = { Text(stringResource(R.string.hint_address_optional)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = balanceText,
                onValueChange = { balanceText = it.filter { ch -> ch.isDigit() || ch == '.' }; onClearError() },
                label = {
                    Text(
                        stringResource(
                            if (isEdit) R.string.form_customer_balance_edit else R.string.form_customer_balance,
                            ltrCurrency
                        )
                    )
                },
                placeholder = { Text("0") },
                prefix = { Text("$currencySymbol ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (!externalError.isNullOrBlank()) {
                Text(
                    text = externalError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Button(
                    onClick = {
                        onSubmit(
                            initialCustomer?.id,
                            name,
                            phone,
                            city,
                            balanceText.toDoubleOrNull() ?: 0.0
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("customer_submit_button")
                ) {
                    Text(stringResource(R.string.form_customer_save))
                }
            }
        }
    }
}

@Composable
fun SupplierFormDialog(
    initialSupplier: Supplier?,
    currencyCode: String,
    businessType: BusinessType,
    externalError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (
        id: String?,
        name: String,
        category: String,
        phone: String,
        city: String,
        payablePkr: Double
    ) -> Unit
) {
    val suggestedCategories = remember(businessType) { BusinessCatalogDefaults.suggestedCategories(businessType) }
    var name by remember(initialSupplier) { mutableStateOf(initialSupplier?.name.orEmpty()) }
    var category by remember(initialSupplier, suggestedCategories) {
        mutableStateOf(initialSupplier?.category ?: suggestedCategories.firstOrNull().orEmpty())
    }
    var phone by remember(initialSupplier) { mutableStateOf(initialSupplier?.phone.orEmpty()) }
    var city by remember(initialSupplier) { mutableStateOf(initialSupplier?.city.orEmpty()) }
    var payableText by remember(initialSupplier) {
        mutableStateOf(
            if (initialSupplier != null && initialSupplier.payablePkr > 0.0) {
                formatEditableNumber(initialSupplier.payablePkr)
            } else {
                ""
            }
        )
    }
    val ltrCurrency = LocaleHelper.ltr(currencyCode)
    val currencySymbol = LocaleHelper.ltr(SupportedCurrency.fromCode(currencyCode).symbol)
    val isEdit = initialSupplier != null

    DukaanFormDialog(
        title = stringResource(if (isEdit) R.string.form_supplier_edit_title else R.string.form_supplier_add_title),
        subtitle = stringResource(R.string.form_supplier_subtitle),
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; onClearError() },
                label = { Text(stringResource(R.string.form_supplier_name)) },
                placeholder = { Text(stringResource(R.string.form_supplier_name_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("supplier_name_input")
            )
            OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                label = { Text(stringResource(R.string.form_supplier_category)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestedCategories.forEach { option ->
                    FilterChip(
                        selected = category.equals(option, ignoreCase = true),
                        onClick = { category = option },
                        label = { Text(option) }
                    )
                }
            }
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(stringResource(R.string.form_supplier_phone)) },
                placeholder = { Text(stringResource(R.string.hint_phone_optional)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text(stringResource(R.string.form_supplier_city)) },
                placeholder = { Text(stringResource(R.string.hint_address_optional)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = payableText,
                onValueChange = { payableText = it.filter { ch -> ch.isDigit() || ch == '.' }; onClearError() },
                label = { Text(stringResource(R.string.form_supplier_payable, ltrCurrency)) },
                placeholder = { Text("0") },
                prefix = { Text("$currencySymbol ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (!externalError.isNullOrBlank()) {
                Text(
                    text = externalError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Button(
                    onClick = {
                        onSubmit(
                            initialSupplier?.id,
                            name,
                            category,
                            phone,
                            city,
                            payableText.toDoubleOrNull() ?: 0.0
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("supplier_submit_button")
                ) {
                    Text(stringResource(R.string.form_supplier_save))
                }
            }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    itemName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_confirm_title)) },
        text = { Text(stringResource(R.string.delete_confirm_body, itemName)) },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text(stringResource(R.string.action_delete))
            }
        }
    )
}

private fun formatEditableNumber(value: Double): String {
    return if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
}
