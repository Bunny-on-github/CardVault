package com.example.offlinecardvault.ui.stack

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.offlinecardvault.audio.NoOpSoundEffectsPlayer
import com.example.offlinecardvault.audio.SoundEffectsPlayer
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
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardStackScreen(
    viewModel: CardStackViewModel,
    soundEffects: SoundEffectsPlayer = NoOpSoundEffectsPlayer,
    onCardSelected: (Long) -> Unit,
    onAddCardClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    BackHandler(enabled = uiState.isExpanded) {
        soundEffects.playStackSettle()
        viewModel.collapseSelector()
    }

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
                    LiftedWalletCardDeck(
                        uiState = uiState,
                        soundEffects = soundEffects,
                        onAdvanceCircular = { viewModel.advanceCircular() },
                        onLiftDeck = { viewModel.expandSelector() },
                        onLowerDeck = { viewModel.collapseSelector() },
                        onSelectCardAndLower = { realIdx -> viewModel.selectCardAndCollapse(realIdx) },
                        onSelectCardIndex = { realIdx -> viewModel.setActiveIndex(realIdx) },
                        onActiveCardTap = onCardSelected
                    )
                }
            }
        }
    }
}

private enum class DeckDragAxis { NONE, HORIZONTAL, VERTICAL }

/**
 * Unified GPU-accelerated overlapping card deck with zero-recomposition swipe and lift physics:
 *
 * - Normal resting view (`isExpanded == false`):
 *   - Swipe left or right → circularly moves the active card to the back of the queue.
 *   - Swipe up → smoothly lifts and fans out the cards in place.
 *   - Tap front card → opens Card Details.
 * - Lifted view (`isExpanded == true`):
 *   - Scroll up or down → glides smoothly between all lifted cards.
 *   - Tap any lifted card → brings it to front focus and settles the deck back down.
 *   - Pull down past the front card (or swipe down on the top handle) → lowers the deck.
 */
@Composable
private fun LiftedWalletCardDeck(
    uiState: CardStackUiState,
    soundEffects: SoundEffectsPlayer,
    onAdvanceCircular: () -> Unit,
    onLiftDeck: () -> Unit,
    onLowerDeck: () -> Unit,
    onSelectCardAndLower: (Int) -> Unit,
    onSelectCardIndex: (Int) -> Unit,
    onActiveCardTap: (Long) -> Unit
) {
    val cards = uiState.cards
    val activeIndex = uiState.activeIndex
    val isLifted = uiState.isExpanded

    val scope = rememberCoroutineScope()
    val liftProgress = remember { Animatable(0f) }
    val scrollPosition = remember { Animatable(0f) }
    val dragOffsetX = remember { Animatable(0f) }
    val liftGesturePull = remember { Animatable(0f) }
    var isHorizontalDragging by remember { mutableStateOf(false) }

    var deckWidthPx by remember { mutableFloatStateOf(900f) }
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val restPeekStepPx = with(density) { 42.dp.toPx() }
    val liftedPeekStepPx = with(density) { 78.dp.toPx() }
    val liftedScrollStepPx = with(density) { 108.dp.toPx() }
    val liftThresholdPx = with(density) { 54.dp.toPx() }

    LaunchedEffect(isLifted) {
        if (isLifted) {
            liftProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        } else {
            launch {
                scrollPosition.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.85f,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
            liftProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    // Recompose only when the discrete focused queue index changes while scrolling lifted cards.
    val focusedQueueCenter by remember(cards.size) {
        derivedStateOf {
            if (!isLifted) 0
            else scrollPosition.value.roundToInt().coerceIn(0, (cards.size - 1).coerceAtLeast(0))
        }
    }

    var lastTickCenter by remember { mutableIntStateOf(0) }
    LaunchedEffect(focusedQueueCenter, isLifted) {
        if (isLifted && focusedQueueCenter != lastTickCenter) {
            soundEffects.playCardTap()
        }
        lastTickCenter = focusedQueueCenter
    }

    // Windowed rendering around current scroll center so at most 6 cards are composed at once.
    val visibleOffsets = remember(cards.size, focusedQueueCenter, isLifted) {
        if (!isLifted) {
            val count = minOf(4, cards.size)
            (0 until count).toList()
        } else {
            val start = (focusedQueueCenter - 1).coerceAtLeast(0)
            val end = (focusedQueueCenter + 4).coerceAtMost(cards.lastIndex)
            (start..end).toList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp)
            .pointerInput(cards.size, activeIndex, isLifted) {
                val velocityTracker = VelocityTracker()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    velocityTracker.resetTracking()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)

                    var axis = DeckDragAxis.NONE
                    var totalDx = 0f
                    var totalDy = 0f
                    var lowerPullDy = 0f

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            val velocity = velocityTracker.calculateVelocity()
                            when {
                                !isLifted && axis == DeckDragAxis.HORIZONTAL -> {
                                    val offsetX = dragOffsetX.value
                                    val threshold = deckWidthPx * 0.22f
                                    val shouldAdvance = cards.size > 1 &&
                                        (abs(offsetX) > threshold || abs(velocity.x) > 550f)

                                    scope.launch {
                                        if (shouldAdvance) {
                                            soundEffects.playCardSwipe()
                                            val exitTarget =
                                                if (offsetX < 0f || (offsetX == 0f && velocity.x < 0f)) {
                                                    -deckWidthPx * 1.15f
                                                } else {
                                                    deckWidthPx * 1.15f
                                                }
                                            dragOffsetX.animateTo(
                                                targetValue = exitTarget,
                                                animationSpec = tween(durationMillis = 165)
                                            )
                                            onAdvanceCircular()
                                            dragOffsetX.snapTo(0f)
                                        } else {
                                            dragOffsetX.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                        }
                                        isHorizontalDragging = false
                                    }
                                }

                                !isLifted && axis == DeckDragAxis.VERTICAL -> {
                                    val pulledUp = liftGesturePull.value
                                    val shouldLift = pulledUp > liftThresholdPx || velocity.y < -520f
                                    scope.launch {
                                        if (shouldLift) {
                                            soundEffects.playStackLift()
                                            liftGesturePull.snapTo(0f)
                                            onLiftDeck()
                                        } else {
                                            liftGesturePull.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(stiffness = Spring.StiffnessMedium)
                                            )
                                        }
                                    }
                                }

                                isLifted && axis == DeckDragAxis.VERTICAL -> {
                                    val maxScroll = (cards.size - 1).coerceAtLeast(0).toFloat()
                                    val shouldLower =
                                        (scrollPosition.value <= 0.15f &&
                                            (lowerPullDy > liftThresholdPx || velocity.y > 650f))
                                    scope.launch {
                                        if (shouldLower) {
                                            soundEffects.playStackSettle()
                                            liftGesturePull.snapTo(0f)
                                            onLowerDeck()
                                        } else {
                                            liftGesturePull.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                            // Momentum-assisted snap to nearest lifted card
                                            val projected = scrollPosition.value - (velocity.y / liftedScrollStepPx) * 0.18f
                                            val targetIndex = projected.roundToInt()
                                                .coerceIn(0, (cards.size - 1).coerceAtLeast(0))
                                                .toFloat()
                                                .coerceIn(0f, maxScroll)
                                            scrollPosition.animateTo(
                                                targetValue = targetIndex,
                                                animationSpec = spring(
                                                    dampingRatio = 0.84f,
                                                    stiffness = Spring.StiffnessMedium
                                                )
                                            )
                                        }
                                    }
                                }

                                else -> {
                                    isHorizontalDragging = false
                                }
                            }
                            break
                        }

                        val delta = change.positionChange()
                        if (delta != Offset.Zero) {
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            totalDx += delta.x
                            totalDy += delta.y

                            if (axis == DeckDragAxis.NONE) {
                                if (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop) {
                                    axis = if (!isLifted && abs(totalDx) >= abs(totalDy)) {
                                        isHorizontalDragging = true
                                        DeckDragAxis.HORIZONTAL
                                    } else {
                                        DeckDragAxis.VERTICAL
                                    }
                                }
                            }

                            when {
                                !isLifted && axis == DeckDragAxis.HORIZONTAL -> {
                                    change.consume()
                                    val rawX = dragOffsetX.value + delta.x
                                    val dampedX = if (cards.size <= 1) rawX * 0.25f else rawX
                                    scope.launch { dragOffsetX.snapTo(dampedX) }
                                }

                                !isLifted && axis == DeckDragAxis.VERTICAL -> {
                                    change.consume()
                                    // Swipe UP (<0 delta.y) lifts the cards visually
                                    val nextPull = (liftGesturePull.value - delta.y).coerceAtLeast(0f)
                                    scope.launch { liftGesturePull.snapTo(nextPull * 0.85f) }
                                }

                                isLifted && axis == DeckDragAxis.VERTICAL -> {
                                    change.consume()
                                    val maxScroll = (cards.size - 1).coerceAtLeast(0).toFloat()
                                    val nextScroll = scrollPosition.value - (delta.y / liftedScrollStepPx)
                                    if (nextScroll < 0f && delta.y > 0f) {
                                        lowerPullDy += delta.y
                                        scope.launch {
                                            scrollPosition.snapTo(0f)
                                            liftGesturePull.snapTo((-lowerPullDy * 0.5f).coerceAtMost(0f))
                                        }
                                    } else {
                                        lowerPullDy = 0f
                                        val clamped = nextScroll.coerceIn(0f, maxScroll)
                                        scope.launch {
                                            liftGesturePull.snapTo(0f)
                                            scrollPosition.snapTo(clamped)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Subtle handle visible when lifted so users can also swipe down from top to lower anytime
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .pointerInput(isLifted) {
                    if (!isLifted) return@pointerInput
                    var downDelta = 0f
                    detectVerticalDragGestures(
                        onDragStart = { downDelta = 0f },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            downDelta += dragAmount
                        },
                        onDragEnd = {
                            if (downDelta > 36f) {
                                soundEffects.playStackSettle()
                                onLowerDeck()
                            }
                        }
                    )
                }
                .graphicsLayer {
                    alpha = liftProgress.value
                },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = CircleShape,
                color = CharcoalElevated.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, CharcoalBorder),
                modifier = Modifier.clickable(enabled = isLifted) {
                    soundEffects.playStackSettle()
                    onLowerDeck()
                }
            ) {
                Text(
                    text = "Lifted · Scroll cards · Tap to select",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
                .onSizeChanged { deckWidthPx = it.width.toFloat().coerceAtLeast(1f) },
            contentAlignment = Alignment.BottomCenter
        ) {
            // Draw back-to-front so front card sits cleanly on top
            for (i in visibleOffsets.indices.reversed()) {
                val queueOffset = visibleOffsets[i]
                val card = uiState.cardAtQueueOffset(queueOffset) ?: continue
                val realIndex = uiState.realIndexAtQueueOffset(queueOffset)

                key(card.id) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .zIndex(20f - queueOffset)
                            .graphicsLayer {
                                val swipeX = dragOffsetX.value
                                val swipeProgress = (abs(swipeX) / (deckWidthPx * 0.62f)).coerceIn(0f, 1f)
                                val pullPreview = (liftGesturePull.value / liftThresholdPx).coerceIn(0f, 0.45f)
                                val lift = (liftProgress.value + if (liftGesturePull.value > 0f) pullPreview else 0f)
                                    .coerceIn(0f, 1.15f)
                                val lowerBounce = if (liftGesturePull.value < 0f) -liftGesturePull.value else 0f

                                val rel = queueOffset - scrollPosition.value
                                val restStep = restPeekStepPx
                                val liftedStep = liftedPeekStepPx
                                val currentStep = restStep + (liftedStep - restStep) * lift
                                val baseLiftOffset = (-22.dp.toPx()) * lift + lowerBounce * 0.6f

                                when {
                                    rel < 0f -> {
                                        // Scrolled past front while browsing lifted deck: slides gently downward & fades
                                        translationX = 0f
                                        translationY = baseLiftOffset + (-rel * 135.dp.toPx())
                                        val s = (1f + 0.03f * lift + rel * 0.04f).coerceIn(0.88f, 1.04f)
                                        scaleX = s
                                        scaleY = s
                                        alpha = (1f + rel * 1.15f).coerceIn(0f, 1f)
                                        rotationX = 4f * lift
                                        rotationZ = 0f
                                    }

                                    queueOffset == 0 && lift < 0.08f -> {
                                        // Normal resting front card with horizontal swipe transform
                                        translationX = swipeX
                                        translationY = baseLiftOffset
                                        val s = 1f - 0.03f * swipeProgress
                                        scaleX = s
                                        scaleY = s
                                        alpha = (1f - 0.28f * swipeProgress).coerceIn(0.6f, 1f)
                                        rotationX = 0f
                                        rotationZ = (swipeX / deckWidthPx) * 8f
                                    }

                                    else -> {
                                        // Active lifted/stacked card + behind cards
                                        val effectiveRel = if (lift < 0.08f) {
                                            (rel - swipeProgress).coerceAtLeast(0f)
                                        } else {
                                            rel
                                        }
                                        translationX = 0f
                                        translationY = baseLiftOffset - (currentStep * effectiveRel)
                                        val scaleDecay = 0.045f - 0.015f * lift.coerceIn(0f, 1f)
                                        val s = (1f + 0.02f * lift - scaleDecay * effectiveRel).coerceAtLeast(0.82f)
                                        scaleX = s
                                        scaleY = s
                                        val alphaDecay = 0.14f - 0.05f * lift.coerceIn(0f, 1f)
                                        alpha = (1f - alphaDecay * effectiveRel).coerceIn(0.45f, 1f)
                                        rotationX = (4.5f * lift).coerceIn(0f, 6f)
                                        rotationZ = 0f
                                    }
                                }
                            }
                    ) {
                        WalletStackCardFace(
                            card = card,
                            showSummaryContent = queueOffset == 0 && !isLifted,
                            summaryAlphaProvider = {
                                if (queueOffset != 0 || isHorizontalDragging) {
                                    0f
                                } else {
                                    val dragFade = (1f - abs(dragOffsetX.value) / 80f).coerceIn(0f, 1f)
                                    val liftFade = (1f - liftProgress.value * 3.2f).coerceIn(0f, 1f)
                                    dragFade * liftFade
                                }
                            },
                            onClick = {
                                if (isLifted) {
                                    soundEffects.playStackSettle()
                                    onSelectCardAndLower(realIndex)
                                } else if (queueOffset == 0 && !isHorizontalDragging) {
                                    soundEffects.playCardTap()
                                    onActiveCardTap(card.id)
                                } else if (queueOffset > 0 && !isHorizontalDragging) {
                                    soundEffects.playCardTap()
                                    onSelectCardIndex(realIndex)
                                }
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Circular position dots indicator
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            cards.forEachIndexed { idx, _ ->
                val displayActiveRealIdx = if (isLifted) {
                    uiState.realIndexAtQueueOffset(focusedQueueCenter)
                } else {
                    activeIndex
                }
                val isSelected = idx == displayActiveRealIdx
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .width(if (isSelected) 22.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) BlueAccentSoft else CharcoalBorder)
                        .clickable {
                            soundEffects.playCardTap()
                            if (isLifted) {
                                onSelectCardAndLower(idx)
                            } else {
                                onSelectCardIndex(idx)
                            }
                        }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val displayIndex = if (isLifted) {
            uiState.realIndexAtQueueOffset(focusedQueueCenter)
        } else {
            activeIndex
        }
        Text(
            text = if (isLifted) {
                "${displayIndex + 1} of ${cards.size} · Scroll up/down · Tap card to bring forward"
            } else {
                "${displayIndex + 1} of ${cards.size} · Swipe left/right for next · Swipe up to lift"
            },
            style = MaterialTheme.typography.labelMedium,
            color = TextMuted,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Unified GPU-friendly card face used across both resting and lifted states without relayouts.
 *
 * - Top row always displays Card Network Brand & Cardholder Name.
 * - Bottom summary (Bank Name, Masked Last 4, Expiry) fades purely inside `graphicsLayer`
 *   when settled in normal view, avoiding recompositions and layout thrashing during swipes/lifts.
 */
@Composable
fun WalletStackCardFace(
    card: DebitCard,
    showSummaryContent: Boolean = true,
    summaryAlphaProvider: () -> Float,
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
        shadowElevation = 12.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(gradient)
                .padding(22.dp)
        ) {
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
                    if (showSummaryContent) {
                        Text(
                            text = card.bankName,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.graphicsLayer { alpha = summaryAlphaProvider() }
                        )
                    }
                }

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

            if (showSummaryContent) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .graphicsLayer { alpha = summaryAlphaProvider() },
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
