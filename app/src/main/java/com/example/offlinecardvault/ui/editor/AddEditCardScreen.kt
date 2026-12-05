package com.example.offlinecardvault.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.example.offlinecardvault.ui.common.VaultIcons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.offlinecardvault.data.VaultCardRepository
import com.example.offlinecardvault.domain.model.CardCategory
import com.example.offlinecardvault.domain.model.CardDraft
import com.example.offlinecardvault.domain.model.CardNetwork
import com.example.offlinecardvault.domain.model.CardValidationErrors
import com.example.offlinecardvault.domain.model.CardValidator
import com.example.offlinecardvault.domain.model.DebitCard
import com.example.offlinecardvault.ui.theme.BlueAccent
import com.example.offlinecardvault.ui.theme.BlueAccentSoft
import com.example.offlinecardvault.ui.theme.BlueSubtleContainer
import com.example.offlinecardvault.ui.theme.CharcoalBorder
import com.example.offlinecardvault.ui.theme.CharcoalCard
import com.example.offlinecardvault.ui.theme.CharcoalElevated
import com.example.offlinecardvault.ui.theme.NavyDeep
import com.example.offlinecardvault.ui.theme.NavySurface
import com.example.offlinecardvault.ui.theme.RoseError
import com.example.offlinecardvault.ui.theme.TextMuted
import com.example.offlinecardvault.ui.theme.TextPrimary
import com.example.offlinecardvault.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditCardScreen(
    editCardId: Long?,
    repository: VaultCardRepository,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf(CardDraft()) }
    var networkManuallySelected by remember { mutableStateOf(false) }
    var maskNumberInput by remember { mutableStateOf(true) }
    var errors by remember { mutableStateOf(CardValidationErrors()) }
    var isSaving by remember { mutableStateOf(false) }
    var loadedExisting by remember { mutableStateOf(false) }

    LaunchedEffect(editCardId) {
        if (editCardId != null && !loadedExisting) {
            val existing = repository.getCard(editCardId)
            if (existing != null) {
                draft = CardDraft(
                    id = existing.id,
                    cardholderName = existing.cardholderName,
                    bankName = existing.bankName,
                    cardNetwork = existing.cardNetwork,
                    cardNumber = existing.cardNumber,
                    expiryInput = existing.formattedExpiry,
                    category = existing.category,
                    keyFeaturesInput = existing.keyFeatures.joinToString("\n"),
                    rewards = existing.rewards
                )
                networkManuallySelected = true
            }
            loadedExisting = true
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = BlueAccent,
        unfocusedBorderColor = CharcoalBorder,
        focusedLabelColor = BlueAccentSoft,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedContainerColor = CharcoalCard,
        unfocusedContainerColor = CharcoalCard,
        errorBorderColor = RoseError,
        errorLabelColor = RoseError
    )

    Scaffold(
        containerColor = NavyDeep,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = TextPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Cancel",
                            tint = TextPrimary
                        )
                    }
                },
                title = {
                    Text(
                        text = if (editCardId == null) "Add Debit Card" else "Edit Debit Card",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(NavyDeep, NavySurface, NavyDeep)))
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = draft.cardholderName,
                onValueChange = {
                    draft = draft.copy(cardholderName = it)
                    errors = errors.copy(cardholderName = null)
                },
                label = { Text("Cardholder Name") },
                isError = errors.cardholderName != null,
                supportingText = errors.cardholderName?.let { { Text(it, color = RoseError) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = draft.bankName,
                onValueChange = {
                    draft = draft.copy(bankName = it)
                    errors = errors.copy(bankName = null)
                },
                label = { Text("Issuing Bank") },
                isError = errors.bankName != null,
                supportingText = errors.bankName?.let { { Text(it, color = RoseError) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Card Network selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Card Network", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CardNetwork.entries.forEach { network ->
                        val selected = draft.cardNetwork == network
                        Surface(
                            color = if (selected) BlueSubtleContainer else CharcoalCard,
                            border = BorderStroke(1.dp, if (selected) BlueAccent else CharcoalBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.clickable {
                                networkManuallySelected = true
                                draft = draft.copy(cardNetwork = network)
                            }
                        ) {
                            Text(
                                text = network.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) BlueAccentSoft else TextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = draft.cardNumber,
                onValueChange = { input ->
                    val digits = CardValidator.normalizeDigits(input).take(19)
                    val suggested = if (!networkManuallySelected) {
                        CardNetwork.suggestFromCardNumber(digits)
                    } else null
                    draft = draft.copy(
                        cardNumber = digits,
                        cardNetwork = suggested ?: draft.cardNetwork
                    )
                    errors = errors.copy(cardNumber = null)
                },
                label = { Text("Card Number (digits only)") },
                isError = errors.cardNumber != null,
                supportingText = errors.cardNumber?.let { { Text(it, color = RoseError) } },
                singleLine = true,
                visualTransformation = if (maskNumberInput) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                trailingIcon = {
                    IconButton(onClick = { maskNumberInput = !maskNumberInput }) {
                        Icon(
                            imageVector = if (maskNumberInput) VaultIcons.Visibility else VaultIcons.VisibilityOff,
                            contentDescription = "Toggle card number visibility",
                            tint = TextSecondary
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = draft.expiryInput,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(4)
                    val formatted = if (digits.length > 2) {
                        "${digits.substring(0, 2)}/${digits.substring(2)}"
                    } else {
                        digits
                    }
                    draft = draft.copy(expiryInput = formatted)
                    errors = errors.copy(expiry = null)
                },
                label = { Text("Expiry Date (MM/YY)") },
                placeholder = { Text("MM/YY", color = TextMuted) },
                isError = errors.expiry != null,
                supportingText = errors.expiry?.let { { Text(it, color = RoseError) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Category selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Category", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CardCategory.entries.forEach { category ->
                        val selected = draft.category == category
                        Surface(
                            color = if (selected) BlueSubtleContainer else CharcoalCard,
                            border = BorderStroke(1.dp, if (selected) BlueAccent else CharcoalBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.clickable {
                                draft = draft.copy(category = category)
                            }
                        ) {
                            Text(
                                text = category.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) BlueAccentSoft else TextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = draft.keyFeaturesInput,
                onValueChange = { draft = draft.copy(keyFeaturesInput = it) },
                label = { Text("Key Features (one per line or comma-separated)") },
                minLines = 3,
                maxLines = 5,
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = draft.rewards,
                onValueChange = { draft = draft.copy(rewards = it) },
                label = { Text("Rewards & Benefits") },
                minLines = 2,
                maxLines = 4,
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                color = CharcoalElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CharcoalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Privacy guarantee: CVV/CVC codes and card PINs are intentionally excluded and will never be stored.",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Button(
                enabled = !isSaving,
                onClick = {
                    val validation = CardValidator.validate(draft)
                    if (validation.hasErrors) {
                        errors = validation
                        return@Button
                    }
                    val expiry = CardValidator.parseExpiry(draft.expiryInput) ?: return@Button
                    isSaving = true
                    scope.launch {
                        val model = DebitCard(
                            id = editCardId ?: 0L,
                            cardholderName = draft.cardholderName.trim(),
                            bankName = draft.bankName.trim(),
                            cardNetwork = draft.cardNetwork,
                            cardNumber = CardValidator.normalizeDigits(draft.cardNumber),
                            expiryMonth = expiry.first,
                            expiryYear = expiry.second,
                            category = draft.category,
                            keyFeatures = CardValidator.parseKeyFeatures(draft.keyFeaturesInput),
                            rewards = draft.rewards.trim()
                        )
                        val savedId = if (editCardId == null) {
                            repository.addCard(model)
                        } else {
                            repository.updateCard(model)
                            editCardId
                        }
                        isSaving = false
                        onSaved(savedId)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BlueAccent)
            ) {
                Text(
                    text = if (editCardId == null) "Encrypt & Save Card" else "Update Encrypted Card",
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
