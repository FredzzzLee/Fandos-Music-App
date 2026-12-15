/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.fandos.music.ui.component

import android.view.HapticFeedbackConstants
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.fandos.music.LocalAnimationsDisabled
import com.fandos.music.constants.EnableHapticFeedbackKey
import com.fandos.music.constants.NavigationBarHeight
import com.fandos.music.constants.NavigationBarMaxWidth
import com.fandos.music.ui.screens.Screens
import com.fandos.music.utils.rememberPreference
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

private val AppleCollapsedCircleSize = 58.dp
private val AppleExpandedPillHeight = 68.dp
private val AppleLensOverhangY = 8.dp
private val AppleNavInnerPadding = 5.dp

/**
 * Apple Music iOS 26-inspired Liquid Glass floating navigation toolbar:
 * - Expanded state: single unified Liquid Glass capsule housing all tabs (icon + label)
 *   with Search on the right edge, featuring an interactive touch-and-drag magnified refractive
 *   Liquid Glass droplet lens with spring inertia, velocity squash-and-stretch, and haptic ticks.
 * - Collapsed state (on scroll down): seamlessly morphs into
 *   `[Active Tab Circle]  (open inline slot for MiniPlayer)  [Search Circle]`.
 *   Tapping the left Active Tab circle springs the full bar right back open.
 */
@Composable
internal fun AppleMusicNavigationToolbar(
    items: List<Screens>,
    pureBlack: Boolean,
    hazeState: HazeState,
    modifier: Modifier,
    isSelected: (Screens) -> Boolean,
    onItemClick: (Screens, Boolean) -> Unit,
    onSearchItemDoubleClick: (() -> Unit)?,
    collapseProgressProvider: () -> Float = { 0f },
    onExpandFromCollapse: () -> Unit = {},
) {
    // Keep Search at the right edge so it detaches cleanly into the right circle when collapsed.
    val orderedItems =
        remember(items) {
            val nonSearch = items.filterNot { it == Screens.Search }
            val hasSearch = Screens.Search in items
            if (hasSearch) nonSearch + Screens.Search else nonSearch
        }
    if (orderedItems.isEmpty()) return

    val hasSearch = remember(orderedItems) { orderedItems.lastOrNull() == Screens.Search }
    val selectedIndex = orderedItems.indexOfFirst(isSelected).coerceAtLeast(0)
    val activeScreen = orderedItems.getOrElse(selectedIndex) { orderedItems.first() }
    val activeNonSearchScreen =
        remember(activeScreen, orderedItems) {
            if (activeScreen == Screens.Search) {
                orderedItems.firstOrNull { it != Screens.Search } ?: activeScreen
            } else {
                activeScreen
            }
        }

    val animationsDisabled = LocalAnimationsDisabled.current
    val view = LocalView.current
    val (enableHapticFeedback) = rememberPreference(EnableHapticFeedbackKey, true)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()
    val colorScheme = MaterialTheme.colorScheme
    val isDarkSurface = pureBlack || colorScheme.surface.luminance() < colorScheme.onSurface.luminance()
    val pillShape = remember { RoundedCornerShape(percent = 50) }

    val collapseProgress = collapseProgressProvider().coerceIn(0f, 1f)
    val expandedAlpha = (1f - collapseProgress * 1.9f).coerceIn(0f, 1f)
    val collapsedAlpha = ((collapseProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
    val isCollapsedInteractive = collapseProgress > 0.55f

    // Local HazeState capturing Layer 1 (outer Liquid Glass pill) + Layer 2 (Home/Library/Search icons & text)
    // so Layer 3 (the top refractive glass droplet) physically refracts and bends the icons & labels underneath it!
    val navContentHazeState = rememberHazeState()

    // Drag & lens physics state
    var isTouching by remember { mutableStateOf(false) }
    var hoveredIndex by remember { mutableIntStateOf(selectedIndex) }
    var dragVelocityPx by remember { mutableFloatStateOf(0f) }
    var trackWidthPx by remember { mutableFloatStateOf(0f) }

    val lensPosition = remember { Animatable(selectedIndex.toFloat()) }

    LaunchedEffect(selectedIndex, isTouching) {
        if (!isTouching) {
            hoveredIndex = selectedIndex
            if (animationsDisabled) {
                lensPosition.snapTo(selectedIndex.toFloat())
            } else {
                lensPosition.animateTo(
                    targetValue = selectedIndex.toFloat(),
                    animationSpec =
                        spring(
                            dampingRatio = 0.62f,
                            stiffness = 380f,
                        ),
                )
            }
        }
    }

    val lensLift by animateFloatAsState(
        targetValue = if (isTouching) 1f else 0f,
        animationSpec =
            if (animationsDisabled) {
                snap()
            } else {
                spring(
                    dampingRatio = 0.56f,
                    stiffness = 390f,
                )
            },
        label = "appleGlassLensLift",
    )

    // Brief optical lift even while tapping between tabs so Layer 3 glides & refracts icons smoothly
    val maxSlotIndex = (orderedItems.size - 1).coerceAtLeast(0).toFloat()
    val travelLift =
        if (animationsDisabled) {
            0f
        } else {
            (abs(lensPosition.value - selectedIndex.toFloat()) * 1.45f).coerceIn(0f, 0.90f)
        }
    val effectiveLensLift = maxOf(lensLift, travelLift)

    // Rubber-band edge overshoot when user pushes past the left/right edges
    val edgeOvershoot =
        when {
            lensPosition.value < 0f -> lensPosition.value
            lensPosition.value > maxSlotIndex -> lensPosition.value - maxSlotIndex
            else -> 0f
        }
    val normalizedSlotOffset =
        if (maxSlotIndex > 0f) {
            ((lensPosition.value / maxSlotIndex) - 0.5f) * 2f // -1f (left) .. +1f (right)
        } else {
            0f
        }

    // Layer 3 velocity squash-and-stretch (juicy bouncy spring)
    val velocityStretch by animateFloatAsState(
        targetValue =
            if (isTouching) {
                ((abs(dragVelocityPx) / 34f) + abs(edgeOvershoot) * 0.45f).coerceIn(0f, 0.24f)
            } else {
                0f
            },
        animationSpec = spring(dampingRatio = 0.50f, stiffness = 360f),
        label = "appleGlassVelocityStretch",
    )

    // Layer 1 independent Apple iOS 26 scale animation (WITHOUT moving horizontally or shrinking Layer 2!):
    // - On press/hold: Layer 1 compresses vertically & tightens slightly while Layer 2 (icons/labels) stays steady,
    //   allowing Layer 3 to protrude taller above/below Layer 1's rim and refract Layer 1's bright border into
    //   the signature curved concave dip ("cekungan") seen in Apple Music iOS 26!
    // - On drag/release: subtle elastic scale-up rebound on release (no horizontal translationX drift!).
    val layer1ScaleY by animateFloatAsState(
        targetValue =
            if (animationsDisabled) {
                1f
            } else {
                val pressCompress = effectiveLensLift * 0.088f
                val velocitySqueeze = if (isTouching) (abs(dragVelocityPx) / 52f).coerceIn(0f, 0.025f) else 0f
                (1f - pressCompress - velocitySqueeze).coerceIn(0.88f, 1.04f)
            },
        animationSpec =
            if (animationsDisabled) {
                snap()
            } else {
                spring(dampingRatio = 0.46f, stiffness = 340f)
            },
        label = "appleGlassLayer1ScaleY",
    )
    val layer1ScaleX by animateFloatAsState(
        targetValue =
            if (animationsDisabled) {
                1f
            } else {
                val pressTighten = -effectiveLensLift * 0.012f
                val edgeStretch = (abs(edgeOvershoot) * 0.06f).coerceIn(0f, 0.022f)
                val velocityBreath = if (isTouching) (abs(dragVelocityPx) / 90f).coerceIn(0f, 0.018f) else 0f
                (1f + pressTighten + edgeStretch + velocityBreath).coerceIn(0.97f, 1.035f)
            },
        animationSpec =
            if (animationsDisabled) {
                snap()
            } else {
                spring(dampingRatio = 0.48f, stiffness = 350f)
            },
        label = "appleGlassLayer1ScaleX",
    )

    val latestOrderedItems by rememberUpdatedState(orderedItems)
    val latestIsSelected by rememberUpdatedState(isSelected)
    val latestOnItemClick by rememberUpdatedState(onItemClick)
    val latestOnSearchDoubleClick by rememberUpdatedState(onSearchItemDoubleClick)
    val latestHapticEnabled by rememberUpdatedState(enableHapticFeedback)

    // Track last tap time for Search double-click support
    val searchClickHandler =
        rememberNavigationItemClick(
            screen = Screens.Search,
            selected = isSelected(Screens.Search),
            onItemClick = onItemClick,
            onSearchItemDoubleClick = onSearchItemDoubleClick,
        )
    val latestSearchClickHandler by rememberUpdatedState(searchClickHandler)

    val restingIndicatorColor =
        if (isDarkSurface) {
            Color.White.copy(alpha = 0.13f)
        } else {
            Color.White.copy(alpha = 0.62f)
        }
    val restingIndicatorBorder =
        if (isDarkSurface) {
            Color.White.copy(alpha = 0.22f)
        } else {
            Color.White.copy(alpha = 0.78f)
        }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        BoxWithConstraints(
            modifier =
                Modifier
                    .widthIn(max = NavigationBarMaxWidth)
                    .fillMaxWidth()
                    .height(NavigationBarHeight),
            contentAlignment = Alignment.BottomCenter,
        ) {
            // 1) EXPANDED UNIFIED LIQUID GLASS TAB BAR
            //    Layer 1: Outer Liquid Glass capsule — compresses vertically when held WITHOUT moving Layer 2,
            //             and rebounds elastically on release (zero horizontal shift, matching Apple Music iOS 26!).
            //    Layer 2: Navigation icons & labels (Home, Library, Search) — stays stationary inside `navContentHazeState`.
            //    Layer 3: Top optical refractive Liquid Glass lens droplet protruding slightly taller than shrunken Layer 1,
            //             bending both Layer 2 icons/labels AND Layer 1's bright specular rim into a real concave dip!
            if (expandedAlpha > 0.01f) {
                val collapseScaleX = lerp(1f, 0.88f, collapseProgress)
                val collapseScaleY = lerp(1f, 0.82f, collapseProgress)

                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .requiredHeight(AppleExpandedPillHeight + AppleLensOverhangY * 2)
                            .graphicsLayer {
                                alpha = expandedAlpha
                                scaleX = collapseScaleX
                                scaleY = collapseScaleY
                                translationY =
                                    collapseProgress * with(density) { 10.dp.toPx() } +
                                        with(density) { AppleLensOverhangY.toPx() }
                            }.then(
                                if (!isCollapsedInteractive) {
                                    Modifier.pointerInput(orderedItems.size, layoutDirection) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            val count = latestOrderedItems.size
                                            if (count <= 0 || trackWidthPx <= 0f) return@awaitEachGesture

                                            val padPx = with(density) { AppleNavInnerPadding.toPx() }
                                            val slotWidth = trackWidthPx / count
                                            fun xToContinuousSlot(px: Float): Float {
                                                val localX = px - padPx
                                                val normalized =
                                                    if (layoutDirection == LayoutDirection.Ltr) {
                                                        localX / slotWidth - 0.5f
                                                    } else {
                                                        (trackWidthPx - localX) / slotWidth - 0.5f
                                                    }
                                                // Apple-style rubber-band resistance past edges
                                                val minSlot = 0f
                                                val maxSlot = (count - 1).toFloat()
                                                return when {
                                                    normalized < minSlot ->
                                                        minSlot - (minSlot - normalized) * 0.26f
                                                    normalized > maxSlot ->
                                                        maxSlot + (normalized - maxSlot) * 0.26f
                                                    else -> normalized
                                                }
                                            }

                                            fun continuousSlotToIndex(slot: Float): Int =
                                                slot.roundToInt().coerceIn(0, count - 1)

                                            isTouching = true
                                            dragVelocityPx = 0f
                                            val initialSlot = xToContinuousSlot(down.position.x)
                                            val initialIndex = continuousSlotToIndex(initialSlot)
                                            hoveredIndex = initialIndex
                                            scope.launch {
                                                lensPosition.animateTo(
                                                    targetValue = initialSlot.coerceIn(-0.22f, (count - 1) + 0.22f),
                                                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 520f),
                                                )
                                            }
                                            if (latestHapticEnabled) {
                                                view.performHapticFeedback(
                                                    HapticFeedbackConstants.CLOCK_TICK,
                                                    HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING,
                                                )
                                            }

                                            val verticalCancelSlopPx = with(density) { 96.dp.toPx() }
                                            var lastX = down.position.x
                                            var lastIdx = initialIndex
                                            var cancelled = false

                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Main)
                                                val change =
                                                    event.changes.firstOrNull { it.id == down.id }
                                                        ?: break
                                                if (!change.pressed) {
                                                    change.consume()
                                                    break
                                                }
                                                cancelled = abs(change.position.y - down.position.y) > verticalCancelSlopPx
                                                val curX = change.position.x
                                                val dx = curX - lastX
                                                lastX = curX
                                                dragVelocityPx = dragVelocityPx * 0.42f + dx * 0.58f

                                                val continuous = xToContinuousSlot(curX)
                                                val newIdx = continuousSlotToIndex(continuous)
                                                if (newIdx != lastIdx) {
                                                    lastIdx = newIdx
                                                    hoveredIndex = newIdx
                                                    if (latestHapticEnabled) {
                                                        view.performHapticFeedback(
                                                            HapticFeedbackConstants.CLOCK_TICK,
                                                            HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING,
                                                        )
                                                    }
                                                }
                                                scope.launch {
                                                    lensPosition.snapTo(continuous)
                                                }
                                                if (abs(dx) > 1.5f) {
                                                    change.consume()
                                                }
                                            }

                                            isTouching = false
                                            dragVelocityPx = 0f

                                            if (!cancelled) {
                                                val targetIndex = hoveredIndex.coerceIn(0, count - 1)
                                                val targetScreen = latestOrderedItems[targetIndex]
                                                val alreadySelected = latestIsSelected(targetScreen)
                                                scope.launch {
                                                    lensPosition.animateTo(
                                                        targetValue = targetIndex.toFloat(),
                                                        animationSpec =
                                                            spring(
                                                                dampingRatio = 0.60f,
                                                                stiffness = 380f,
                                                            ),
                                                    )
                                                }
                                                if (targetScreen == Screens.Search && latestOnSearchDoubleClick != null) {
                                                    latestSearchClickHandler()
                                                } else {
                                                    latestOnItemClick(targetScreen, alreadySelected)
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Modifier
                                },
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    val slotCount = orderedItems.size
                    val slotWidthDp =
                        if (trackWidthPx > 0f) {
                            with(density) { (trackWidthPx / slotCount).toDp() }
                        } else {
                            0.dp
                        }
                    val indicatorOffsetPx =
                        if (trackWidthPx > 0f) {
                            if (layoutDirection == LayoutDirection.Ltr) {
                                lensPosition.value * (trackWidthPx / slotCount)
                            } else {
                                trackWidthPx - (lensPosition.value + 1f) * (trackWidthPx / slotCount)
                            }
                        } else {
                            0f
                        }
                    val lensScaleX = 1f + effectiveLensLift * 0.14f + velocityStretch
                    val lensScaleY = (1f + effectiveLensLift * 0.24f - velocityStretch * 0.38f).coerceAtLeast(0.95f)

                    // CAPTURE GROUP (Layer 1 + Resting Pill + Layer 2) with vertical overhang room:
                    // Because `navContentHazeState` includes AppleLensOverhangY above & below Layer 1,
                    // Layer 1's compressed bright specular top & bottom rims sit INSIDE Layer 3's tall lens,
                    // causing Haze 2.1.0's optical shader to naturally bend Layer 1's rim into the Apple iOS 26 concave dip!
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .hazeSource(state = navContentHazeState),
                        contentAlignment = Alignment.Center,
                    ) {
                        // LAYER 1: Outer Liquid Glass capsule — shrinks independently when held (Layer 2 stays steady!)
                        LiquidGlassSurface(
                            shape = pillShape,
                            hazeState = hazeState,
                            pureBlack = pureBlack,
                            variant = LiquidGlassVariant.SURFACE,
                            shadowElevation = if (isDarkSurface) 14.dp else 10.dp,
                            highlightBoost = effectiveLensLift * 0.42f,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(AppleExpandedPillHeight)
                                    .graphicsLayer {
                                        scaleX = layer1ScaleX
                                        scaleY = layer1ScaleY
                                    },
                        ) {}

                        // Inner track: soft resting indicator (when idle) + LAYER 2 (Stationary Icons & Labels)
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(AppleExpandedPillHeight)
                                    .padding(AppleNavInnerPadding)
                                    .selectableGroup()
                                    .onSizeChanged { size ->
                                        trackWidthPx = size.width.toFloat()
                                    },
                        ) {
                            // Resting soft active pill underneath Layer 2 (fades out cleanly as Layer 3 lens lifts)
                            if (slotWidthDp > 0.dp) {
                                val restingAlpha = (1f - effectiveLensLift * 0.92f).coerceIn(0f, 1f)
                                if (restingAlpha > 0.01f) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .width(slotWidthDp)
                                                .fillMaxHeight()
                                                .graphicsLayer {
                                                    translationX = indicatorOffsetPx
                                                    scaleX = lensScaleX
                                                    scaleY = lensScaleY
                                                    alpha = restingAlpha
                                                }.clip(pillShape)
                                                .background(restingIndicatorColor)
                                                .border(0.75.dp, restingIndicatorBorder, pillShape),
                                    )
                                }
                            }

                            // LAYER 2: Navigation icons & labels (Home, Library, Search)
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                orderedItems.forEachIndexed { index, screen ->
                                    key(screen.route) {
                                        val isHighlighted =
                                            if (isTouching) {
                                                hoveredIndex == index
                                            } else {
                                                isSelected(screen)
                                            }
                                        val proximityToLens =
                                            (1f - abs(lensPosition.value - index.toFloat())).coerceIn(0f, 1f)
                                        AppleMusicNavigationItem(
                                            screen = screen,
                                            selected = isHighlighted,
                                            lensMagnification = proximityToLens * effectiveLensLift,
                                            modifier = Modifier.weight(1f).fillMaxHeight(),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // LAYER 3 (ON TOP OF LAYER 2 & PROTRUDING OVER SHRUNKEN LAYER 1!):
                    // Magnifying, crystal-clear optical Liquid Glass lens droplet that samples `navContentHazeState`
                    // so its curved glass rim bends BOTH Home/Library/Search AND Layer 1's top/bottom borders!
                    if (slotWidthDp > 0.dp && effectiveLensLift > 0.01f) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(AppleExpandedPillHeight)
                                    .padding(AppleNavInnerPadding),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .width(slotWidthDp)
                                        .fillMaxHeight()
                                        .graphicsLayer {
                                            translationX = indicatorOffsetPx
                                            scaleX = lensScaleX
                                            scaleY = lensScaleY
                                            alpha = effectiveLensLift
                                            shadowElevation = with(density) { (16.dp * effectiveLensLift).toPx() }
                                            shape = pillShape
                                            clip = true
                                        },
                            ) {
                                if (isShaderGlassSupported) {
                                    FloatingBarGlassBackground(
                                        hazeState = navContentHazeState,
                                        shape = pillShape,
                                        pureBlack = pureBlack,
                                        variant = LiquidGlassVariant.REFRACTIVE_LENS,
                                        highlightBoost = effectiveLensLift,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Color.White.copy(alpha = if (isDarkSurface) 0.14f else 0.24f),
                                                ).border(1.25.dp, Color.White.copy(alpha = 0.58f), pillShape),
                                    )
                                }
                                // Subtle luminous optical rim glow without obscuring the refracted icons/labels
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.radialGradient(
                                                    colors =
                                                        listOf(
                                                            Color.White.copy(alpha = if (isDarkSurface) 0.10f else 0.20f),
                                                            Color.Transparent,
                                                        ),
                                                ),
                                            ),
                                )
                            }
                        }
                    }
                }
            }

            // 2) COLLAPSED APPLE MUSIC INLINE DOCK (on scroll down):
            //    [Active Tab Circle] <--- transparent open gap for inline MiniPlayer ---> [Search Circle]
            if (collapsedAlpha > 0.01f) {
                val circleScale = lerp(0.74f, 1f, collapsedAlpha)
                val horizontalSlidePx = with(density) { 18.dp.toPx() } * (1f - collapsedAlpha)

                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(AppleCollapsedCircleSize)
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Left circular Liquid Glass active-tab button (tapping expands nav bar back!)
                    LiquidGlassCircleButton(
                        onClick = {
                            if (enableHapticFeedback) {
                                view.performHapticFeedback(
                                    HapticFeedbackConstants.CONTEXT_CLICK,
                                    HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING,
                                )
                            }
                            onExpandFromCollapse()
                        },
                        size = AppleCollapsedCircleSize,
                        hazeState = hazeState,
                        pureBlack = pureBlack,
                        contentColor = MaterialTheme.colorScheme.primary,
                        enabled = isCollapsedInteractive,
                        modifier =
                            Modifier.graphicsLayer {
                                alpha = collapsedAlpha
                                scaleX = circleScale
                                scaleY = circleScale
                                translationX = horizontalSlidePx
                            },
                    ) {
                        Icon(
                            painter = painterResource(activeNonSearchScreen.iconIdActive),
                            contentDescription = stringResource(activeNonSearchScreen.titleId),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    // Center pass-through spacer — intentionally does NOT consume touches
                    // so the docked inline MiniPlayer receives taps, play/pause, and horizontal swipe!
                    Spacer(modifier = Modifier.weight(1f))

                    // Right circular Liquid Glass Search button
                    if (hasSearch) {
                        LiquidGlassCircleButton(
                            onClick = {
                                if (enableHapticFeedback) {
                                    view.performHapticFeedback(
                                        HapticFeedbackConstants.CONTEXT_CLICK,
                                        HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING,
                                    )
                                }
                                searchClickHandler()
                            },
                            size = AppleCollapsedCircleSize,
                            hazeState = hazeState,
                            pureBlack = pureBlack,
                            contentColor =
                                if (isSelected(Screens.Search)) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            enabled = isCollapsedInteractive,
                            modifier =
                                Modifier.graphicsLayer {
                                    alpha = collapsedAlpha
                                    scaleX = circleScale
                                    scaleY = circleScale
                                    translationX = -horizontalSlidePx
                                },
                        ) {
                            Icon(
                                painter = painterResource(Screens.Search.iconIdActive),
                                contentDescription = stringResource(Screens.Search.titleId),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleMusicNavigationItem(
    screen: Screens,
    selected: Boolean,
    lensMagnification: Float,
    modifier: Modifier,
) {
    val animationsDisabled = LocalAnimationsDisabled.current
    val motionScheme = MaterialTheme.motionScheme
    val tint by animateColorAsState(
        targetValue =
            if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f)
            },
        animationSpec = if (animationsDisabled) snap() else motionScheme.fastEffectsSpec(),
        label = "appleMusicItemTint",
    )
    val baseScale by animateFloatAsState(
        targetValue = if (selected) 1.05f else 1f,
        animationSpec = if (animationsDisabled) snap() else motionScheme.fastSpatialSpec(),
        label = "appleMusicItemScale",
    )
    val combinedScale = baseScale + lensMagnification * 0.11f
    val title = stringResource(screen.titleId)

    Column(
        modifier =
            modifier
                .semantics {
                    contentDescription = title
                    this.selected = selected
                    role = Role.Tab
                }.graphicsLayer {
                    scaleX = combinedScale
                    scaleY = combinedScale
                },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Crossfade(
            targetState = selected,
            animationSpec = if (animationsDisabled) snap() else motionScheme.fastEffectsSpec(),
            label = "appleMusicItemIcon",
        ) { active ->
            Icon(
                painter = painterResource(if (active) screen.iconIdActive else screen.iconIdInactive),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(23.dp),
            )
        }
        Text(
            text = title,
            color = tint,
            fontSize = 10.5.sp,
            lineHeight = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
