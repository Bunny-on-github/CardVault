package com.example.offlinecardvault.ui.details

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.offlinecardvault.data.VaultCardRepository
import com.example.offlinecardvault.domain.model.CardNetwork
import com.example.offlinecardvault.domain.model.CardValidator
import com.example.offlinecardvault.domain.model.DebitCard
import com.example.offlinecardvault.ui.common.VaultIcons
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CardDetailsScreen(
    cardId: Long,
    repository: VaultCardRepository,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit
) {
    val cards by repository.cards.collectAsState()
    val initialIndex = remember(cards, cardId) {
        cards.indexOfFirst { it.id == cardId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { cards.size }
    )
    val currentCard = cards.getOrNull(pagerState.currentPage)
    var isNumberRevealed by remember(pagerState.currentPage) { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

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
                            contentDescription = "Back to card stack",
                            tint = TextPrimary
                        )
                    }
                },
                title = {
                    Text("Card Details", style = MaterialTheme.typography.titleLarge)
                },
                actions = {
                    if (currentCard != null) {
                        IconButton(onClick = { onEdit(currentCard.id) }) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit card",
                                tint = BlueAccentSoft
                            )
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = VaultIcons.DeleteOutline,
                                contentDescription = "Delete card",
                                tint = RoseError
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (cards.isEmpty() || currentCard == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Card not available", color = TextSecondary)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(NavyDeep, NavySurface, NavyDeep)))
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Horizontal sliding across cards showing full details directly on the card face
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth(),
                pageSpacing = 12.dp
            ) { page ->
                val card = cards[page]
                val revealedForPage = if (page == pagerState.currentPage) isNumberRevealed else false
                InteractiveDetailsCardFace(
                    card = card,
                    isNumberRevealed = revealedForPage,
                    onToggleReveal = { isNumberRevealed = !isNumberRevealed },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            if (cards.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    cards.forEachIndexed { idx, _ ->
                        val selected = idx == pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(5.dp)
                                .width(if (selected) 18.dp else 5.dp)
                                .clip(CircleShape)
                                .background(if (selected) BlueAccentSoft else CharcoalBorder)
                        )
                    }
                }
            }

            // Category, Key Features & Rewards below the interactive card
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CharcoalCard,
                    border = BorderStroke(1.dp, CharcoalBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "CATEGORY",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextMuted
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = currentCard.category.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "CLIPBOARD EXPORT",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextMuted
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Disabled",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }

                // Key Features
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CharcoalCard,
                    border = BorderStroke(1.dp, CharcoalBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "KEY FEATURES",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (currentCard.keyFeatures.isEmpty()) {
                            Text(
                                text = "No key features recorded",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                currentCard.keyFeatures.forEach { feature ->
                                    Surface(
                                        color = CharcoalElevated,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, CharcoalBorder)
                                    ) {
                                        Text(
                                            text = feature,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Rewards
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CharcoalCard,
                    border = BorderStroke(1.dp, CharcoalBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "REWARDS & BENEFITS",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = currentCard.rewards.ifBlank { "No rewards notes recorded" },
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (currentCard.rewards.isBlank()) TextSecondary else TextPrimary
                        )
                    }
                }

                Text(
                    text = "Security notice: CVV/CVC and ATM PINs are never stored by Offline Card Vault.",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }
        }
    }

    if (showDeleteDialog && currentCard != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = CharcoalCard,
            title = { Text("Delete Card?", color = TextPrimary) },
            text = {
                Text(
                    "Remove ${currentCard.bankName} (${CardValidator.maskCardNumber(currentCard.cardNumber)}) from your encrypted vault?",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        val idToDelete = currentCard.id
                        scope.launch {
                            repository.deleteCard(idToDelete)
                            if (cards.size <= 1) {
                                onBack()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseError, contentColor = NavyDeep)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun InteractiveDetailsCardFace(
    card: DebitCard,
    isNumberRevealed: Boolean,
    onToggleReveal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gradient = remember(card.cardNetwork) { detailsGradientForNetwork(card.cardNetwork) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, BlueAccentSoft.copy(alpha = 0.28f)),
        shadowElevation = 14.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(gradient)
                .padding(22.dp)
        ) {
            // Top: Bank Name + Card Brand/Network
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = card.bankName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = card.category.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }

                Surface(
                    color = BlueSubtleContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = card.cardNetwork.displayName.uppercase(),
                        style = MaterialTheme.typography.labelLarge.copy(
                            letterSpacing = 1.2.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = BlueAccentSoft,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Center: Full Card Number (masked by default with inline reveal toggle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.CenterStart),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isNumberRevealed) {
                        CardValidator.formatCardNumber(card.cardNumber)
                    } else {
                        CardValidator.maskCardNumber(card.cardNumber)
                    },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )

                IconButton(onClick = onToggleReveal) {
                    Icon(
                        imageVector = if (isNumberRevealed) VaultIcons.VisibilityOff else VaultIcons.Visibility,
                        contentDescription = if (isNumberRevealed) "Mask card number" else "Reveal card number",
                        tint = BlueAccentSoft
                    )
                }
            }

            // Bottom: Cardholder Name + Expiry Date
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CARDHOLDER",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = card.cardholderName.uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.sp),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "VALID THRU",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = card.formattedExpiry,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

private fun detailsGradientForNetwork(network: CardNetwork): Brush {
    val accentTint = when (network) {
        CardNetwork.VISA -> Color(0xFF1A2D5A)
        CardNetwork.MASTERCARD -> Color(0xFF1E2642)
        CardNetwork.RUPAY -> Color(0xFF162C46)
        CardNetwork.AMEX -> Color(0xFF1A304C)
        CardNetwork.DISCOVER -> Color(0xFF1F283D)
        CardNetwork.MAESTRO -> Color(0xFF18263F)
        CardNetwork.OTHER -> CharcoalElevated
    }
    return Brush.linearGradient(
        colors = listOf(
            CharcoalCard,
            accentTint,
            NavySurface
        )
    )
}
