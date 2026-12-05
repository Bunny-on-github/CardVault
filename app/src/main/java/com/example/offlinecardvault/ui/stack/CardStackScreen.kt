package com.example.offlinecardvault.ui.stack

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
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
                    AnimatedContent(
                        targetState = uiState.isExpanded,
                        transitionSpec = {
                            if (targetState) {
                                (fadeIn(tween(220)) + slideInVertically(tween(260)) { -it / 6 }) togetherWith
                                    (fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 8 })
                            } else {
                                (fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 6 }) togetherWith
                                    (fadeOut(tween(180)) + slideOutVertically(tween(220)) { -it / 8 })
                            }
                        },
                        label = "CardStackExpandTransition"
                    ) { expanded ->
                        if (expanded) {
                            ExpandedCardSelector(
                                uiState = uiState,
                                onSelectCard = { realIdx -> viewModel.selectCardAndCollapse(realIdx) },
                                onCollapse = { viewModel.collapseSelector() }
                            )
                        } else {
                            CircularVerticalCardStack(
                                uiState = uiState,
                                onAdvanceCircular = { viewModel.advanceCircular() },
                                onExpandSelector = { viewModel.expandSelector() },
                                onSelectCardIndex = { realIdx -> viewModel.setActiveIndex(realIdx) },
                                onActiveCardTap = onCardSelected
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class DragAxis { NONE, HORIZONTAL, VERTICAL }

/**
 * Normal Card View with vertically stacked cards and circular horizontal swipe navigation:
 * - Swiping left OR right moves the active card to the back of the circular queue and advances
 *   to the next card (wrapping from the last card back to the first).
 * - Swiping down smoothly expands the card selector.
 */
@Composable
private fun CircularVerticalCardStack(
    uiState: CardStackUiState,
    onAdvanceCircular: () -> Unit,
    onExpandSelector: () -> Unit,
    onSelectCardIndex: (Int) -> Unit,
    onActiveCardTap: (Long) -> Unit
) {
    val cards = uiState.cards
    val activeIndex = uiState.activeIndex
    val scope = rememberCoroutineScope()
    val dragOffsetX = remember { Animatable(0f) }
    val dragOffsetY = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var deckWidthPx by remember { mutableFloatStateOf(900f) }
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val expandThresholdPx = with(density) { 68.dp.toPx() }

    // Render up to 4 cards in circular queue order (0 = active front card, 1..3 = stacked behind).
    val visibleQueueCount = minOf(4, cards.size)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp)
            .pointerInput(cards.size, activeIndex) {
                val velocityTracker = VelocityTracker()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    velocityTracker.resetTracking()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)

                    var axis = DragAxis.NONE
                    var totalDx = 0f
                    var totalDy = 0f

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            // Gesture ended
                            val velocity = velocityTracker.calculateVelocity()
                            when (axis) {
                                DragAxis.HORIZONTAL -> {
                                    val offsetX = dragOffsetX.value
                                    val threshold = deckWidthPx * 0.22f
                                    val shouldAdvance = cards.size > 1 &&
                                        (abs(offsetX) > threshold || abs(velocity.x) > 550f)

                                    scope.launch {
                                        if (shouldAdvance) {
                                            val exitTarget = if (offsetX < 0f || (offsetX == 0f && velocity.x < 0f)) {
                                                -deckWidthPx * 1.15f
                                            } else {
                                                deckWidthPx * 1.15f
                                            }
                                            dragOffsetX.animateTo(
                                                targetValue = exitTarget,
                                                animationSpec = tween(durationMillis = 170)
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
                                        isDragging = false
                                    }
                                }

                                DragAxis.VERTICAL -> {
                                    val offsetY = dragOffsetY.value
                                    val shouldExpand = offsetY > expandThresholdPx || velocity.y > 550f
                                    scope.launch {
                                        if (shouldExpand) {
                                            dragOffsetY.snapTo(0f)
                                            onExpandSelector()
                                        } else {
                                            dragOffsetY.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMedium
                                                )
                                            )
                                        }
                                        isDragging = false
                                    }
                                }

                                DragAxis.NONE -> {
                                    isDragging = false
                                }
                            }
                            break
                        }

                        val delta = change.positionChange()
                        if (delta != Offset.Zero) {
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            totalDx += delta.x
                            totalDy += delta.y

                            if (axis == DragAxis.NONE) {
                                if (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop) {
                                    axis = if (abs(totalDx) >= abs(totalDy)) {
                                        DragAxis.HORIZONTAL
                                    } else {
                                        DragAxis.VERTICAL
                                    }
                                    isDragging = true
                                }
                            }

                            when (axis) {
                                DragAxis.HORIZONTAL -> {
                                    change.consume()
                                    val rawX = dragOffsetX.value + delta.x
                                    val dampedX = if (cards.size <= 1) rawX * 0.25f else rawX
                                    scope.launch { dragOffsetX.snapTo(dampedX) }
                                }

                                DragAxis.VERTICAL -> {
                                    change.consume()
                                    val rawY = (dragOffsetY.value + delta.y).coerceAtLeast(0f)
                                    scope.launch { dragOffsetY.snapTo(rawY * 0.65f) }
                                }

                                DragAxis.NONE -> Unit
                            }
                        }
                    }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
                .onSizeChanged { deckWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .graphicsLayer {
                    translationY = dragOffsetY.value * 0.55f
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            val currentDragX = dragOffsetX.value
            val swipeProgress = (abs(currentDragX) / (deckWidthPx * 0.62f)).coerceIn(0f, 1f)
            val expandPullProgress = (dragOffsetY.value / expandThresholdPx).coerceIn(0f, 1f)
            val verticalPeekStepPx = with(density) { 46.dp.toPx() }

            // Draw back-to-front (largest queueOffset first, 0 last on top)
            for (queueOffset in (visibleQueueCount - 1) downTo 0) {
                val card = uiState.cardAtQueueOffset(queueOffset) ?: continue
                val realIndex = uiState.realIndexAtQueueOffset(queueOffset)

                key(card.id) {
                    val translationX: Float
                    val translationY: Float
                    val scale: Float
                    val alpha: Float
                    val rotationZ: Float
                    val zIndex: Float

                    if (queueOffset == 0) {
                        translationX = currentDragX
                        translationY = 0f
                        scale = 1f - 0.03f * swipeProgress
                        alpha = (1f - 0.28f * swipeProgress).coerceIn(0.6f, 1f)
                        rotationZ = (currentDragX / deckWidthPx) * 8f
                        zIndex = 10f
                    } else {
                        // Cards behind rise smoothly forward during either horizontal swipe or downward expand pull
                        val effectiveOffset = (queueOffset - swipeProgress).coerceAtLeast(0f)
                        val pullFanOut = 1f + 0.35f * expandPullProgress
                        translationX = 0f
                        translationY = -verticalPeekStepPx * effectiveOffset * pullFanOut
                        scale = (1f - 0.045f * effectiveOffset).coerceAtLeast(0.84f)
                        alpha = (1f - 0.14f * effectiveOffset).coerceIn(0.45f, 1f)
                        rotationZ = 0f
                        zIndex = 10f - queueOffset
                    }

                    val showActiveSummary = queueOffset == 0 && !isDragging &&
                        abs(currentDragX) < 12f && dragOffsetY.value < 12f

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .zIndex(zIndex)
                            .graphicsLayer {
                                this.translationX = translationX
                                this.translationY = translationY
                                this.scaleX = scale
                                this.scaleY = scale
                                this.alpha = alpha
                                this.rotationZ = rotationZ
                            }
                    ) {
                        WalletStackCardFace(
                            card = card,
                            showActiveSummary = showActiveSummary,
                            onClick = {
                                if (queueOffset == 0 && !isDragging) {
                                    onActiveCardTap(card.id)
                                } else if (queueOffset > 0 && !isDragging) {
                                    onSelectCardIndex(realIndex)
                                }
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Circular position indicators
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
            text = "${activeIndex + 1} of ${cards.size} · Swipe left/right for next · Swipe down for all",
            style = MaterialTheme.typography.labelMedium,
            color = TextMuted,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Expanded vertically scrollable selector displaying all cards in compact stacked form.
 * Each card shows ONLY card brand/network and cardholder's first name.
 * Swiping up collapses back to the normal card stack.
 */
@Composable
private fun ExpandedCardSelector(
    uiState: CardStackUiState,
    onSelectCard: (Int) -> Unit,
    onCollapse: () -> Unit
) {
    val cards = uiState.cards
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val collapseDragY = remember { Animatable(0f) }
    val density = LocalDensity.current
    val collapseThresholdPx = with(density) { 56.dp.toPx() }

    val nestedScrollConnection = remember(listState, collapseThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // If user pulls back down while partially pulled up to collapse, consume back to 0 first.
                if (source == NestedScrollSource.UserInput && available.y > 0f && collapseDragY.value < 0f) {
                    val next = (collapseDragY.value + available.y).coerceAtMost(0f)
                    val consumedY = next - collapseDragY.value
                    scope.launch { collapseDragY.snapTo(next) }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y < 0f && !listState.canScrollForward) {
                    val next = (collapseDragY.value + available.y * 0.7f).coerceAtMost(0f)
                    scope.launch { collapseDragY.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val pulledUp = collapseDragY.value
                if (pulledUp < -collapseThresholdPx ||
                    (!listState.canScrollForward && available.y < -700f)
                ) {
                    collapseDragY.snapTo(0f)
                    onCollapse()
                } else if (pulledUp < 0f) {
                    collapseDragY.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                    )
                }
                return Velocity.Zero
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .graphicsLayer {
                translationY = collapseDragY.value * 0.5f
            }
    ) {
        // Dedicated swipe-up header handle so users can collapse from anywhere regardless of list length
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var dragUp = 0f
                    detectVerticalDragGestures(
                        onDragStart = { dragUp = 0f },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            dragUp = (dragUp + dragAmount).coerceAtMost(0f)
                            scope.launch { collapseDragY.snapTo(dragUp * 0.7f) }
                        },
                        onDragEnd = {
                            scope.launch {
                                if (collapseDragY.value < -collapseThresholdPx * 0.65f) {
                                    collapseDragY.snapTo(0f)
                                    onCollapse()
                                } else {
                                    collapseDragY.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                collapseDragY.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                            }
                        }
                    )
                }
                .padding(top = 6.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(CharcoalBorder)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "All Cards (${cards.size}) · Tap to select · Swipe up to collapse",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .nestedScroll(nestedScrollConnection),
            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(
                count = cards.size,
                key = { queueOffset -> uiState.cardAtQueueOffset(queueOffset)!!.id }
            ) { queueOffset ->
                val card = uiState.cardAtQueueOffset(queueOffset) ?: return@items
                val realIndex = uiState.realIndexAtQueueOffset(queueOffset)
                CompactSelectorCardItem(
                    card = card,
                    isActive = queueOffset == 0,
                    onClick = { onSelectCard(realIndex) }
                )
            }
        }
    }
}

/**
 * Compact selector item displaying ONLY card brand/network and cardholder's first name.
 */
@Composable
private fun CompactSelectorCardItem(
    card: DebitCard,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val gradient = remember(card.cardNetwork) { cardGradientForNetwork(card.cardNetwork) }
    val firstName = remember(card.cardholderName) { firstNameOnly(card.cardholderName) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(82.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "Select ${card.cardNetwork.displayName} card for $firstName"
            },
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) BlueAccentSoft else CharcoalBorder
        ),
        shadowElevation = if (isActive) 8.dp else 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(gradient)
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = card.cardNetwork.displayName.uppercase(),
                style = MaterialTheme.typography.titleMedium.copy(
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = BlueAccentSoft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = firstName.uppercase(),
                style = MaterialTheme.typography.titleMedium.copy(
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

internal fun firstNameOnly(fullName: String): String =
    fullName.trim().split(Regex("\\s+")).firstOrNull().orEmpty()

/**
 * Normal-view card face inside the vertical stack.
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
