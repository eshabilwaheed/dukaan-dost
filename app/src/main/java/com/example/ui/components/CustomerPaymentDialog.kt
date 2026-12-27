package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.Customer
import com.example.data.model.PaymentMethod
import com.example.data.model.SupportedCurrency
import com.example.util.CashflowCalculator
import com.example.util.LocaleHelper
import com.example.util.PkrFormatter
import java.util.Calendar
import java.util.TimeZone

private val ReceiptMethods = listOf(
    PaymentMethod.CASH,
    PaymentMethod.BANK,
    PaymentMethod.JAZZCASH,
    PaymentMethod.EASYPAISA
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecordCustomerPaymentDialog(
    customer: Customer,
    currencyCode: String,
    externalError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (
        customerId: String,
        amountPkr: Double,
        paymentMethod: PaymentMethod,
        paymentDateMillis: Long,
        note: String
    ) -> Unit
) {
    var amountText by remember(customer.id) { mutableStateOf("") }
    var method by remember(customer.id) { mutableStateOf(PaymentMethod.CASH) }
    var paymentDateMillis by remember(customer.id) { mutableLongStateOf(System.currentTimeMillis()) }
    var note by remember(customer.id) { mutableStateOf("") }
    var localError by remember(customer.id) { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val ltrCurrency = LocaleHelper.ltr(currencyCode)
    val currencySymbol = LocaleHelper.ltr(SupportedCurrency.fromCode(currencyCode).symbol)
    val formattedDue = PkrFormatter.format(customer.khataBalancePkr, currencyCode = currencyCode)
    val displayError = localError ?: externalError

    val emptyOrInvalidError = stringResource(R.string.msg_payment_invalid_amount)
    val positiveError = stringResource(R.string.msg_payment_amount_positive)
    val overpaymentError = stringResource(R.string.msg_payment_exceeds_balance)
    val noBalanceError = stringResource(R.string.msg_payment_no_balance)

    DukaanFormDialog(
        title = stringResource(R.string.form_payment_title),
        subtitle = stringResource(R.string.form_payment_subtitle, customer.name),
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        text = stringResource(R.string.form_payment_outstanding),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = formattedDue,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    localError = null
                    onClearError()
                },
                label = { Text(stringResource(R.string.form_payment_amount, ltrCurrency)) },
                placeholder = { Text("0") },
                prefix = { Text("$currencySymbol ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = !displayError.isNullOrBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_amount_input")
            )

            if (customer.khataBalancePkr > 0.0) {
                val fullText = if (customer.khataBalancePkr % 1.0 == 0.0) {
                    customer.khataBalancePkr.toLong().toString()
                } else {
                    customer.khataBalancePkr.toString()
                }
                FilterChip(
                    selected = amountText.trim().toDoubleOrNull()?.let {
                        kotlin.math.abs(it - customer.khataBalancePkr) < 0.005
                    } == true,
                    onClick = {
                        amountText = fullText
                        localError = null
                        onClearError()
                    },
                    label = { Text(stringResource(R.string.form_payment_full_balance, formattedDue)) },
                    modifier = Modifier.testTag("payment_full_balance_chip")
                )
            }

            Text(
                text = stringResource(R.string.form_payment_method),
                style = MaterialTheme.typography.titleSmall
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ReceiptMethods.forEach { option ->
                    FilterChip(
                        selected = method == option,
                        onClick = {
                            method = option
                            localError = null
                            onClearError()
                        },
                        label = { Text(stringResource(option.labelRes)) },
                        modifier = Modifier.testTag("payment_method_${option.name.lowercase()}")
                    )
                }
            }

            Text(
                text = stringResource(R.string.form_payment_date),
                style = MaterialTheme.typography.titleSmall
            )
            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_date_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarToday,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(LocaleHelper.ltr(CashflowCalculator.formatDateLabel(paymentDateMillis)))
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.form_payment_note)) },
                placeholder = { Text(stringResource(R.string.form_payment_note_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_note_input")
            )

            if (!displayError.isNullOrBlank()) {
                Text(
                    text = displayError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("payment_error_text")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val cleaned = amountText.trim()
                        val parsed = cleaned.toDoubleOrNull()
                        when {
                            customer.khataBalancePkr <= 0.0 -> localError = noBalanceError
                            cleaned.isEmpty() || parsed == null || !parsed.isFinite() ->
                                localError = emptyOrInvalidError
                            parsed <= 0.0 -> localError = positiveError
                            customer.khataBalancePkr - parsed < -0.0001 ->
                                localError = overpaymentError
                            else -> onSubmit(customer.id, parsed, method, paymentDateMillis, note)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("payment_submit_button")
                ) {
                    Text(stringResource(R.string.form_payment_save))
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = paymentDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedUtc = datePickerState.selectedDateMillis
                        if (selectedUtc != null) {
                            paymentDateMillis = utcDateToLocalMidday(selectedUtc)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

private fun utcDateToLocalMidday(utcMillis: Long): Long {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = utcMillis
    }
    return Calendar.getInstance().apply {
        set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
        set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
        set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
