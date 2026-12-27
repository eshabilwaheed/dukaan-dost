package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BusinessProfile
import com.example.data.model.BusinessType
import com.example.data.model.SupportedCurrency
import com.example.ui.theme.DukaanTheme
import com.example.util.LocaleHelper

/**
 * Reusable editable business profile form shared by both the initial
 * Business Setup screen and the Settings screen.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BusinessProfileForm(
    initialProfile: BusinessProfile,
    submitLabel: String,
    isSaving: Boolean,
    onSubmit: (
        ownerName: String,
        businessName: String,
        businessType: BusinessType,
        phoneNumber: String,
        address: String,
        currencyCode: String
    ) -> Unit,
    modifier: Modifier = Modifier,
    externalError: String? = null
) {
    val ext = DukaanTheme.extendedColors

    var ownerName by remember(initialProfile.ownerName) { mutableStateOf(initialProfile.ownerName) }
    var businessName by remember(initialProfile.businessName) { mutableStateOf(initialProfile.businessName) }
    var businessType by remember(initialProfile.businessType) { mutableStateOf(initialProfile.businessType) }
    var phoneNumber by remember(initialProfile.phoneNumber) { mutableStateOf(initialProfile.phoneNumber) }
    var address by remember(initialProfile.address) { mutableStateOf(initialProfile.address) }
    var currency by remember(initialProfile.currencyCode) { mutableStateOf(initialProfile.currency) }
    var currencyExpanded by remember { mutableStateOf(false) }
    var localErrorRes by remember { mutableStateOf<Int?>(null) }

    val displayedError = localErrorRes?.let { stringResource(it) } ?: externalError

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OutlinedTextField(
            value = ownerName,
            onValueChange = {
                ownerName = it
                localErrorRes = null
            },
            label = { Text(stringResource(R.string.field_owner_name)) },
            placeholder = { Text(stringResource(R.string.hint_owner_name)) },
            leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_owner_name_input")
        )

        OutlinedTextField(
            value = businessName,
            onValueChange = {
                businessName = it
                localErrorRes = null
            },
            label = { Text(stringResource(R.string.field_business_name)) },
            placeholder = { Text(stringResource(R.string.hint_business_name)) },
            leadingIcon = { Icon(Icons.Outlined.Storefront, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_business_name_input")
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.field_business_type),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BusinessType.entries.forEach { option ->
                    val selected = businessType == option
                    FilterChip(
                        selected = selected,
                        onClick = { businessType = option },
                        label = {
                            Text(
                                text = stringResource(option.labelRes),
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = ext.subtleBorder,
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.testTag("business_type_${option.name.lowercase()}")
                    )
                }
            }
        }

        ExposedDropdownMenuBox(
            expanded = currencyExpanded,
            onExpandedChange = { currencyExpanded = it }
        ) {
            OutlinedTextField(
                value = LocaleHelper.ltr(currency.displayName),
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.field_currency)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = currencyExpanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .testTag("profile_currency_selector")
            )
            ExposedDropdownMenu(
                expanded = currencyExpanded,
                onDismissRequest = { currencyExpanded = false }
            ) {
                SupportedCurrency.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(LocaleHelper.ltr("${option.displayName}  •  ${option.symbol}")) },
                        onClick = {
                            currency = option
                            currencyExpanded = false
                        }
                    )
                }
            }
        }

        OutlinedTextField(
            value = phoneNumber,
            onValueChange = { phoneNumber = it },
            label = { Text(stringResource(R.string.field_phone_optional)) },
            placeholder = { Text(LocaleHelper.ltr(stringResource(R.string.hint_phone_optional))) },
            leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_phone_input")
        )

        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text(stringResource(R.string.field_address_optional)) },
            placeholder = { Text(stringResource(R.string.hint_address_optional)) },
            leadingIcon = { Icon(Icons.Outlined.LocationOn, contentDescription = null) },
            minLines = 2,
            maxLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_address_input")
        )

        if (displayedError != null) {
            Text(
                text = displayedError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Button(
            onClick = {
                when {
                    ownerName.trim().isEmpty() -> localErrorRes = R.string.error_owner_required
                    businessName.trim().isEmpty() -> localErrorRes = R.string.error_business_required
                    else -> {
                        localErrorRes = null
                        onSubmit(
                            ownerName,
                            businessName,
                            businessType,
                            phoneNumber,
                            address,
                            currency.code
                        )
                    }
                }
            },
            enabled = !isSaving,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("profile_save_button")
        ) {
            Text(
                text = if (isSaving) stringResource(R.string.action_saving) else submitLabel,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
