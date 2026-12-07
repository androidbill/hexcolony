package com.phase10.scorekeeper

import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = Store(applicationContext)
        setContent {
            var themeIdx by remember { mutableIntStateOf(store.loadTheme()) }
            var settings by remember { mutableStateOf(store.loadSettings()) }
            var showTheme by remember { mutableStateOf(false) }
            var showSettings by remember { mutableStateOf(false) }
            var game by remember { mutableStateOf(store.load()) }
            var history by remember { mutableStateOf(store.loadHistory()) }
            var setupNames by remember { mutableStateOf(game.players.map { it.name }) }
            var setup by remember { mutableStateOf(game.players.isEmpty()) }
            var pendingImport by remember { mutableStateOf<Pair<Game, List<HistoryEntry>>?>(null) }

            val systemDark = isSystemInDarkTheme()
            val theme = THEMES[resolveTheme(themeIdx, settings.followSystem, systemDark)]
            val ctx = LocalContext.current
            val haptic = LocalHapticFeedback.current
            val fb = remember { Feedback(haptic) }
            fb.settings = settings
            DisposableEffect(Unit) { onDispose { fb.release() } }

            SideEffect {
                window.setBackgroundDrawable(ColorDrawable(theme.scheme.background.toArgb()))
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !theme.dark
                    isAppearanceLightNavigationBars = !theme.dark
                }
                if (settings.keepAwake) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }

            val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) {
                    val text = try { contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } } catch (e: Exception) { null }
                    val parsed = text?.let { Store.parseBackup(it) }
                    if (parsed == null) Toast.makeText(ctx, "That isn't a Phase 10 backup file", Toast.LENGTH_LONG).show()
                    else pendingImport = parsed
                }
            }

            val change: (Game) -> Unit = { game = it; store.save(it) }

            CompositionLocalProvider(LocalAppTheme provides theme) {
                MaterialTheme(colorScheme = theme.scheme) {
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(theme.scheme.background, theme.gradientEnd)))) {
                        Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
                            if (setup) {
                                SetupScreen(
                                    initial = setupNames,
                                    onTheme = { showTheme = true },
                                    onStart = { names ->
                                        change(Game(names.mapIndexed { i, n -> Player(i + 1L, n) }))
                                        setupNames = names
                                        setup = false
                                    },
                                )
                            } else {
                                GameScreen(
                                    game, history, fb, change,
                                    onRecord = { history = history + it; store.saveHistory(history) },
                                    onUnrecord = { history = history.dropLast(1); store.saveHistory(history) },
                                    onClearHistory = { history = emptyList(); store.saveHistory(history) },
                                    onTheme = { showTheme = true },
                                    onSettings = { showSettings = true },
                                    onNewGame = { setupNames = game.players.map { it.name }; setup = true },
                                )
                            }
                        }
                    }

                    if (showTheme) ThemeDialog(
                        selected = themeIdx, follow = settings.followSystem,
                        onPick = { themeIdx = it; store.saveTheme(it) },
                        onFollow = { settings = settings.copy(followSystem = it); store.saveSettings(settings) },
                        onDismiss = { showTheme = false },
                    )
                    if (showSettings) SettingsDialog(
                        settings, onChange = { settings = it; store.saveSettings(it) },
                        onExport = { exportBackup(ctx, game, history) },
                        onImport = { importer.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        onDismiss = { showSettings = false },
                    )
                    pendingImport?.let { (g, h) ->
                        AlertDialog(
                            onDismissRequest = { pendingImport = null },
                            title = { Text("Restore this backup?") },
                            text = { Text("This replaces the current game and your stats (${h.size} finished games in the backup).") },
                            confirmButton = {
                                TextButton(onClick = {
                                    change(g); history = h; store.saveHistory(h)
                                    setup = g.players.isEmpty(); setupNames = g.players.map { it.name }
                                    pendingImport = null; showSettings = false
                                }) { Text("Restore") }
                            },
                            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Cancel") } },
                        )
                    }
                }
            }
        }
    }
}
