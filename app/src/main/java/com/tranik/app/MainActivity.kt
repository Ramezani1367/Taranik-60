package com.tranik.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.annotation.StringRes
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import com.tranik.app.data.model.Track
import com.tranik.app.data.source.LanguageStore
import com.tranik.app.util.LocaleHelper
import com.tranik.app.ui.screens.*
import com.tranik.app.ui.theme.*
import com.tranik.app.ui.viewmodel.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** زبان اعمال‌شده روی منابع این Activity (برای تشخیص تغییر و recreate). */
    private var appliedLanguage: String = "fa"

    override fun attachBaseContext(newBase: Context) {
        appliedLanguage = LanguageStore.read(newBase)
        super.attachBaseContext(LocaleHelper.wrap(newBase, appliedLanguage))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settingsVm: SettingsViewModel = hiltViewModel()
            val settingsState by settingsVm.state.collectAsState()

            // اگر کاربر زبان را عوض کرد، Activity باید با منابع جدید بازسازی شود
            LaunchedEffect(settingsState.language) {
                if (settingsState.language.isNotBlank() && settingsState.language != appliedLanguage) {
                    appliedLanguage = settingsState.language
                    recreate()
                }
            }

            TarAnikTheme(theme = settingsState.theme) {
                var hasAudioPermission by remember { mutableStateOf(checkAudioPermission()) }
                var hasNotificationPermission by remember { mutableStateOf(checkNotificationPermission()) }

                val audioLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted -> hasAudioPermission = granted }

                val notificationLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted -> hasNotificationPermission = granted }

                // درخواست اجازه نوتیفیکیشن در اندروید ۱۳ به بالا
                LaunchedEffect(hasAudioPermission) {
                    if (hasAudioPermission &&
                        !hasNotificationPermission &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                if (hasAudioPermission) {
                    TarAnikAppContent()
                } else {
                    PermissionScreen(onRequest = { audioLauncher.launch(audioPermission()) })
                }
            }
        }
    }

    private fun audioPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            Manifest.permission.READ_MEDIA_AUDIO
        else
            Manifest.permission.READ_EXTERNAL_STORAGE

    private fun checkAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, audioPermission()) == PackageManager.PERMISSION_GRANTED

    private fun checkNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            this, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }
}

@Composable
fun PermissionScreen(onRequest: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Bg), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Text("🎵 " + stringResource(R.string.app_name), fontSize = 32.sp, color = TextPrimary)
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.permission_required),
                color = TextSecondary,
                fontSize = 15.sp
            )
            Spacer(Modifier.height(32.dp))
            Button(
                onClick = onRequest,
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(stringResource(R.string.permission_grant), fontSize = 16.sp)
            }
        }
    }
}

sealed class Screen(val route: String, @StringRes val labelRes: Int) {
    object Library : Screen("library", R.string.nav_library)
    object Player : Screen("player", R.string.nav_player)
    object Tags : Screen("tags", R.string.nav_edit)
    object Lyrics : Screen("lyrics", R.string.nav_lyrics)
    object Sync : Screen("sync", R.string.nav_sync)
    object Translate : Screen("translate", R.string.content_translate)
    object Export : Screen("export", R.string.export_title)
    object Settings : Screen("settings", R.string.nav_settings)
    /** نمایش تمام‌صفحهٔ ترانه (کارائوکه/اسکرول/صفحه‌ای). */
    object FullLyrics : Screen("full_lyrics", R.string.lyrics_preview_title)
}

@Composable
fun TarAnikAppContent() {
    val navController = rememberNavController()
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route
    val playerVm: PlayerViewModel = hiltViewModel()
    val libraryVm: LibraryViewModel = hiltViewModel()
    val playerState by playerVm.state.collectAsState()
    val currentTrack = playerState.currentTrack
    val isPlaying = playerState.isPlaying
    val showMiniPlayer = currentTrack != null && currentRoute != Screen.Player.route
    val snackbarHostState = remember { SnackbarHostState() }

    // ترکی که برای ویرایش تگ از کتابخانه انتخاب شده است
    var tagEditTrack by remember { mutableStateOf<Track?>(null) }
    // متن اولیه برای صفحه ترجمه (از لیریک جاری)
    var translateInitialText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        libraryVm.globalError.collect { error ->
            if (error != null) {
                snackbarHostState.showSnackbar(error)
                libraryVm.clearError()
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Column {
                if (showMiniPlayer) {
                    MiniPlayer(
                        track = currentTrack!!,
                        isPlaying = isPlaying,
                        albumArtUri = if (currentTrack.albumId >= 0) playerVm.getAlbumArtUri(currentTrack.albumId) else null,
                        onPlayPause = { playerVm.togglePlay() },
                        onClick = { navController.navigate(Screen.Player.route) }
                    )
                }
                if (currentRoute != null) {
                    BottomNav(currentRoute = currentRoute, onNav = { screen ->
                        // اگر همین الان روی همان تب هستیم، navigate نکن:
                        // popUpTo(start) + navigate(همان route) یک ورودی تکراری می‌ساخت
                        // و صفحه‌ی بعدی اشتباه به نظر می‌رسید.
                        if (currentRoute == screen.route) return@BottomNav
                        // تب «ادیت» به یک ترکی نیاز دارد: آهنگ پخش‌شده، وگرنه اولین ترکی کتابخانه
                        if (screen == Screen.Tags && tagEditTrack == null) {
                            tagEditTrack = currentTrack ?: libraryVm.state.value.filteredTracks.firstOrNull()
                        }
                        navController.navigate(screen.route) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    })
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            NavHost(
                navController = navController,
                startDestination = Screen.Library.route,
                enterTransition = { fadeIn(animationSpec = tween(180)) },
                exitTransition = { fadeOut(animationSpec = tween(140)) },
                popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                popExitTransition = { fadeOut(animationSpec = tween(140)) }
            ) {
                composable(Screen.Library.route) {
                    LibraryScreen(
                        vm = libraryVm,
                        playerVm = playerVm,
                        onPlay = { track, context ->
                            val allTracks = libraryVm.state.value.filteredTracks
                            playerVm.playTrack(track, context, allTracks)
                        },
                        onEdit = { track ->
                            tagEditTrack = track
                            navController.navigate(Screen.Tags.route)
                        }
                    )
                }
                composable(Screen.Player.route) {
                    PlayerScreen(
                        vm = playerVm,
                        onTranslate = { navController.navigate(Screen.Translate.route) },
                        onExport = { navController.navigate(Screen.Export.route) },
                        onLyrics = { navController.navigate(Screen.FullLyrics.route) },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Screen.Tags.route) {
                    val tagVm: TagEditorViewModel = hiltViewModel()
                    LaunchedEffect(tagEditTrack?.id) {
                        tagEditTrack?.let { tagVm.loadTrack(it) }
                    }
                    TagEditorScreen(vm = tagVm, onBack = { navController.popBackStack() })
                }
                composable(Screen.Lyrics.route) {
                    val lyricsVm: LyricsViewModel = hiltViewModel()
                    val lyricsState by lyricsVm.state.collectAsState()
                    LaunchedEffect(currentTrack) { currentTrack?.let { lyricsVm.loadTrack(it) } }
                    LyricsEditorScreen(
                        vm = lyricsVm,
                        onNavigateToSync = { navController.navigate(Screen.Sync.route) },
                        onNavigateToTranslate = {
                            translateInitialText = lyricsState.lyricsText
                            navController.navigate(Screen.Translate.route)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Screen.Sync.route) {
                    val syncVm: SyncViewModel = hiltViewModel()
                    val lyricsVm: LyricsViewModel = hiltViewModel()
                    LaunchedEffect(currentTrack) { currentTrack?.let { lyricsVm.loadTrack(it) } }
                    SyncScreen(vm = syncVm, playerVm = playerVm, lyricsVm = lyricsVm, onBack = { navController.popBackStack() })
                }
                composable(Screen.Translate.route) {
                    val translateVm: TranslateViewModel = hiltViewModel()
                    TranslateScreen(
                        vm = translateVm,
                        currentTrack = currentTrack,
                        initialText = translateInitialText,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Screen.Export.route) {
                    val exportVm: ExportViewModel = hiltViewModel()
                    ExportScreen(vm = exportVm, currentTrack = currentTrack, onBack = { navController.popBackStack() })
                }
                composable(Screen.FullLyrics.route) {
                    FullLyricsScreen(
                        playerVm = playerVm,
                        onTranslate = { navController.navigate(Screen.Translate.route) },
                        onEditLyrics = { navController.navigate(Screen.Lyrics.route) },
                        onClose = { navController.popBackStack() }
                    )
                }
                composable(Screen.Settings.route) {
                    val settingsVm: SettingsViewModel = hiltViewModel()
                    SettingsScreen(vm = settingsVm, onBack = { navController.popBackStack() })
                }
            }
        }
    }
}

@Composable
fun BottomNav(currentRoute: String?, onNav: (Screen) -> Unit) {
    val items = listOf(Screen.Library, Screen.Player, Screen.Tags, Screen.Lyrics, Screen.Settings)
    NavigationBar(containerColor = Surface) {
        items.forEach { screen ->
            val selected = when (screen) {
                // ترجمه / خروجی / همگام‌سازی از صفحه‌ی پلیر باز می‌شوند → تب پلیر روشن بماند
                Screen.Player -> currentRoute in listOf(
                    Screen.Player.route, Screen.Translate.route, Screen.Export.route, Screen.Sync.route, Screen.FullLyrics.route
                )
                Screen.Settings -> currentRoute == Screen.Settings.route
                else -> currentRoute == screen.route
            }
            NavigationBarItem(
                selected = selected,
                onClick = { onNav(screen) },
                icon = { Icon(
                    when (screen) {
                        Screen.Library -> Icons.Default.LibraryMusic
                        Screen.Player -> Icons.Default.PlayCircleOutline
                        Screen.Tags -> Icons.Default.Edit
                        Screen.Lyrics -> Icons.Default.TextFields
                        Screen.Settings -> Icons.Default.Settings
                        else -> Icons.Default.MoreHoriz
                    },
                    contentDescription = stringResource(screen.labelRes)
                ) },
                label = { Text(stringResource(screen.labelRes), fontSize = 10.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Accent,
                    selectedTextColor = Accent,
                    unselectedIconColor = TextTertiary,
                    indicatorColor = SurfaceVariant
                )
            )
        }
    }
}

@Composable
fun MiniPlayer(track: Track, isPlaying: Boolean, albumArtUri: android.net.Uri?, onPlayPause: () -> Unit, onClick: () -> Unit) {
    // همراستای پلیر: کاور چپ، متن وسط، دکمه‌ی پخش راست
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Surface(onClick = onClick, color = SurfaceVariant, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                if (albumArtUri != null) {
                    coil.compose.AsyncImage(model = albumArtUri, contentDescription = null, modifier = Modifier.fillMaxSize())
                } else {
                    Box(Modifier.fillMaxSize().background(SurfaceElevated), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.MusicNote,
                            stringResource(R.string.content_album_art),
                            tint = Accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(track.displayName, fontSize = 13.sp, color = TextPrimary, maxLines = 1)
                Text(track.displayArtist, fontSize = 11.sp, color = TextTertiary, maxLines = 1)
            }
            IconButton(onClick = onPlayPause) {
                Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Accent)
            }
        }
    }
    }
}
