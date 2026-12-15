/*
 * Fando's Music — Universal Profile Avatar Composable
 * Supports HTTP(S) URLs (Google photoURL / web URLs), Fando's Music Web Base64 data URIs
 * (`data:image/jpeg;base64,...`), and relative web asset paths.
 */

package com.fandos.music.ui.component

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.fandos.music.auth.FandoFirebaseConfig

@Composable
fun FandoAvatarImage(
    avatarUrl: String?,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    fallback: @Composable () -> Unit = {},
) {
    val trimmed = avatarUrl?.trim().orEmpty()
    val decodedBase64Bitmap: ImageBitmap? =
        remember(trimmed) {
            if (trimmed.startsWith("data:image/", ignoreCase = true) && trimmed.contains(",")) {
                runCatching {
                    val base64Part = trimmed.substringAfter(",")
                    val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            } else {
                null
            }
        }

    val resolvedRemoteUrl =
        remember(trimmed) {
            when {
                trimmed.isBlank() -> null
                trimmed.startsWith("data:image/", ignoreCase = true) -> null
                trimmed.startsWith("http://", ignoreCase = true) ||
                    trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                trimmed.startsWith("/") -> "${FandoFirebaseConfig.WEB_BASE_URL}$trimmed"
                else -> null
            }
        }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        fallback()
        when {
            decodedBase64Bitmap != null -> {
                Image(
                    bitmap = decodedBase64Bitmap,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            resolvedRemoteUrl != null -> {
                val context = LocalContext.current
                val request =
                    remember(context, resolvedRemoteUrl) {
                        ImageRequest
                            .Builder(context)
                            .data(resolvedRemoteUrl)
                            .build()
                    }
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
