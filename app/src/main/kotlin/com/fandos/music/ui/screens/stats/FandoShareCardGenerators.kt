/*
 * Fando's Music — 1080x1920 Shareable Card Generators
 * Includes:
 *  1. Sound Capsule (monthly) with iOS 26 light-frosted Liquid Glass panel & fandomusic.web.app footer
 *  2. All-Time Wrapped 2026 (6 themes) with iOS 26 light-frosted Liquid Glass panel & fandomusic.web.app footer
 *  3. Song Share Card (Classic White exact Web ShareModal match + iOS 26 Liquid Glass toggle)
 *  4. Lyrics Share Card (exact Web ShareModal frosted Liquid Glass layout over saturated album bokeh)
 */

package com.fandos.music.ui.screens.stats

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import com.fandos.music.R
import com.fandos.music.auth.FandoStatSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

@Immutable
data class SoundCapsuleShareData(
    val monthName: String,
    val year: Int,
    val minutesListened: Long,
    val topArtistImage: String?,
    val topArtists: List<Pair<String, Int>>,
    val topSongs: List<FandoStatSong>,
)

@Immutable
data class WrappedThemeOption(
    val id: String,
    val name: String,
    val colorInt: Int,
    val isDarkBg: Boolean,
)

val WrappedThemeOptions =
    listOf(
        WrappedThemeOption("faded_red", "Faded Red", Color.parseColor("#F87171"), false),
        WrappedThemeOption("orange", "Orange", Color.parseColor("#FF4B3E"), false),
        WrappedThemeOption("purple", "Purple", Color.parseColor("#A855F7"), true),
        WrappedThemeOption("dark", "Dark Gray", Color.parseColor("#18181B"), true),
        WrappedThemeOption("tosca", "Tosca", Color.parseColor("#0D9488"), false),
        WrappedThemeOption("pink", "Pink", Color.parseColor("#EC4899"), false),
    )

@Immutable
data class WrappedShareData(
    val minutesListened: Long,
    val totalPlays: Int,
    val topArtistImage: String?,
    val topArtists: List<Pair<String, Int>>,
    val topSongs: List<FandoStatSong>,
    val year: Int = LocalDate.now().year,
)

enum class SongCardStyle {
    CLASSIC_WHITE,
    LIQUID_GLASS,
}

@Immutable
data class SongShareData(
    val songId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
)

@Immutable
data class LyricsCardShareData(
    val songId: String?,
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
    val lines: List<String>,
)

object FandoShareCardGenerators {
    private const val WIDTH = 1080
    private const val HEIGHT = 1920
    private const val BRAND_NAME = "Fando's Music"
    private const val BRAND_LINK = "fandomusic.web.app"

    suspend fun generateSoundCapsuleBitmap(
        context: Context,
        data: SoundCapsuleShareData,
    ): Bitmap =
        withContext(Dispatchers.IO) {
            val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            // 1. Clean Dark Zinc base (#18181b)
            canvas.drawColor(Color.parseColor("#18181B"))

            // 2. Top 1/3 HD Artist Cover with smooth bottom fade
            val coverBitmap = loadHighResArtwork(context, data.topArtistImage)
            val imageHeight = 620f
            if (coverBitmap != null) {
                drawCenterCrop(canvas, coverBitmap, RectF(0f, 0f, WIDTH.toFloat(), imageHeight))
                val fadePaint =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader =
                            LinearGradient(
                                0f,
                                imageHeight - 170f,
                                0f,
                                imageHeight,
                                Color.TRANSPARENT,
                                Color.parseColor("#18181B"),
                                Shader.TileMode.CLAMP,
                            )
                    }
                canvas.drawRect(0f, imageHeight - 170f, WIDTH.toFloat(), imageHeight, fadePaint)
            }

            // 3. Dominant accent color + subtle iOS 26 soft bokeh glow behind the rankings glass card
            val dominantColor = extractDominantColor(coverBitmap) ?: Color.parseColor("#A855F7")
            canvas.drawRect(0f, imageHeight, WIDTH.toFloat(), imageHeight + 10f, Paint().apply { color = dominantColor })

            val domR = Color.red(dominantColor)
            val domG = Color.green(dominantColor)
            val domB = Color.blue(dominantColor)
            // Soft, natural bokeh blobs (no loud neon stripes) so the iOS 26 glass rim catches subtle diffused color
            canvas.drawCircle(
                WIDTH * 0.22f,
                imageHeight + 540f,
                420f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader =
                        RadialGradient(
                            WIDTH * 0.22f,
                            imageHeight + 540f,
                            420f,
                            Color.argb(66, domR, domG, domB),
                            Color.TRANSPARENT,
                            Shader.TileMode.CLAMP,
                        )
                },
            )
            canvas.drawCircle(
                WIDTH * 0.80f,
                imageHeight + 700f,
                460f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader =
                        RadialGradient(
                            WIDTH * 0.80f,
                            imageHeight + 700f,
                            460f,
                            Color.argb(54, 124, 77, 255),
                            Color.TRANSPARENT,
                            Shader.TileMode.CLAMP,
                        )
                },
            )

            val padding = 72f
            val contentX = padding
            var currentY = imageHeight + 88f

            // Header Date (top right)
            val datePaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(175, 255, 255, 255)
                    textSize = 34f
                    textAlign = Paint.Align.RIGHT
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
            val genDate = LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US))
            canvas.drawText(genDate, WIDTH - padding, currentY + 12f, datePaint)

            // Title: "My [Month] Sound\nCapsule"
            currentY += 38f
            val titlePaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 84f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            canvas.drawText("My ${data.monthName} Sound", contentX, currentY, titlePaint)
            canvas.drawText("Capsule", contentX, currentY + 96f, titlePaint)

            // Refined iOS 26 light-frosted smoked Liquid Glass panel
            currentY += 156f
            val panelRect = RectF(padding - 16f, currentY, WIDTH - padding + 16f, currentY + 468f)
            drawIos26LiquidGlassPanel(
                sourceBitmap = bitmap,
                canvas = canvas,
                rect = panelRect,
                cornerRadius = 46f,
                isDarkGlass = true,
            )

            // High-contrast Top Artists & Top Songs inside glass panel
            currentY += 74f
            val leftColX = contentX + 12f
            val rightColX = WIDTH / 2f + 22f
            val maxColWidth = WIDTH / 2f - padding - 46f

            val headerPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 42f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    setShadowLayer(8f, 0f, 3f, Color.argb(120, 0, 0, 0))
                }
            canvas.drawText("Top artists", leftColX, currentY, headerPaint)
            canvas.drawText("Top songs", rightColX, currentY, headerPaint)

            currentY += 72f
            val itemPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(245, 255, 255, 255)
                    textSize = 37f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    setShadowLayer(6f, 0f, 2f, Color.argb(115, 0, 0, 0))
                }
            for (i in 0 until 5) {
                val y = currentY + i * 66f
                data.topArtists.getOrNull(i)?.let { (artistName, _) ->
                    drawTruncatedText(canvas, "${i + 1}  $artistName", leftColX, y, maxColWidth, itemPaint)
                }
                data.topSongs.getOrNull(i)?.let { song ->
                    drawTruncatedText(canvas, "${i + 1}  ${song.title}", rightColX, y, maxColWidth, itemPaint)
                }
            }

            // Time Listened
            currentY = panelRect.bottom + 84f
            canvas.drawText("Time listened", contentX, currentY, headerPaint)

            currentY += 88f
            val minutesPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#B388FF")
                    textSize = 82f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            val formattedMinutes = NumberFormat.getNumberInstance(Locale.US).format(data.minutesListened)
            canvas.drawText("$formattedMinutes minutes", contentX, currentY, minutesPaint)

            // Bottom-Left Footer: Logo + "Fando's Music" + "fandomusic.web.app" below it
            drawBrandFooter(
                context = context,
                canvas = canvas,
                leftX = padding,
                bottomY = HEIGHT - 76f,
                primaryTextColor = Color.WHITE,
                linkTextColor = Color.argb(185, 255, 255, 255),
            )

            bitmap
        }

    suspend fun generateWrappedBitmap(
        context: Context,
        data: WrappedShareData,
        theme: WrappedThemeOption,
    ): Bitmap =
        withContext(Dispatchers.IO) {
            val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            // 1. Background Color
            canvas.drawColor(theme.colorInt)

            // 2. Exact Web Wrapped Abstract Shapes
            drawWrappedAbstractShapes(canvas, WIDTH.toFloat(), HEIGHT.toFloat())

            // 3. Top Artist Square Cover with Drop Shadow
            val coverBitmap = loadHighResArtwork(context, data.topArtistImage)
            val imgSize = 610f
            val imgX = (WIDTH - imgSize) / 2f
            val imgY = 148f

            val shadowPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    setShadowLayer(44f, 0f, 22f, Color.argb(150, 0, 0, 0))
                }
            canvas.drawRoundRect(
                RectF(imgX, imgY, imgX + imgSize, imgY + imgSize),
                24f,
                24f,
                shadowPaint,
            )

            val artToDraw = coverBitmap ?: loadAppLogoBitmap(context)
            if (artToDraw != null) {
                drawRoundedBitmap(
                    canvas = canvas,
                    bitmap = artToDraw,
                    dst = RectF(imgX, imgY, imgX + imgSize, imgY + imgSize),
                    radius = 24f,
                )
            }

            // 4. Refined iOS 26 Light-Frosted Liquid Glass Card around rankings & stats
            val padding = 72f
            val panelTop = imgY + imgSize + 58f
            val panelRect = RectF(padding - 16f, panelTop, WIDTH - padding + 16f, panelTop + 690f)
            drawIos26LiquidGlassPanel(
                sourceBitmap = bitmap,
                canvas = canvas,
                rect = panelRect,
                cornerRadius = 48f,
                isDarkGlass = theme.isDarkBg,
            )

            var currentY = panelTop + 76f
            val leftColX = padding + 16f
            val rightColX = WIDTH / 2f + 22f
            val maxColWidth = WIDTH / 2f - padding - 46f

            val textColor = if (theme.isDarkBg) Color.WHITE else Color.parseColor("#111111")
            val subtleTextColor =
                if (theme.isDarkBg) Color.argb(210, 255, 255, 255) else Color.argb(200, 17, 17, 17)
            val textShadowColor =
                if (theme.isDarkBg) Color.argb(125, 0, 0, 0) else Color.argb(95, 255, 255, 255)

            val labelPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = subtleTextColor
                    textSize = 38f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    setShadowLayer(5f, 0f, 1.5f, textShadowColor)
                }
            canvas.drawText("Top Artists", leftColX, currentY, labelPaint)
            canvas.drawText("Top Songs", rightColX, currentY, labelPaint)

            currentY += 64f
            val rowPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textColor
                    textSize = 42f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    setShadowLayer(6f, 0f, 2f, textShadowColor)
                }
            for (i in 0 until 5) {
                val y = currentY + i * 64f
                data.topArtists.getOrNull(i)?.let { (artist, _) ->
                    drawTruncatedText(canvas, "${i + 1}  $artist", leftColX, y, maxColWidth, rowPaint)
                }
                data.topSongs.getOrNull(i)?.let { song ->
                    drawTruncatedText(canvas, "${i + 1}  ${song.title}", rightColX, y, maxColWidth, rowPaint)
                }
            }

            // Minutes Listened & Total Plays
            currentY += 5 * 64f + 62f
            canvas.drawText("Minutes Listened", leftColX, currentY, labelPaint)
            canvas.drawText("Total Plays", rightColX, currentY, labelPaint)

            currentY += 94f
            val bigStatPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textColor
                    textSize = 86f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    setShadowLayer(8f, 0f, 2.5f, textShadowColor)
                }
            val nf = NumberFormat.getNumberInstance(Locale.US)
            canvas.drawText(nf.format(data.minutesListened), leftColX, currentY, bigStatPaint)
            canvas.drawText(nf.format(data.totalPlays), rightColX, currentY, bigStatPaint)

            // 5. Footer: Bottom-left Logo + Fando's Music + fandomusic.web.app, Bottom-right WRAPPED 2026
            val footerBottomY = HEIGHT - 76f
            drawBrandFooter(
                context = context,
                canvas = canvas,
                leftX = padding,
                bottomY = footerBottomY,
                primaryTextColor = textColor,
                linkTextColor = subtleTextColor,
            )
            val footerRightPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textColor
                    textSize = 30f
                    textAlign = Paint.Align.RIGHT
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            canvas.drawText("FANDO'S MUSIC WRAPPED ${data.year}", WIDTH - padding, footerBottomY - 26f, footerRightPaint)

            bitmap
        }

    /**
     * Generates the 1080x1920 Song Share Card matching Fando's Music Web `ShareModal.jsx`:
     * - Apple Music-style 250%-saturated heavy-blurred album-cover color-blob background
     * - Classic White (#FFFFFF) exact web card OR iOS 26 light-frosted Liquid Glass card
     * - Includes Fando's Music logo + "fandomusic.web.app" right beneath it
     */
    suspend fun generateSongShareBitmap(
        context: Context,
        data: SongShareData,
        style: SongCardStyle = SongCardStyle.CLASSIC_WHITE,
    ): Bitmap =
        withContext(Dispatchers.IO) {
            val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val coverBitmap = loadHighResArtwork(context, data.thumbnailUrl)
            drawAppleMusicAbstractBackdrop(canvas, coverBitmap)

            val cardWidth = 840f
            val padding = 48f
            val coverSize = cardWidth - padding * 2f

            val titlePaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (style == SongCardStyle.CLASSIC_WHITE) Color.parseColor("#111111") else Color.WHITE
                    textSize = 54f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    if (style == SongCardStyle.LIQUID_GLASS) {
                        setShadowLayer(8f, 0f, 3f, Color.argb(120, 0, 0, 0))
                    }
                }
            val titleLines = wrapTextLines(data.title.ifBlank { "Unknown Title" }, coverSize, titlePaint, maxLines = 3)
            val titleLineHeight = 64f
            val titleHeight = titleLines.size * titleLineHeight

            val artistHeight = 46f
            val brandBlockHeight = 82f
            val cardHeight = padding + coverSize + 46f + titleHeight + 14f + artistHeight + 34f + brandBlockHeight + padding
            val cardX = (WIDTH - cardWidth) / 2f
            val cardY = (HEIGHT - cardHeight) / 2f
            val cardRect = RectF(cardX, cardY, cardX + cardWidth, cardY + cardHeight)

            // Soft card drop shadow
            canvas.drawRoundRect(
                cardRect,
                48f,
                48f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(55, 0, 0, 0)
                    setShadowLayer(34f, 0f, 14f, Color.argb(95, 0, 0, 0))
                },
            )

            if (style == SongCardStyle.CLASSIC_WHITE) {
                canvas.drawRoundRect(cardRect, 48f, 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            } else {
                drawIos26LiquidGlassPanel(
                    sourceBitmap = bitmap,
                    canvas = canvas,
                    rect = cardRect,
                    cornerRadius = 48f,
                    isDarkGlass = true,
                )
            }

            // Cover artwork with soft shadow
            val coverX = cardX + padding
            val coverY = cardY + padding
            val coverRect = RectF(coverX, coverY, coverX + coverSize, coverY + coverSize)
            canvas.drawRoundRect(
                coverRect,
                26f,
                26f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (style == SongCardStyle.CLASSIC_WHITE) Color.WHITE else Color.argb(40, 0, 0, 0)
                    setShadowLayer(24f, 0f, 10f, Color.argb(70, 0, 0, 0))
                },
            )
            if (coverBitmap != null) {
                drawRoundedBitmap(canvas, coverBitmap, coverRect, 26f)
            }

            // Title lines
            var textY = coverY + coverSize + 94f
            titleLines.forEach { line ->
                canvas.drawText(line, coverX, textY, titlePaint)
                textY += titleLineHeight
            }

            // Artist
            textY += 6f
            val artistPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color =
                        if (style == SongCardStyle.CLASSIC_WHITE) {
                            Color.parseColor("#666666")
                        } else {
                            Color.argb(210, 255, 255, 255)
                        }
                    textSize = 42f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    if (style == SongCardStyle.LIQUID_GLASS) {
                        setShadowLayer(6f, 0f, 2f, Color.argb(110, 0, 0, 0))
                    }
                }
            drawTruncatedText(canvas, data.artist.ifBlank { "Unknown Artist" }, coverX, textY, coverSize, artistPaint)

            // Bottom-left Logo + Fando's Music + fandomusic.web.app
            drawBrandFooter(
                context = context,
                canvas = canvas,
                leftX = coverX,
                bottomY = cardRect.bottom - padding + 4f,
                primaryTextColor =
                    if (style == SongCardStyle.CLASSIC_WHITE) Color.parseColor("#555555") else Color.argb(235, 255, 255, 255),
                linkTextColor =
                    if (style == SongCardStyle.CLASSIC_WHITE) Color.parseColor("#888888") else Color.argb(175, 255, 255, 255),
                logoSize = 52f,
            )

            bitmap
        }

    /**
     * Generates the 1080x1920 Lyrics Share Card matching Fando's Music Web `ShareModal.jsx`:
     * - Heavy-blurred saturated album-cover color-blob background
     * - Centered iOS 26 light-frosted Liquid Glass card with crisp white wrapped lyrics
     * - Thin translucent divider, 160x160 rounded album cover, title, artist, logo + "fandomusic.web.app"
     */
    suspend fun generateLyricsShareBitmap(
        context: Context,
        data: LyricsCardShareData,
    ): Bitmap =
        withContext(Dispatchers.IO) {
            val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val coverBitmap = loadHighResArtwork(context, data.thumbnailUrl)
            drawAppleMusicAbstractBackdrop(canvas, coverBitmap)

            val cardWidth = 900f
            val padding = 60f
            val maxLyricWidth = cardWidth - padding * 2f

            val lyricPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 58f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    setShadowLayer(8f, 0f, 3f, Color.argb(130, 0, 0, 0))
                }
            val wrappedLines = mutableListOf<String>()
            data.lines.take(5).forEach { raw ->
                val clean = raw.trim()
                if (clean.isNotEmpty()) {
                    wrappedLines.addAll(wrapTextLines(clean, maxLyricWidth, lyricPaint, maxLines = 4))
                }
            }
            if (wrappedLines.isEmpty()) wrappedLines.add("♪")

            val lineSpacing = 78f
            val lyricsHeight = wrappedLines.size * lineSpacing
            val coverSize = 166f
            val cardHeight = (padding + lyricsHeight + 36f + 42f + coverSize + padding).coerceAtMost(HEIGHT - 160f)
            val cardX = (WIDTH - cardWidth) / 2f
            val cardY = (HEIGHT - cardHeight) / 2f
            val cardRect = RectF(cardX, cardY, cardX + cardWidth, cardY + cardHeight)

            // Soft drop shadow behind card
            canvas.drawRoundRect(
                cardRect,
                48f,
                48f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(48, 0, 0, 0)
                    setShadowLayer(32f, 0f, 12f, Color.argb(95, 0, 0, 0))
                },
            )

            // iOS 26 Light-Frosted Liquid Glass Card over the saturated album bokeh
            drawIos26LiquidGlassPanel(
                sourceBitmap = bitmap,
                canvas = canvas,
                rect = cardRect,
                cornerRadius = 48f,
                isDarkGlass = true,
            )

            // Lyrics lines
            var currentY = cardY + padding + 52f
            wrappedLines.forEach { line ->
                canvas.drawText(line, cardX + padding, currentY, lyricPaint)
                currentY += lineSpacing
            }

            // Divider
            val dividerY = cardRect.bottom - padding - coverSize - 38f
            canvas.drawLine(
                cardX + padding,
                dividerY,
                cardX + cardWidth - padding,
                dividerY,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(48, 255, 255, 255)
                    strokeWidth = 2f
                },
            )

            // Bottom Meta Row: Cover + Title + Artist + Logo & fandomusic.web.app
            val metaTop = dividerY + 38f
            val coverRect = RectF(cardX + padding, metaTop, cardX + padding + coverSize, metaTop + coverSize)
            if (coverBitmap != null) {
                drawRoundedBitmap(canvas, coverBitmap, coverRect, 24f)
            }

            val textX = cardX + padding + coverSize + 36f
            val maxMetaW = cardRect.right - padding - textX

            val songTitlePaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 44f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    setShadowLayer(6f, 0f, 2f, Color.argb(120, 0, 0, 0))
                }
            drawTruncatedText(canvas, data.title.ifBlank { "Unknown Title" }, textX, metaTop + 42f, maxMetaW, songTitlePaint)

            val songArtistPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(195, 255, 255, 255)
                    textSize = 34f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
            drawTruncatedText(canvas, data.artist.ifBlank { "Unknown Artist" }, textX, metaTop + 92f, maxMetaW, songArtistPaint)

            // Brand logo + Fando's Music + fandomusic.web.app right below artist
            val logo = loadAppLogoBitmap(context)
            val miniLogoSize = 44f
            val brandTop = metaTop + 116f
            var brandTextX = textX
            if (logo != null) {
                drawRoundedBitmap(
                    canvas,
                    logo,
                    RectF(textX, brandTop, textX + miniLogoSize, brandTop + miniLogoSize),
                    11f,
                )
                brandTextX = textX + miniLogoSize + 14f
            }
            val brandPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(225, 255, 255, 255)
                    textSize = 25f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            val linkPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(165, 255, 255, 255)
                    textSize = 22f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
            canvas.drawText(BRAND_NAME, brandTextX, brandTop + 20f, brandPaint)
            canvas.drawText(BRAND_LINK, brandTextX, brandTop + 44f, linkPaint)

            bitmap
        }

    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        displayName: String,
    ): Result<Uri> =
        withContext(Dispatchers.IO) {
            runCatching {
                val values =
                    ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, "$displayName.jpg")
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(
                                MediaStore.Images.Media.RELATIVE_PATH,
                                "${Environment.DIRECTORY_PICTURES}/Fando's Music",
                            )
                            put(MediaStore.Images.Media.IS_PENDING, 1)
                        }
                    }
                val resolver = context.contentResolver
                val uri =
                    resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("Could not create MediaStore image entry")
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                } ?: error("Could not open output stream")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                uri
            }
        }

    suspend fun createShareIntent(
        context: Context,
        bitmap: Bitmap,
        fileName: String,
        title: String,
        text: String,
    ): Result<Intent> =
        withContext(Dispatchers.IO) {
            runCatching {
                val shareDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
                val file = File(shareDir, "$fileName.jpg")
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
                val contentUri =
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.FileProvider",
                        file,
                    )
                val intent =
                    Intent(Intent.ACTION_SEND).apply {
                        type = "image/jpeg"
                        putExtra(Intent.EXTRA_STREAM, contentUri)
                        putExtra(Intent.EXTRA_SUBJECT, title)
                        putExtra(Intent.EXTRA_TEXT, text)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                Intent.createChooser(intent, title)
            }
        }

    /**
     * Draws the bottom-left Fando's Music logo + brand name + "fandomusic.web.app" directly beneath it.
     */
    private fun drawBrandFooter(
        context: Context,
        canvas: Canvas,
        leftX: Float,
        bottomY: Float,
        primaryTextColor: Int,
        linkTextColor: Int,
        logoSize: Float = 56f,
    ) {
        val logo = loadAppLogoBitmap(context)
        val logoTop = bottomY - logoSize - 26f
        if (logo != null) {
            drawRoundedBitmap(
                canvas = canvas,
                bitmap = logo,
                dst = RectF(leftX, logoTop, leftX + logoSize, logoTop + logoSize),
                radius = logoSize * 0.26f,
            )
        }
        val namePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryTextColor
                textSize = logoSize * 0.56f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        canvas.drawText(BRAND_NAME, leftX + logoSize + 16f, logoTop + logoSize * 0.68f, namePaint)

        // Link directly below the logo at bottom-left as requested!
        val linkPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = linkTextColor
                textSize = 25f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
        canvas.drawText(BRAND_LINK, leftX, bottomY, linkPaint)
    }

    /**
     * Reproduces Fando's Music Web `ShareModal.jsx` abstract heavy-blurred 250%-saturated
     * 3-layer rotated album-cover bokeh background over #050505.
     */
    private fun drawAppleMusicAbstractBackdrop(
        canvas: Canvas,
        cover: Bitmap?,
    ) {
        canvas.drawColor(Color.parseColor("#050505"))
        if (cover == null) {
            val fallbackGrad =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader =
                        LinearGradient(
                            0f,
                            0f,
                            WIDTH.toFloat(),
                            HEIGHT.toFloat(),
                            Color.parseColor("#2E1A63"),
                            Color.parseColor("#0E0B1A"),
                            Shader.TileMode.CLAMP,
                        )
                }
            canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), fallbackGrad)
            return
        }

        // Fast smooth multi-pass blur via downscale + high saturation color matrix
        val small1 = Bitmap.createScaledBitmap(cover, 72, 72, true)
        val small2 = Bitmap.createScaledBitmap(small1, 24, 24, true)
        val blurredBlob = Bitmap.createScaledBitmap(small2, 360, 360, true)
        small1.recycle()
        small2.recycle()

        val satMatrix = ColorMatrix().apply { setSaturation(2.35f) }
        val satFilter = ColorMatrixColorFilter(satMatrix)

        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = satFilter
            }

        // Layer 1: centered oversized blob
        paint.alpha = 255
        canvas.drawBitmap(blurredBlob, null, RectF(-360f, -200f, WIDTH + 360f, HEIGHT + 200f), paint)

        // Layer 2: rotated 180 deg shifted color blob
        canvas.save()
        canvas.translate(WIDTH / 2f, HEIGHT / 2f)
        canvas.rotate(180f)
        paint.alpha = 180
        canvas.drawBitmap(blurredBlob, null, RectF(-WIDTH * 0.72f + 160f, -HEIGHT * 0.65f + 220f, WIDTH * 0.72f + 160f, HEIGHT * 0.65f + 220f), paint)

        // Layer 3: rotated +90 deg extra color mix
        canvas.rotate(90f)
        paint.alpha = 135
        canvas.drawBitmap(blurredBlob, null, RectF(-HEIGHT * 0.75f - 140f, -WIDTH * 0.85f - 260f, HEIGHT * 0.75f - 140f, WIDTH * 0.85f - 260f), paint)
        canvas.restore()

        blurredBlob.recycle()

        // Gentle vignette for richness
        canvas.drawRect(
            0f,
            0f,
            WIDTH.toFloat(),
            HEIGHT.toFloat(),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader =
                    RadialGradient(
                        WIDTH / 2f,
                        HEIGHT / 2f,
                        HEIGHT * 0.78f,
                        Color.TRANSPARENT,
                        Color.argb(115, 0, 0, 0),
                        Shader.TileMode.CLAMP,
                    )
            },
        )
    }

    /**
     * Refined iOS 26 Light-Frosted Liquid Glass panel inspired by the iOS 26 folder card:
     * - Smooth, creamy light-frosted bokeh interior (clear enough to show colors & shapes behind)
     * - Subtle, classy curved edge refraction along the rounded perimeter
     * - Smoked translucent contrast tint so foreground text stays effortlessly readable
     * - Razor-thin corner-weighted white specular Fresnel rim (brightest at top-left & bottom-right)
     */
    private fun drawIos26LiquidGlassPanel(
        sourceBitmap: Bitmap,
        canvas: Canvas,
        rect: RectF,
        cornerRadius: Float,
        isDarkGlass: Boolean,
    ) {
        val left = rect.left.toInt().coerceIn(0, sourceBitmap.width - 1)
        val top = rect.top.toInt().coerceIn(0, sourceBitmap.height - 1)
        val right = rect.right.toInt().coerceIn(left + 1, sourceBitmap.width)
        val bottom = rect.bottom.toInt().coerceIn(top + 1, sourceBitmap.height)
        val srcW = right - left
        val srcH = bottom - top

        val scale = 2
        val w = (srcW / scale).coerceAtLeast(16)
        val h = (srcH / scale).coerceAtLeast(16)

        val crop = Bitmap.createBitmap(sourceBitmap, left, top, srcW, srcH)
        val sharpHalf = Bitmap.createScaledBitmap(crop, w, h, true)
        // Two-stage gentle blur for silky, lighter iOS 26 frosting (shows background colors clearly without pixel noise)
        val blurPass1 = Bitmap.createScaledBitmap(sharpHalf, (w / 4).coerceAtLeast(10), (h / 4).coerceAtLeast(10), true)
        val blurPass2 = Bitmap.createScaledBitmap(blurPass1, (w / 7).coerceAtLeast(8), (h / 7).coerceAtLeast(8), true)
        val frostedHalf = Bitmap.createScaledBitmap(blurPass2, w, h, true)
        crop.recycle()
        blurPass1.recycle()
        blurPass2.recycle()

        val sharpPx = IntArray(w * h)
        val frostPx = IntArray(w * h)
        val outPx = IntArray(w * h)
        sharpHalf.getPixels(sharpPx, 0, w, 0, 0, w, h)
        frostedHalf.getPixels(frostPx, 0, w, 0, 0, w, h)
        sharpHalf.recycle()
        frostedHalf.recycle()

        val halfW = w * 0.5f
        val halfH = h * 0.5f
        val r = (cornerRadius / scale).coerceIn(4f, minOf(halfW, halfH) - 2f)
        val bx = halfW - r
        val by = halfH - r
        val bevel = 16f // Subtle 32px curved optical rim on 1080p (refined, not bulky!)
        val maxDisp = 10f // Delicate 20px optical edge refraction on 1080p!

        fun sample(
            buf: IntArray,
            fx: Float,
            fy: Float,
        ): Int {
            val ix = fx.toInt().coerceIn(0, w - 1)
            val iy = fy.toInt().coerceIn(0, h - 1)
            return buf[iy * w + ix]
        }

        // Smoked dark-glass tint vs airy light-glass tint (calibrated for Pilihan 2 lighter frost + high text contrast)
        val tintR = if (isDarkGlass) 14f else 255f
        val tintG = if (isDarkGlass) 16f else 255f
        val tintB = if (isDarkGlass) 22f else 255f
        val tintAlpha = if (isDarkGlass) 0.30f else 0.22f

        for (y in 0 until h) {
            val py = y + 0.5f - halfH
            val ay = abs(py)
            val qy = ay - by
            val rowOff = y * w
            for (x in 0 until w) {
                val px = x + 0.5f - halfW
                val ax = abs(px)
                val qx = ax - bx

                val outsideX = maxOf(qx, 0f)
                val outsideY = maxOf(qy, 0f)
                val outsideLen = hypot(outsideX, outsideY)
                val insideDist = minOf(maxOf(qx, qy), 0f)
                val sdf = outsideLen + insideDist - r
                if (sdf > 0.5f) {
                    outPx[rowOff + x] = 0
                    continue
                }

                val distFromEdge = (-sdf).coerceAtLeast(0f)
                val fPix = frostPx[rowOff + x]
                val sPix = sharpPx[rowOff + x]

                val baseR: Float
                val baseG: Float
                val baseB: Float
                var rimGlow = 0f

                if (distFromEdge < bevel) {
                    var nx: Float
                    var ny: Float
                    if (outsideLen > 0.001f) {
                        nx = (outsideX / outsideLen) * if (px >= 0f) 1f else -1f
                        ny = (outsideY / outsideLen) * if (py >= 0f) 1f else -1f
                    } else if (qx > qy) {
                        nx = if (px >= 0f) 1f else -1f
                        ny = 0f
                    } else {
                        nx = 0f
                        ny = if (py >= 0f) 1f else -1f
                    }

                    val edgeT = (1f - distFromEdge / bevel).coerceIn(0f, 1f)
                    val curve = sin(edgeT * (PI * 0.5)).toFloat()
                    val disp = curve * curve * maxDisp

                    // Gentle chromatic micro-refraction along curved glass edge
                    val rPix = sample(frostPx, x - nx * disp * 1.08f, y - ny * disp * 1.08f)
                    val gPix = sample(frostPx, x - nx * disp * 1.00f, y - ny * disp * 1.00f)
                    val bPix = sample(frostPx, x - nx * disp * 0.92f, y - ny * disp * 0.92f)
                    val sEdge = sample(sharpPx, x - nx * disp, y - ny * disp)

                    val crispMix = 0.24f + edgeT * 0.30f
                    baseR = Color.red(rPix) * (1f - crispMix) + Color.red(sEdge) * crispMix
                    baseG = Color.green(gPix) * (1f - crispMix) + Color.green(sEdge) * crispMix
                    baseB = Color.blue(bPix) * (1f - crispMix) + Color.blue(sEdge) * crispMix

                    // Corner-weighted Fresnel catchlight (strongest at top-left & bottom-right corners like iOS 26!)
                    val tlDot = ((-nx * 0.70f - ny * 0.71f)).coerceIn(0f, 1f)
                    val brDot = ((nx * 0.70f + ny * 0.71f)).coerceIn(0f, 1f)
                    val cornerCatch = maxOf(tlDot, brDot * 0.75f)
                    rimGlow = (edgeT * edgeT * edgeT) * (0.06f + cornerCatch * 0.26f)
                } else {
                    // Lighter frosted interior: 68% silky frost + 32% subtle sharp detail so shapes/colors show softly
                    baseR = Color.red(fPix) * 0.68f + Color.red(sPix) * 0.32f
                    baseG = Color.green(fPix) * 0.68f + Color.green(sPix) * 0.32f
                    baseB = Color.blue(fPix) * 0.68f + Color.blue(sPix) * 0.32f
                }

                // Subtle top-down glass sheen
                val sheen = ((1f - y.toFloat() / h) * 0.045f).coerceIn(0f, 0.045f)
                val finalR = (baseR * (1f - tintAlpha) + tintR * tintAlpha + (rimGlow + sheen) * 255f).toInt().coerceIn(0, 255)
                val finalG = (baseG * (1f - tintAlpha) + tintG * tintAlpha + (rimGlow + sheen) * 255f).toInt().coerceIn(0, 255)
                val finalB = (baseB * (1f - tintAlpha) + tintB * tintAlpha + (rimGlow + sheen) * 260f).toInt().coerceIn(0, 255)
                outPx[rowOff + x] = Color.argb(255, finalR, finalG, finalB)
            }
        }

        val glassBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        glassBmp.setPixels(outPx, 0, w, 0, 0, w, h)

        val clipPath = Path().apply { addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawBitmap(glassBmp, null, rect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        canvas.restore()
        glassBmp.recycle()

        // Razor-thin, corner-weighted specular white border (matching the iOS 26 folder card!)
        val rimPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.2f
                shader =
                    LinearGradient(
                        rect.left,
                        rect.top,
                        rect.right,
                        rect.bottom,
                        intArrayOf(
                            Color.argb(if (isDarkGlass) 185 else 210, 255, 255, 255),
                            Color.argb(if (isDarkGlass) 42 else 65, 255, 255, 255),
                            Color.argb(if (isDarkGlass) 145 else 175, 230, 240, 255),
                        ),
                        floatArrayOf(0f, 0.50f, 1f),
                        Shader.TileMode.CLAMP,
                    )
            }
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, rimPaint)
    }

    private fun drawWrappedAbstractShapes(
        canvas: Canvas,
        w: Float,
        h: Float,
    ) {
        val g1Paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader =
                    LinearGradient(
                        0f,
                        0f,
                        w / 2f,
                        h / 3f,
                        Color.parseColor("#00FF88"),
                        Color.parseColor("#00B8FF"),
                        Shader.TileMode.CLAMP,
                    )
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            }
        canvas.drawRect(50f, 0f, 450f, 400f, g1Paint)

        val g2Paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader =
                    RadialGradient(
                        w,
                        0f,
                        600f,
                        Color.parseColor("#FF00FF"),
                        Color.parseColor("#FF8800"),
                        Shader.TileMode.CLAMP,
                    )
            }
        val spikePath =
            Path().apply {
                moveTo(w - 400f, 0f)
                lineTo(w, 0f)
                lineTo(w, 600f)
                quadTo(w - 200f, 400f, w - 400f, 0f)
                close()
            }
        canvas.drawPath(spikePath, g2Paint)

        val pxPaint = Paint().apply { color = Color.parseColor("#00FF44") }
        val pixelSize = 20f
        canvas.save()
        canvas.translate(-50f, 400f)
        fun drawPx(
            gx: Int,
            gy: Int,
        ) {
            canvas.drawRect(gx * pixelSize, gy * pixelSize, (gx + 1) * pixelSize, (gy + 1) * pixelSize, pxPaint)
        }
        for (i in 0 until 15) {
            drawPx(10, i)
            drawPx(i, 10)
        }
        for (i in 2 until 12) {
            drawPx(i, i)
            drawPx(20 - i, i)
        }
        canvas.restore()

        val waveY = 820f
        val wavePath =
            Path().apply {
                moveTo(w, waveY)
                cubicTo(w - 200f, waveY + 150f, w - 600f, waveY - 150f, 0f, waveY + 50f)
            }
        val darkWavePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 40f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = Color.parseColor("#111111")
            }
        canvas.drawPath(wavePath, darkWavePaint)

        val neonWavePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 24f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                shader =
                    LinearGradient(
                        0f,
                        waveY - 200f,
                        w,
                        waveY + 200f,
                        Color.parseColor("#00FFFF"),
                        Color.parseColor("#FF00FF"),
                        Shader.TileMode.CLAMP,
                    )
            }
        canvas.drawPath(wavePath, neonWavePaint)
    }

    private fun wrapTextLines(
        text: String,
        maxWidth: Float,
        paint: Paint,
        maxLines: Int = 5,
    ): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        var current = words.first()
        for (i in 1 until words.size) {
            val candidate = "$current ${words[i]}"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                lines.add(current)
                current = words[i]
                if (lines.size >= maxLines - 1) {
                    val remaining = words.drop(i).joinToString(" ")
                    lines.add(ellipsize(remaining, maxWidth, paint))
                    return lines
                }
            }
        }
        lines.add(ellipsize(current, maxWidth, paint))
        return lines
    }

    private fun ellipsize(
        text: String,
        maxWidth: Float,
        paint: Paint,
    ): String {
        if (paint.measureText(text) <= maxWidth) return text
        var out = text
        while (out.isNotEmpty() && paint.measureText("$out...") > maxWidth) {
            out = out.dropLast(1)
        }
        return "$out..."
    }

    private fun drawCenterCrop(
        canvas: Canvas,
        src: Bitmap,
        dst: RectF,
    ) {
        val scale = maxOf(dst.width() / src.width, dst.height() / src.height)
        val scaledW = src.width * scale
        val scaledH = src.height * scale
        val left = dst.left + (dst.width() - scaledW) / 2f
        val top = dst.top + (dst.height() - scaledH) / 2f
        canvas.save()
        canvas.clipRect(dst)
        canvas.drawBitmap(src, null, RectF(left, top, left + scaledW, top + scaledH), Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.restore()
    }

    private fun drawRoundedBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        dst: RectF,
        radius: Float,
    ) {
        val clipPath = Path().apply { addRoundRect(dst, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)
        drawCenterCrop(canvas, bitmap, dst)
        canvas.restore()
    }

    private fun drawTruncatedText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Float,
        paint: Paint,
    ) {
        canvas.drawText(ellipsize(text, maxWidth, paint), x, y, paint)
    }

    private fun extractDominantColor(bitmap: Bitmap?): Int? {
        if (bitmap == null) return null
        return runCatching {
            val tiny = Bitmap.createScaledBitmap(bitmap, 1, 1, true)
            val pixel = tiny.getPixel(0, 0)
            tiny.recycle()
            val r = Color.red(pixel)
            val g = Color.green(pixel)
            val b = Color.blue(pixel)
            val brightness = (r * 299 + g * 587 + b * 114) / 1000
            if (brightness > 40) Color.rgb(r, g, b) else null
        }.getOrNull()
    }

    private fun loadAppLogoBitmap(context: Context): Bitmap? =
        runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.fandos_logo_glass)
        }.getOrNull()

    private fun loadHighResArtwork(
        context: Context,
        rawUrl: String?,
    ): Bitmap? {
        val clean = rawUrl?.trim().orEmpty()
        if (clean.isBlank() || !clean.startsWith("http", ignoreCase = true)) {
            return loadAppLogoBitmap(context)
        }
        val upgraded =
            when {
                Regex("=w\\d+-h\\d+").containsMatchIn(clean) ->
                    clean.replace(Regex("=w\\d+-h\\d+[^&]*"), "=w1200-h1200-l90-rj")
                clean.contains("=s") ->
                    clean.replace(Regex("=s\\d+[^&]*"), "=s1200")
                else -> clean
            }
        return downloadBitmap(upgraded) ?: downloadBitmap(clean) ?: loadAppLogoBitmap(context)
    }

    private fun downloadBitmap(urlString: String): Bitmap? =
        runCatching {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            conn.inputStream.use { input ->
                BitmapFactory.decodeStream(input)
            }
        }.getOrNull()
}
