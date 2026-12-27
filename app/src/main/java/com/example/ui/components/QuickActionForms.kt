package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.Customer
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.SupportedCurrency
import com.example.ui.theme.DukaanTheme
import com.example.util.LocaleHelper
import com.example.util.PkrFormatter

private data class ExpenseCategoryOption(val key: String, val labelRes: Int)

private val ExpenseCategories = listOf(
    ExpenseCategoryOption("Utilities", R.string.exp_cat_utilities),
    ExpenseCategoryOption("Rent", R.string.exp_cat_rent),
    ExpenseCategoryOption("Salaries", R.string.exp_cat_salaries),
    ExpenseCategoryOption("Delivery", R.string.exp_cat_delivery),
    ExpenseCategoryOption("Packaging", R.string.exp_cat_packaging),
    ExpenseCategoryOption("Maintenance", R.string.exp_cat_maintenance)
)

@Composable
internal fun DukaanFormDialog(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val ext = DukaanTheme.extendedColors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 520.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("form_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.action_close_dialog)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                content()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewSaleFormDialog(
    products: List<Product>,
    customers: List<Customer>,
    currencyCode: String,
    externalError: String?,
    onClearError: () -> Unit,
    onAddProductClick: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (productId: String, quantity: Int, customerId: String?, method: PaymentMethod, discountPkr: Double) -> Unit
) {
    val ext = DukaanTheme.extendedColors
    val ltrCurrency = LocaleHelper.ltr(currencyCode)
    val currencySymbol = LocaleHelper.ltr(SupportedCurrency.fromCode(currencyCode).symbol)

    DukaanFormDialog(
        title = stringResource(R.string.form_sale_title),
        subtitle = stringResource(R.string.form_sale_subtitle, ltrCurrency),
        onDismiss = onDismiss
    ) {
        if (products.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Inventory2,
                    contentDescription = null,
                    tint = ext.mutedText,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = stringResource(R.string.form_sale_no_products),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.mutedText,
                    textAlign = TextAlign.Center
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = onAddProductClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("sale_empty_add_product_button")
                    ) {
                        Text(stringResource(R.string.action_add_product))
                    }
                }
            }
            return@DukaanFormDialog
        }

        val inStockProducts = remember(products) { products.filter { it.stockQty > 0 }.ifEmpty { products } }
        var selectedProduct by remember(inStockProducts) { mutableStateOf(inStockProducts.firstOrNull()) }
        var selectedCustomer by remember(customers) { mutableStateOf<Customer?>(null) }
        var quantity by remember { mutableIntStateOf(1) }
        var discountText by remember { mutableStateOf("") }
        var method by remember { mutableStateOf(PaymentMethod.CASH) }
        var productMenuOpen by remember { mutableStateOf(false) }
        var customerMenuOpen by remember { mutableStateOf(false) }
        var localError by remember { mutableStateOf<String?>(null) }

        val walkInLabel = stringResource(R.string.walk_in_customer)
        val selectErrorText = stringResource(R.string.form_sale_error_select)
        val creditCustomerErrorText = stringResource(R.string.form_sale_error_credit_customer)
        val subtotalAmount = (selectedProduct?.salePricePkr ?: 0.0) * quantity
        val discountAmount = (discountText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
        val totalAmount = (subtotalAmount - discountAmount).coerceAtLeast(0.0)
        val displayError = localError ?: externalError

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ExposedDropdownMenuBox(
                expanded = productMenuOpen,
                onExpandedChange = { productMenuOpen = it }
            ) {
                OutlinedTextField(
                    value = selectedProduct?.let {
                        stringResource(R.string.form_sale_left, it.name, it.stockQty)
                    }.orEmpty(),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.form_sale_product)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = productMenuOpen) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .testTag("sale_product_selector")
                )
                ExposedDropdownMenu(
                    expanded = productMenuOpen,
                    onDismissRequest = { productMenuOpen = false }
                ) {
                    inStockProducts.forEach { product ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "${product.name}  •  ${
                                        PkrFormatter.format(product.salePricePkr, currencyCode = currencyCode)
                                    } ${LocaleHelper.ltr("(${product.stockQty})")}"
                                )
                            },
                            onClick = {
                                selectedProduct = product
                                productMenuOpen = false
                                localError = null
                                onClearError()
                            }
                        )
                    }
                }
            }

            ExposedDropdownMenuBox(
                expanded = customerMenuOpen,
                onExpandedChange = { customerMenuOpen = it }
            ) {
                OutlinedTextField(
                    value = selectedCustomer?.name ?: walkInLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.form_sale_customer)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerMenuOpen) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .testTag("sale_customer_selector")
                )
                ExposedDropdownMenu(
                    expanded = customerMenuOpen,
                    onDismissRequest = { customerMenuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(walkInLabel) },
                        onClick = {
                            selectedCustomer = null
                            customerMenuOpen = false
                            localError = null
                            onClearError()
                        }
                    )
                    customers.forEach { customer ->
                        DropdownMenuItem(
                            text = { Text(customer.name) },
                            onClick = {
                                selectedCustomer = customer
                                customerMenuOpen = false
                                localError = null
                                onClearError()
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.form_sale_qty), style = MaterialTheme.typography.titleSmall)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { if (quantity > 1) quantity-- },
                        modifier = Modifier.testTag("sale_qty_minus")
                    ) {
                        Icon(
                            Icons.Outlined.Remove,
                            contentDescription = stringResource(R.string.action_decrease_qty),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = LocaleHelper.ltr(quantity.toString()),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    IconButton(
                        onClick = { quantity++ },
                        modifier = Modifier.testTag("sale_qty_plus")
                    ) {
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = stringResource(R.string.action_increase_qty),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Text(stringResource(R.string.form_sale_method), style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PaymentMethod.entries.forEach { option ->
                    FilterChip(
                        selected = method == option,
                        onClick = {
                            method = option
                            localError = null
                            onClearError()
                        },
                        label = { Text(stringResource(option.labelRes)) },
                        modifier = Modifier.testTag("sale_method_${option.name.lowercase()}")
                    )
                }
            }

            OutlinedTextField(
                value = discountText,
                onValueChange = { discountText = it.filter { ch -> ch.isDigit() || ch == '.' }; localError = null; onClearError() },
                label = { Text(stringResource(R.string.form_sale_discount, ltrCurrency)) },
                placeholder = { Text("0") },
                prefix = { Text("$currencySymbol ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().testTag("sale_discount_input")
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            if (method == PaymentMethod.KHATA) {
                                R.string.form_sale_total_credit
                            } else {
                                R.string.form_sale_total_due
                            }
                        ),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = PkrFormatter.format(totalAmount, currencyCode = currencyCode),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            if (!displayError.isNullOrBlank()) {
                Text(
                    text = displayError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val pId = selectedProduct?.id
                        when {
                            pId == null -> localError = selectErrorText
                            method == PaymentMethod.KHATA && selectedCustomer == null ->
                                localError = creditCustomerErrorText
                            else -> onSubmit(pId, quantity, selectedCustomer?.id, method, discountText.toDoubleOrNull() ?: 0.0)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("sale_submit_button")
                ) {
                    Text(stringResource(R.string.form_sale_save))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogExpenseFormDialog(
    currencyCode: String,
    externalError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (category: String, description: String, amountPkr: Double, method: PaymentMethod, isOperating: Boolean) -> Unit
) {
    var categoryKey by remember { mutableStateOf(ExpenseCategories.first().key) }
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var isOperating by remember { mutableStateOf(true) }
    val ltrCurrency = LocaleHelper.ltr(currencyCode)
    val currencySymbol = LocaleHelper.ltr(SupportedCurrency.fromCode(currencyCode).symbol)

    DukaanFormDialog(
        title = stringResource(R.string.form_expense_title),
        subtitle = stringResource(R.string.form_expense_subtitle),
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.form_expense_category), style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ExpenseCategories.forEach { option ->
                    FilterChip(
                        selected = categoryKey == option.key,
                        onClick = { categoryKey = option.key },
                        label = { Text(stringResource(option.labelRes)) }
                    )
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it; onClearError() },
                label = { Text(stringResource(R.string.form_expense_desc)) },
                placeholder = { Text(stringResource(R.string.form_expense_desc_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_desc_input")
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' }; onClearError() },
                label = { Text(stringResource(R.string.form_expense_amount, ltrCurrency)) },
                placeholder = { Text("0") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                prefix = { Text("$currencySymbol ") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_amount_input")
            )

            Text(stringResource(R.string.form_expense_paid_from), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(PaymentMethod.CASH, PaymentMethod.BANK, PaymentMethod.JAZZCASH, PaymentMethod.EASYPAISA).forEach { opt ->
                    FilterChip(
                        selected = method == opt,
                        onClick = { method = opt },
                        label = { Text(stringResource(opt.labelRes)) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = isOperating,
                    onClick = { isOperating = true },
                    label = { Text(stringResource(R.string.form_expense_operating)) }
                )
                FilterChip(
                    selected = !isOperating,
                    onClick = { isOperating = false },
                    label = { Text(stringResource(R.string.form_expense_non_operating)) }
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
                        val amount = amountText.toDoubleOrNull() ?: 0.0
                        onSubmit(categoryKey, description, amount, method, isOperating)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("expense_submit_button")
                ) {
                    Text(stringResource(R.string.form_expense_save))
                }
            }
        }
    }
}
