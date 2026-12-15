/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.fandos.music.ui.component

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.GlassOptics
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.hazeGlass

val isGlassBackgroundSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

internal val isShaderGlassSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/**
 * Provides the active backdrop [HazeState] for floating navigation/player surfaces
 * and overlays across Fando's Music so Liquid Glass can be applied consistently everywhere.
 */
val LocalFloatingBarsHazeState = compositionLocalOf<HazeState?> { null }
val LocalMenuHazeState = compositionLocalOf<HazeState?> { null }
val LocalGlassPureBlack = compositionLocalOf { false }

@Immutable
enum class LiquidGlassVariant {
    /** Crisp translucent pill/capsule glass (Navigation Bar, Mini Player, floating buttons). */
    SURFACE,
    /** High-clarity optical magnifier droplet with strong specular highlight (morphing bubble). */
    LENS,
    /**
     * Ultra-clear optical refraction lens drawn ON TOP of Layer 2 navigation icons/labels
     * (Home, Library, Search) so the curved glass edges physically bend and magnify them.
     */
    REFRACTIVE_LENS,
    /** Slightly richer frosted Liquid Glass for legible text-heavy popups, overflow menus, sheets & dialogs. */
    OVERLAY,
    /** Lightweight subtle glass for chips and secondary inline pills. */
    SUBTLE,
}

@OptIn(ExperimentalHazeApi::class)
@Composable
fun FloatingBarGlassBackground(
    hazeState: HazeState,
    shape: RoundedCornerShape,
    pureBlack: Boolean,
    modifier: Modifier = Modifier,
    variant: LiquidGlassVariant = LiquidGlassVariant.SURFACE,
    highlightBoost: Float = 0f,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDarkSurface = pureBlack || colorScheme.surface.luminance() < colorScheme.onSurface.luminance()
    val surfaceColor =
        when {
            pureBlack -> Color(0xFF0A0A10)
            isDarkSurface -> colorScheme.surfaceContainerHigh
            else -> colorScheme.surfaceContainerLowest
        }

    if (!isGlassBackgroundSupported) {
        LegacyLiquidGlassFallback(
            hazeState = hazeState,
            shape = shape,
            surfaceColor = surfaceColor,
            isDarkSurface = isDarkSurface,
            variant = variant,
            highlightBoost = highlightBoost,
            modifier = modifier,
        )
        return
    }

    if (!isShaderGlassSupported) {
        FrostedGlassBackground(
            hazeState = hazeState,
            shape = shape,
            surfaceColor = surfaceColor,
            isDarkSurface = isDarkSurface,
            variant = variant,
            highlightBoost = highlightBoost,
            modifier = modifier,
        )
        return
    }

    val clampedBoost = highlightBoost.coerceIn(0f, 1f)
    val hazeInput = remember(hazeState) { HazeInput.Sources(hazeState) }
    val glassStyle =
        remember(shape, surfaceColor, isDarkSurface, variant, clampedBoost) {
            val base =
                when (variant) {
                    LiquidGlassVariant.SURFACE,
                    LiquidGlassVariant.LENS,
                    LiquidGlassVariant.REFRACTIVE_LENS,
                    LiquidGlassVariant.SUBTLE,
                    -> GlassStyle.clear

                    LiquidGlassVariant.OVERLAY -> GlassStyle.regular
                }
            val tintAlpha =
                when (variant) {
                    LiquidGlassVariant.SURFACE -> if (isDarkSurface) 0.20f else 0.24f
                    LiquidGlassVariant.LENS -> if (isDarkSurface) 0.08f else 0.14f
                    LiquidGlassVariant.REFRACTIVE_LENS -> if (isDarkSurface) 0.04f else 0.07f
                    LiquidGlassVariant.OVERLAY -> if (isDarkSurface) 0.44f else 0.56f
                    LiquidGlassVariant.SUBTLE -> if (isDarkSurface) 0.16f else 0.20f
                }
            val specular =
                when (variant) {
                    LiquidGlassVariant.SURFACE -> (if (isDarkSurface) 0.52f else 0.62f) + clampedBoost * 0.22f
                    LiquidGlassVariant.LENS -> (0.78f + clampedBoost * 0.18f).coerceAtMost(1f)
                    LiquidGlassVariant.REFRACTIVE_LENS -> (0.86f + clampedBoost * 0.14f).coerceAtMost(1f)
                    LiquidGlassVariant.OVERLAY -> (if (isDarkSurface) 0.44f else 0.52f) + clampedBoost * 0.16f
                    LiquidGlassVariant.SUBTLE -> 0.36f + clampedBoost * 0.16f
                }.coerceIn(0f, 1f)
            val ambient =
                when (variant) {
                    LiquidGlassVariant.SURFACE -> 0.22f + clampedBoost * 0.14f
                    LiquidGlassVariant.LENS -> 0.38f + clampedBoost * 0.18f
                    LiquidGlassVariant.REFRACTIVE_LENS -> 0.44f + clampedBoost * 0.16f
                    LiquidGlassVariant.OVERLAY -> 0.18f + clampedBoost * 0.10f
                    LiquidGlassVariant.SUBTLE -> 0.14f
                }.coerceIn(0f, 1f)
            val chroma =
                when (variant) {
                    LiquidGlassVariant.LENS -> 1.24f
                    LiquidGlassVariant.REFRACTIVE_LENS -> 1.24f
                    LiquidGlassVariant.SURFACE -> 1.14f
                    LiquidGlassVariant.OVERLAY -> 1.08f
                    LiquidGlassVariant.SUBTLE -> 1.06f
                }
            val whitePointValue =
                when (variant) {
                    LiquidGlassVariant.LENS -> if (isDarkSurface) 0.05f + clampedBoost * 0.08f else 0.14f
                    LiquidGlassVariant.REFRACTIVE_LENS -> if (isDarkSurface) 0.04f + clampedBoost * 0.06f else 0.10f
                    LiquidGlassVariant.SURFACE -> if (isDarkSurface) -0.04f else 0.10f
                    LiquidGlassVariant.OVERLAY -> if (isDarkSurface) -0.08f else 0.08f
                    LiquidGlassVariant.SUBTLE -> if (isDarkSurface) -0.05f else 0.06f
                }

            base.then {
                shape(shape)
                backgroundColor(
                    if (variant == LiquidGlassVariant.REFRACTIVE_LENS) {
                        Color.Transparent
                    } else {
                        surfaceColor
                    },
                )
                if (variant == LiquidGlassVariant.REFRACTIVE_LENS) {
                    optics(
                        runCatching {
                            GlassOptics.clear.copy(
                                blurRadius = OpticalSizeValue.Fixed(0.5.dp),
                                refractionStrength = 0.94f,
                                refractionDisplacement = 16.dp,
                                refractionDetailIntensity = 0.88f,
                            )
                        }.getOrDefault(GlassOptics.clear),
                    )
                }
                tint(
                    if (variant == LiquidGlassVariant.LENS || variant == LiquidGlassVariant.REFRACTIVE_LENS) {
                        Color.White.copy(alpha = (tintAlpha + clampedBoost * 0.04f).coerceIn(0f, 1f))
                    } else {
                        surfaceColor.copy(alpha = tintAlpha.coerceIn(0f, 1f))
                    },
                )
                whitePoint(whitePointValue)
                contrast(
                    when (variant) {
                        LiquidGlassVariant.REFRACTIVE_LENS -> 0.06f
                        LiquidGlassVariant.LENS -> 0.06f
                        else -> 0f
                    },
                )
                chromaMultiplier(chroma)
                specularIntensity(specular)
                edgeShadow(
                    Color.Black.copy(
                        alpha =
                            when (variant) {
                                LiquidGlassVariant.REFRACTIVE_LENS -> 0.08f
                                LiquidGlassVariant.LENS -> 0.12f
                                LiquidGlassVariant.OVERLAY -> 0.14f
                                else -> 0.08f
                            },
                    ),
                )
                ambientResponse(ambient)
            }
        }

    Box(
        modifier =
            modifier
                .hazeGlass(
                    input = hazeInput,
                    style = glassStyle,
                    performanceMode = HazePerformanceMode.Default,
                    expandLayerBounds = true,
                ).liquidGlassSpecularOverlay(
                    shape = shape,
                    isDarkSurface = isDarkSurface,
                    variant = variant,
                    highlightBoost = clampedBoost,
                ),
    )
}

/**
 * Adds Apple iOS 26-style liquid convex rim catchlight and subtle inner top sheen on top of the
 * shader or blur surface so the glass reads crisply even over pure black or uniform backgrounds.
 */
internal fun Modifier.liquidGlassSpecularOverlay(
    shape: Shape,
    isDarkSurface: Boolean,
    variant: LiquidGlassVariant,
    highlightBoost: Float = 0f,
): Modifier {
    val boost = highlightBoost.coerceIn(0f, 1f)
    val topRimAlpha =
        when (variant) {
            LiquidGlassVariant.LENS,
            LiquidGlassVariant.REFRACTIVE_LENS,
            -> (if (isDarkSurface) 0.62f else 0.85f) + boost * 0.14f
            LiquidGlassVariant.SURFACE -> (if (isDarkSurface) 0.34f else 0.68f) + boost * 0.16f
            LiquidGlassVariant.OVERLAY -> (if (isDarkSurface) 0.28f else 0.60f) + boost * 0.14f
            LiquidGlassVariant.SUBTLE -> if (isDarkSurface) 0.20f else 0.48f
        }.coerceAtMost(0.95f)
    val midRimAlpha =
        when (variant) {
            LiquidGlassVariant.LENS,
            LiquidGlassVariant.REFRACTIVE_LENS,
            -> if (isDarkSurface) 0.16f else 0.28f
            else -> if (isDarkSurface) 0.06f else 0.14f
        }
    val bottomRimAlpha =
        when (variant) {
            LiquidGlassVariant.LENS,
            LiquidGlassVariant.REFRACTIVE_LENS,
            -> if (isDarkSurface) 0.38f else 0.56f
            LiquidGlassVariant.SURFACE -> if (isDarkSurface) 0.18f else 0.34f
            LiquidGlassVariant.OVERLAY -> if (isDarkSurface) 0.14f else 0.28f
            LiquidGlassVariant.SUBTLE -> if (isDarkSurface) 0.10f else 0.22f
        }
    val borderWidth = if (variant == LiquidGlassVariant.LENS || variant == LiquidGlassVariant.REFRACTIVE_LENS) 1.25.dp else 0.9.dp
    val sheenAlpha =
        when (variant) {
            LiquidGlassVariant.REFRACTIVE_LENS -> (if (isDarkSurface) 0.10f else 0.18f) + boost * 0.08f
            LiquidGlassVariant.LENS -> (if (isDarkSurface) 0.18f else 0.28f) + boost * 0.12f
            LiquidGlassVariant.SURFACE -> (if (isDarkSurface) 0.08f else 0.16f) + boost * 0.06f
            LiquidGlassVariant.OVERLAY -> (if (isDarkSurface) 0.06f else 0.12f) + boost * 0.06f
            LiquidGlassVariant.SUBTLE -> if (isDarkSurface) 0.04f else 0.08f
        }

    return this
        .drawWithCache {
            val topSheen =
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = sheenAlpha),
                    0.42f to Color.White.copy(alpha = sheenAlpha * 0.15f),
                    1f to Color.Transparent,
                )
            val causticSpot =
                if (variant == LiquidGlassVariant.LENS || variant == LiquidGlassVariant.REFRACTIVE_LENS || boost > 0.05f) {
                    Brush.radialGradient(
                        colors =
                            listOf(
                                Color.White.copy(alpha = (0.24f + boost * 0.22f).coerceAtMost(0.45f)),
                                Color.Transparent,
                            ),
                        center = Offset(size.width * 0.28f, size.height * 0.14f),
                        radius = size.maxDimension * 0.65f,
                    )
                } else {
                    null
                }
            onDrawWithContent {
                drawContent()
                drawRect(brush = topSheen)
                if (causticSpot != null) {
                    drawRect(brush = causticSpot)
                }
            }
        }.border(
            width = borderWidth,
            brush =
                Brush.linearGradient(
                    colors =
                        listOf(
                            Color.White.copy(alpha = topRimAlpha),
                            Color.White.copy(alpha = midRimAlpha),
                            Color(0xFFC4D8FF).copy(alpha = bottomRimAlpha),
                        ),
                ),
            shape = shape,
        )
}

@Composable
private fun FrostedGlassBackground(
    hazeState: HazeState,
    shape: RoundedCornerShape,
    surfaceColor: Color,
    isDarkSurface: Boolean,
    variant: LiquidGlassVariant,
    highlightBoost: Float,
    modifier: Modifier,
) {
    val hazeInput = remember(hazeState) { HazeInput.Sources(hazeState) }
    val blurRadius =
        when (variant) {
            LiquidGlassVariant.LENS -> 10.dp
            LiquidGlassVariant.REFRACTIVE_LENS -> 4.dp
            LiquidGlassVariant.SURFACE -> 18.dp
            LiquidGlassVariant.OVERLAY -> 26.dp
            LiquidGlassVariant.SUBTLE -> 14.dp
        }
    val tintAlpha =
        when (variant) {
            LiquidGlassVariant.LENS -> if (isDarkSurface) 0.24f else 0.36f
            LiquidGlassVariant.REFRACTIVE_LENS -> if (isDarkSurface) 0.12f else 0.20f
            LiquidGlassVariant.SURFACE -> if (isDarkSurface) 0.42f else 0.44f
            LiquidGlassVariant.OVERLAY -> if (isDarkSurface) 0.62f else 0.68f
            LiquidGlassVariant.SUBTLE -> if (isDarkSurface) 0.34f else 0.36f
        }
    val blurStyle =
        remember(surfaceColor, isDarkSurface, variant) {
            HazeBlurStyle {
                backgroundColor(surfaceColor)
                blurRadius(blurRadius)
                noiseFactor(if (variant == LiquidGlassVariant.OVERLAY) 0.05f else 0.02f)
                colorEffects(
                    listOf(
                        HazeColorEffect.tint(
                            if (variant == LiquidGlassVariant.LENS) {
                                Color.White.copy(alpha = tintAlpha)
                            } else {
                                surfaceColor.copy(alpha = tintAlpha)
                            },
                        ),
                    ),
                )
                fallbackColorEffect(HazeColorEffect.tint(surfaceColor))
            }
        }
    Box(
        modifier =
            modifier
                .hazeBlur(
                    input = hazeInput,
                    style = blurStyle,
                    expandLayerBounds = true,
                ).liquidGlassSpecularOverlay(
                    shape = shape,
                    isDarkSurface = isDarkSurface,
                    variant = variant,
                    highlightBoost = highlightBoost,
                ),
    )
}

@Composable
private fun LegacyLiquidGlassFallback(
    hazeState: HazeState,
    shape: RoundedCornerShape,
    surfaceColor: Color,
    isDarkSurface: Boolean,
    variant: LiquidGlassVariant,
    highlightBoost: Float,
    modifier: Modifier,
) {
    val tintAlpha =
        when (variant) {
            LiquidGlassVariant.LENS -> if (isDarkSurface) 0.32f else 0.56f
            LiquidGlassVariant.REFRACTIVE_LENS -> if (isDarkSurface) 0.14f else 0.24f
            LiquidGlassVariant.SURFACE -> if (isDarkSurface) 0.68f else 0.78f
            LiquidGlassVariant.OVERLAY -> if (isDarkSurface) 0.84f else 0.90f
            LiquidGlassVariant.SUBTLE -> if (isDarkSurface) 0.54f else 0.64f
        }
    Box(
        modifier =
            modifier
                .background(surfaceColor.copy(alpha = tintAlpha), shape)
                .liquidGlassSpecularOverlay(
                    shape = shape,
                    isDarkSurface = isDarkSurface,
                    variant = variant,
                    highlightBoost = highlightBoost,
                ),
    )
}

/**
 * Reusable Liquid Glass container that renders real refraction & specular rim lighting
 * whenever a [HazeState] is available, gracefully degrading to translucent frosted glass otherwise.
 */
@Composable
fun LiquidGlassSurface(
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalFloatingBarsHazeState.current,
    pureBlack: Boolean = LocalGlassPureBlack.current,
    variant: LiquidGlassVariant = LiquidGlassVariant.SURFACE,
    shadowElevation: Dp = 8.dp,
    highlightBoost: Float = 0f,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDarkSurface = pureBlack || colorScheme.surface.luminance() < colorScheme.onSurface.luminance()
    val fallbackColor =
        when {
            pureBlack -> Color(0xFF101016)
            isDarkSurface -> colorScheme.surfaceContainerHigh
            else -> colorScheme.surfaceContainerLowest
        }

    Box(
        modifier =
            modifier
                .then(
                    if (shadowElevation > 0.dp) {
                        Modifier.shadow(
                            elevation = shadowElevation,
                            shape = shape,
                            ambientColor = Color.Black.copy(alpha = if (isDarkSurface) 0.45f else 0.16f),
                            spotColor = Color.Black.copy(alpha = if (isDarkSurface) 0.55f else 0.22f),
                        )
                    } else {
                        Modifier
                    },
                ).clip(shape),
        contentAlignment = contentAlignment,
    ) {
        if (hazeState != null) {
            FloatingBarGlassBackground(
                hazeState = hazeState,
                shape = shape,
                pureBlack = pureBlack,
                variant = variant,
                highlightBoost = highlightBoost,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            val alpha =
                when (variant) {
                    LiquidGlassVariant.OVERLAY -> if (isDarkSurface) 0.86f else 0.92f
                    LiquidGlassVariant.LENS -> if (isDarkSurface) 0.32f else 0.52f
                    LiquidGlassVariant.REFRACTIVE_LENS -> if (isDarkSurface) 0.14f else 0.24f
                    LiquidGlassVariant.SURFACE -> if (isDarkSurface) 0.72f else 0.82f
                    LiquidGlassVariant.SUBTLE -> if (isDarkSurface) 0.50f else 0.66f
                }
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        .background(fallbackColor.copy(alpha = alpha), shape)
                        .liquidGlassSpecularOverlay(
                            shape = shape,
                            isDarkSurface = isDarkSurface,
                            variant = variant,
                            highlightBoost = highlightBoost,
                        ),
            )
        }
        content()
    }
}

/**
 * Apple iOS 26 circular Liquid Glass action button (used for TopAppBar `...`, back `<`,
 * collapsed navigation pills, and floating circular controls) with spring press physics.
 */
@Composable
fun LiquidGlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    hazeState: HazeState? = LocalFloatingBarsHazeState.current,
    pureBlack: Boolean = LocalGlassPureBlack.current,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec =
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
        label = "liquidGlassCirclePressScale",
    )
    val highlightBoost by animateFloatAsState(
        targetValue = if (isPressed) 0.8f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "liquidGlassCirclePressBoost",
    )
    val pillShape = remember { RoundedCornerShape(percent = 50) }

    LiquidGlassSurface(
        shape = pillShape,
        hazeState = hazeState,
        pureBlack = pureBlack,
        variant = LiquidGlassVariant.SURFACE,
        shadowElevation = 6.dp,
        highlightBoost = highlightBoost,
        modifier =
            modifier
                .size(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }.clip(CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ),
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}
