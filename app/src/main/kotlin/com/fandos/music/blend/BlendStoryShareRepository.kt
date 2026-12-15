/*
 * Fando's Music — Blend Story Shareable Image Exporter
 * Renders 1080x1920 vertical story cards (Taste Match, Shared Anthem, Shared Artists, Listening Vibe)
 * to PNG and returns a FileProvider URI for Android share sheets.
 */

package com.fandos.music.blend

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.graphics.withSave
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.fandos.music.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class BlendStorySlide {
    TASTE_MATCH,
    SHARED_ANTHEM,
    SHARED_ARTISTS,
    LISTENING_VIBE,
}

@Singleton
class BlendStoryShareRepository
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        suspend fun exportSlide(
            blend: BlendPlaylist,
            slide: BlendStorySlide,
        ): Uri =
            withContext(Dispatchers.Default) {
                val anthemBitmap =
                    blend.insights.sharedAnthem
                        ?.thumbnailUrl
                        ?.takeIf { it.isNotBlank() }
                        ?.let { loadBitmap(it, 720) }

                val avatarBitmaps =
                    buildMap<String, Bitmap> {
                        blend.participants.forEach { p ->
                            if (p.avatarUrl.isNotBlank()) {
                                loadBitmap(p.avatarUrl, 240)?.let { put(p.uid, it) }
                            }
                        }
                    }

                val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
                var output: File? = null
                try {
                    val canvas = Canvas(bitmap)
                    drawStoryPoster(canvas, blend, slide, anthemBitmap, avatarBitmaps)
                    withContext(Dispatchers.IO) {
                        val dir = File(context.cacheDir, "blend")
                        check(dir.isDirectory || dir.mkdirs())
                        dir
                            .listFiles()
                            ?.filter { it.lastModified() < System.currentTimeMillis() - 86_400_000L }
                            ?.forEach { it.delete() }
                        val file = File(dir, "blend_${blend.code}_${slide.name}_${UUID.randomUUID()}.png")
                        output = file
                        file.outputStream().use { stream ->
                            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
                        }
                        FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
                    }
                } catch (e: Exception) {
                    output?.delete()
                    throw e
                } finally {
                    bitmap.recycle()
                }
            }

        private suspend fun loadBitmap(
            url: String,
            size: Int,
        ): Bitmap? =
            runCatching {
                val result =
                    context.imageLoader.execute(
                        ImageRequest
                            .Builder(context)
                            .data(url)
                            .size(size)
                            .allowHardware(false)
                            .build(),
                    )
                result.image?.toBitmap()
            }.getOrNull()

        private fun drawStoryPoster(
            canvas: Canvas,
            blend: BlendPlaylist,
            slide: BlendStorySlide,
            anthemBitmap: Bitmap?,
            avatarBitmaps: Map<String, Bitmap>,
        ) {
            val palette = BlendArtPalettes.forSeed(blend.coverSeed)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            // 1. Generative mesh background
            paint.shader =
                LinearGradient(
                    0f,
                    0f,
                    1080f,
                    1920f,
                    intArrayOf(palette.bgTop.toArgb(), palette.bgBottom.toArgb()),
                    null,
                    Shader.TileMode.CLAMP,
                )
            canvas.drawRect(0f, 0f, 1080f, 1920f, paint)

            val rnd = Random(blend.coverSeed + slide.ordinal * 97L)
            val orbCount = blend.participants.size.coerceIn(2, BlendConstants.MAX_PARTICIPANTS)
            for (i in 0 until orbCount) {
                val angle = rnd.nextDouble(0.0, PI * 2.0)
                val cx = 540f + (cos(angle) * 320f).toFloat()
                val cy = 540f + i * 260f + (sin(angle) * 140f).toFloat()
                val rgb = palette.orbs[i % palette.orbs.size].toArgb() and 0x00FFFFFF
                paint.shader =
                    RadialGradient(
                        cx,
                        cy,
                        680f,
                        intArrayOf(rgb or 0xA8000000.toInt(), rgb or 0x33000000, rgb),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                canvas.drawRect(0f, 0f, 1080f, 1920f, paint)
            }
            paint.shader = null

            // Header badge
            drawTextBlock(
                canvas = canvas,
                text = "FANDO'S MUSIC  •  BLEND STORY",
                x = 84f,
                y = 96f,
                width = 912,
                sizePx = 34f,
                color = 0xCCFFFFFF.toInt(),
                bold = true,
            )
            drawTextBlock(
                canvas = canvas,
                text = blend.title,
                x = 84f,
                y = 152f,
                width = 912,
                sizePx = 56f,
                color = Color.WHITE,
                bold = true,
            )

            // Slide-specific hero content
            when (slide) {
                BlendStorySlide.TASTE_MATCH -> {
                    // Avatars row
                    drawAvatarRow(canvas, blend.participants, avatarBitmaps, centerY = 560f, radius = 84f)

                    // Big Match Percentage
                    val pctText =
                        if (blend.isReady) "${blend.insights.tasteMatchPercent}%" else "-"
                    drawTextBlock(
                        canvas = canvas,
                        text = pctText,
                        x = 84f,
                        y = 740f,
                        width = 912,
                        sizePx = 220f,
                        color = Color.WHITE,
                        bold = true,
                        alignment = Layout.Alignment.ALIGN_CENTER,
                    )
                    drawTextBlock(
                        canvas = canvas,
                        text = context.getString(R.string.blend_story_taste_match_label),
                        x = 84f,
                        y = 1010f,
                        width = 912,
                        sizePx = 42f,
                        color = palette.accent.toArgb(),
                        bold = true,
                        alignment = Layout.Alignment.ALIGN_CENTER,
                    )
                    drawTextBlock(
                        canvas = canvas,
                        text =
                            blend.insights.matchLabel.ifBlank {
                                context.getString(R.string.blend_story_taste_match_fallback)
                            },
                        x = 100f,
                        y = 1090f,
                        width = 880,
                        sizePx = 54f,
                        color = 0xEEFFFFFF.toInt(),
                        bold = false,
                        alignment = Layout.Alignment.ALIGN_CENTER,
                    )
                }

                BlendStorySlide.SHARED_ANTHEM -> {
                    drawTextBlock(
                        canvas = canvas,
                        text = context.getString(R.string.blend_story_anthem_header),
                        x = 84f,
                        y = 330f,
                        width = 912,
                        sizePx = 38f,
                        color = palette.accent.toArgb(),
                        bold = true,
                        alignment = Layout.Alignment.ALIGN_CENTER,
                    )

                    val artRect = RectF(240f, 440f, 840f, 1040f)
                    if (anthemBitmap != null) {
                        drawRoundedBitmap(canvas, anthemBitmap, artRect, 48f)
                    } else {
                        paint.color = 0x33FFFFFF
                        canvas.drawRoundRect(artRect, 48f, 48f, paint)
                    }

                    val anthem = blend.insights.sharedAnthem
                    drawTextBlock(
                        canvas = canvas,
                        text = anthem?.title ?: context.getString(R.string.blend_story_anthem_empty),
                        x = 84f,
                        y = 1110f,
                        width = 912,
                        sizePx = 68f,
                        color = Color.WHITE,
                        bold = true,
                        alignment = Layout.Alignment.ALIGN_CENTER,
                    )
                    drawTextBlock(
                        canvas = canvas,
                        text = anthem?.artist.orEmpty(),
                        x = 84f,
                        y = 1290f,
                        width = 912,
                        sizePx = 44f,
                        color = 0xCCFFFFFF.toInt(),
                        bold = false,
                        alignment = Layout.Alignment.ALIGN_CENTER,
                    )
                }

                BlendStorySlide.SHARED_ARTISTS -> {
                    drawTextBlock(
                        canvas = canvas,
                        text = context.getString(R.string.blend_story_artists_poster_header),
                        x = 84f,
                        y = 340f,
                        width = 912,
                        sizePx = 38f,
                        color = palette.accent.toArgb(),
                        bold = true,
                    )
                    val artists = blend.insights.sharedArtists.take(5)
                    if (artists.isEmpty()) {
                        drawTextBlock(
                            canvas = canvas,
                            text = context.getString(R.string.blend_story_artists_poster_empty),
                            x = 84f,
                            y = 640f,
                            width = 912,
                            sizePx = 56f,
                            color = Color.WHITE,
                            bold = true,
                        )
                    } else {
                        artists.forEachIndexed { idx, artistName ->
                            val topY = 470f + idx * 195f
                            val cardRect = RectF(84f, topY, 996f, topY + 158f)
                            paint.color = 0x26FFFFFF
                            canvas.drawRoundRect(cardRect, 36f, 36f, paint)
                            drawTextBlock(
                                canvas = canvas,
                                text = "#${idx + 1}",
                                x = 132f,
                                y = topY + 42f,
                                width = 120,
                                sizePx = 56f,
                                color = palette.accent.toArgb(),
                                bold = true,
                            )
                            drawTextBlock(
                                canvas = canvas,
                                text = artistName,
                                x = 260f,
                                y = topY + 46f,
                                width = 690,
                                sizePx = 52f,
                                color = Color.WHITE,
                                bold = true,
                            )
                        }
                    }
                }

                BlendStorySlide.LISTENING_VIBE -> {
                    drawTextBlock(
                        canvas = canvas,
                        text = context.getString(R.string.blend_story_vibe_header),
                        x = 84f,
                        y = 340f,
                        width = 912,
                        sizePx = 38f,
                        color = palette.accent.toArgb(),
                        bold = true,
                    )
                    blend.participants.take(BlendConstants.MAX_PARTICIPANTS).forEachIndexed { idx, p ->
                        val topY = 470f + idx * 195f
                        val cardRect = RectF(84f, topY, 996f, topY + 158f)
                        paint.color = 0x26FFFFFF
                        canvas.drawRoundRect(cardRect, 36f, 36f, paint)
                        val vibe = blend.insights.participantVibes[p.uid].orEmpty().ifBlank { "All-Day Listener" }
                        drawTextBlock(
                            canvas = canvas,
                            text = p.nickname,
                            x = 132f,
                            y = topY + 32f,
                            width = 820,
                            sizePx = 46f,
                            color = Color.WHITE,
                            bold = true,
                        )
                        drawTextBlock(
                            canvas = canvas,
                            text = vibe,
                            x = 132f,
                            y = topY + 92f,
                            width = 820,
                            sizePx = 36f,
                            color = palette.accent.toArgb(),
                            bold = false,
                        )
                    }
                }
            }

            // Footer CTA
            drawTextBlock(
                canvas = canvas,
                text =
                    context.getString(
                        R.string.blend_story_poster_footer,
                        blend.code,
                        blend.participants.size,
                        BlendConstants.MAX_PARTICIPANTS,
                    ),
                x = 84f,
                y = 1740f,
                width = 912,
                sizePx = 36f,
                color = 0xCCFFFFFF.toInt(),
                bold = true,
                alignment = Layout.Alignment.ALIGN_CENTER,
            )
            drawTextBlock(
                canvas = canvas,
                text = "fandomusic.web.app/app/blend?code=${blend.code}",
                x = 84f,
                y = 1800f,
                width = 912,
                sizePx = 30f,
                color = 0x99FFFFFF.toInt(),
                bold = false,
                alignment = Layout.Alignment.ALIGN_CENTER,
            )
        }

        private fun drawAvatarRow(
            canvas: Canvas,
            participants: List<BlendParticipant>,
            bitmaps: Map<String, Bitmap>,
            centerY: Float,
            radius: Float,
        ) {
            if (participants.isEmpty()) return
            val step = radius * 1.55f
            val totalWidth = (participants.size - 1) * step
            val startX = 540f - totalWidth / 2f
            val borderPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    style = Paint.Style.STROKE
                    strokeWidth = 8f
                }
            val bgPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF2D2A4A.toInt()
                }
            val letterPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = radius * 0.9f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }

            participants.forEachIndexed { idx, p ->
                val cx = startX + idx * step
                val bmp = bitmaps[p.uid]
                if (bmp != null) {
                    val shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                    val matrix = Matrix()
                    val scale = maxOf((radius * 2f) / bmp.width, (radius * 2f) / bmp.height)
                    matrix.setScale(scale, scale)
                    matrix.postTranslate(cx - bmp.width * scale / 2f, centerY - bmp.height * scale / 2f)
                    shader.setLocalMatrix(matrix)
                    val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
                    canvas.drawCircle(cx, centerY, radius, bmpPaint)
                } else {
                    canvas.drawCircle(cx, centerY, radius, bgPaint)
                    val initial = p.nickname.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
                    canvas.drawText(initial, cx, centerY + radius * 0.32f, letterPaint)
                }
                canvas.drawCircle(cx, centerY, radius, borderPaint)
            }
        }

        private fun drawRoundedBitmap(
            canvas: Canvas,
            bitmap: Bitmap,
            rect: RectF,
            cornerRadius: Float,
        ) {
            val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val matrix = Matrix()
            val scale = maxOf(rect.width() / bitmap.width, rect.height() / bitmap.height)
            matrix.setScale(scale, scale)
            matrix.postTranslate(
                rect.centerX() - bitmap.width * scale / 2f,
                rect.centerY() - bitmap.height * scale / 2f,
            )
            shader.setLocalMatrix(matrix)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, paint)
        }

        private fun drawTextBlock(
            canvas: Canvas,
            text: String,
            x: Float,
            y: Float,
            width: Int,
            sizePx: Float,
            color: Int,
            bold: Boolean,
            alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        ) {
            val tp =
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color
                    this.textSize = sizePx
                    this.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                }
            val layout =
                StaticLayout.Builder
                    .obtain(text, 0, text.length, tp, width)
                    .setAlignment(alignment)
                    .setMaxLines(3)
                    .build()
            canvas.withSave {
                translate(x, y)
                layout.draw(this)
            }
        }
    }
