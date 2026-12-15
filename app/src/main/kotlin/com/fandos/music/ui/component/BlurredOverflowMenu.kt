/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.fandos.music.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.fandos.music.LocalAnimationsDisabled
import com.fandos.music.R
import dev.chrisbanes.haze.HazeState
import kotlin.math.PI
import kotlin.math.sin

/**
 * Apple iOS 26 Liquid Glass morphing overflow menu (inspired by `titik 3 animasi.mp4`
 * and Fando's Music web `ActionMenu.jsx`).
 *
 * Smoothly expands out of the circular `...` Liquid Glass trigger button as a shimmering
 * refractive liquid droplet with spring physics, fading in content as the bubble opens
 * and shrinking cleanly back into the circle when dismissed.
 */
@Composable
fun BlurredOverflowMenu(
    expanded: Boolean,
    hazeState: HazeState,
    pureBlack: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    pivotFractionX: Float = 0.90f,
    pivotFractionY: Float = 0.04f,
    content: @Composable ColumnScope.() -> Unit,
) {
    val animationsDisabled = LocalAnimationsDisabled.current
    var keepPopupMounted by remember { mutableStateOf(expanded) }
    val morphProgress = remember { Animatable(if (expanded) 1f else 0f) }

    LaunchedEffect(expanded, animationsDisabled) {
        if (expanded) {
            keepPopupMounted = true
            if (animationsDisabled) {
                morphProgress.snapTo(1f)
            } else {
                morphProgress.animateTo(
                    targetValue = 1f,
                    animationSpec =
                        spring(
                            dampingRatio = 0.74f,
                            stiffness = 400f,
                        ),
                )
            }
        } else if (keepPopupMounted) {
            if (animationsDisabled) {
                morphProgress.snapTo(0f)
            } else {
                morphProgress.animateTo(
                    targetValue = 0f,
                    animationSpec =
                        spring(
                            dampingRatio = 0.86f,
                            stiffness = 500f,
                        ),
                )
            }
            keepPopupMounted = false
        }
    }

    if (!keepPopupMounted) return

    val progress = morphProgress.value.coerceIn(0f, 1.08f)
    val clampedProgress = progress.coerceIn(0f, 1f)
    // Shimmer bloom peaks mid-morph (just like the luminous liquid droplet in titik 3 animasi.mp4)
    val morphShimmer = sin(clampedProgress * PI.toFloat()).coerceIn(0f, 1f)
    val cornerDp = lerp(28f, 22f, clampedProgress).dp
    val shape = RoundedCornerShape(cornerDp)
    val isDarkSurface =
        pureBlack || MaterialTheme.colorScheme.surface.luminance() < MaterialTheme.colorScheme.onSurface.luminance()
    val menuTitle = stringResource(R.string.more_options)

    DropdownMenuPopup(
        expanded = keepPopupMounted,
        onDismissRequest = onDismissRequest,
    ) {
        val scaleXValue = lerp(0.18f, 1f, progress).coerceAtLeast(0.14f)
        val scaleYValue = lerp(0.14f, 1f, progress).coerceAtLeast(0.12f)
        val containerAlpha = (clampedProgress / 0.16f).coerceIn(0f, 1f)
        // Content appears after droplet opens and fades out early while droplet collapses back
        val contentAlpha = ((clampedProgress - 0.24f) / 0.56f).coerceIn(0f, 1f)

        Box(
            modifier =
                modifier
                    .width(268.dp)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(pivotFractionX, pivotFractionY)
                        scaleX = scaleXValue
                        scaleY = scaleYValue
                        alpha = containerAlpha
                    }.shadow(
                        elevation = (16.dp * clampedProgress).coerceAtLeast(0.dp),
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = if (isDarkSurface) 0.50f else 0.18f),
                        spotColor = Color.Black.copy(alpha = if (isDarkSurface) 0.62f else 0.24f),
                    ).clip(shape),
        ) {
            // Live AGSL Liquid Glass refractive surface
            FloatingBarGlassBackground(
                hazeState = hazeState,
                shape = shape,
                pureBlack = pureBlack,
                variant = LiquidGlassVariant.OVERLAY,
                highlightBoost = morphShimmer * 0.85f,
                modifier = Modifier.matchParentSize(),
            )

            // Mid-morph luminous liquid-droplet specular flash (matches titik 3 animasi.mp4)
            if (morphShimmer > 0.02f) {
                Box(
                    modifier =
                        Modifier
                            .matchParentSize()
                            .background(
                                Brush.radialGradient(
                                    colors =
                                        listOf(
                                            Color(0xFF9AC8FF).copy(alpha = morphShimmer * if (isDarkSurface) 0.24f else 0.34f),
                                            Color.White.copy(alpha = morphShimmer * 0.12f),
                                            Color.Transparent,
                                        ),
                                ),
                            ),
                )
            }

            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .semantics { paneTitle = menuTitle }
                        .heightIn(max = 560.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp)
                        .graphicsLayer {
                            alpha = contentAlpha
                        },
                content = content,
            )
        }
    }
}

@Composable
fun OverflowMenuDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.padding(horizontal = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
    )
}
