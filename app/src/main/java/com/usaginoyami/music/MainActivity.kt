package com.usaginoyami.music

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.usaginoyami.music.data.Song
import com.usaginoyami.music.ui.AddToPlaylistDialog
import com.usaginoyami.music.ui.EqualizerSheet
import com.usaginoyami.music.ui.LibraryScreen
import com.usaginoyami.music.ui.NowPlayingScreen
import com.usaginoyami.music.ui.OptionsSheet
import com.usaginoyami.music.ui.PlayerViewModel
import com.usaginoyami.music.ui.QueueSheet
import com.usaginoyami.music.ui.UsagiColors
import com.usaginoyami.music.ui.UsagiTheme

class MainActivity : ComponentActivity() {

    private val vm: PlayerViewModel by viewModels()

    private val audioPermission: String =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        vm.onMicPermission(granted(Manifest.permission.RECORD_AUDIO))

        setContent {
            UsagiTheme {
                var hasLibrary by remember { mutableStateOf(granted(audioPermission)) }
                var hasMic by remember { mutableStateOf(granted(Manifest.permission.RECORD_AUDIO)) }
                var showPlayer by remember { mutableStateOf(false) }
                var showQueue by remember { mutableStateOf(false) }
                var showEqualizer by remember { mutableStateOf(false) }
                var showOptions by remember { mutableStateOf(false) }
                var playlistTarget by remember { mutableStateOf<Song?>(null) }

                val notificationLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { /* sem notificação a música toca igual, só some o controle na barra */ }

                val libraryLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { ok ->
                    hasLibrary = ok
                    if (ok) vm.loadLibrary()
                    if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                val micLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { ok ->
                    hasMic = ok
                    vm.onMicPermission(ok)
                }

                val lyricsPicker = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri -> if (uri != null) vm.importLyrics(uri) }

                val lyricsFolderPicker = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocumentTree()
                ) { uri -> if (uri != null) vm.setLyricsFolder(uri) }

                LaunchedEffect(Unit) {
                    if (hasLibrary) {
                        vm.loadLibrary()
                        if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    } else {
                        libraryLauncher.launch(audioPermission)
                    }
                }

                Box(Modifier.fillMaxSize().background(UsagiColors.Bg)) {
                    LibraryScreen(
                        vm = vm,
                        hasPermission = hasLibrary,
                        onRequestPermission = { libraryLauncher.launch(audioPermission) },
                        onOpenPlayer = { showPlayer = true },
                        onAddToPlaylist = { playlistTarget = it }
                    )

                    AnimatedVisibility(
                        visible = showPlayer,
                        enter = slideInVertically { it },
                        exit = slideOutVertically { it }
                    ) {
                        NowPlayingScreen(
                            vm = vm,
                            hasMic = hasMic,
                            onRequestMic = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            onClose = { showPlayer = false },
                            onOpenQueue = { showQueue = true },
                            onOpenEqualizer = { showEqualizer = true },
                            onPickLyrics = { lyricsPicker.launch(arrayOf("*/*")) },
                            onPickLyricsFolder = { lyricsFolderPicker.launch(null) },
                            onOpenOptions = { showOptions = true },
                            onAddToPlaylist = { vm.current?.let { playlistTarget = it } }
                        )
                    }

                    if (showQueue) QueueSheet(vm) { showQueue = false }
                    if (showEqualizer) EqualizerSheet(vm) { showEqualizer = false }
                    if (showOptions) OptionsSheet(vm) { showOptions = false }
                    playlistTarget?.let { song ->
                        AddToPlaylistDialog(vm, song) { playlistTarget = null }
                    }
                }

                // Registrado depois da biblioteca para ter prioridade: fecha o player primeiro.
                BackHandler(enabled = showPlayer) { showPlayer = false }
            }
        }
    }
}
