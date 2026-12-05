package com.example.offlinecardvault.ui.stack

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import com.example.offlinecardvault.domain.model.CardNetwork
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
import com.example.offlinecardvault.ui.theme.TextMuted
import com.example.offlinecardvault.ui.theme.TextPrimary
import com.example.offlinecardvault.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardStackScreen(
    viewModel: CardStackViewModel,
    onCardSelected: (Long) -> Unit,
    onAddCardClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = NavyDeep,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = TextPrimary
                ),
                title = {
                    Text(
                        text = "Card Vault",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                },
                actions = {
                    IconButton(onClick = onAddCardClick) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add card",
                            tint = TextPrimary
                        )
                    }
                    IconButton(onClick = { viewModel.lockVault() }) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Lock vault",
                            tint = TextSecondary
                        )
                    }
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = TextSecondary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(NavyDeep, NavySurface, NavyDeep)
                    )
                )
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            when {
                uiState.isLoading && uiState.cards.isEmpty() -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            color = BlueAccentSoft,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Decrypting vault…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }

                uiState.cards.isEmpty() -> {
                    EmptyVaultContent(
                        onAddCardClick = onAddCardClick,
                        onLoadDemoClick = { viewModel.loadSyntheticDemoCards() }
                    )
                }

                else -> {
                    SamsungStyleVerticalCardStack(
                        cards = uiState.cards,
                        activeIndex = uiState.activeIndex,
                        onNextCard = { viewModel.nextCard() },
                        onPreviousCard = { viewModel.previousCard() },
                        onSelectCardIndex = { viewModel.setActiveIndex(it) },
                        onActiveCardTap = onCardSelected
                    )
                }
            }
        }
    }
}

/**
 * Samsung Wallet-inspired vertical overlapping card stack.
 *
 * - Vertical swipes (up/down) smoothly cycle through nearby cards using GPU-only `graphicsLayer` transforms.
 * - Stacked cards and cards in vertical motion remain minimal (network + cardholder name only) for
 *   zero clutter and fast rendering.
 * - The settled active front card displays quick-reference info (brand, bank name, last 4 digits, expiry)
 *   and opens full details on tap.
 */
@Composable
private fun SamsungStyleVerticalCardStack(
    cards: List<DebitCard>,
    activeIndex: Int,
    onNextCard: () -> Unit,
    onPreviousCard: () -> Unit,
    onSelectCardIndex: (Int) -> Unit,
    onActiveCardTap: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }
    var isDraggingVertically by remember { mutableStateOf(false) }
    var deckHeightPx by remember { mutableFloatStateOf(950f) }
    val density = LocalDensity.current

    // Windowed rendering: render at most 5 nearby cards around activeIndex.
    val nearbyIndices = remember(cards.size, activeIndex) {
        ((activeIndex - 1)..(activeIndex + 3)).filter { it in cards.indices }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
                .onSizeChanged { deckHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(activeIndex, cards.size) {
                    val velocityTracker = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = {
                            isDraggingVertically = true
                            velocityTracker.resetTracking()
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val rawTarget = dragOffsetY.value + dragAmount
                            val hasNext = activeIndex < cards.lastIndex
                            val hasPrev = activeIndex > 0
                            // Swipe UP (<0) advances to next card; swipe DOWN (>0) goes to previous card
                            val damped = when {
                                rawTarget < 0f && !hasNext -> rawTarget * 0.22f
                                rawTarget > 0f && !hasPrev -> rawTarget * 0.22f
                                else -> rawTarget
                            }
                            scope.launch {
                                dragOffsetY.snapTo(damped)
                            }
                        },
                        onDragEnd = {
                            val velocityY = velocityTracker.calculateVelocity().y
                            val offset = dragOffsetY.value
                            val threshold = deckHeightPx * 0.16f
                            val hasNext = activeIndex < cards.lastIndex
                            val hasPrev = activeIndex > 0

                            scope.launch {
                                when {
                                    hasNext && (offset < -threshold || velocityY < -600f) -> {
                                        dragOffsetY.animateTo(
                                            targetValue = -deckHeightPx * 0.72f,
                                            animationSpec = tween(durationMillis = 165)
                                        )
                                        onNextCard()
                                        dragOffsetY.snapTo(0f)
                                    }

                                    hasPrev && (offset > threshold || velocityY > 600f) -> {
                                        dragOffsetY.animateTo(
                                            targetValue = deckHeightPx * 0.72f,
                                            animationSpec = tween(durationMillis = 165)
                                        )
                                        onPreviousCard()
                                        dragOffsetY.snapTo(0f)
                                    }

                                    else -> {
                                        dragOffsetY.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                }
                                isDraggingVertically = false
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                dragOffsetY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMedium)
                                )
                                isDraggingVertically = false
                            }
                        }
                    )
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            val currentDrag = dragOffsetY.value
            val swipeUpProgress = (-currentDrag / (deckHeightPx * 0.55f)).coerceIn(0f, 1f)
            val swipeDownProgress = (currentDrag / (deckHeightPx * 0.55f)).coerceIn(0f, 1f)
            val verticalPeekStepPx = with(density) { 46.dp.toPx() }

            // Draw back-to-front so active card sits cleanly on top
            val drawOrder = nearbyIndices.sortedByDescending { it - activeIndex }
            drawOrder.forEach { index ->
                val card = cards[index]
                val delta = index - activeIndex

                key(card.id) {
                    val translationY: Float
                    val scale: Float
                    val alpha: Float
                    val zIndex: Float

                    when {
                        delta == 0 -> {
                            translationY = if (currentDrag > 0f && activeIndex > 0) {
                                // Current active card steps back upward into stacked slot as previous returns
                                -verticalPeekStepPx * swipeDownProgress
                            } else {
                                currentDrag * 0.85f
                            }
                            scale = if (currentDrag > 0f && activeIndex > 0) {
                                1f - 0.045f * swipeDownProgress
                            } else {
                                1f - 0.03f * swipeUpProgress
                            }
                            alpha = if (currentDrag < 0f) {
                                (1f - 0.45f * swipeUpProgress).coerceIn(0.45f, 1f)
                            } else {
                                1f - 0.14f * swipeDownProgress
                            }
                            zIndex = if (currentDrag > 0f && activeIndex > 0) 9f else 10f
                        }

                        delta > 0 -> {
                            // Cards behind peek upward like Samsung Wallet
                            val effectiveDelta = (delta - swipeUpProgress).coerceAtLeast(0f)
                            translationY = -verticalPeekStepPx * effectiveDelta
                            scale = (1f - 0.045f * effectiveDelta).coerceAtLeast(0.84f)
                            alpha = (1f - 0.14f * effectiveDelta).coerceIn(0.45f, 1f)
                            zIndex = 10f - delta
                        }

                        else -> {
                            // delta == -1 (previous card sliding down into active slot)
                            val reveal = swipeDownProgress
                            translationY = if (currentDrag > 0f) {
                                (deckHeightPx * 0.65f) * (1f - reveal)
                            } else {
                                deckHeightPx * 0.8f
                            }
                            scale = 0.96f + 0.04f * reveal
                            alpha = if (currentDrag > 0f) (0.35f + 0.65f * reveal).coerceIn(0f, 1f) else 0f
                            zIndex = 11f
                        }
                    }

                    val showActiveSummary = delta == 0 && !isDraggingVertically && abs(currentDrag) < 12f

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .zIndex(zIndex)
                            .graphicsLayer {
                                this.translationY = translationY
                                this.scaleX = scale
                                this.scaleY = scale
                                this.alpha = alpha
                            }
                    ) {
                        WalletStackCardFace(
                            card = card,
                            showActiveSummary = showActiveSummary,
                            onClick = {
                                if (delta == 0 && abs(currentDrag) < 14f) {
                                    onActiveCardTap(card.id)
                                } else if (delta > 0) {
                                    onSelectCardIndex(index)
                                }
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Vertical position dots indicator
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            cards.forEachIndexed { idx, _ ->
                val isSelected = idx == activeIndex
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .width(if (isSelected) 22.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) BlueAccentSoft else CharcoalBorder)
                        .clickable { onSelectCardIndex(idx) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "${activeIndex + 1} of ${cards.size} · Swipe up/down · Tap front card for details",
            style = MaterialTheme.typography.labelMedium,
            color = TextMuted,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Samsung Wallet-style card face inside the vertical stack.
 *
 * - Stacked / dragging cards show ONLY network brand and cardholder name (fast, uncluttered).
 * - Settled front card smoothly shows quick-reference summary: network brand, bank name,
 *   masked last 4 digits, expiry, and cardholder name.
 */
@Composable
fun WalletStackCardFace(
    card: DebitCard,
    showActiveSummary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gradient = remember(card.cardNetwork) { cardGradientForNetwork(card.cardNetwork) }
    val lastFour = remember(card.cardNumber) {
        val digits = card.cardNumber.filter(Char::isDigit)
        if (digits.length >= 4) digits.takeLast(4) else digits
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "${card.cardNetwork.displayName} card for ${card.cardholderName}"
            },
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, BlueAccentSoft.copy(alpha = 0.24f)),
        shadowElevation = 14.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(gradient)
                .padding(22.dp)
        ) {
            // Top header bar (always visible on peeking cards in the vertical stack)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = card.cardNetwork.displayName.uppercase(),
                        style = MaterialTheme.typography.labelLarge.copy(
                            letterSpacing = 1.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = BlueAccentSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    AnimatedVisibility(
                        visible = showActiveSummary,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(80))
                    ) {
                        Text(
                            text = card.bankName,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Cardholder name shown cleanly at top-right so stacked cards remain identifiable
                Text(
                    text = card.cardholderName.uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(
                        letterSpacing = 0.9.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Quick-reference details appear only when settled at the front/top of stack
            AnimatedVisibility(
                visible = showActiveSummary,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(80)),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "CARD ENDING IN",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMuted
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "•••• $lastFour",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "EXPIRES",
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
}

private fun cardGradientForNetwork(network: CardNetwork): Brush {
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

@Composable
private fun EmptyVaultContent(
    onAddCardClick: () -> Unit,
    onLoadDemoClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(BlueSubtleContainer)
                .border(1.dp, CharcoalBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = VaultIcons.CreditCard,
                contentDescription = null,
                tint = BlueAccentSoft,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "No Cards Stored",
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Add a personal debit card reference or load synthetic demo cards to preview the vault.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onAddCardClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BlueAccent)
        ) {
            Text("Add Debit Card", fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onLoadDemoClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, CharcoalBorder)
        ) {
            Text("Load Synthetic Demo Cards", color = TextSecondary)
        }
    }
}
