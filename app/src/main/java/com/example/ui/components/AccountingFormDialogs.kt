package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AccountTransactionType
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.PurchaseOrder
import com.example.data.model.SaleRecord
import com.example.data.model.Supplier
import com.example.data.model.SupportedCurrency
import com.example.ui.theme.DukaanTheme
import com.example.util.CashflowCalculator
import com.example.util.InventoryCosting
import com.example.util.LocaleHelper
import com.example.util.PkrFormatter

private val CashBankWalletMethods = listOf(
    PaymentMethod.CASH,
    PaymentMethod.BANK,
    PaymentMethod.JAZZCASH,
    PaymentMethod.EASYPAISA
)

private val AccountOptions = listOf(
    "acc_cash" to R.string.method_cash,
    "acc_bank" to R.string.method_bank,
    "acc_jazz" to R.string.method_jazzcash,
    "acc_easy" to R.string.method_easypaisa
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecordPurchaseDialog(
    products: List<Product>,
    suppliers: List<Supplier>,
    currencyCode: String,
    externalError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (
        productId: String,
        quantity: Int,
        unitCostPricePkr: Double,
        supplierId: String?,
        paymentMethod: PaymentMethod,
        purchaseDateMillis: Long,
        receivedAtMillis: Long?
    ) -> Unit
) {
    val ext = DukaanTheme.extendedColors
    val currencySymbol = LocaleHelper.ltr(SupportedCurrency.fromCode(currencyCode).symbol)
    val ltrCurrency = LocaleHelper.ltr(currencyCode)

    DukaanFormDialog(
        title = stringResource(R.string.form_purchase_title),
        subtitle = stringResource(R.string.form_purchase_subtitle),
        onDismiss = onDismiss
    ) {
        if (products.isEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.empty_products), color = ext.mutedText)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                }
            }
            return@DukaanFormDialog
        }

        var selectedProduct by remember(products) { mutableStateOf(products.first()) }
        var selectedSupplier by remember(suppliers) { mutableStateOf<Supplier?>(null) }
        var qtyText by remember { mutableStateOf("1") }
        var unitCostText by remember { mutableStateOf(selectedProduct.costPricePkr.takeIf { it > 0.0 }?.toString().orEmpty()) }
        var method by remember { mutableStateOf(PaymentMethod.CASH) }
        var receivedNow by remember { mutableStateOf(true) }
        var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
        var showDatePicker by remember { mutableStateOf(false) }
        var productMenuOpen by remember { mutableStateOf(false) }
        var supplierMenuOpen by remember { mutableStateOf(false) }

        val qty = qtyText.toIntOrNull() ?: 0
        val unitCost = unitCostText.toDoubleOrNull() ?: -1.0
        val avgPreview = if (receivedNow && qty > 0 && unitCost >= 0.0) {
            InventoryCosting.calculateWeightedAverageCost(selectedProduct.stockQty, selectedProduct.costPricePkr, qty, unitCost)
        } else null

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ExposedDropdownMenuBox(expanded = productMenuOpen, onExpandedChange = { productMenuOpen = it }) {
                OutlinedTextField(
                    value = selectedProduct.name,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.form_sale_product)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = productMenuOpen) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(expanded = productMenuOpen, onDismissRequest = { productMenuOpen = false }) {
                    products.forEach { p ->
                        DropdownMenuItem(
                            text = { Text("${p.name} (${p.stockQty} ${p.unit})") },
                            onClick = {
                                selectedProduct = p
                                unitCostText = p.costPricePkr.takeIf { it > 0.0 }?.toString().orEmpty()
                                productMenuOpen = false
                                onClearError()
                            }
                        )
                    }
                }
            }

            ExposedDropdownMenuBox(expanded = supplierMenuOpen, onExpandedChange = { supplierMenuOpen = it }) {
                OutlinedTextField(
                    value = selectedSupplier?.name ?: stringResource(R.string.form_purchase_direct),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.form_purchase_supplier)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = supplierMenuOpen) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(expanded = supplierMenuOpen, onDismissRequest = { supplierMenuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.form_purchase_direct)) },
                        onClick = { selectedSupplier = null; supplierMenuOpen = false }
                    )
                    suppliers.forEach { s ->
                        DropdownMenuItem(
                            text = { Text(s.name) },
                            onClick = { selectedSupplier = s; supplierMenuOpen = false }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it.filter(Char::isDigit); onClearError() },
                    label = { Text(stringResource(R.string.form_sale_qty)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("purchase_qty_input")
                )
                OutlinedTextField(
                    value = unitCostText,
                    onValueChange = { unitCostText = it.filter { ch -> ch.isDigit() || ch == '.' }; onClearError() },
                    label = { Text(stringResource(R.string.form_purchase_unit_cost, ltrCurrency)) },
                    singleLine = true,
                    prefix = { Text("$currencySymbol ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1.3f).testTag("purchase_cost_input")
                )
            }

            if (avgPreview != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = stringResource(
                            R.string.form_purchase_avg_preview,
                            PkrFormatter.format(avgPreview, currencyCode = currencyCode),
                            selectedProduct.unit
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = receivedNow, onCheckedChange = { receivedNow = it })
                Text(stringResource(R.string.form_purchase_received_now), style = MaterialTheme.typography.bodyMedium)
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PaymentMethod.entries.forEach { opt ->
                    FilterChip(
                        selected = method == opt,
                        onClick = { method = opt; onClearError() },
                        label = { Text(stringResource(opt.labelRes)) }
                    )
                }
            }

            DatePickerRow(dateMillis = dateMillis, onClick = { showDatePicker = true })

            if (!externalError.isNullOrBlank()) {
                Text(externalError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Button(
                    onClick = {
                        onSubmit(
                            selectedProduct.id,
                            qty,
                            unitCostText.toDoubleOrNull() ?: -1.0,
                            selectedSupplier?.id,
                            method,
                            dateMillis,
                            if (receivedNow) dateMillis else null
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("purchase_submit_button")
                ) {
                    Text(stringResource(R.string.form_purchase_save))
                }
            }
        }

        if (showDatePicker) {
            SimpleDatePickerDialog(initialMillis = dateMillis, onDismiss = { showDatePicker = false }) {
                dateMillis = it
                showDatePicker = false
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceivePurchaseDialog(
    purchase: PurchaseOrder,
    products: List<Product>,
    currencyCode: String,
    externalError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (purchaseId: String, productId: String, quantity: Int, unitCostPricePkr: Double, receivedAtMillis: Long) -> Unit
) {
    val ltrCurrency = LocaleHelper.ltr(currencyCode)
    val currencySymbol = LocaleHelper.ltr(SupportedCurrency.fromCode(currencyCode).symbol)
    DukaanFormDialog(
        title = stringResource(R.string.form_receive_title, LocaleHelper.ltr(purchase.poNumber)),
        subtitle = stringResource(R.string.form_receive_subtitle),
        onDismiss = onDismiss
    ) {
        if (products.isEmpty()) {
            Text(stringResource(R.string.empty_products), color = DukaanTheme.extendedColors.mutedText)
            return@DukaanFormDialog
        }
        var selectedProduct by remember(products) { mutableStateOf(products.first()) }
        var productMenuOpen by remember { mutableStateOf(false) }
        var qtyText by remember { mutableStateOf("1") }
        var costText by remember { mutableStateOf(selectedProduct.costPricePkr.takeIf { it > 0 }?.toString().orEmpty()) }
        var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
        var showDatePicker by remember { mutableStateOf(false) }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ExposedDropdownMenuBox(expanded = productMenuOpen, onExpandedChange = { productMenuOpen = it }) {
                OutlinedTextField(
                    value = selectedProduct.name,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.form_sale_product)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = productMenuOpen) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(expanded = productMenuOpen, onDismissRequest = { productMenuOpen = false }) {
                    products.forEach { p ->
                        DropdownMenuItem(text = { Text(p.name) }, onClick = { selectedProduct = p; productMenuOpen = false })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it.filter(Char::isDigit); onClearError() },
                    label = { Text(stringResource(R.string.form_sale_qty)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it.filter { ch -> ch.isDigit() || ch == '.' }; onClearError() },
                    label = { Text(stringResource(R.string.form_purchase_unit_cost, ltrCurrency)) },
                    singleLine = true,
                    prefix = { Text("$currencySymbol ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1.3f)
                )
            }
            DatePickerRow(dateMillis = dateMillis, onClick = { showDatePicker = true })
            if (!externalError.isNullOrBlank()) {
                Text(externalError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Button(
                    onClick = {
                        onSubmit(purchase.id, selectedProduct.id, qtyText.toIntOrNull() ?: 0, costText.toDoubleOrNull() ?: -1.0, dateMillis)
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.form_receive_save))
                }
            }
        }
        if (showDatePicker) {
            SimpleDatePickerDialog(initialMillis = dateMillis, onDismiss = { showDatePicker = false }) {
                dateMillis = it; showDatePicker = false
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordSupplierPaymentDialog(
    supplier: Supplier,
    currencyCode: String,
    externalError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (supplierId: String, amountPkr: Double, method: PaymentMethod, dateMillis: Long, note: String) -> Unit
) {
    val ltrCurrency = LocaleHelper.ltr(currencyCode)
    val currencySymbol = LocaleHelper.ltr(SupportedCurrency.fromCode(currencyCode).symbol)
    var amountText by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var note by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    DukaanFormDialog(
        title = stringResource(R.string.form_supplier_payment_title),
        subtitle = "${supplier.name}  •  ${
            stringResource(R.string.form_supplier_payment_subtitle, PkrFormatter.format(supplier.payablePkr, currencyCode = currencyCode))
        }",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' }; onClearError() },
                label = { Text(stringResource(R.string.form_expense_amount, ltrCurrency)) },
                prefix = { Text("$currencySymbol ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().testTag("supplier_payment_amount_input")
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CashBankWalletMethods.forEach { opt ->
                    FilterChip(
                        selected = method == opt,
                        onClick = { method = opt },
                        label = { Text(stringResource(opt.labelRes)) }
                    )
                }
            }
            DatePickerRow(dateMillis = dateMillis, onClick = { showDatePicker = true })
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.col_note)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (!externalError.isNullOrBlank()) {
                Text(externalError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Button(
                    onClick = {
                        onSubmit(supplier.id, amountText.toDoubleOrNull() ?: 0.0, method, dateMillis, note)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("supplier_payment_submit_button")
                ) {
                    Text(stringResource(R.string.form_supplier_payment_save))
                }
            }
        }
        if (showDatePicker) {
            SimpleDatePickerDialog(initialMillis = dateMillis, onDismiss = { showDatePicker = false }) {
                dateMillis = it; showDatePicker = false
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordSalesReturnDialog(
    sale: SaleRecord,
    currencyCode: String,
    externalError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (
        saleId: String,
        quantity: Int,
        refundAmountPkr: Double,
        refundMethod: PaymentMethod,
        restockInventory: Boolean,
        reason: String,
        returnDateMillis: Long
    ) -> Unit
) {
    val ltrCurrency = LocaleHelper.ltr(currencyCode)
    val currencySymbol = LocaleHelper.ltr(SupportedCurrency.fromCode(currencyCode).symbol)
    var qty by remember { mutableIntStateOf(1) }
    val perUnitApprox = if (sale.quantity > 0) sale.totalPkr / sale.quantity else 0.0
    var refundText by remember { mutableStateOf(String.format("%.2f", perUnitApprox)) }
    var method by remember { mutableStateOf(if (sale.customerId.isNotBlank() && sale.method == PaymentMethod.KHATA) PaymentMethod.KHATA else PaymentMethod.CASH) }
    var restock by remember { mutableStateOf(true) }
    var reason by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    DukaanFormDialog(
        title = stringResource(R.string.form_return_title, LocaleHelper.ltr(sale.invoiceNo)),
        subtitle = stringResource(R.string.form_return_subtitle, sale.quantity, sale.productName),
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.form_return_qty), style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { if (qty > 1) { qty--; refundText = String.format("%.2f", perUnitApprox * qty) } }) { Text("-") }
                    Text(LocaleHelper.ltr(qty.toString()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = { if (qty < sale.quantity) { qty++; refundText = String.format("%.2f", perUnitApprox * qty) } }) { Text("+") }
                }
            }
            OutlinedTextField(
                value = refundText,
                onValueChange = { refundText = it.filter { ch -> ch.isDigit() || ch == '.' }; onClearError() },
                label = { Text(stringResource(R.string.form_return_refund, ltrCurrency)) },
                prefix = { Text("$currencySymbol ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Text(stringResource(R.string.form_return_method), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val allowed = if (sale.customerId.isNotBlank()) PaymentMethod.entries else CashBankWalletMethods
                allowed.forEach { opt ->
                    FilterChip(selected = method == opt, onClick = { method = opt }, label = { Text(stringResource(opt.labelRes)) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = restock, onCheckedChange = { restock = it })
                Text(stringResource(R.string.form_return_restock), style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text(stringResource(R.string.form_return_reason)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            DatePickerRow(dateMillis = dateMillis, onClick = { showDatePicker = true })
            if (!externalError.isNullOrBlank()) {
                Text(externalError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Button(
                    onClick = { onSubmit(sale.id, qty, refundText.toDoubleOrNull() ?: -1.0, method, restock, reason, dateMillis) },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.form_return_save))
                }
            }
        }
        if (showDatePicker) {
            SimpleDatePickerDialog(initialMillis = dateMillis, onDismiss = { showDatePicker = false }) {
                dateMillis = it; showDatePicker = false
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordOtherIncomeDialog(
    currencyCode: String,
    externalError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (category: String, description: String, amountPkr: Double, method: PaymentMethod, dateMillis: Long) -> Unit
) {
    val ltrCurrency = LocaleHelper.ltr(currencyCode)
    val currencySymbol = LocaleHelper.ltr(SupportedCurrency.fromCode(currencyCode).symbol)
    var category by remember { mutableStateOf("Commission") }
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    DukaanFormDialog(
        title = stringResource(R.string.form_income_title),
        subtitle = stringResource(R.string.form_income_subtitle),
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Commission", "Scrap", "Rent", "Other").forEach { cat ->
                    FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                }
            }
            OutlinedTextField(
                value = description,
                onValueChange = { description = it; onClearError() },
                label = { Text(stringResource(R.string.form_income_desc)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' }; onClearError() },
                label = { Text(stringResource(R.string.form_expense_amount, ltrCurrency)) },
                prefix = { Text("$currencySymbol ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CashBankWalletMethods.forEach { opt ->
                    FilterChip(selected = method == opt, onClick = { method = opt }, label = { Text(stringResource(opt.labelRes)) })
                }
            }
            DatePickerRow(dateMillis = dateMillis, onClick = { showDatePicker = true })
            if (!externalError.isNullOrBlank()) {
                Text(externalError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Button(
                    onClick = { onSubmit(category, description, amountText.toDoubleOrNull() ?: 0.0, method, dateMillis) },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.form_income_save))
                }
            }
        }
        if (showDatePicker) {
            SimpleDatePickerDialog(initialMillis = dateMillis, onDismiss = { showDatePicker = false }) {
                dateMillis = it; showDatePicker = false
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountTransactionDialog(
    currencyCode: String,
    externalError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (
        entryType: AccountTransactionType,
        amountPkr: Double,
        fromAccountId: String?,
        toAccountId: String?,
        description: String,
        note: String,
        dateMillis: Long
    ) -> Unit
) {
    val ltrCurrency = LocaleHelper.ltr(currencyCode)
    val currencySymbol = LocaleHelper.ltr(SupportedCurrency.fromCode(currencyCode).symbol)
    var entryType by remember { mutableStateOf(AccountTransactionType.ACCOUNT_TRANSFER) }
    var fromId by remember { mutableStateOf("acc_cash") }
    var toId by remember { mutableStateOf("acc_bank") }
    var adjustmentIsAdd by remember { mutableStateOf(true) }
    var amountText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val typeLabels = listOf(
        AccountTransactionType.OPENING_BALANCE to R.string.ledger_type_opening_balance,
        AccountTransactionType.OWNER_INVESTMENT to R.string.ledger_type_owner_investment,
        AccountTransactionType.OWNER_WITHDRAWAL to R.string.ledger_type_owner_withdrawal,
        AccountTransactionType.ACCOUNT_TRANSFER to R.string.ledger_type_account_transfer,
        AccountTransactionType.ADJUSTMENT to R.string.ledger_type_adjustment
    )

    DukaanFormDialog(
        title = stringResource(R.string.form_account_tx_title),
        subtitle = stringResource(R.string.form_account_tx_subtitle),
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.form_account_tx_type), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                typeLabels.forEach { (type, res) ->
                    FilterChip(selected = entryType == type, onClick = { entryType = type; onClearError() }, label = { Text(stringResource(res)) })
                }
            }

            if (entryType == AccountTransactionType.ADJUSTMENT) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = adjustmentIsAdd, onClick = { adjustmentIsAdd = true }, label = { Text(stringResource(R.string.form_account_tx_adj_add)) })
                    FilterChip(selected = !adjustmentIsAdd, onClick = { adjustmentIsAdd = false }, label = { Text(stringResource(R.string.form_account_tx_adj_sub)) })
                }
            }

            val showFrom = entryType == AccountTransactionType.OWNER_WITHDRAWAL ||
                entryType == AccountTransactionType.ACCOUNT_TRANSFER ||
                (entryType == AccountTransactionType.ADJUSTMENT && !adjustmentIsAdd)
            val showTo = entryType == AccountTransactionType.OPENING_BALANCE ||
                entryType == AccountTransactionType.OWNER_INVESTMENT ||
                entryType == AccountTransactionType.ACCOUNT_TRANSFER ||
                (entryType == AccountTransactionType.ADJUSTMENT && adjustmentIsAdd)

            if (showFrom) {
                Text(stringResource(R.string.form_account_tx_from), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccountOptions.forEach { (id, res) ->
                        FilterChip(selected = fromId == id, onClick = { fromId = id; onClearError() }, label = { Text(stringResource(res)) })
                    }
                }
            }

            if (showTo) {
                Text(stringResource(R.string.form_account_tx_to), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccountOptions.forEach { (id, res) ->
                        FilterChip(selected = toId == id, onClick = { toId = id; onClearError() }, label = { Text(stringResource(res)) })
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' }; onClearError() },
                label = { Text(stringResource(R.string.form_expense_amount, ltrCurrency)) },
                prefix = { Text("$currencySymbol ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(R.string.form_income_desc)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.col_note)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            DatePickerRow(dateMillis = dateMillis, onClick = { showDatePicker = true })
            if (!externalError.isNullOrBlank()) {
                Text(externalError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Button(
                    onClick = {
                        onSubmit(
                            entryType,
                            amountText.toDoubleOrNull() ?: 0.0,
                            if (showFrom) fromId else null,
                            if (showTo) toId else null,
                            description,
                            note,
                            dateMillis
                        )
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.form_account_tx_save))
                }
            }
        }
        if (showDatePicker) {
            SimpleDatePickerDialog(initialMillis = dateMillis, onDismiss = { showDatePicker = false }) {
                dateMillis = it; showDatePicker = false
            }
        }
    }
}

@Composable
private fun DatePickerRow(dateMillis: Long, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.col_date), style = MaterialTheme.typography.titleSmall)
        OutlinedButton(onClick = onClick) {
            Text(LocaleHelper.ltr(CashflowCalculator.formatDateLabel(dateMillis)))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleDatePickerDialog(initialMillis: Long, onDismiss: () -> Unit, onSelect: (Long) -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onSelect(state.selectedDateMillis ?: initialMillis) }) {
                Text(stringResource(R.string.yh_custom_range_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    ) {
        DatePicker(state = state)
    }
}
