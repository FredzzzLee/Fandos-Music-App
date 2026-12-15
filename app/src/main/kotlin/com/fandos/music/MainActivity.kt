/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.fandos.music

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.OpenableColumns
import android.view.View
import android.view.WindowManager
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastFirstOrNull
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.datastore.preferences.core.edit
import androidx.graphics.shapes.Morph
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata.MEDIA_TYPE_MUSIC
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import androidx.window.core.layout.WindowSizeClass
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.valentinilk.shimmer.LocalShimmerTheme
import dagger.hilt.android.AndroidEntryPoint
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.fandos.music.aod.ACTION_AOD_MODE
import com.fandos.music.constants.AodAutoStartScreenOffKey
import com.fandos.music.constants.AppBarHeight
import com.fandos.music.constants.AppFontPreference
import com.fandos.music.constants.CustomFontUriKey
import com.fandos.music.constants.CustomThemeColorKey
import com.fandos.music.constants.WallpaperExtractionFailedKey
import com.fandos.music.constants.DarkModeKey
import com.fandos.music.constants.DefaultOpenTabKey
import com.fandos.music.constants.DisableAnimationsKey
import com.fandos.music.constants.DisableScreenshotKey
import com.fandos.music.constants.DynamicThemeKey
import com.fandos.music.constants.EnableHapticFeedbackKey
import com.fandos.music.constants.FontPreferenceKey
import com.fandos.music.constants.HasPressedStarKey
import com.fandos.music.constants.AodModeEnabledKey
import com.fandos.music.constants.LaunchCountKey
import com.fandos.music.constants.MiniPlayerBottomSpacing
import com.fandos.music.constants.MiniPlayerHeight
import com.fandos.music.constants.MiniPlayerLastAnchorKey
import com.fandos.music.constants.NavigationBarAnimationSpec
import com.fandos.music.constants.NavigationBarBackgroundStyle
import com.fandos.music.constants.NavigationBarBackgroundStyleKey
import com.fandos.music.constants.NavigationBarBottomPadding
import com.fandos.music.constants.NavigationBarHeight
import com.fandos.music.constants.NavigationBarHorizontalPadding
import com.fandos.music.constants.NavigationBarMode
import com.fandos.music.constants.NavigationBarModeKey
import com.fandos.music.constants.PauseSearchHistoryKey
import com.fandos.music.constants.PlayerBackgroundStyle
import com.fandos.music.constants.PlayerBackgroundStyleKey
import com.fandos.music.constants.PlayerDesignStyle
import com.fandos.music.constants.PlayerDesignStyleKey
import com.fandos.music.constants.PureBlackKey
import com.fandos.music.constants.RemindAfterKey
import com.fandos.music.constants.SYSTEM_DEFAULT
import com.fandos.music.constants.SearchSource
import com.fandos.music.constants.SearchSourceKey
import com.fandos.music.constants.StopMusicOnTaskClearKey
import com.fandos.music.constants.UseSystemFontKey
import com.fandos.music.db.MusicDatabase
import com.fandos.music.db.entities.Album
import com.fandos.music.db.entities.Artist
import com.fandos.music.db.entities.Playlist
import com.fandos.music.db.entities.SearchHistory
import com.fandos.music.db.entities.Song
import com.fandos.music.extensions.toMediaItem
import com.fandos.music.innertube.YouTube
import com.fandos.music.innertube.models.AlbumItem
import com.fandos.music.innertube.models.ArtistItem
import com.fandos.music.innertube.models.EpisodeItem
import com.fandos.music.innertube.models.PlaylistItem
import com.fandos.music.innertube.models.PodcastItem
import com.fandos.music.innertube.models.SongItem
import com.fandos.music.innertube.models.WatchEndpoint
import com.fandos.music.models.toMediaMetadata
import com.fandos.music.musicrecognition.ACTION_MUSIC_RECOGNITION
import com.fandos.music.musicrecognition.MusicRecognitionRoute
import com.fandos.music.musicrecognition.openMusicRecognition
import com.fandos.music.onboarding.OnboardingScreenState
import com.fandos.music.onboarding.OnboardingViewModel
import com.fandos.music.playback.DownloadUtil
import com.fandos.music.playback.MusicService
import com.fandos.music.playback.MusicService.MusicBinder
import com.fandos.music.playback.PlayerConnection
import com.fandos.music.playback.queues.ListQueue
import com.fandos.music.playback.queues.LocalAlbumRadio
import com.fandos.music.playback.queues.Queue
import com.fandos.music.playback.queues.YouTubeAlbumRadio
import com.fandos.music.playback.queues.YouTubeQueue
import com.fandos.music.ui.back.BackOwnershipPolicy
import com.fandos.music.ui.component.BottomSheetMenu
import com.fandos.music.ui.component.BottomSheetPage
import com.fandos.music.ui.component.COLLAPSED_ANCHOR
import com.fandos.music.ui.component.DISMISSED_ANCHOR
import com.fandos.music.ui.component.EXPANDED_ANCHOR
import com.fandos.music.ui.component.FloatingNavigationToolbar
import com.fandos.music.ui.component.IconButton
import com.fandos.music.ui.component.LiquidGlassCircleButton
import com.fandos.music.ui.component.LiquidGlassSurface
import com.fandos.music.ui.component.LiquidGlassVariant
import com.fandos.music.ui.component.LocalBottomSheetPageState
import com.fandos.music.ui.component.LocalFloatingBarsHazeState
import com.fandos.music.ui.component.LocalGlassPureBlack
import com.fandos.music.ui.component.LocalMenuHazeState
import com.fandos.music.ui.component.LocalMenuState
import com.fandos.music.ui.component.NetworkStatusBanner
import com.fandos.music.ui.component.StarDialog
import com.fandos.music.ui.component.TopAppBarOverflowMenu
import com.fandos.music.ui.component.TopSearch
import com.fandos.music.ui.component.TvNavigationRail
import com.fandos.music.ui.component.WhatsNewDialog
import com.fandos.music.ui.component.rememberBottomSheetState
import com.fandos.music.ui.component.shimmer.ShimmerTheme
import com.fandos.music.ui.menu.YouTubeSongMenu
import com.fandos.music.ui.player.BottomSheetPlayer
import com.fandos.music.ui.player.EditorialMorphShape
import com.fandos.music.ui.screens.library.LibraryHeaderContentPadding
import com.fandos.music.ui.screens.LOGIN_ROUTE
import com.fandos.music.ui.screens.LOGIN_URL_ARGUMENT
import com.fandos.music.ui.screens.LoginScreen
import com.fandos.music.ui.screens.Screens
import com.fandos.music.ui.screens.buildLoginRoute
import com.fandos.music.ui.screens.navigationBuilder
import com.fandos.music.ui.screens.onboarding.OnboardingRoute
import com.fandos.music.ui.screens.settings.AppUpdateRoute
import com.fandos.music.ui.screens.settings.AppUpdateScreen
import com.fandos.music.viewmodels.AppUpdateState
import com.fandos.music.viewmodels.AppUpdateViewModel
import com.fandos.music.ui.screens.search.LocalSearchScreen
import com.fandos.music.ui.screens.search.OnlineSearchResultArgument
import com.fandos.music.ui.screens.search.OnlineSearchResultRoutePrefix
import com.fandos.music.ui.screens.search.OnlineSearchScreen
import com.fandos.music.ui.screens.search.OnlineSearchSortMenu
import com.fandos.music.ui.screens.search.decodeOnlineSearchQuery
import com.fandos.music.ui.screens.search.onlineSearchResultRoute
import com.fandos.music.ui.screens.settings.DarkMode
import com.fandos.music.ui.screens.settings.NavigationTab
import com.fandos.music.ui.theme.ArchiveTuneTheme
import com.fandos.music.ui.theme.ColorSaver
import com.fandos.music.ui.theme.DefaultThemeColor
import com.fandos.music.ui.theme.extractThemeColor
import com.fandos.music.ui.theme.extractWallpaperThemeColor
import com.fandos.music.ui.utils.LocalIsTvDevice
import com.fandos.music.ui.utils.TvRippleThemeConfiguration
import com.fandos.music.ui.utils.appBarScrollBehavior
import com.fandos.music.ui.utils.backToMain
import com.fandos.music.ui.utils.isTvDevice
import com.fandos.music.ui.utils.navigateToAlbum
import com.fandos.music.ui.utils.navigateToArtist
import com.fandos.music.ui.utils.resetHeightOffset
import com.fandos.music.settings.AppLanguageSettingsUseCases
import com.fandos.music.settings.AppLocaleApplier
import com.fandos.music.updates.ObserveUpdateSettingsUseCase
import com.fandos.music.utils.SyncUtils
import com.fandos.music.utils.Updater
import com.fandos.music.utils.dataStore
import com.fandos.music.utils.get
import com.fandos.music.utils.isLowRamDevice
import com.fandos.music.utils.rememberEnumPreference
import com.fandos.music.utils.rememberPreference
import com.fandos.music.utils.reportException
import com.fandos.music.viewmodels.BackupCategory
import com.fandos.music.viewmodels.BackupRestoreViewModel
import com.fandos.music.viewmodels.GatekeeperViewModel
import com.fandos.music.viewmodels.HomeViewModel
import com.fandos.music.viewmodels.MainMenuViewModel
import com.fandos.music.viewmodels.NetworkBannerViewModel
import com.fandos.music.viewmodels.NewsViewModel
import com.fandos.music.viewmodels.OnlineSearchViewModel
import com.fandos.music.viewmodels.WhatsNewState
import com.fandos.music.viewmodels.WhatsNewViewModel
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration.Companion.days

@Suppress("DEPRECATION", "ASSIGNED_BUT_NEVER_ACCESSED_VARIABLE")
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var database: MusicDatabase

    @Inject
    lateinit var downloadUtil: DownloadUtil

    @Inject
    lateinit var syncUtils: SyncUtils

    @Inject
    lateinit var observeUpdateSettings: ObserveUpdateSettingsUseCase

    @Inject
    lateinit var appLanguageSettings: AppLanguageSettingsUseCases

    @Inject
    lateinit var fandoFirebaseRepository: com.fandos.music.auth.FandoFirebaseRepository

    private lateinit var navController: NavHostController
    private var pendingIntent: Intent? = null
    private var pendingDeepLinkQueue: Queue? = null
    private var pendingVoiceSearchQuery: String? = null
    private var pendingAodModeRequest = false
    private var aodPreferenceReadJob: Job? = null
    private var pendingAodModeJob: Job? = null
    private var aodModeLaunchRequestCount by mutableIntStateOf(0)
    private var isAodScreenOffReceiverRegistered = false
    private var pendingTogetherJoinLink: String? = null
    private var pendingBackupRestoreUri by mutableStateOf<Uri?>(null)
    private var appLocaleInitialized by mutableStateOf(false)

    private var playerConnection by mutableStateOf<PlayerConnection?>(null)
    private var isMusicServiceBound = false
    private var immersiveStatusBarsHidden = false

    private val aodScreenOffReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context?,
                intent: Intent?,
            ) {
                if (intent?.action != Intent.ACTION_SCREEN_OFF) return
                if (playerConnection?.player?.isPlaying != true) return
                requestAodMode(requireAutoStart = true)
            }
        }

    private val serviceConnection =
        object : ServiceConnection {
            override fun onServiceConnected(
                name: ComponentName?,
                service: IBinder?,
            ) {
                isMusicServiceBound = true
                if (service is MusicBinder) {
                    playerConnection?.dispose()
                    playerConnection =
                        PlayerConnection(this@MainActivity, service, database, lifecycleScope)
                    playPendingDeepLinkQueueIfReady()
                    playPendingVoiceSearchIfReady()
                    openPendingAodModeIfReady()
                    joinPendingTogetherIfReady()
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                isMusicServiceBound = false
                pendingAodModeJob?.cancel()
                pendingAodModeJob = null
                playerConnection?.dispose()
                playerConnection = null
            }
        }

    private fun playPendingDeepLinkQueueIfReady() {
        val pending = pendingDeepLinkQueue ?: return
        val connection = playerConnection ?: return
        pendingDeepLinkQueue = null
        connection.playQueue(pending)
    }

    private fun playPendingVoiceSearchIfReady() {
        val query = pendingVoiceSearchQuery ?: return
        val connection = playerConnection ?: return
        pendingVoiceSearchQuery = null
        connection.playFromVoiceSearch(query)
    }

    private fun requestAodMode(requireAutoStart: Boolean = false) {
        aodPreferenceReadJob?.cancel()
        aodPreferenceReadJob =
            lifecycleScope.launch {
                try {
                    val preferences = dataStore.data.first()
                    val isAodEnabled = preferences[AodModeEnabledKey] ?: false
                    val shouldAutoStart = preferences[AodAutoStartScreenOffKey] ?: true
                    if (!isAodEnabled || (requireAutoStart && !shouldAutoStart)) return@launch

                    pendingAodModeRequest = true
                    startMusicServiceSafely()
                    openPendingAodModeIfReady()
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (throwable: Throwable) {
                    pendingAodModeRequest = false
                    reportException(throwable)
                }
            }
    }

    private fun registerAodScreenOffReceiver() {
        if (isAodScreenOffReceiverRegistered) return
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(aodScreenOffReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(aodScreenOffReceiver, filter)
        }
        isAodScreenOffReceiverRegistered = true
    }

    private fun unregisterAodScreenOffReceiver() {
        if (!isAodScreenOffReceiverRegistered) return
        unregisterReceiver(aodScreenOffReceiver)
        isAodScreenOffReceiverRegistered = false
    }

    private fun openPendingAodModeIfReady() {
        if (!pendingAodModeRequest) return
        val connection = playerConnection ?: return
        pendingAodModeRequest = false
        pendingAodModeJob?.cancel()
        pendingAodModeJob =
            lifecycleScope.launch {
                connection.queueRestoreCompleted.first { it }
                if (hasRestorablePlayback(connection)) {
                    aodModeLaunchRequestCount++
                }
            }
    }

    private fun joinPendingTogetherIfReady() {
        val pending = pendingTogetherJoinLink ?: return
        val connection = playerConnection ?: return
        pendingTogetherJoinLink = null
        lifecycleScope.launch(Dispatchers.IO) {
            val displayName =
                runCatching { dataStore.data.first()[com.fandos.music.constants.TogetherDisplayNameKey] }
                    .getOrNull()
                    ?.trim()
                    .orEmpty()
                    .ifBlank { Build.MODEL ?: getString(R.string.app_name) }
            val onlineCode =
                if (com.fandos.music.together.TogetherLink.decode(pending) == null) {
                    com.fandos.music.together.TogetherLink.extractOnlineCode(pending)
                } else {
                    null
                }
            withContext(Dispatchers.Main) {
                if (onlineCode != null) {
                    connection.service.joinTogetherOnline(onlineCode, displayName)
                } else {
                    connection.service.joinTogether(pending, displayName)
                }
            }
        }
    }

    private fun hasRestorablePlayback(connection: PlayerConnection): Boolean =
        (
            connection.player.currentMediaItem != null ||
                connection.player.mediaItemCount > 0 ||
                connection.mediaMetadata.value != null
        )

    private suspend fun awaitRestorablePlayback(connection: PlayerConnection): Boolean {
        repeat(15) {
            if (hasRestorablePlayback(connection)) return true
            delay(100)
        }

        return hasRestorablePlayback(connection)
    }

    override fun onStart() {
        super.onStart()
        registerAodScreenOffReceiver()
        isMusicServiceBound =
            bindService(
                Intent(this, MusicService::class.java),
                serviceConnection,
                Context.BIND_AUTO_CREATE,
            )
        playPendingDeepLinkQueueIfReady()
        openPendingAodModeIfReady()
    }

    private fun safeUnbindMusicService() {
        if (!isMusicServiceBound) return
        try {
            unbindService(serviceConnection)
        } catch (e: IllegalArgumentException) {
        } catch (e: Exception) {
            reportException(e)
        } finally {
            isMusicServiceBound = false
        }
    }

    override fun onStop() {
        unregisterAodScreenOffReceiver()
        if (!isMusicServiceBound || playerConnection?.aodModeEnabled?.value == true) {
            super.onStop()
            return
        }
        safeUnbindMusicService()
        super.onStop()
    }

    override fun onDestroy() {
        aodPreferenceReadJob?.cancel()
        aodPreferenceReadJob = null
        super.onDestroy()

        val shouldStopOnTaskClear =
            if (!isFinishing) {
                false
            } else {
                dataStore.get(StopMusicOnTaskClearKey, false)
            }

        if (shouldStopOnTaskClear) {
            playerConnection?.service?.stopAndClearPlayback(clearPersistentState = true)
            safeUnbindMusicService()
            stopService(Intent(this, MusicService::class.java))
        }
        playerConnection?.dispose()
        playerConnection = null
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && immersiveStatusBarsHidden) {
            setStatusBarsHidden(true)
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleApplier.wrap(newBase))
    }

    private fun extractGoogleAuthCallbackUri(intent: Intent?): Uri? {
        val dataUri = intent?.data ?: return null
        val isCallback =
            intent.action == com.fandos.music.auth.FandoGoogleAuthCoordinator.ACTION_GOOGLE_AUTH_CALLBACK ||
                (dataUri.scheme.equals("fandosmusic", ignoreCase = true) && dataUri.authority.equals("auth-callback", ignoreCase = true))
        return dataUri.takeIf { isCallback }
    }

    private fun clearGoogleAuthCallbackFromIntent(intent: Intent?) {
        if (extractGoogleAuthCallbackUri(intent) != null) {
            intent?.data = null
            intent?.action = null
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val googleAuthUri = extractGoogleAuthCallbackUri(intent)
        if (googleAuthUri != null && !::navController.isInitialized) {
            com.fandos.music.auth.FandoGoogleAuthCoordinator.emit(googleAuthUri)
            clearGoogleAuthCallbackFromIntent(intent)
            return
        }
        if (::navController.isInitialized) {
            handleIntent(intent, navController)
        } else {
            pendingIntent = intent
        }
    }

    @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    moveTaskToBack(true)
                }
            },
        )

        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LTR
        WindowCompat.setDecorFitsSystemWindows(window, false)

        lifecycleScope.launch {
            appLanguageSettings.observeSettings()
                .map(appLanguageSettings::languageTag)
                .distinctUntilChanged()
                .catch { exception ->
                    if (exception is CancellationException) throw exception
                    reportException(exception)
                    Toast.makeText(this@MainActivity, R.string.error_unknown, Toast.LENGTH_LONG).show()
                    appLocaleInitialized = true
                }
                .collect { languageTag ->
                    if (AppLocaleApplier.apply(this@MainActivity, languageTag)) {
                        recreate()
                        return@collect
                    }
                    appLocaleInitialized = true
                }
        }

        lifecycleScope.launch(Dispatchers.IO) {
            dataStore.data
                .map { it[DisableScreenshotKey] ?: false }
                .distinctUntilChanged()
                .collectLatest {
                    withContext(Dispatchers.Main) {
                        if (it) {
                            window.setFlags(
                                WindowManager.LayoutParams.FLAG_SECURE,
                                WindowManager.LayoutParams.FLAG_SECURE,
                            )
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        }
                    }
                }
        }

        setContent {
            if (!appLocaleInitialized) return@setContent

            val whatsNewViewModel: WhatsNewViewModel = hiltViewModel()
            val backupInProgress by whatsNewViewModel.backupInProgress.collectAsStateWithLifecycle()

            val gatekeeperViewModel: GatekeeperViewModel = hiltViewModel()
            LaunchedEffect(Unit) {
                gatekeeperViewModel.blockedMessages.collect { message ->
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                }
            }

            val automaticUpdatePromptDue = rememberSaveable {
                System.currentTimeMillis() - Updater.lastCheckTime > 1.days.inWholeMilliseconds
            }
            val startupUpdateViewModel = if (BuildConfig.UPDATER_AVAILABLE) hiltViewModel<AppUpdateViewModel>() else null
            val startupUpdateState = startupUpdateViewModel?.state?.collectAsStateWithLifecycle()?.value
            val requiredUpdate = startupUpdateViewModel?.updateRequired?.collectAsStateWithLifecycle()?.value == true ||
                (startupUpdateState as? AppUpdateState.Success)?.release?.isMandatory == true
            val latestVersionName = (startupUpdateState as? AppUpdateState.Success)?.release?.version
            val updateSettingsFlow = remember(observeUpdateSettings) { observeUpdateSettings() }
            val updateSettings by
                updateSettingsFlow.collectAsStateWithLifecycle(
                    initialValue = null,
                )

            LaunchedEffect(Unit) {
                while (playerConnection == null) {
                    delay(100)
                }
                delay(500)

                try {
                    val redownload = withContext(Dispatchers.IO) {
                        dataStore.data.first()[com.fandos.music.constants.RedownloadOnRestoreKey] ?: false
                    }
                    if (redownload) {
                        val downloaded = withContext(Dispatchers.IO) {
                            database.downloadedSongsList()
                        }
                        if (downloaded.isNotEmpty()) {
                            downloaded.forEach { song ->
                                val downloadRequest = androidx.media3.exoplayer.offline.DownloadRequest
                                    .Builder(song.id, song.id.toUri())
                                    .setCustomCacheKey(song.id)
                                    .setData(song.title.toByteArray())
                                    .build()
                                androidx.media3.exoplayer.offline.DownloadService.sendAddDownload(
                                    this@MainActivity,
                                    com.fandos.music.playback.ExoDownloadService::class.java,
                                    downloadRequest,
                                    false,
                                )
                            }
                            withContext(Dispatchers.Main) {
                                Toast.makeText(this@MainActivity, "Re-downloading ${downloaded.size} offline songs...", Toast.LENGTH_LONG).show()
                            }
                        }
                        withContext(Dispatchers.IO) {
                            dataStore.edit { prefs ->
                                prefs[com.fandos.music.constants.RedownloadOnRestoreKey] = false
                            }
                        }
                    }
                } catch (e: Exception) {
                    com.fandos.music.utils.reportException(e)
                }

            }

            LaunchedEffect(
                updateSettings?.automaticChecksEnabled,
                updateSettings?.notificationsEnabled,
            ) {
                if (updateSettings == null) return@LaunchedEffect
                com.fandos.music.utils.UpdateNotificationManager
                    .checkForUpdates(this@MainActivity)
            }

            val bottomSheetPageState =
                remember {
                    com.fandos.music.ui.component
                        .BottomSheetPageState()
                }
            val menuState =
                remember {
                    com.fandos.music.ui.component
                        .MenuState()
                }
            var presentedUpdateVersion by rememberSaveable { mutableStateOf<String?>(null) }
            val pendingUpdateVersion = latestVersionName?.takeIf {
                BuildConfig.UPDATER_AVAILABLE && automaticUpdatePromptDue && updateSettings?.automaticChecksEnabled == true &&
                    it != presentedUpdateVersion && Updater.isUpdateAvailable(it, BuildConfig.VERSION_NAME)
            }

            val enableDynamicTheme by rememberPreference(DynamicThemeKey, defaultValue = true)
            val customThemeColorValue by rememberPreference(CustomThemeColorKey, defaultValue = "default")
            val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
            val defaultDisableAnimations = remember(this@MainActivity) { applicationContext.isLowRamDevice() }
            val disableAnimations by rememberPreference(
                DisableAnimationsKey,
                defaultValue = defaultDisableAnimations,
            )
            val forceHighRefreshRate by rememberPreference(
                com.fandos.music.constants.ForceHighRefreshRateKey,
                defaultValue = false,
            )
            com.fandos.music.ui.screens.settings.AppRefreshRateEffect(isEnabled = forceHighRefreshRate)
            val fontPreference by rememberEnumPreference(FontPreferenceKey, defaultValue = AppFontPreference.DEFAULT)
            val customFontUri by rememberPreference(CustomFontUriKey, defaultValue = "")
            val legacyUseSystemFont by rememberPreference(UseSystemFontKey, defaultValue = false)
            val isSystemInDarkTheme = isSystemInDarkTheme()
            val useDarkTheme =
                remember(darkTheme, isSystemInDarkTheme) {
                    if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
                }
            val pureBlackEnabled by rememberPreference(PureBlackKey, defaultValue = false)
            val pureBlack = pureBlackEnabled && useDarkTheme

            val customThemeSeedPalette =
                remember(customThemeColorValue) {
                    if (customThemeColorValue.startsWith("#")) {
                        null
                    } else if (customThemeColorValue.startsWith("seedPalette:")) {
                        com.fandos.music.ui.theme.ThemeSeedPaletteCodec
                            .decodeFromPreference(customThemeColorValue)
                    } else {
                        com.fandos.music.ui.screens.settings.ThemePalettes
                            .findById(customThemeColorValue)
                            ?.let {
                                com.fandos.music.ui.theme.ThemeSeedPalette(
                                    primary = it.primary,
                                    secondary = it.secondary,
                                    tertiary = it.tertiary,
                                    neutral = it.neutral,
                                )
                            }
                    }
                }

            val customThemeColor =
                remember(customThemeColorValue, customThemeSeedPalette) {
                    if (customThemeColorValue.startsWith("#")) {
                        try {
                            val colorString = customThemeColorValue.removePrefix("#")
                            Color(android.graphics.Color.parseColor("#$colorString"))
                        } catch (e: Exception) {
                            DefaultThemeColor
                        }
                    } else {
                        customThemeSeedPalette?.primary ?: DefaultThemeColor
                    }
                }

            var themeColor by rememberSaveable(stateSaver = ColorSaver) {
                mutableStateOf(DefaultThemeColor)
            }

            LaunchedEffect(legacyUseSystemFont) {
                if (!legacyUseSystemFont) return@LaunchedEffect
                val preferences = dataStore.data.first()
                if (preferences[FontPreferenceKey] == null) {
                    dataStore.edit { it[FontPreferenceKey] = AppFontPreference.SYSTEM.name }
                }
            }

            LaunchedEffect(playerConnection, enableDynamicTheme, isSystemInDarkTheme, customThemeColor) {
                val playerConnection = playerConnection
                if (!enableDynamicTheme || playerConnection == null) {
                    themeColor = if (!enableDynamicTheme) customThemeColor else DefaultThemeColor
                    return@LaunchedEffect
                }
                playerConnection.service.currentMediaMetadata.collectLatest { song ->
                    if (song != null) {
                        withContext(Dispatchers.Default) {
                            try {
                                val result =
                                    imageLoader.execute(
                                        ImageRequest
                                            .Builder(this@MainActivity)
                                            .data(song.thumbnailUrl)
                                            .allowHardware(false)
                                            .build(),
                                    )
                                val extractedColor = result.image?.toBitmap()?.extractThemeColor()
                                withContext(Dispatchers.Main) {
                                    themeColor = extractedColor ?: DefaultThemeColor
                                }
                            } catch (e: Exception) {
                                withContext(Dispatchers.Main) {
                                    themeColor = DefaultThemeColor
                                }
                            }
                        }
                    } else {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            themeColor = DefaultThemeColor
                        } else {
                            val wallpaperColor = extractWallpaperThemeColor(this@MainActivity)
                            themeColor = wallpaperColor ?: customThemeColor
                            dataStore.edit { prefs ->
                                prefs[WallpaperExtractionFailedKey] = wallpaperColor == null
                            }
                        }
                    }
                }
            }

            ArchiveTuneTheme(
                darkTheme = useDarkTheme,
                pureBlack = pureBlack,
                themeColor = themeColor,
                seedPalette = if (!enableDynamicTheme) customThemeSeedPalette else null,
                disableAnimations = disableAnimations,
                fontPreference = fontPreference,
                customFontUri = customFontUri,
            ) {
                val navController = rememberNavController()
                val onboardingViewModel: OnboardingViewModel = hiltViewModel()
                val onboardingState by onboardingViewModel.screenState.collectAsStateWithLifecycle()
                var showOnboardingLogin by rememberSaveable { mutableStateOf(false) }
                val onboardingContentState = rememberSaveableStateHolder()
                val shouldShowOnboarding =
                    when (val state = onboardingState) {
                        OnboardingScreenState.Loading -> true
                        OnboardingScreenState.Empty -> true
                        is OnboardingScreenState.Error -> true
                        is OnboardingScreenState.Success -> state.uiState.shouldShowOnboarding
                    }

                val isOnboardingConfirmed =
                    (onboardingState as? OnboardingScreenState.Success)?.uiState?.shouldShowOnboarding == true
                if (shouldShowOnboarding) {
                    LaunchedEffect(isOnboardingConfirmed, showOnboardingLogin) {
                        if (!isOnboardingConfirmed) return@LaunchedEffect
                        val coldStartGoogleAuthUri = extractGoogleAuthCallbackUri(intent)
                        if (coldStartGoogleAuthUri != null) {
                            com.fandos.music.auth.FandoGoogleAuthCoordinator.emit(coldStartGoogleAuthUri)
                            clearGoogleAuthCallbackFromIntent(intent)
                        }
                        if (!showOnboardingLogin) {
                            com.fandos.music.auth.FandoGoogleAuthCoordinator.redirects.collect {
                                showOnboardingLogin = true
                            }
                        }
                    }
                    CompositionLocalProvider(LocalAnimationsDisabled provides disableAnimations) {
                        if (showOnboardingLogin) {
                            CompositionLocalProvider(
                                LocalPlayerAwareWindowInsets provides WindowInsets.systemBars,
                            ) {
                                com.fandos.music.ui.screens.FandoAuthScreen(
                                    navController = navController,
                                    onAuthComplete = {
                                        clearGoogleAuthCallbackFromIntent(intent)
                                        onboardingViewModel.onLoginCompleted()
                                        showOnboardingLogin = false
                                    },
                                    onNavigateBack = {
                                        onboardingViewModel.onLoginDismissed()
                                        showOnboardingLogin = false
                                    },
                                )
                            }
                        } else {
                            onboardingContentState.SaveableStateProvider("setup") {
                                OnboardingRoute(
                                    viewModel = onboardingViewModel,
                                    onLoginRequested = { showOnboardingLogin = true },
                                )
                            }
                        }
                    }
                    return@ArchiveTuneTheme
                }

                if (requiredUpdate && startupUpdateViewModel != null) {
                    CompositionLocalProvider(
                        LocalPlayerAwareWindowInsets provides WindowInsets.systemBars,
                        LocalAnimationsDisabled provides disableAnimations,
                    ) {
                        AppUpdateScreen(
                            navController = navController,
                            viewModel = startupUpdateViewModel,
                            onReleaseChecked = { presentedUpdateVersion = it?.version },
                        )
                    }
                    return@ArchiveTuneTheme
                }

                BoxWithConstraints(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                if (pureBlack) Color.Black else MaterialTheme.colorScheme.surface,
                            ),
                ) {
                    val focusManager = LocalFocusManager.current
                    val density = LocalDensity.current
                    val windowsInsets = WindowInsets.systemBars
                    val topInset = with(density) { windowsInsets.getTop(density).toDp() }
                    val bottomInset = with(density) { windowsInsets.getBottom(density).toDp() }
                    val bottomInsetDp = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

                    val isTvDevice = remember { applicationContext.isTvDevice() }
                    val useRail =
                        isTvDevice ||
                            currentWindowAdaptiveInfo()
                                .windowSizeClass
                                .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

                    DisposableEffect(navController) {
                        this@MainActivity.navController = navController
                        onDispose {}
                    }
                    val coroutineScope = rememberCoroutineScope()
                    val homeViewModel: HomeViewModel = hiltViewModel()
                    val networkBannerViewModel: NetworkBannerViewModel = hiltViewModel()
                    val newsViewModel: NewsViewModel = hiltViewModel()
                    val mainMenuViewModel: MainMenuViewModel = hiltViewModel()
                    val topAppBarOverflowExpanded by mainMenuViewModel.expanded.collectAsStateWithLifecycle()
                    val menuProfileState by mainMenuViewModel.profileState.collectAsStateWithLifecycle()
                    val menuAccountImageUrl by homeViewModel.accountImageUrl.collectAsStateWithLifecycle()
                    val menuHazeState = rememberHazeState()
                    val floatingBarsHazeState = rememberHazeState()
                    val navigationBarBackgroundStyle by rememberEnumPreference(
                        key = NavigationBarBackgroundStyleKey,
                        defaultValue = NavigationBarBackgroundStyle.GLASS,
                    )
                    val navigationBarMode by rememberEnumPreference(
                        key = NavigationBarModeKey,
                        defaultValue = NavigationBarMode.APPLE_MUSIC,
                    )
                    val menuLifecycleOwner = LocalLifecycleOwner.current
                    LaunchedEffect(mainMenuViewModel, navController, menuLifecycleOwner) {
                        menuLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                            mainMenuViewModel.destinations.collect { destination ->
                                navController.navigate(destination.route) { launchSingleTop = true }
                            }
                        }
                    }
                    val allLocalItems by homeViewModel.allLocalItems.collectAsState()
                    val allYtItems by homeViewModel.allYtItems.collectAsState()
                    val networkBannerState by networkBannerViewModel.bannerState.collectAsStateWithLifecycle()
                    val latestUnreadNewsTimestamp by newsViewModel.latestUnreadNewsTimestamp.collectAsStateWithLifecycle()
                    val hasUnreadNews = false
                    LaunchedEffect(fandoFirebaseRepository) {
                        runCatching { fandoFirebaseRepository.syncWithFirestore() }
                        fandoFirebaseRepository.observeAndAutoSyncPlaylists()
                    }
                    LaunchedEffect(fandoFirebaseRepository, menuLifecycleOwner) {
                        var isFirstResume = true
                        menuLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                            if (isFirstResume) {
                                isFirstResume = false
                            } else {
                                runCatching { fandoFirebaseRepository.syncWithFirestore() }
                            }
                        }
                    }
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val visibleBackStackEntries by navController.visibleEntries.collectAsStateWithLifecycle()
                    val (previousTab) = rememberSaveable { mutableStateOf("home") }
                    val currentRoute = navBackStackEntry?.destination?.route
                    val hasVisibleLoginWebView =
                        remember(currentRoute, visibleBackStackEntries) {
                            currentRoute?.substringBefore('?') == LOGIN_ROUTE ||
                                visibleBackStackEntries.any { entry ->
                                    entry.destination.route?.substringBefore('?') == LOGIN_ROUTE
                                }
                        }
                    val menuHazeSourceModifier =
                        remember(menuHazeState, hasVisibleLoginWebView) {
                            if (hasVisibleLoginWebView) Modifier else Modifier.hazeSource(menuHazeState)
                        }
                    val floatingBarsHazeSourceModifier =
                        remember(floatingBarsHazeState, hasVisibleLoginWebView) {
                            if (hasVisibleLoginWebView) Modifier else Modifier.hazeSource(floatingBarsHazeState)
                        }
                    val isAppUpdateScreen = currentRoute?.substringBefore('?') == AppUpdateRoute
                    val currentNavigationLifecycle = navBackStackEntry?.lifecycle?.currentStateFlow
                        ?.collectAsStateWithLifecycle()?.value
                    val isYearInMusicScreen = currentRoute?.startsWith("year_in_music") == true
                    val isYearInMusicStory = if (isYearInMusicScreen) {
                        navBackStackEntry?.savedStateHandle?.getStateFlow("recap_immersive", false)
                            ?.collectAsStateWithLifecycle()?.value == true
                    } else false

                    val navigationItems =
                        remember(isTvDevice) {
                            if (isTvDevice) Screens.TvMainScreens else Screens.MainScreens
                        }
                    val (savedMiniPlayerAnchor, setSavedMiniPlayerAnchor) =
                        rememberPreference(
                            MiniPlayerLastAnchorKey,
                            defaultValue = COLLAPSED_ANCHOR,
                        )
                    val defaultOpenTab by rememberEnumPreference(DefaultOpenTabKey, NavigationTab.HOME)
                    val pauseSearchHistory by rememberPreference(PauseSearchHistoryKey, defaultValue = false)
                    val tabOpenedFromShortcut =
                        remember {
                            when (intent?.action) {
                                ACTION_LIBRARY -> NavigationTab.LIBRARY
                                ACTION_SEARCH -> NavigationTab.SEARCH
                                else -> null
                            }
                        }
                    val launchMusicRecognitionFromShortcut =
                        remember {
                            intent?.action == ACTION_MUSIC_RECOGNITION
                        }

                    val topLevelScreens =
                        remember(navigationItems) {
                            navigationItems.map(Screens::route) + "settings"
                        }

                    val (query, onQueryChange) =
                        rememberSaveable(stateSaver = TextFieldValue.Saver) {
                            mutableStateOf(TextFieldValue())
                        }

                    var active by rememberSaveable {
                        mutableStateOf(false)
                    }

                    val onActiveChange: (Boolean) -> Unit = { newActive ->
                        active = newActive
                        if (!newActive) {
                            focusManager.clearFocus()
                            if (navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route }) {
                                onQueryChange(TextFieldValue())
                            }
                        }
                    }

                    var searchSource by rememberEnumPreference(SearchSourceKey, SearchSource.ONLINE)

                    val searchBarFocusRequester = remember { FocusRequester() }
                    val tvRailFocusRequester = remember { FocusRequester() }
                    val contentAreaFocusRequester = remember { FocusRequester() }
                    val playerFocusRequester = remember { FocusRequester() }


                    val openSearch: () -> Unit = {
                        onActiveChange(true)
                        searchBarFocusRequester.requestFocus()
                    }

                    val onSearch: (String) -> Unit = {
                        if (it.isNotEmpty()) {
                            onActiveChange(false)
                            navController.navigate(onlineSearchResultRoute(it))
                            if (!pauseSearchHistory) {
                                database.query {
                                    insert(SearchHistory(query = it))
                                }
                            }
                        }
                    }

                    var openSearchImmediately: Boolean by remember {
                        mutableStateOf(intent?.action == ACTION_SEARCH)
                    }

                    val shouldShowSearchBar =
                        remember(active, navBackStackEntry) {
                            active ||
                                navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route } ||
                                navBackStackEntry?.destination?.route?.startsWith(OnlineSearchResultRoutePrefix) == true
                        }

                    val shouldShowNavigationBar =
                        remember(navBackStackEntry, active) {
                            navBackStackEntry?.destination?.route == null ||
                                navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route } &&
                                !active
                        }

                    val shouldShowHomeShuffleButton =
                        currentRoute == Screens.Home.route &&
                            (allLocalItems.isNotEmpty() || allYtItems.isNotEmpty())

                    fun getBottomNavPadding(): Dp =
                        if (shouldShowNavigationBar && !useRail) {
                            NavigationBarHeight
                        } else {
                            0.dp
                        }

                    val floatingBarsBottomPadding = NavigationBarBottomPadding
                    val navVisibleHeight = NavigationBarHeight

                    val bottomNavigationBarHeightState = animateDpAsState(
                        targetValue = if (shouldShowNavigationBar && !useRail) navVisibleHeight else 0.dp,
                        animationSpec = if (disableAnimations) snap() else NavigationBarAnimationSpec,
                        label = "",
                    )
                    val bottomNavigationBarHeight by bottomNavigationBarHeightState

                    val playerBottomSheetState =
                        rememberBottomSheetState(
                            dismissedBound = 0.dp,
                            collapsedBound =
                                bottomInset +
                                    (if (shouldShowNavigationBar && !useRail) floatingBarsBottomPadding else 0.dp) +
                                    getBottomNavPadding() +
                                    MiniPlayerBottomSpacing +
                                    MiniPlayerHeight,
                            expandedBound = maxHeight,
                        )
                    var homeOverflowMenuExpanded by rememberSaveable { mutableStateOf(false) }
                    val showHomeOverflowFab =
                        shouldShowHomeShuffleButton &&
                            !useRail &&
                            (playerBottomSheetState.isDismissed || playerBottomSheetState.isCollapsed)

                    LaunchedEffect(showHomeOverflowFab) {
                        if (!showHomeOverflowFab) {
                            homeOverflowMenuExpanded = false
                        }
                    }
                    val isAppleNavActive =
                        navigationBarMode == NavigationBarMode.APPLE_MUSIC &&
                            !useRail &&
                            shouldShowNavigationBar
                    var isAppleNavCollapsed by rememberSaveable { mutableStateOf(false) }

                    LaunchedEffect(currentRoute, isAppleNavActive, playerBottomSheetState.isExpandedOrExpanding) {
                        if (!isAppleNavActive || playerBottomSheetState.isExpandedOrExpanding) {
                            isAppleNavCollapsed = false
                        }
                    }
                    LaunchedEffect(currentRoute) {
                        isAppleNavCollapsed = false
                        mainMenuViewModel.dismiss()
                    }

                    val appleNavCollapseProgress by animateFloatAsState(
                        targetValue =
                            if (isAppleNavActive && isAppleNavCollapsed && !playerBottomSheetState.isExpandedOrExpanding) {
                                1f
                            } else {
                                0f
                            },
                        animationSpec =
                            if (disableAnimations) {
                                snap()
                            } else {
                                spring(
                                    dampingRatio = 0.80f,
                                    stiffness = 380f,
                                )
                            },
                        label = "appleNavCollapseProgress",
                    )

                    val appleNavCollapseThresholdPx = with(density) { 28.dp.toPx() }
                    val appleNavExpandThresholdPx = with(density) { 18.dp.toPx() }
                    val appleNavScrollConnection =
                        remember(isAppleNavActive, appleNavCollapseThresholdPx, appleNavExpandThresholdPx) {
                            object : NestedScrollConnection {
                                var downAccumulator = 0f
                                var upAccumulator = 0f

                                override fun onPostScroll(
                                    consumed: Offset,
                                    available: Offset,
                                    source: NestedScrollSource,
                                ): Offset {
                                    if (!isAppleNavActive || playerBottomSheetState.isExpandedOrExpanding) {
                                        return Offset.Zero
                                    }
                                    val dy = consumed.y
                                    if (dy < -1f) {
                                        upAccumulator = 0f
                                        downAccumulator += -dy
                                        if (downAccumulator >= appleNavCollapseThresholdPx) {
                                            isAppleNavCollapsed = true
                                            downAccumulator = 0f
                                        }
                                    } else if (dy > 1f) {
                                        downAccumulator = 0f
                                        upAccumulator += dy
                                        if (upAccumulator >= appleNavExpandThresholdPx) {
                                            isAppleNavCollapsed = false
                                            upAccumulator = 0f
                                        }
                                    }
                                    return Offset.Zero
                                }
                            }
                        }

                    val playerBackground by rememberEnumPreference(
                        key = PlayerBackgroundStyleKey,
                        defaultValue = PlayerBackgroundStyle.DEFAULT,
                    )
                    val playerDesignStyle by rememberEnumPreference(
                        key = PlayerDesignStyleKey,
                        defaultValue = PlayerDesignStyle.V4,
                    )

                    val aodModeEnabled by remember(playerConnection) {
                        playerConnection?.aodModeEnabled ?: MutableStateFlow(false)
                    }.collectAsStateWithLifecycle()

                    LaunchedEffect(aodModeLaunchRequestCount, playerConnection) {
                        val launchRequestCount = aodModeLaunchRequestCount
                        if (launchRequestCount == 0) return@LaunchedEffect
                        val connection = playerConnection ?: return@LaunchedEffect
                        if (!hasRestorablePlayback(connection)) return@LaunchedEffect
                        if (!playerBottomSheetState.isExpandedOrExpanding) {
                            playerBottomSheetState.expandSoft()
                        }
                        connection.aodModeEnabled.value = true
                        if (aodModeLaunchRequestCount == launchRequestCount) {
                            aodModeLaunchRequestCount = 0
                        }
                    }

                    LaunchedEffect(aodModeEnabled) {
                        val controller = WindowCompat.getInsetsController(window, window.decorView)
                        if (aodModeEnabled) {
                            controller.systemBarsBehavior =
                                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                            controller.hide(WindowInsetsCompat.Type.systemBars())
                            @Suppress("DEPRECATION")
                            window.addFlags(
                                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                                WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON or
                                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                            )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                                setShowWhenLocked(true)
                                setTurnScreenOn(true)
                            }
                        } else {
                            controller.show(WindowInsetsCompat.Type.systemBars())
                            controller.systemBarsBehavior =
                                WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                            @Suppress("DEPRECATION")
                            window.clearFlags(
                                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                                WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON or
                                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                            )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                                setShowWhenLocked(false)
                                setTurnScreenOn(false)
                            }
                        }
                    }

                    LaunchedEffect(useDarkTheme, playerBottomSheetState.isExpanded, playerBackground, aodModeEnabled, isAppUpdateScreen) {
                        if (aodModeEnabled) return@LaunchedEffect
                        val isDarkStatusBar =
                            if (!isAppUpdateScreen && playerBottomSheetState.isExpanded &&
                                playerBackground != PlayerBackgroundStyle.DEFAULT
                            ) {
                                true
                            } else {
                                useDarkTheme
                            }
                        setSystemBarAppearance(isDarkStatusBar)
                    }

                    val miniPlayerAnchor by remember(playerBottomSheetState) {
                        derivedStateOf {
                            when {
                                playerBottomSheetState.isExpanded -> EXPANDED_ANCHOR
                                playerBottomSheetState.isDismissed -> DISMISSED_ANCHOR
                                else -> COLLAPSED_ANCHOR
                            }
                        }
                    }

                    var miniPlayerAnchorPersistenceEnabled by remember(playerConnection) {
                        mutableStateOf(false)
                    }

                    LaunchedEffect(miniPlayerAnchor, isYearInMusicStory, miniPlayerAnchorPersistenceEnabled) {
                        if (!isYearInMusicStory && miniPlayerAnchorPersistenceEnabled) {
                            setSavedMiniPlayerAnchor(miniPlayerAnchor)
                        }
                    }

                    var yearInMusicSavedPlayerAnchor by rememberSaveable { mutableStateOf(-1) }

                    val shouldHideStatusBars =
                        (isYearInMusicScreen && isYearInMusicStory) ||
                            (!isAppUpdateScreen && playerBottomSheetState.isExpandedOrExpanding &&
                                playerDesignStyle == PlayerDesignStyle.V7)

                    LaunchedEffect(shouldHideStatusBars, aodModeEnabled) {
                        if (aodModeEnabled) return@LaunchedEffect
                        setStatusBarsHidden(shouldHideStatusBars)
                    }

                    LaunchedEffect(isYearInMusicStory, playerConnection) {
                        val connection = playerConnection ?: return@LaunchedEffect
                        if (isYearInMusicStory) {
                            if (yearInMusicSavedPlayerAnchor == -1) {
                                yearInMusicSavedPlayerAnchor =
                                    when {
                                        playerBottomSheetState.isExpanded -> EXPANDED_ANCHOR
                                        playerBottomSheetState.isCollapsed -> COLLAPSED_ANCHOR
                                        playerBottomSheetState.isDismissed -> DISMISSED_ANCHOR
                                        else -> COLLAPSED_ANCHOR
                                    }
                            }

                            if (!playerBottomSheetState.isDismissed) {
                                playerBottomSheetState.dismiss()
                            }
                        } else if (yearInMusicSavedPlayerAnchor != -1) {
                            val anchorToRestore = yearInMusicSavedPlayerAnchor
                            yearInMusicSavedPlayerAnchor = -1

                            if (!awaitRestorablePlayback(connection)) {
                                playerBottomSheetState.dismiss()
                            } else {
                                when (anchorToRestore) {
                                    EXPANDED_ANCHOR -> playerBottomSheetState.expandSoft()
                                    COLLAPSED_ANCHOR -> playerBottomSheetState.collapseSoft()
                                    DISMISSED_ANCHOR -> playerBottomSheetState.collapseSoft()
                                    else -> playerBottomSheetState.collapseSoft()
                                }
                            }
                        }
                    }

                    val playerAwareWindowInsets =
                        remember(
                            useRail,
                            bottomInset,
                            shouldShowNavigationBar,
                            playerBottomSheetState.isDismissed,
                            isAppUpdateScreen,
                        ) {
                            var bottom = bottomInset
                            if (shouldShowNavigationBar && !useRail) {
                                bottom += getBottomNavPadding() + floatingBarsBottomPadding
                            }
                            if (!isAppUpdateScreen && !playerBottomSheetState.isDismissed) {
                                bottom += MiniPlayerHeight + MiniPlayerBottomSpacing
                            }
                            windowsInsets
                                .only(
                                    (
                                        if (useRail) {
                                            WindowInsetsSides.Right
                                        } else {
                                            WindowInsetsSides.Horizontal
                                        }
                                    ) + WindowInsetsSides.Top,
                                ).add(WindowInsets(top = AppBarHeight, bottom = bottom))
                        }

                    val homeScrollBehavior =
                        appBarScrollBehavior(
                            canScroll = {
                                navBackStackEntry?.destination?.route?.startsWith(OnlineSearchResultRoutePrefix) == false &&
                                    navBackStackEntry?.destination?.route != Screens.Library.route &&
                                    !playerBottomSheetState.isExpandedOrExpanding
                            },
                        )
                    val searchScrollBehavior =
                        appBarScrollBehavior(
                            canScroll = {
                                navBackStackEntry?.destination?.route?.startsWith(OnlineSearchResultRoutePrefix) == false &&
                                    navBackStackEntry?.destination?.route != Screens.Library.route &&
                                    !playerBottomSheetState.isExpandedOrExpanding
                            },
                        )
                    val libraryScrollBehavior =
                        appBarScrollBehavior(
                            canScroll = {
                                navBackStackEntry?.destination?.route == Screens.Library.route &&
                                    !playerBottomSheetState.isExpandedOrExpanding
                            },
                        )
                    val topAppBarScrollBehavior =
                        appBarScrollBehavior(
                            canScroll = {
                                navBackStackEntry?.destination?.route?.startsWith(OnlineSearchResultRoutePrefix) == false &&
                                    navBackStackEntry?.destination?.route != Screens.Library.route &&
                                    !playerBottomSheetState.isExpandedOrExpanding
                            },
                        )

                    val handlePrimaryNavigationClick: (Screens, Boolean) -> Unit = { screen, isSelected ->
                        if (isSelected) {
                            if (screen == Screens.Search) {
                                openSearch()
                                coroutineScope.launch { searchScrollBehavior.state.resetHeightOffset() }
                            } else {
                                navController.currentBackStackEntry?.savedStateHandle?.set("scrollToTop", true)
                                when (screen) {
                                    Screens.Home -> {
                                        coroutineScope.launch { homeScrollBehavior.state.resetHeightOffset() }
                                    }

                                    Screens.Library -> {
                                        coroutineScope.launch { libraryScrollBehavior.state.resetHeightOffset() }
                                    }

                                    else -> {}
                                }
                            }
                        } else {
                            if (navController.currentDestination?.route != screen.route) {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.startDestinationId) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    }

                    LaunchedEffect(currentRoute, playerBottomSheetState.isExpanded) {
                        if (!playerBottomSheetState.isExpanded) {
                            when (currentRoute) {
                                Screens.Home.route -> {
                                    homeScrollBehavior.state.resetHeightOffset()
                                }

                                Screens.Search.route -> {
                                    searchScrollBehavior.state.resetHeightOffset()
                                }

                                Screens.Library.route -> {
                                    libraryScrollBehavior.state.resetHeightOffset()
                                }

                                else -> {}
                            }
                        }
                    }

                    var previousRoute by rememberSaveable { mutableStateOf<String?>(null) }

                    LaunchedEffect(navBackStackEntry) {
                        val currentRoute = navBackStackEntry?.destination?.route

                        val isEnteringSubScreen =
                            currentRoute != null &&
                                currentRoute !in topLevelScreens &&
                                currentRoute.startsWith(OnlineSearchResultRoutePrefix) != true
                        if (isEnteringSubScreen) {
                            topAppBarScrollBehavior.state.heightOffset = 0f
                            topAppBarScrollBehavior.state.contentOffset = 0f
                        }

                        previousRoute = currentRoute

                        if ((
                                currentRoute?.startsWith("artist/") == true ||
                                    currentRoute?.startsWith("album/") == true ||
                                    currentRoute?.startsWith("local_playlist/") == true
                            ) &&
                            playerBottomSheetState.isExpandedOrExpanding
                        ) {
                            playerBottomSheetState.collapseSoft()
                        }

                        if (navBackStackEntry?.destination?.route?.startsWith(OnlineSearchResultRoutePrefix) == true) {
                            val searchQuery =
                                decodeOnlineSearchQuery(
                                    navBackStackEntry
                                        ?.arguments
                                        ?.getString(OnlineSearchResultArgument)
                                        .orEmpty(),
                                )
                            onQueryChange(
                                TextFieldValue(
                                    searchQuery,
                                    TextRange(searchQuery.length),
                                ),
                            )
                        } else if (navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route } ||
                            navBackStackEntry?.destination?.route in topLevelScreens
                        ) {
                            onQueryChange(TextFieldValue())
                        }
                    }
                    LaunchedEffect(active) {
                        if (active) {
                            when (currentRoute) {
                                Screens.Home.route -> {
                                    homeScrollBehavior.state.resetHeightOffset()
                                }

                                Screens.Search.route -> {
                                    searchScrollBehavior.state.resetHeightOffset()
                                }

                                Screens.Library.route -> {
                                    libraryScrollBehavior.state.resetHeightOffset()
                                }

                                else -> {}
                            }
                            searchBarFocusRequester.requestFocus()
                        }
                    }

                    LaunchedEffect(isTvDevice, useRail, active, currentRoute, shouldShowNavigationBar) {
                        if (
                            isTvDevice &&
                            useRail &&
                            shouldShowNavigationBar &&
                            !active &&
                            currentRoute in topLevelScreens
                        ) {
                            delay(100)
                            tvRailFocusRequester.requestFocus()
                        }
                    }

                    var restoredMiniPlayerAnchor by remember(playerConnection) { mutableStateOf(false) }

                    LaunchedEffect(playerConnection, savedMiniPlayerAnchor, isYearInMusicStory, playerBottomSheetState) {
                        if (restoredMiniPlayerAnchor) return@LaunchedEffect
                        val connection = playerConnection ?: return@LaunchedEffect
                        connection.queueRestoreCompleted.first { it }
                        if (!awaitRestorablePlayback(connection)) {
                            if (!playerBottomSheetState.isDismissed) {
                                playerBottomSheetState.dismiss()
                            }
                        } else {
                            if (!isYearInMusicStory) {
                                when (savedMiniPlayerAnchor) {
                                    EXPANDED_ANCHOR -> playerBottomSheetState.expandSoft()
                                    COLLAPSED_ANCHOR -> playerBottomSheetState.collapseSoft()
                                    DISMISSED_ANCHOR -> playerBottomSheetState.collapseSoft()
                                    else -> playerBottomSheetState.collapseSoft()
                                }
                            }
                        }
                        restoredMiniPlayerAnchor = true
                        miniPlayerAnchorPersistenceEnabled = true
                    }

                    val currentPlayerBottomSheetState = rememberUpdatedState(playerBottomSheetState)
                    val currentIsYearInMusicStory = rememberUpdatedState(isYearInMusicStory)

                    DisposableEffect(playerConnection) {
                        val player =
                            playerConnection?.player ?: return@DisposableEffect onDispose { }
                        val listener =
                            object : Player.Listener {
                                private fun collapseDismissedMiniPlayerForActivePlayback() {
                                    if (
                                        player.mediaItemCount > 0 &&
                                        player.currentMediaItem != null &&
                                        player.playWhenReady &&
                                        player.playbackState != Player.STATE_IDLE &&
                                        player.playbackState != Player.STATE_ENDED &&
                                        currentPlayerBottomSheetState.value.isDismissed &&
                                        !currentIsYearInMusicStory.value
                                    ) {
                                        currentPlayerBottomSheetState.value.collapseSoft()
                                    }
                                }

                                override fun onMediaItemTransition(
                                    mediaItem: MediaItem?,
                                    reason: Int,
                                ) {
                                    collapseDismissedMiniPlayerForActivePlayback()
                                }

                                override fun onTimelineChanged(
                                    timeline: Timeline,
                                    reason: Int,
                                ) {
                                    collapseDismissedMiniPlayerForActivePlayback()
                                }

                                override fun onPlaybackStateChanged(playbackState: Int) {
                                    collapseDismissedMiniPlayerForActivePlayback()
                                }

                                override fun onPlayWhenReadyChanged(
                                    playWhenReady: Boolean,
                                    reason: Int,
                                ) {
                                    collapseDismissedMiniPlayerForActivePlayback()
                                }
                            }
                        player.addListener(listener)
                        onDispose {
                            player.removeListener(listener)
                        }
                    }

                    var shouldShowTopBar by rememberSaveable { mutableStateOf(false) }

                    LaunchedEffect(navBackStackEntry) {
                        shouldShowTopBar =
                            !active && navBackStackEntry?.destination?.route in topLevelScreens &&
                            navBackStackEntry?.destination?.route != "settings"
                    }

                    var sharedSong: SongItem? by remember {
                        mutableStateOf(null)
                    }

                    LaunchedEffect(Unit) {
                        if (pendingIntent != null) {
                            handleIntent(pendingIntent, navController)
                            pendingIntent = null
                        } else {
                            handleIntent(intent, navController)
                        }
                    }

                    var showStarDialog by remember { mutableStateOf(false) }
                    var starPromptPending by remember { mutableStateOf(false) }
                    val blockingStartupModal =
                        pendingBackupRestoreUri != null || backupInProgress || sharedSong != null ||
                            menuState.isVisible || menuState.dialogContent != null || bottomSheetPageState.isVisible ||
                            playerBottomSheetState.isExpandedOrExpanding || active || homeOverflowMenuExpanded || topAppBarOverflowExpanded
                    val canPresentStartupPrompt =
                        LocalWindowInfo.current.isWindowFocused && !blockingStartupModal && !showStarDialog && !isAppUpdateScreen

                    LaunchedEffect(pendingUpdateVersion, canPresentStartupPrompt, isAppUpdateScreen, currentNavigationLifecycle) {
                        if (pendingUpdateVersion != null) {
                            if (isAppUpdateScreen) {
                                presentedUpdateVersion = pendingUpdateVersion
                            } else if (canPresentStartupPrompt && currentNavigationLifecycle == Lifecycle.State.RESUMED) {
                                navController.navigate(AppUpdateRoute) { launchSingleTop = true }
                                presentedUpdateVersion = pendingUpdateVersion
                            }
                        }
                    }
                    LaunchedEffect(starPromptPending, pendingUpdateVersion, canPresentStartupPrompt) {
                        if (starPromptPending && pendingUpdateVersion == null && canPresentStartupPrompt) {
                            starPromptPending = false
                            showStarDialog = true
                        }
                    }

                    LaunchedEffect(Unit) {
                        kotlinx.coroutines.delay(3000)

                        withContext(Dispatchers.IO) {
                            val current = dataStore[LaunchCountKey] ?: 0
                            val newCount = current + 1
                            dataStore.edit { prefs ->
                                prefs[LaunchCountKey] = newCount
                            }
                        }

                        val shouldShow =
                            withContext(Dispatchers.IO) {
                                val hasPressed = dataStore[HasPressedStarKey] ?: false
                                val remindAfter = dataStore[RemindAfterKey] ?: 3
                                !hasPressed && (dataStore[LaunchCountKey] ?: 0) >= remindAfter
                            }

                        starPromptPending = false
                    }

                    if (showStarDialog) {
                        StarDialog(
                            onDismissRequest = { showStarDialog = false },
                            onSupport = {
                                coroutineScope.launch {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            dataStore.edit { prefs ->
                                                prefs[HasPressedStarKey] = true
                                                prefs[RemindAfterKey] = Int.MAX_VALUE
                                            }
                                        }
                                    } catch (e: Exception) {
                                        reportException(e)
                                    } finally {
                                        showStarDialog = false
                                    }
                                }
                            },
                            onLater = {
                                coroutineScope.launch {
                                    try {
                                        val launch = withContext(Dispatchers.IO) { dataStore[LaunchCountKey] ?: 0 }
                                        withContext(Dispatchers.IO) {
                                            dataStore.edit { prefs ->
                                                prefs[RemindAfterKey] = launch + 20
                                            }
                                        }
                                    } catch (e: Exception) {
                                        reportException(e)
                                    } finally {
                                        showStarDialog = false
                                    }
                                }
                            },
                        )
                    }

                    val currentTitleRes =
                        remember(navBackStackEntry) {
                            when (navBackStackEntry?.destination?.route) {
                                Screens.Home.route -> R.string.home
                                Screens.Search.route -> R.string.search
                                Screens.Library.route -> R.string.filter_library
                                else -> null
                            }
                        }
                    val haptic = LocalHapticFeedback.current
                    val (enableHapticFeedback) = rememberPreference(EnableHapticFeedbackKey, true)
                    val customHaptic =
                        remember(haptic, enableHapticFeedback) {
                            object : HapticFeedback {
                                override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                                    if (enableHapticFeedback) {
                                        haptic.performHapticFeedback(hapticFeedbackType)
                                    }
                                }
                            }
                        }

                    val playerBackDispatcherOwner = checkNotNull(LocalNavigationEventDispatcherOwner.current)
                    val screenBackEnabled by remember(playerBottomSheetState, isAppUpdateScreen) {
                        derivedStateOf {
                            BackOwnershipPolicy.screensHandleBack(
                                isAppUpdateScreen = isAppUpdateScreen,
                                isExpandedOrExpanding = playerBottomSheetState.isExpandedOrExpanding,
                            )
                        }
                    }
                    val screenBackDispatcherOwner =
                        rememberNavigationEventDispatcherOwner(
                            enabled = screenBackEnabled,
                            parent = playerBackDispatcherOwner,
                        )

                    CompositionLocalProvider(
                        LocalHapticFeedback provides customHaptic,
                        LocalAnimationsDisabled provides disableAnimations,
                        LocalDatabase provides database,
                        LocalContentColor provides if (pureBlack) Color.White else contentColorFor(MaterialTheme.colorScheme.surface),
                        LocalPlayerConnection provides playerConnection,
                        LocalPlayerAwareWindowInsets provides playerAwareWindowInsets,
                        LocalDownloadUtil provides downloadUtil,
                        LocalShimmerTheme provides ShimmerTheme,
                        LocalFloatingBarsHazeState provides floatingBarsHazeState,
                        LocalMenuHazeState provides menuHazeState,
                        LocalGlassPureBlack provides pureBlack,
                        LocalSyncUtils provides syncUtils,
                        LocalIsTvDevice provides isTvDevice,
                        LocalRippleThemeConfiguration provides
                            if (isTvDevice) TvRippleThemeConfiguration else LocalRippleThemeConfiguration.current,
                        com.fandos.music.ui.component.LocalBottomSheetPageState provides bottomSheetPageState,
                        com.fandos.music.ui.component.LocalMenuState provides menuState,
                    ) {
                        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides screenBackDispatcherOwner) {
                            Row {
                                AnimatedVisibility(
                                    visible =
                                        useRail &&
                                            shouldShowNavigationBar &&
                                            (isTvDevice || !playerBottomSheetState.isExpandedOrExpanding),
                                    enter = fadeIn(animationSpec = tween(durationMillis = if (disableAnimations) 0 else 150)),
                                    exit = fadeOut(animationSpec = tween(durationMillis = if (disableAnimations) 0 else 100)),
                                ) {
                                    if (isTvDevice) {
                                        TvNavigationRail(
                                            items = navigationItems,
                                            selectedItemRoute =
                                                if (active) {
                                                    Screens.Search.route
                                                } else {
                                                    currentRoute
                                                },
                                            modifier = Modifier,
                                            selectedItemFocusRequester = tvRailFocusRequester,
                                            contentFocusRequester =
                                                if (playerBottomSheetState.isExpandedOrExpanding) {
                                                    playerFocusRequester
                                                } else if (active ||
                                                    navBackStackEntry?.destination?.route?.startsWith(OnlineSearchResultRoutePrefix) == true
                                                ) {
                                                    searchBarFocusRequester
                                                } else {
                                                    contentAreaFocusRequester
                                                },
                                            onItemClick = { screen ->
                                                val wasPlayerActive = playerBottomSheetState.isExpandedOrExpanding
                                                if (wasPlayerActive) {
                                                    playerBottomSheetState.collapse(if (disableAnimations) snap() else spring())
                                                }
                                                val isSelected =
                                                    navBackStackEntry?.destination?.hierarchy?.any { it.route == screen.route } == true
                                                if (wasPlayerActive && isSelected) {
                                                    return@TvNavigationRail
                                                }
                                                handlePrimaryNavigationClick(screen, isSelected)
                                            },
                                        )
                                    } else {
                                        NavigationRail(
                                            containerColor = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer,
                                            contentColor = if (pureBlack) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            header = { Spacer(Modifier.height(24.dp)) },
                                        ) {
                                            navigationItems.fastForEach { screen ->
                                                val isSelected =
                                                    navBackStackEntry?.destination?.hierarchy?.any { it.route == screen.route } == true

                                                NavigationRailItem(
                                                    selected = isSelected,
                                                    icon = {
                                                        Icon(
                                                            painter =
                                                                painterResource(
                                                                    id = if (isSelected) screen.iconIdActive else screen.iconIdInactive,
                                                                ),
                                                            contentDescription = null,
                                                        )
                                                    },
                                                    label = {
                                                        Text(
                                                            text = stringResource(screen.titleId),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    },
                                                    onClick = {
                                                        val wasPlayerActive = playerBottomSheetState.isExpanded

                                                        if (wasPlayerActive) {
                                                            playerBottomSheetState.collapse(if (disableAnimations) snap() else spring())
                                                        }

                                                        if (wasPlayerActive && isSelected) return@NavigationRailItem
                                                        handlePrimaryNavigationClick(screen, isSelected)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }

                                Scaffold(
                                    topBar = {
                                        if (shouldShowTopBar) {
                                            val shouldUseFloatingTopBar =
                                                remember(navBackStackEntry) {
                                                    navBackStackEntry?.destination?.route == Screens.Home.route ||
                                                        navBackStackEntry?.destination?.route == Screens.Search.route ||
                                                        navBackStackEntry?.destination?.route == Screens.Library.route
                                                }
                                            val shouldShowBlurBackground =
                                                remember(navBackStackEntry) {
                                                    shouldUseFloatingTopBar
                                                }

                                            val surfaceColor = MaterialTheme.colorScheme.surface
                                            val currentScrollBehavior =
                                                when (navBackStackEntry?.destination?.route) {
                                                    Screens.Home.route -> homeScrollBehavior

                                                    Screens.Search.route -> searchScrollBehavior

                                                    Screens.Library.route -> libraryScrollBehavior

                                                    else -> topAppBarScrollBehavior
                                                }
                                            val isLibraryRoute = navBackStackEntry?.destination?.route == Screens.Library.route

                                            // Rigid slide (Step 3): the header translates as a block via
                                            // Modifier.offset while the M3 TopAppBar itself gets
                                            // scrollBehavior = null (below), so it never collapses or
                                            // double-renders. The floating behavior only listens to
                                            // scroll (non-consuming) and updates heightOffset.
                                            //
                                            // heightOffsetLimit must be set from the measured header
                                            // height. The header Box is a single shared shell composable
                                            // whose size is identical for Home/Search, so onSizeChanged
                                            // fires only once (size doesn't change on tab switch).
                                            // Therefore: measure once here, then apply the limit to the
                                            // CURRENT route's state via LaunchedEffect so every route gets
                                            // its limit on entry (not just the first-measured one).
                                            var headerHeightPx by remember { mutableStateOf(0) }
                                            val libraryChipHeightPx = with(LocalDensity.current) { LibraryHeaderContentPadding.toPx() }
                                            LaunchedEffect(currentScrollBehavior, headerHeightPx, libraryChipHeightPx) {
                                                if (headerHeightPx > 0) {
                                                    val limit = -(headerHeightPx + if (isLibraryRoute) libraryChipHeightPx else 0f)
                                                    val state = currentScrollBehavior.state
                                                    if (state.heightOffsetLimit != limit) {
                                                        state.heightOffsetLimit = limit
                                                        state.heightOffset = state.heightOffset.coerceIn(limit, 0f)
                                                    }
                                                }
                                            }

                                            Box(
                                                modifier =
                                                    Modifier
                                                        .onSizeChanged { size ->
                                                            if (size.height > 0) headerHeightPx = size.height
                                                        }.offset {
                                                            IntOffset(
                                                                x = 0,
                                                                y =
                                                                    currentScrollBehavior.state.heightOffset.roundToInt(),
                                                            )
                                                        },
                                            ) {
                                                // Gradient shadow background. It lives inside the
                                                // translating Box (which moves by the full heightOffset,
                                                // so the TopAppBar fully hides), but a counter-offset
                                                // clamps the gradient's net translation to [-appBarHeight, 0]
                                                // so it parks with its top band over the status bar instead
                                                // of sliding fully off â€” a legibility scrim once the header
                                                // is hidden.
                                                if (shouldShowBlurBackground) {
                                                    val appBarHeightPx = with(LocalDensity.current) { AppBarHeight.toPx() }
                                                    Box(
                                                        modifier =
                                                            Modifier
                                                                .offset {
                                                                    val raw = currentScrollBehavior.state.heightOffset
                                                                    val clamped = raw.coerceAtLeast(-appBarHeightPx)
                                                                    IntOffset(x = 0, y = (clamped - raw).roundToInt())
                                                                }.fillMaxWidth()
                                                                .height(
                                                                    AppBarHeight +
                                                                        with(LocalDensity.current) {
                                                                            WindowInsets.systemBars.getTop(LocalDensity.current).toDp()
                                                                        },
                                                                ).background(
                                                                    Brush.verticalGradient(
                                                                        colors =
                                                                            listOf(
                                                                                surfaceColor.copy(alpha = 0.95f),
                                                                                surfaceColor.copy(alpha = 0.85f),
                                                                                surfaceColor.copy(alpha = 0.6f),
                                                                                Color.Transparent,
                                                                            ),
                                                                    ),
                                                                ),
                                                    )
                                                }

                                                TopAppBar(
                                                    windowInsets =
                                                        WindowInsets.safeDrawing.only(
                                                            (
                                                                if (useRail) {
                                                                    WindowInsetsSides.Right
                                                                } else {
                                                                    WindowInsetsSides.Horizontal
                                                                }
                                                            ) + WindowInsetsSides.Top,
                                                        ),
                                                    title = {
                                                        TopAppBarBrand()
                                                    },
                                                    actions = {
                                                        val hasUpdateAvailable =
                                                            BuildConfig.UPDATER_AVAILABLE &&
                                                                Updater.isUpdateAvailable(latestVersionName ?: BuildConfig.VERSION_NAME, BuildConfig.VERSION_NAME)
                                                        val newsTooltipState = rememberTooltipState()
                                                        val newsLifecycleOwner = LocalLifecycleOwner.current
                                                        LaunchedEffect(
                                                            latestUnreadNewsTimestamp,
                                                            newsLifecycleOwner,
                                                            newsTooltipState,
                                                        ) {
                                                            val timestamp = latestUnreadNewsTimestamp
                                                            if (timestamp == null) {
                                                                newsTooltipState.dismiss()
                                                                return@LaunchedEffect
                                                            }
                                                            newsLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                                                                if (newsViewModel.claimUnreadNewsTooltip(timestamp)) {
                                                                    try {
                                                                        newsTooltipState.show()
                                                                    } finally {
                                                                        newsTooltipState.dismiss()
                                                                    }
                                                                }
                                                            }
                                                        }
                                                        TooltipBox(
                                                            positionProvider =
                                                                if (hasUnreadNews) {
                                                                    TooltipDefaults.rememberRichTooltipPositionProvider()
                                                                } else {
                                                                    TooltipDefaults.rememberPlainTooltipPositionProvider()
                                                                },
                                                            tooltip = {
                                                                if (hasUnreadNews) {
                                                                    RichTooltip(
                                                                        title = { Text(stringResource(R.string.news_tooltip_title)) },
                                                                    ) {
                                                                        Text(stringResource(R.string.news_tooltip_body))
                                                                    }
                                                                } else {
                                                                    PlainTooltip {
                                                                        Text(stringResource(R.string.more_options))
                                                                    }
                                                                }
                                                            },
                                                            state = newsTooltipState,
                                                        ) {
                                                            Box {
                                                                TranslucentTopAppBarIconButton(
                                                                    onClick = {
                                                                        newsTooltipState.dismiss()
                                                                        mainMenuViewModel.toggle()
                                                                    },
                                                                    hazeState = menuHazeState,
                                                                    pureBlack = pureBlack,
                                                                    morphedOpen = topAppBarOverflowExpanded,
                                                                ) {
                                                                    BadgedBox(badge = {
                                                                        if (hasUnreadNews || hasUpdateAvailable) {
                                                                            Badge()
                                                                        }
                                                                    }) {
                                                                        Icon(
                                                                            painter = painterResource(R.drawable.more_horiz),
                                                                            contentDescription =
                                                                                stringResource(R.string.more_options),
                                                                        )
                                                                    }
                                                                }
                                                                TopAppBarOverflowMenu(
                                                                    expanded = topAppBarOverflowExpanded,
                                                                    profileState = menuProfileState,
                                                                    accountImageUrl = menuAccountImageUrl,
                                                                    hazeState = menuHazeState,
                                                                    pureBlack = pureBlack,
                                                                    hasUnreadNews = hasUnreadNews,
                                                                    hasUpdateAvailable = hasUpdateAvailable,
                                                                    onDismissRequest = mainMenuViewModel::dismiss,
                                                                    onSelect = { destination ->
                                                                        newsTooltipState.dismiss()
                                                                        mainMenuViewModel.select(destination)
                                                                    },
                                                                )
                                                            }
                                                        }
                                                    },
                                                    scrollBehavior =
                                                        if (shouldUseFloatingTopBar) {
                                                            null
                                                        } else {
                                                            topAppBarScrollBehavior
                                                        },
                                                    colors =
                                                        TopAppBarDefaults.topAppBarColors(
                                                            containerColor =
                                                                if (shouldUseFloatingTopBar) {
                                                                    Color.Transparent
                                                                } else if (pureBlack) {
                                                                    Color.Black
                                                                } else {
                                                                    MaterialTheme.colorScheme.surface
                                                                },
                                                            scrolledContainerColor =
                                                                if (shouldUseFloatingTopBar) {
                                                                    Color.Transparent
                                                                } else if (pureBlack) {
                                                                    Color.Black
                                                                } else {
                                                                    MaterialTheme.colorScheme.surface
                                                                },
                                                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                                                            actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        ),
                                                )
                                            }
                                        }
                                        AnimatedVisibility(
                                            visible =
                                                active ||
                                                    navBackStackEntry?.destination?.route?.startsWith(OnlineSearchResultRoutePrefix) == true,
                                            enter = fadeIn(animationSpec = tween(durationMillis = if (disableAnimations) 0 else 300)),
                                            exit = fadeOut(animationSpec = tween(durationMillis = if (disableAnimations) 0 else 200)),
                                        ) {
                                            TopSearch(
                                                query = query,
                                                onQueryChange = onQueryChange,
                                                onSearch = onSearch,
                                                active = active,
                                                onActiveChange = onActiveChange,
                                                placeholder = {
                                                    Text(
                                                        text =
                                                            stringResource(
                                                                when (searchSource) {
                                                                    SearchSource.LOCAL -> R.string.search_library
                                                                    SearchSource.ONLINE -> R.string.search_yt_music
                                                                },
                                                            ),
                                                    )
                                                },
                                                leadingIcon = {
                                                    IconButton(
                                                        onClick = {
                                                            when {
                                                                active -> {
                                                                    onActiveChange(false)
                                                                }

                                                                !navigationItems.fastAny {
                                                                    it.route == navBackStackEntry?.destination?.route
                                                                } -> {
                                                                    navController.navigateUp()
                                                                }

                                                                else -> {
                                                                    onActiveChange(true)
                                                                }
                                                            }
                                                        },
                                                        onLongClick = {
                                                            when {
                                                                active -> {}

                                                                !navigationItems.fastAny {
                                                                    it.route == navBackStackEntry?.destination?.route
                                                                } -> {
                                                                    navController.backToMain()
                                                                }

                                                                else -> {}
                                                            }
                                                        },
                                                    ) {
                                                        Icon(
                                                            painterResource(
                                                                if (active ||
                                                                    !navigationItems.fastAny {
                                                                        it.route == navBackStackEntry?.destination?.route
                                                                    }
                                                                ) {
                                                                    R.drawable.arrow_back
                                                                } else {
                                                                    R.drawable.search
                                                                },
                                                            ),
                                                            contentDescription = null,
                                                        )
                                                    }
                                                },
                                                trailingIcon = {
                                                    Row {
                                                        if (active) {
                                                            if (query.text.isNotEmpty()) {
                                                                IconButton(
                                                                    onClick = {
                                                                        onQueryChange(
                                                                            TextFieldValue(
                                                                                "",
                                                                            ),
                                                                        )
                                                                    },
                                                                ) {
                                                                    Icon(
                                                                        painter = painterResource(R.drawable.close),
                                                                        contentDescription = null,
                                                                    )
                                                                }
                                                            }
                                                            IconButton(
                                                                onClick = {
                                                                    searchSource =
                                                                        if (searchSource ==
                                                                            SearchSource.ONLINE
                                                                        ) {
                                                                            SearchSource.LOCAL
                                                                        } else {
                                                                            SearchSource.ONLINE
                                                                        }
                                                                },
                                                            ) {
                                                                Icon(
                                                                    painter =
                                                                        painterResource(
                                                                            when (searchSource) {
                                                                                SearchSource.LOCAL -> R.drawable.library_music
                                                                                SearchSource.ONLINE -> R.drawable.language
                                                                            },
                                                                        ),
                                                                    contentDescription = null,
                                                                )
                                                            }
                                                        } else if (currentRoute?.startsWith(OnlineSearchResultRoutePrefix) == true) {
                                                            navBackStackEntry?.let { onlineSearchEntry ->
                                                                key(onlineSearchEntry.id) {
                                                                    val onlineSearchViewModel: OnlineSearchViewModel =
                                                                        hiltViewModel(onlineSearchEntry)
                                                                    val onlineSearchSort by
                                                                        onlineSearchViewModel.sort.collectAsStateWithLifecycle()
                                                                    OnlineSearchSortMenu(
                                                                        sort = onlineSearchSort,
                                                                        pureBlack = pureBlack,
                                                                        onSortKeySelected = onlineSearchViewModel::selectSortKey,
                                                                        onSortDescendingChange =
                                                                            onlineSearchViewModel::selectSortDescending,
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                },
                                                modifier =
                                                    Modifier
                                                        .focusRequester(searchBarFocusRequester)
                                                        .let { with(this@BoxWithConstraints) { it.align(Alignment.TopCenter) } },
                                                focusRequester = searchBarFocusRequester,
                                                leftFocusRequester = tvRailFocusRequester,
                                                colors =
                                                    if (pureBlack && active) {
                                                        SearchBarDefaults.colors(
                                                            containerColor = Color.Black,
                                                            dividerColor = Color.DarkGray,
                                                            inputFieldColors =
                                                                TextFieldDefaults.colors(
                                                                    focusedTextColor = Color.White,
                                                                    unfocusedTextColor = Color.Gray,
                                                                    focusedContainerColor = Color.Transparent,
                                                                    unfocusedContainerColor = Color.Transparent,
                                                                    cursorColor = Color.White,
                                                                    focusedIndicatorColor = Color.Transparent,
                                                                    unfocusedIndicatorColor = Color.Transparent,
                                                                ),
                                                        )
                                                    } else {
                                                        SearchBarDefaults.colors(
                                                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                        )
                                                    },
                                            ) {
                                                Crossfade(
                                                    targetState = searchSource,
                                                    animationSpec = tween(durationMillis = if (disableAnimations) 0 else 300),
                                                    label = "",
                                                    modifier =
                                                        Modifier
                                                            .fillMaxSize()
                                                            .hazeSource(floatingBarsHazeState, zIndex = 1f)
                                                            .padding(
                                                                bottom = if (!playerBottomSheetState.isDismissed) MiniPlayerHeight else 0.dp,
                                                            ).navigationBarsPadding(),
                                                ) { searchSource ->
                                                    when (searchSource) {
                                                        SearchSource.LOCAL -> {
                                                            LocalSearchScreen(
                                                                query = query.text,
                                                                navController = navController,
                                                                onDismiss = { onActiveChange(false) },
                                                                pureBlack = pureBlack,
                                                            )
                                                        }

                                                        SearchSource.ONLINE -> {
                                                            OnlineSearchScreen(
                                                                query = query.text,
                                                                onQueryChange = onQueryChange,
                                                                navController = navController,
                                                                onSearch = {
                                                                    navController.navigate(onlineSearchResultRoute(it))
                                                                    if (!pauseSearchHistory) {
                                                                        database.query {
                                                                            insert(SearchHistory(query = it))
                                                                        }
                                                                    }
                                                                },
                                                                onDismiss = { onActiveChange(false) },
                                                                pureBlack = pureBlack,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    bottomBar = playerBar@ {
                                        if (isAppUpdateScreen) return@playerBar
                                        Box {
                                            val navigationProximityProvider: () -> Float =
                                                remember(playerBottomSheetState, bottomNavigationBarHeightState) {
                                                    {
                                                        val navRatio =
                                                            (bottomNavigationBarHeightState.value / navVisibleHeight).coerceIn(0f, 1f)
                                                        val isNavTransitioning =
                                                            bottomNavigationBarHeightState.value > 0.dp &&
                                                                bottomNavigationBarHeightState.value < navVisibleHeight
                                                        val morphThreshold = MiniPlayerHeight + MiniPlayerBottomSpacing
                                                        val swipeDeviation =
                                                            if (isNavTransitioning && playerBottomSheetState.targetAnchor == COLLAPSED_ANCHOR) {
                                                                0.dp
                                                            } else {
                                                                playerBottomSheetState.value.let { v ->
                                                                    if (v < playerBottomSheetState.collapsedBound) {
                                                                        playerBottomSheetState.collapsedBound - v
                                                                    } else {
                                                                        v - playerBottomSheetState.collapsedBound
                                                                    }
                                                                }
                                                            }
                                                        val sheetPresence = (1f - (swipeDeviation / morphThreshold)).coerceIn(0f, 1f)
                                                        navRatio * sheetPresence
                                                    }
                                                }

                                            CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides playerBackDispatcherOwner) {
                                                BottomSheetPlayer(
                                                    state = playerBottomSheetState,
                                                    navController = navController,
                                                    hazeState = floatingBarsHazeState,
                                                    pureBlack = pureBlack,
                                                    navigationProximityProvider = navigationProximityProvider,
                                                    navigationBarMode = navigationBarMode,
                                                    appleNavCollapseProgressProvider = { appleNavCollapseProgress },
                                                    focusRequester = playerFocusRequester,
                                                    exitLeftFocusRequester = if (isTvDevice && useRail) tvRailFocusRequester else null,
                                                )
                                            }

                                            if (useRail) return@Box

                                            val navSlideDistance =
                                                bottomInset + floatingBarsBottomPadding + navVisibleHeight

                                            Box(
                                                modifier =
                                                    Modifier
                                                        .align(Alignment.BottomCenter)
                                                        .height(navSlideDistance)
                                                        .offset {
                                                            if (bottomNavigationBarHeight == 0.dp) {
                                                                IntOffset(
                                                                    x = 0,
                                                                    y = navSlideDistance.roundToPx(),
                                                                )
                                                            } else {
                                                                val slideOffset =
                                                                    navSlideDistance *
                                                                        playerBottomSheetState.progress.coerceIn(
                                                                            0f,
                                                                            1f,
                                                                        )
                                                                val hideOffset =
                                                                    navSlideDistance *
                                                                        (
                                                                            1 -
                                                                                bottomNavigationBarHeight.coerceAtMost(navVisibleHeight) /
                                                                                navVisibleHeight
                                                                        )
                                                                IntOffset(
                                                                    x = 0,
                                                                    y = (slideOffset + hideOffset).roundToPx(),
                                                                )
                                                            }
                                                        },
                                            ) {
                                                FloatingNavigationToolbar(
                                                    items = navigationItems,
                                                    pureBlack = pureBlack,
                                                    backgroundStyle = navigationBarBackgroundStyle,
                                                    hazeState = floatingBarsHazeState,
                                                    miniPlayerProximityProvider = navigationProximityProvider,
                                                    navigationBarMode = navigationBarMode,
                                                    appleNavCollapseProgressProvider = { appleNavCollapseProgress },
                                                    onExpandFromCollapse = { isAppleNavCollapsed = false },
                                                    modifier =
                                                        Modifier
                                                            .align(Alignment.BottomCenter)
                                                            .padding(
                                                                start = NavigationBarHorizontalPadding,
                                                                end = NavigationBarHorizontalPadding,
                                                                bottom = bottomInset + floatingBarsBottomPadding,
                                                            ).height(navVisibleHeight),
                                                    isSelected = { screen ->
                                                        navBackStackEntry?.destination?.hierarchy?.any { it.route == screen.route } ==
                                                            true
                                                    },
                                                    onItemClick = { screen, isSelected ->
                                                        val wasPlayerActive = playerBottomSheetState.isExpandedOrExpanding
                                                        if (wasPlayerActive) {
                                                            playerBottomSheetState.collapse(
                                                                if (disableAnimations) snap() else spring(),
                                                            )
                                                        }
                                                        if (!wasPlayerActive || !isSelected) {
                                                            handlePrimaryNavigationClick(screen, isSelected)
                                                        }
                                                    },
                                                    onSearchItemDoubleClick = {
                                                        searchSource = SearchSource.ONLINE
                                                        openSearch()
                                                    },
                                                )
                                            }

                                            val collapseFabAdjustment =
                                                if (playerBottomSheetState.isCollapsed) {
                                                    (MiniPlayerHeight + MiniPlayerBottomSpacing) * (1f - appleNavCollapseProgress)
                                                } else {
                                                    0.dp
                                                }
                                            val homeOverflowFabBottomPadding =
                                                bottomInset +
                                                    floatingBarsBottomPadding +
                                                    navVisibleHeight +
                                                    HomeOverflowFabSpacing +
                                                    collapseFabAdjustment
                                            HomeOverflowFabVisibility(
                                                visible = showHomeOverflowFab,
                                                modifier =
                                                    Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(
                                                            end = NavigationBarHorizontalPadding,
                                                            bottom = homeOverflowFabBottomPadding,
                                                        ),
                                            ) {
                                                HomeOverflowFab(
                                                    expanded = homeOverflowMenuExpanded,
                                                    onExpandedChange = { homeOverflowMenuExpanded = it },
                                                    onShuffleClick = {
                                                        val useLocalSource =
                                                            when {
                                                                allLocalItems.isNotEmpty() && allYtItems.isNotEmpty() -> {
                                                                    Random.nextFloat() < 0.5f
                                                                }

                                                                allLocalItems.isNotEmpty() -> {
                                                                    true
                                                                }

                                                                else -> {
                                                                    false
                                                                }
                                                            }

                                                        coroutineScope.launch(Dispatchers.Main) {
                                                            if (useLocalSource) {
                                                                when (val luckyItem = allLocalItems.random()) {
                                                                    is Song -> {
                                                                        playerConnection?.playQueue(
                                                                            if (luckyItem.song.isLocal) {
                                                                                ListQueue(items = listOf(luckyItem.toMediaItem()))
                                                                            } else {
                                                                                YouTubeQueue.radio(luckyItem.toMediaMetadata())
                                                                            },
                                                                        )
                                                                    }

                                                                    is Album -> {
                                                                        val albumWithSongs =
                                                                            withContext(Dispatchers.IO) {
                                                                                database.albumWithSongs(luckyItem.id).first()
                                                                            }

                                                                        albumWithSongs?.let {
                                                                            playerConnection?.playQueue(LocalAlbumRadio(it))
                                                                        }
                                                                    }

                                                                    is Artist -> {
                                                                        Unit
                                                                    }

                                                                    is Playlist -> {
                                                                        Unit
                                                                    }
                                                                }
                                                            } else {
                                                                when (val luckyItem = allYtItems.random()) {
                                                                    is SongItem -> {
                                                                        playerConnection?.playQueue(
                                                                            YouTubeQueue.radio(luckyItem.toMediaMetadata()),
                                                                        )
                                                                    }

                                                                    is AlbumItem -> {
                                                                        playerConnection?.playQueue(
                                                                            YouTubeAlbumRadio(luckyItem.playlistId),
                                                                        )
                                                                    }

                                                                    is ArtistItem -> {
                                                                        luckyItem.radioEndpoint?.let {
                                                                            playerConnection?.playQueue(YouTubeQueue(it))
                                                                        }
                                                                    }

                                                                    is PlaylistItem -> {
                                                                        luckyItem.playEndpoint?.let {
                                                                            playerConnection?.playQueue(YouTubeQueue.playlist(it))
                                                                        }
                                                                    }

                                                                    is PodcastItem -> {
                                                                        navController.navigate("podcast/${Uri.encode(luckyItem.browseId)}")
                                                                    }

                                                                    is EpisodeItem -> {
                                                                        playerConnection?.playQueue(
                                                                            ListQueue(
                                                                                title = luckyItem.podcast?.name ?: luckyItem.title,
                                                                                items = listOf(luckyItem.toMediaItem()),
                                                                            ),
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    },
                                                    onMusicRecognitionClick = {
                                                        navController.navigate(MusicRecognitionRoute)
                                                    },
                                                    onMusicTogetherClick = {
                                                        navController.navigate("settings/music_together")
                                                    },
                                                    onBlendClick = {
                                                        navController.navigate(com.fandos.music.ui.screens.blend.BLEND_HUB_ROUTE)
                                                    },
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize().then(menuHazeSourceModifier),
                                ) {
                                    var transitionDirection =
                                        AnimatedContentTransitionScope.SlideDirection.Left

                                    if (navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route }) {
                                        if (navigationItems.fastAny { it.route == previousTab }) {
                                            val curIndex =
                                                navigationItems.indexOf(
                                                    navigationItems.fastFirstOrNull {
                                                        it.route == navBackStackEntry?.destination?.route
                                                    },
                                                )

                                            val prevIndex =
                                                navigationItems.indexOf(
                                                    navigationItems.fastFirstOrNull {
                                                        it.route == previousTab
                                                    },
                                                )

                                            if (prevIndex > curIndex) {
                                                AnimatedContentTransitionScope.SlideDirection.Right.also {
                                                    transitionDirection = it
                                                }
                                            }
                                        }
                                    }

                                    val backEnterTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition =
                                        remember(disableAnimations, navigationItems) {
                                            {
                                                if (disableAnimations) {
                                                    fadeIn(tween(0))
                                                } else if ((
                                                        navigationItems.fastAny { it.route == initialState.destination.route } ||
                                                            initialState.destination.route?.startsWith(OnlineSearchResultRoutePrefix) == true
                                                    ) &&
                                                    navigationItems.fastAny { it.route == targetState.destination.route }
                                                ) {
                                                    fadeIn(tween(250))
                                                } else {
                                                    slideInHorizontally(animationSpec = tween(250)) { -it }
                                                }
                                            }
                                        }
                                    val backExitTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition =
                                        remember(disableAnimations, navigationItems) {
                                            {
                                                if (disableAnimations) {
                                                    fadeOut(tween(0))
                                                } else if ((
                                                        navigationItems.fastAny { it.route == initialState.destination.route } ||
                                                            initialState.destination.route?.startsWith(OnlineSearchResultRoutePrefix) == true
                                                    ) &&
                                                    navigationItems.fastAny { it.route == targetState.destination.route }
                                                ) {
                                                    fadeOut(tween(200))
                                                } else {
                                                    slideOutHorizontally(animationSpec = tween(200)) { it }
                                                }
                                            }
                                        }

                                    NavHost(
                                        navController = navController,
                                        startDestination =
                                            if (launchMusicRecognitionFromShortcut) {
                                                MusicRecognitionRoute
                                            } else {
                                                when (tabOpenedFromShortcut ?: defaultOpenTab) {
                                                    NavigationTab.HOME -> Screens.Home.route
                                                    NavigationTab.LIBRARY -> Screens.Library.route
                                                    else -> Screens.Home.route
                                                }
                                            },
                                        enterTransition = {
                                            if (disableAnimations) {
                                                fadeIn(tween(0))
                                            } else if (initialState.destination.route in topLevelScreens &&
                                                targetState.destination.route in topLevelScreens
                                            ) {
                                                fadeIn(tween(250))
                                            } else {
                                                fadeIn(tween(250)) + slideInHorizontally(animationSpec = tween(250)) { it }
                                            }
                                        },
                                        exitTransition = {
                                            if (disableAnimations) {
                                                fadeOut(tween(0))
                                            } else if (initialState.destination.route in topLevelScreens &&
                                                targetState.destination.route in topLevelScreens
                                            ) {
                                                fadeOut(tween(200))
                                            } else {
                                                fadeOut(tween(200)) + slideOutHorizontally(animationSpec = tween(200)) { -it }
                                            }
                                        },
                                        popEnterTransition = backEnterTransition,
                                        popExitTransition = backExitTransition,
                                        predictivePopEnterTransition = { _ ->
                                            if (targetState.destination.route?.startsWith(OnlineSearchResultRoutePrefix) == true) {
                                                if (disableAnimations) {
                                                    fadeIn(tween(0))
                                                } else if (initialState.destination.route?.startsWith(OnlineSearchResultRoutePrefix) == true) {
                                                    fadeIn(tween(250))
                                                } else {
                                                    fadeIn(tween(250)) + slideInHorizontally { -it / 2 }
                                                }
                                            } else {
                                                backEnterTransition()
                                            }
                                        },
                                        predictivePopExitTransition = { _ ->
                                            if (initialState.destination.route?.startsWith(OnlineSearchResultRoutePrefix) == true) {
                                                fadeOut(tween(if (disableAnimations) 0 else 200))
                                            } else {
                                                backExitTransition()
                                            }
                                        },
                                        modifier =
                                            Modifier
                                                .then(floatingBarsHazeSourceModifier)
                                                .then(
                                                    if (isTvDevice) {
                                                        Modifier
                                                            .focusRequester(contentAreaFocusRequester)
                                                            .focusProperties {
                                                                onEnter = {
                                                                    if (playerBottomSheetState.isExpandedOrExpanding) {
                                                                        cancelFocusChange()
                                                                    }
                                                                }
                                                            }.focusGroup()
                                                    } else {
                                                        Modifier
                                                    },
                                                ).nestedScroll(
                                                    appleNavScrollConnection,
                                                ).nestedScroll(
                                                    topAppBarScrollBehavior.nestedScrollConnection,
                                                ),
                                    ) {
                                        navigationBuilder(
                                            navController,
                                            topAppBarScrollBehavior,
                                            homeViewModel,
                                            { latestVersionName },
                                            disableAnimations,
                                            onUpdateReleaseChecked = { release ->
                                                startupUpdateViewModel?.acceptCheckedRelease(release)
                                                presentedUpdateVersion = release?.version
                                            },
                                            homeScrollConnection = homeScrollBehavior.nestedScrollConnection,
                                            searchScrollConnection = searchScrollBehavior.nestedScrollConnection,
                                            libraryScrollBehavior = libraryScrollBehavior,
                                        )
                                    }
                                }
                            }
                        }

                        BottomSheetMenu(
                            state = LocalMenuState.current,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )

                        BottomSheetPage(
                            state = LocalBottomSheetPageState.current,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )

                        sharedSong?.let { song ->
                            playerConnection?.let {
                                Dialog(
                                    onDismissRequest = { sharedSong = null },
                                    properties = DialogProperties(usePlatformDefaultWidth = false),
                                ) {
                                    Surface(
                                        modifier = Modifier.padding(24.dp),
                                        shape = RoundedCornerShape(16.dp),
                                        color = AlertDialogDefaults.containerColor,
                                        tonalElevation = AlertDialogDefaults.TonalElevation,
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            YouTubeSongMenu(
                                                song = song,
                                                navController = navController,
                                                onDismiss = { sharedSong = null },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        NetworkStatusBanner(
                            state = networkBannerState,
                            modifier =
                                Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(
                                        top = if (shouldShowTopBar) topInset + AppBarHeight + 8.dp else topInset + 8.dp,
                                        start = 16.dp,
                                        end = 16.dp,
                                    ).zIndex(10f),
                        )
                    }

                    pendingBackupRestoreUri?.let { uri ->
                        BackupRestoreFromIntentDialog(uri = uri)
                    }

                    LaunchedEffect(shouldShowSearchBar, openSearchImmediately) {
                        if (shouldShowSearchBar && openSearchImmediately) {
                            onActiveChange(true)
                            try {
                                delay(100)
                                searchBarFocusRequester.requestFocus()
                            } catch (_: Exception) {
                            }
                            openSearchImmediately = false
                        }
                    }

                    val openSearchFromRoute =
                        navBackStackEntry
                            ?.savedStateHandle
                            ?.getStateFlow("openSearch", false)
                            ?.collectAsStateWithLifecycle()

                    LaunchedEffect(openSearchFromRoute?.value) {
                        if (openSearchFromRoute?.value == true) {
                            navBackStackEntry?.savedStateHandle?.set("openSearch", false)
                            openSearch()
                        }
                    }
                }
            }
        }
    }

    private fun isBackupUri(uri: Uri?): Boolean {
        if (uri == null) return false
        val path = uri.lastPathSegment?.lowercase(Locale.US)
        return path?.endsWith(".backup") == true || uri.toString().lowercase(Locale.US).endsWith(".backup")
    }

    private fun handleIntent(
        intent: Intent?,
        navController: NavHostController,
    ) {
        if (intent == null) return
        intent.getStringExtra("navigate_to")?.takeIf { it.isNotBlank() }?.let { route ->
            navController.navigate(route) {
                launchSingleTop = true
            }
            intent.removeExtra("navigate_to")
            return
        }
        val dataUri = intent.data
        if (
            intent.action == com.fandos.music.auth.FandoGoogleAuthCoordinator.ACTION_GOOGLE_AUTH_CALLBACK ||
            (dataUri?.scheme.equals("fandosmusic", ignoreCase = true) && dataUri?.authority.equals("auth-callback", ignoreCase = true))
        ) {
            if (dataUri != null) {
                com.fandos.music.auth.FandoGoogleAuthCoordinator.emit(dataUri)
                val currentRoute = navController.currentBackStackEntry?.destination?.route
                if (currentRoute != com.fandos.music.ui.screens.FANDO_AUTH_ROUTE) {
                    lifecycleScope.launch {
                        fandoFirebaseRepository
                            .completeGoogleAuthCallback(dataUri)
                            .onSuccess {
                                com.fandos.music.auth.FandoGoogleAuthCoordinator.clear()
                                Toast
                                    .makeText(
                                        this@MainActivity,
                                        "Signed in with Google to Fando's Music!",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                            }
                    }
                }
            }
            return
        }
        if (isBackupUri(dataUri)) {
            pendingBackupRestoreUri = dataUri
            return
        }
        if (intent.action == ACTION_MUSIC_RECOGNITION) {
            navController.openMusicRecognition(0L)
            return
        }
        if (intent.action == ACTION_AOD_MODE) {
            requestAodMode()
            return
        }
        if (intent.action == "android.media.action.MEDIA_PLAY_FROM_SEARCH") {
            val query =
                (
                    intent.getStringExtra("query")
                        ?: intent.getStringExtra("android.intent.extra.TITLE")
                        ?: ""
                ).trim()
            if (query.isNotBlank()) {
                pendingVoiceSearchQuery = query
                startMusicServiceSafely()
                playPendingVoiceSearchIfReady()
            }
            return
        }
        if (handleExternalAudioIntent(intent)) {
            return
        }
        handleDeepLinkIntent(intent, navController)
    }

    private fun handleExternalAudioIntent(intent: Intent): Boolean {
        val incomingUris =
            buildList {
                intent.data?.let(::add)
                when (intent.action) {
                    Intent.ACTION_SEND -> {
                        IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let(::add)
                    }

                    Intent.ACTION_SEND_MULTIPLE -> {
                        addAll(
                            IntentCompat
                                .getParcelableArrayListExtra(
                                    intent,
                                    Intent.EXTRA_STREAM,
                                    Uri::class.java,
                                ).orEmpty(),
                        )
                    }
                }
            }.distinct()

        if (incomingUris.isEmpty()) return false

        val fallbackMimeType = intent.type
        val playableUris =
            incomingUris.filter { uri ->
                val mimeType = contentResolver.getType(uri)
                mimeType.isAudioMimeType() || fallbackMimeType.isAudioMimeType() || uri.hasAudioExtension()
            }
        if (playableUris.isEmpty()) return false

        pendingDeepLinkQueue = ListQueue(items = playableUris.map(::toExternalAudioMediaItem))
        startMusicServiceSafely()
        playPendingDeepLinkQueueIfReady()
        return true
    }

    private fun toExternalAudioMediaItem(uri: Uri): MediaItem {
        val mediaId = uri.toString()
        val title = resolveExternalAudioTitle(uri)
        val metadata =
            com.fandos.music.models.MediaMetadata(
                id = mediaId,
                title = title,
                artists = emptyList(),
                duration = -1,
            )
        return MediaItem
            .Builder()
            .setMediaId(mediaId)
            .setUri(uri)
            .setTag(metadata)
            .setMediaMetadata(
                androidx.media3.common.MediaMetadata
                    .Builder()
                    .setTitle(title)
                    .setIsPlayable(true)
                    .setMediaType(MEDIA_TYPE_MUSIC)
                    .build(),
            ).build()
    }

    private fun resolveExternalAudioTitle(uri: Uri): String {
        val displayName =
            runCatching {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    val columnIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (columnIndex >= 0 && cursor.moveToFirst()) cursor.getString(columnIndex) else null
                }
            }.getOrNull()
        return displayName
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment
                ?.substringAfterLast('/')
                ?.substringBefore('?')
                ?.trim()
                ?.takeIf { it.isNotBlank() }
            ?: getString(R.string.unknown)
    }

    private fun String?.isAudioMimeType(): Boolean = this?.startsWith("audio/", ignoreCase = true) == true

    private fun Uri.hasAudioExtension(): Boolean {
        val extension = MimeTypeMap.getFileExtensionFromUrl(toString()).orEmpty()
        val normalized = extension.lowercase(Locale.US)
        return normalized in setOf("aac", "flac", "m4a", "mp3", "ogg", "opus", "wav", "webm")
    }

    private fun handleDeepLinkIntent(
        intent: Intent,
        navController: NavHostController,
    ) {
        val rawUri = intent.data ?: intent.extras?.getString(Intent.EXTRA_TEXT)?.firstWebLink()?.toUri() ?: return
        val uri = rawUri.normalizeYouTubeAppUri() ?: return
        if (!uri.isHierarchical) return
        val coroutineScope = lifecycleScope

        val authority = uri.authority?.lowercase()
        if (uri.scheme.equals("fandosmusic", ignoreCase = true) && authority == "auth-callback") {
            com.fandos.music.auth.FandoGoogleAuthCoordinator.emit(uri)
            val currentRoute = navController.currentBackStackEntry?.destination?.route
            if (currentRoute != com.fandos.music.ui.screens.FANDO_AUTH_ROUTE) {
                coroutineScope.launch {
                    fandoFirebaseRepository
                        .completeGoogleAuthCallback(uri)
                        .onSuccess {
                            com.fandos.music.auth.FandoGoogleAuthCoordinator.clear()
                            Toast
                                .makeText(
                                    this@MainActivity,
                                    "Signed in with Google to Fando's Music!",
                                    Toast.LENGTH_SHORT,
                                ).show()
                        }
                }
            }
            return
        }
        val isFandoWebTogether =
            (uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true)) &&
                authority == "fandomusic.web.app" &&
                (
                    uri.path?.trimEnd('/')?.equals("/app/together", ignoreCase = true) == true ||
                        uri.path?.trimEnd('/')?.equals("/together", ignoreCase = true) == true
                )
        if ((uri.scheme.equals("fandosmusic", ignoreCase = true) && authority == "together") || isFandoWebTogether) {
            pendingTogetherJoinLink = uri.toString()
            startMusicServiceSafely()
            joinPendingTogetherIfReady()
            navController.navigate("settings/music_together") {
                launchSingleTop = true
            }
            return
        }

        val isFandoWebBlend =
            (uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true)) &&
                authority == "fandomusic.web.app" &&
                (
                    uri.path?.trimEnd('/')?.startsWith("/app/blend", ignoreCase = true) == true ||
                        uri.path?.trimEnd('/')?.startsWith("/blend", ignoreCase = true) == true
                )
        if ((uri.scheme.equals("fandosmusic", ignoreCase = true) && authority == "blend") || isFandoWebBlend) {
            val blendCode = com.fandos.music.blend.BlendLink.extractCode(uri.toString())
            val targetRoute =
                if (!blendCode.isNullOrBlank()) {
                    "${com.fandos.music.ui.screens.blend.BLEND_HUB_ROUTE}?code=${Uri.encode(blendCode)}"
                } else {
                    com.fandos.music.ui.screens.blend.BLEND_HUB_ROUTE
                }
            navController.navigate(targetRoute) {
                launchSingleTop = true
            }
            return
        }

        if (uri.scheme.equals("fandosmusic", ignoreCase = true) && authority == "login") {
            navController.navigate(buildLoginRoute(uri.getQueryParameter(LOGIN_URL_ARGUMENT)))
            return
        }

        when (val path = uri.pathSegments.firstOrNull()) {
            "playlist" -> {
                uri.getQueryParameter("list")?.let { playlistId ->
                    if (playlistId.startsWith("OLAK5uy_")) {
                        coroutineScope.launch {
                            YouTube
                                .albumSongs(playlistId)
                                .onSuccess { songs ->
                                    songs.firstOrNull()?.album?.id?.let { browseId ->
                                        navController.navigateToAlbum(browseId)
                                    }
                                }.onFailure { reportException(it) }
                        }
                    } else {
                        navController.navigate("online_playlist/$playlistId")
                    }
                }
            }

            "browse" -> {
                uri.lastPathSegment?.let { browseId ->
                    navController.navigateToAlbum(browseId)
                }
            }

            "channel", "c" -> {
                uri.lastPathSegment?.let { artistId ->
                    navController.navigateToArtist(artistId)
                }
            }

            else -> {
                val videoId =
                    when {
                        path == "watch" -> uri.getQueryParameter("v")
                        path == "embed" || path == "v" -> uri.pathSegments.getOrNull(1)
                        uri.host.equals("youtu.be", ignoreCase = true) -> path
                        else -> null
                    }?.trim()?.takeIf { it.isNotEmpty() }
                val playlistId = uri.getQueryParameter("list")?.trim()?.takeIf { it.isNotEmpty() }
                val shouldShufflePlaylist = uri.requestsShuffledPlayback()

                videoId?.let { vid ->
                    coroutineScope.launch {
                        val resolvedSong =
                            withContext(Dispatchers.IO) {
                                YouTube.queue(listOf(vid))
                            }.onFailure {
                                reportException(it)
                            }.getOrNull()
                                ?.let { queued -> queued.firstOrNull { it.id == vid } ?: queued.firstOrNull() }

                        pendingDeepLinkQueue =
                            resolvedSong?.let { song -> ListQueue(items = listOf(song.toMediaItem())) }
                                ?: YouTubeQueue(WatchEndpoint(videoId = vid, playlistId = playlistId))
                        startMusicServiceSafely()
                        playPendingDeepLinkQueueIfReady()
                    }
                    return
                }

                if (path == "watch" && !playlistId.isNullOrBlank()) {
                    coroutineScope.launch {
                        val result =
                            withContext(Dispatchers.IO) {
                                YouTube.playlist(playlistId)
                            }

                        result
                            .onSuccess { playlistPage ->
                                val endpoint =
                                    when {
                                        shouldShufflePlaylist -> {
                                            playlistPage.playlist.shuffleEndpoint
                                                ?: playlistPage.playlist.playEndpoint
                                        }

                                        else -> {
                                            playlistPage.playlist.playEndpoint
                                                ?: playlistPage.playlist.shuffleEndpoint
                                        }
                                    }

                                endpoint?.let {
                                    pendingDeepLinkQueue = YouTubeQueue.playlist(it)
                                    startMusicServiceSafely()
                                    playPendingDeepLinkQueueIfReady()
                                } ?: navController.navigate("online_playlist/$playlistId")
                            }.onFailure {
                                reportException(it)
                            }
                    }
                }
            }
        }
    }

    private fun String.firstWebLink(): String? =
        split(WhitespaceRegex).firstOrNull { token ->
            token.startsWith("https://", ignoreCase = true) || token.startsWith("http://", ignoreCase = true)
        } ?: trim().takeIf { it.isNotEmpty() }

    private fun Uri.normalizeYouTubeAppUri(): Uri? {
        val isYouTubeAppScheme =
            scheme.equals("vnd.youtube", ignoreCase = true) || scheme.equals("vnd.youtube.launch", ignoreCase = true)
        if (!isYouTubeAppScheme) return this
        val videoId =
            schemeSpecificPart
                ?.removePrefix("//")
                ?.substringBefore('?')
                ?.substringBefore('#')
                ?.substringBefore('/')
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: return null
        return Uri
            .Builder()
            .scheme("https")
            .authority("www.youtube.com")
            .path("watch")
            .appendQueryParameter("v", videoId)
            .build()
    }

    private fun android.net.Uri.requestsShuffledPlayback(): Boolean {
        val value = getQueryParameter("shuffle")?.trim()?.lowercase(Locale.US) ?: return false
        return value == "1" || value == "true"
    }

    private fun startMusicServiceSafely() {
        runCatching { startService(Intent(this, com.fandos.music.playback.MusicService::class.java)) }
            .onFailure { reportException(it) }
    }

    @SuppressLint("ObsoleteSdkInt")
    private fun setSystemBarAppearance(isDark: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView.rootView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            window.statusBarColor =
                (if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.2f)).toArgb()
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            window.navigationBarColor =
                (if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.2f)).toArgb()
        }
    }

    private fun setStatusBarsHidden(hidden: Boolean) {
        immersiveStatusBarsHidden = hidden
        val controller = WindowCompat.getInsetsController(window, window.decorView)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes =
                window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        if (hidden) {
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                        } else {
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
                        }
                }
        }

        if (hidden) {
            window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
    }

    @Composable
    private fun BackupRestoreFromIntentDialog(
        uri: Uri,
        viewModel: BackupRestoreViewModel = hiltViewModel(),
    ) {
        var selected by remember { mutableStateOf(BackupCategory.entries.toSet()) }

        AlertDialog(
            onDismissRequest = { pendingBackupRestoreUri = null },
            icon = { Icon(painterResource(R.drawable.restore), null) },
            title = { Text(stringResource(R.string.restore_options_title)) },
            text = {
                Column {
                    BackupCategory.entries.forEach { category ->
                        val isChecked = category in selected
                        val labelRes =
                            when (category) {
                                BackupCategory.LIBRARY -> R.string.backup_category_library
                                BackupCategory.ACCOUNT -> R.string.backup_category_account
                                BackupCategory.SETTINGS -> R.string.backup_category_settings
                                BackupCategory.DOWNLOADS -> R.string.backup_category_downloads
                            }
                        val descRes =
                            when (category) {
                                BackupCategory.LIBRARY -> R.string.backup_category_library_desc
                                BackupCategory.ACCOUNT -> R.string.backup_category_account_desc
                                BackupCategory.SETTINGS -> R.string.backup_category_settings_desc
                                BackupCategory.DOWNLOADS -> R.string.backup_category_downloads_desc
                            }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = Color.Transparent,
                            onClick = {
                                selected = if (isChecked) selected - category else selected + category
                            },
                        ) {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 72.dp)
                                        .padding(horizontal = 4.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(labelRes),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(descRes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                androidx.compose.material3.Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        selected = if (checked) selected + category else selected - category
                                    },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val uri = pendingBackupRestoreUri ?: return@TextButton
                        pendingBackupRestoreUri = null
                        viewModel.restore(this@MainActivity, uri, selected)
                    },
                    enabled = selected.isNotEmpty(),
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(R.string.action_restore))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingBackupRestoreUri = null },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    companion object {
        const val ACTION_SEARCH = "com.fandos.music.action.SEARCH"
        const val ACTION_LIBRARY = "com.fandos.music.action.LIBRARY"
        private val WhitespaceRegex = Regex("\\s+")
    }
}

val LocalDatabase = staticCompositionLocalOf<MusicDatabase> { error("No database provided") }
val LocalPlayerConnection =
    staticCompositionLocalOf<PlayerConnection?> { error("No PlayerConnection provided") }
val LocalPlayerAwareWindowInsets =
    compositionLocalOf<WindowInsets> { error("No WindowInsets provided") }
val LocalDownloadUtil = staticCompositionLocalOf<DownloadUtil> { error("No DownloadUtil provided") }
val LocalSyncUtils = staticCompositionLocalOf<SyncUtils> { error("No SyncUtils provided") }

private val HomeOverflowFabSpacing = 12.dp
private const val HomeOverflowFabIconRotation = 90f

@Composable
private fun HomeOverflowFabVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val motionScheme = MaterialTheme.motionScheme

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter =
            fadeIn(animationSpec = motionScheme.fastEffectsSpec()) +
                scaleIn(
                    initialScale = 0.8f,
                    animationSpec = motionScheme.defaultSpatialSpec(),
                ),
        exit =
            fadeOut(animationSpec = motionScheme.fastEffectsSpec()) +
                scaleOut(
                    targetScale = 0.8f,
                    animationSpec = motionScheme.fastSpatialSpec(),
                ),
        label = "homeOverflowFabVisibility",
    ) {
        content()
    }
}

@Composable
private fun HomeOverflowFab(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onShuffleClick: () -> Unit,
    onMusicRecognitionClick: () -> Unit,
    onMusicTogetherClick: () -> Unit,
    onBlendClick: () -> Unit,
) {
    BackHandler(expanded) { onExpandedChange(false) }
    val moreLabel = stringResource(R.string.more)
    val stateLabel =
        stringResource(if (expanded) R.string.home_fab_menu_expanded else R.string.home_fab_menu_collapsed)
    val hazeState = LocalFloatingBarsHazeState.current
    val pureBlack = LocalGlassPureBlack.current
    val expandProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 420f),
        label = "homeOverflowGlassExpand",
    )
    val pillShape = remember { RoundedCornerShape(percent = 50) }

    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (expandProgress > 0.02f) {
            val menuItems =
                listOf(
                    Triple(R.drawable.mic, R.string.music_recognition, onMusicRecognitionClick),
                    Triple(R.drawable.auto_awesome, R.string.blend, onBlendClick),
                    Triple(R.drawable.multi_user, R.string.music_together, onMusicTogetherClick),
                    Triple(R.drawable.shuffle, R.string.shuffle, onShuffleClick),
                )
            menuItems.forEachIndexed { index, (iconRes, labelRes, action) ->
                val itemStagger = ((expandProgress - (menuItems.lastIndex - index) * 0.08f) / 0.78f).coerceIn(0f, 1f)
                LiquidGlassSurface(
                    shape = pillShape,
                    hazeState = hazeState,
                    pureBlack = pureBlack,
                    variant = LiquidGlassVariant.OVERLAY,
                    shadowElevation = 10.dp,
                    highlightBoost = (1f - itemStagger) * 0.45f,
                    modifier =
                        Modifier.graphicsLayer {
                            alpha = itemStagger
                            val scale = 0.72f + 0.28f * itemStagger
                            scaleX = scale
                            scaleY = scale
                            translationY = (1f - itemStagger) * 28f
                        },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier =
                            Modifier
                                .clickable {
                                    onExpandedChange(false)
                                    action()
                                }.padding(horizontal = 18.dp, vertical = 12.dp),
                    ) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        LiquidGlassCircleButton(
            onClick = { onExpandedChange(!expanded) },
            size = 54.dp,
            hazeState = hazeState,
            pureBlack = pureBlack,
            contentColor = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier =
                Modifier.semantics {
                    traversalIndex = -1f
                    stateDescription = stateLabel
                    contentDescription = moreLabel
                },
        ) {
            val icon = if (expandProgress > 0.5f) R.drawable.close else R.drawable.more_horiz
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier =
                    Modifier
                        .size(24.dp)
                        .graphicsLayer {
                            rotationZ = expandProgress * HomeOverflowFabIconRotation
                        },
            )
        }
    }
}

private const val TopAppBarIconButtonContainerAlpha = 0.48f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TopAppBarBrand() {
    val playerConnection = LocalPlayerConnection.current
    val isPlaying = playerConnection?.isPlaying?.collectAsStateWithLifecycle()?.value == true
    val morph = remember { Morph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided) }
    val morphProgress by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "brandBadgeMorph",
    )
    val badgeColor by animateColorAsState(
        targetValue =
            if (isPlaying) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.primaryContainer
            },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "brandBadgeColor",
    )
    val badgeContentColor by animateColorAsState(
        targetValue =
            if (isPlaying) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "brandBadgeContentColor",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.semantics(mergeDescendants = true) { heading() },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(40.dp)
                    .graphicsLayer {
                        val scale = 1f + morphProgress * 0.06f
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(RoundedCornerShape(12.dp)),
        ) {
            androidx.compose.foundation.Image(
                painter = painterResource(R.drawable.fandos_logo_glass),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLargeEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TranslucentTopAppBarIconButton(
    onClick: () -> Unit,
    hazeState: dev.chrisbanes.haze.HazeState? = LocalMenuHazeState.current,
    pureBlack: Boolean = LocalGlassPureBlack.current,
    morphedOpen: Boolean = false,
    content: @Composable () -> Unit,
) {
    val morphScale by animateFloatAsState(
        targetValue = if (morphedOpen) 0.78f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "topBarOverflowTriggerScale",
    )
    val morphAlpha by animateFloatAsState(
        targetValue = if (morphedOpen) 0.25f else 1f,
        animationSpec = tween(durationMillis = 140),
        label = "topBarOverflowTriggerAlpha",
    )
    LiquidGlassCircleButton(
        onClick = onClick,
        size = 42.dp,
        hazeState = hazeState,
        pureBlack = pureBlack,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier =
            Modifier
                .padding(end = 6.dp)
                .graphicsLayer {
                    scaleX = morphScale
                    scaleY = morphScale
                    alpha = morphAlpha
                },
    ) {
        content()
    }
}
