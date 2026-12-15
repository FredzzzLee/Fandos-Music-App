/*
 * Fando's Music — Liquid Glass Firebase Login & Registration Screen
 */

package com.fandos.music.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.fandos.music.R
import com.fandos.music.auth.FandoFirebaseConfig
import com.fandos.music.auth.FandoGoogleAuthCoordinator
import com.fandos.music.ui.component.LiquidGlassCircleButton
import com.fandos.music.ui.component.LiquidGlassSurface
import com.fandos.music.ui.component.LiquidGlassVariant
import com.fandos.music.ui.component.LocalFloatingBarsHazeState
import com.fandos.music.ui.component.LocalGlassPureBlack
import com.fandos.music.viewmodels.FandoAuthViewModel

const val FANDO_AUTH_ROUTE = "fando_auth"

@Composable
fun FandoAuthScreen(
    navController: NavController,
    onAuthComplete: (() -> Unit)? = null,
    onNavigateBack: (() -> Unit)? = null,
    viewModel: FandoAuthViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val hazeState = LocalFloatingBarsHazeState.current
    val pureBlack = LocalGlassPureBlack.current

    var isSignInMode by rememberSaveable { mutableStateOf(true) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var nickname by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = onNavigateBack != null) {
        onNavigateBack?.invoke()
    }

    LaunchedEffect(Unit) {
        FandoGoogleAuthCoordinator.redirects.collect { callbackUri ->
            FandoGoogleAuthCoordinator.clear()
            viewModel.completeGoogleSignIn(callbackUri)
        }
    }

    LaunchedEffect(uiState.authCompleted) {
        if (uiState.authCompleted) {
            Toast.makeText(context, uiState.infoMessage ?: "Signed in to Fando's Music", Toast.LENGTH_SHORT).show()
            viewModel.consumeAuthCompleted()
            if (onAuthComplete != null) {
                onAuthComplete()
            } else {
                navController.navigateUp()
            }
        }
    }

    val accentColor = MaterialTheme.colorScheme.primary
    val onAccentColor = MaterialTheme.colorScheme.onPrimary
    val authDarkScheme =
        remember(accentColor, onAccentColor) {
            darkColorScheme(
                primary = accentColor,
                onPrimary = onAccentColor,
                background = Color.Black,
                onBackground = Color.White,
                surface = Color.Black,
                onSurface = Color.White,
                onSurfaceVariant = Color(0xFFB8B8C4),
            )
        }

    MaterialTheme(colorScheme = authDarkScheme) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .systemBarsPadding()
                    .imePadding(),
        ) {
            // Floating Liquid Glass back button
            LiquidGlassCircleButton(
                onClick = {
                    if (onNavigateBack != null) {
                        onNavigateBack()
                    } else {
                        navController.navigateUp()
                    }
                },
                hazeState = hazeState,
                pureBlack = true,
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.arrow_back),
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }

        Column(
            modifier =
                Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Fando's Music Glass Logo
            Image(
                painter = painterResource(R.drawable.fandos_logo_glass),
                contentDescription = "Fando's Music",
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(24.dp)),
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Fando's Music",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text =
                        if (isSignInMode) {
                            "Sign in with your Fando's Music account to sync liked songs, history & profile with the web app."
                        } else {
                            "Create your Fando's Music account to sync across Android & Web."
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            LiquidGlassSurface(
                shape = RoundedCornerShape(28.dp),
                hazeState = hazeState,
                pureBlack = true,
                variant = LiquidGlassVariant.OVERLAY,
                shadowElevation = 16.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Continue with Google (Firebase Web Bridge via Chrome Custom Tab)
                    Button(
                        onClick = {
                            viewModel.clearMessages()
                            val authUri =
                                Uri
                                    .parse(FandoFirebaseConfig.WEB_MOBILE_AUTH_URL)
                                    .buildUpon()
                                    .appendQueryParameter("appPkg", context.packageName)
                                    .build()
                            runCatching {
                                CustomTabsIntent
                                    .Builder()
                                    .setShowTitle(true)
                                    .build()
                                    .launchUrl(context, authUri)
                            }.onFailure {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, authUri))
                                }.onFailure {
                                    Toast
                                        .makeText(
                                            context,
                                            "Could not open browser for Google Sign-In.",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                }
                            }
                        },
                        enabled = !uiState.isLoading,
                        shape = RoundedCornerShape(percent = 50),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF141418),
                                disabledContainerColor = Color.White.copy(alpha = 0.6f),
                                disabledContentColor = Color(0xFF141418).copy(alpha = 0.6f),
                            ),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                    ) {
                        GoogleLogoGlyph(modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Continue with Google",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                        )
                        Text(
                            text = "or with email",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                        )
                    }

                    // Sign In / Register segmented Liquid Glass pill
                    val pillShape = RoundedCornerShape(percent = 50)
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(pillShape)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                .padding(4.dp),
                    ) {
                        listOf(true to "Sign In", false to "Register").forEach { (mode, label) ->
                            val selected = isSignInMode == mode
                            Box(
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .clip(pillShape)
                                        .background(
                                            if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                Color.Transparent
                                            },
                                        ).clickable {
                                            isSignInMode = mode
                                            viewModel.clearMessages()
                                        }.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color =
                                        if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                )
                            }
                        }
                    }

                    val fieldShape = RoundedCornerShape(16.dp)
                    val fieldColors =
                        OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
                        )

                    AnimatedVisibility(visible = !isSignInMode) {
                        OutlinedTextField(
                            value = nickname,
                            onValueChange = { nickname = it },
                            label = { Text("Nickname") },
                            singleLine = true,
                            shape = fieldShape,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        singleLine = true,
                        shape = fieldShape,
                        colors = fieldColors,
                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                            ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        singleLine = true,
                        shape = fieldShape,
                        colors = fieldColors,
                        visualTransformation =
                            if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { passwordVisible = !passwordVisible }) {
                                Text(
                                    text = if (passwordVisible) "Hide" else "Show",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        },
                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                            ),
                        keyboardActions =
                            KeyboardActions(
                                onDone = {
                                    if (isSignInMode) {
                                        viewModel.signIn(email, password)
                                    } else {
                                        viewModel.signUp(email, password, nickname)
                                    }
                                },
                            ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (isSignInMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                onClick = { viewModel.sendPasswordReset(email) },
                                enabled = !uiState.isLoading,
                            ) {
                                Text("Forgot password?")
                            }
                        }
                    }

                    uiState.errorMessage?.let { err ->
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    uiState.infoMessage?.let { info ->
                        Text(
                            text = info,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    Button(
                        onClick = {
                            if (isSignInMode) {
                                viewModel.signIn(email, password)
                            } else {
                                viewModel.signUp(email, password, nickname)
                            }
                        },
                        enabled = !uiState.isLoading,
                        shape = RoundedCornerShape(percent = 50),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Text(
                                text = if (isSignInMode) "Sign In" else "Create Account",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun GoogleLogoGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.21f
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)
        // Red top-left arc
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 215f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt),
        )
        // Yellow left arc
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 135f,
            sweepAngle = 82f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt),
        )
        // Green bottom arc
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 35f,
            sweepAngle = 102f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt),
        )
        // Blue right arc
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -10f,
            sweepAngle = 50f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt),
        )
        // Blue horizontal bar
        val midY = size.height / 2f
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.50f, midY),
            end = Offset(size.width - inset * 0.4f, midY),
            strokeWidth = stroke,
            cap = StrokeCap.Butt,
        )
    }
}
