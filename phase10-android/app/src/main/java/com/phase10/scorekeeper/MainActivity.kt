package com.phase10.scorekeeper

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(applicationContext)
        setContent {
            var themeIdx by remember { mutableIntStateOf(store.loadTheme()) }
            var showTheme by remember { mutableStateOf(false) }
            val theme = THEMES[themeIdx]
            SideEffect {
                window.setBackgroundDrawable(ColorDrawable(theme.scheme.background.toArgb()))
                window.statusBarColor = theme.scheme.background.toArgb()
                window.navigationBarColor = theme.scheme.background.toArgb()
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !theme.dark
                    isAppearanceLightNavigationBars = !theme.dark
                }
            }
            CompositionLocalProvider(LocalAppTheme provides theme) {
            MaterialTheme(colorScheme = theme.scheme) {
                Surface(Modifier.fillMaxSize()) {
                    if (showTheme) ThemeDialog(themeIdx, onPick = { themeIdx = it; store.saveTheme(it) }, onDismiss = { showTheme = false })
                    var game by remember { mutableStateOf(store.load()) }
                    var setupNames by remember { mutableStateOf(game.players.map { it.name }) }
                    var setup by remember { mutableStateOf(game.players.isEmpty()) }
                    val change: (Game) -> Unit = { game = it; store.save(it) }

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
                        GameScreen(game, change, onTheme = { showTheme = true }, onNewGame = {
                            setupNames = game.players.map { it.name }
                            setup = true
                        })
                    }
                }
            }
            }
        }
    }
}

@Composable
fun SetupScreen(initial: List<String>, onTheme: () -> Unit, onStart: (List<String>) -> Unit) {
    var names by remember { mutableStateOf(if (initial.size >= 2) initial else listOf("", "")) }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Phase 10", fontSize = 34.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = onTheme) { Text("Theme") }
        }
        Text("Who's playing?", fontSize = 18.sp)
        names.forEachIndexed { i, n ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = n,
                    onValueChange = { v -> names = names.toMutableList().also { it[i] = v } },
                    label = { Text("Player ${i + 1}") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                if (names.size > 2) {
                    TextButton(onClick = { names = names.toMutableList().also { it.removeAt(i) } }) { Text("Remove") }
                }
            }
        }
        if (names.size < 6) {
            OutlinedButton(onClick = { names = names + "" }) { Text("+ Add player") }
        }
        Button(
            onClick = { onStart(names.mapIndexed { i, n -> n.trim().ifEmpty { "Player ${i + 1}" } }) },
            colors = ButtonDefaults.buttonColors(containerColor = LocalAppTheme.current.accent, contentColor = LocalAppTheme.current.onAccent),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Start game", fontSize = 18.sp) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(game: Game, change: (Game) -> Unit, onTheme: () -> Unit, onNewGame: () -> Unit) {
    var showScore by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showPhases by remember { mutableStateOf(false) }
    var confirmNew by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Player?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Phase 10 — Round ${game.rounds.size + 1}") },
                actions = {
                    TextButton(onClick = { showPhases = true }) { Text("Phases") }
                    Box {
                        TextButton(onClick = { menu = true }) { Text("⋮", fontSize = 22.sp) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Round history") }, onClick = { menu = false; showHistory = true })
                            DropdownMenuItem(
                                text = { Text("Undo last round") },
                                enabled = game.rounds.isNotEmpty(),
                                onClick = { menu = false; change(game.copy(rounds = game.rounds.dropLast(1))) },
                            )
                            DropdownMenuItem(text = { Text("Color theme") }, onClick = { menu = false; onTheme() })
                            DropdownMenuItem(text = { Text("New game") }, onClick = { menu = false; confirmNew = true })
                        }
                    }
                },
            )
        },
        bottomBar = {
            Button(
                onClick = { showScore = true },
                colors = ButtonDefaults.buttonColors(containerColor = LocalAppTheme.current.accent, contentColor = LocalAppTheme.current.onAccent),
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 8.dp).height(52.dp),
            ) { Text("Score round", fontSize = 18.sp) }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().padding(12.dp, 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (game.isOver) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Text(
                        "Game over! Winner: " + game.winners().joinToString(" & ") { it.name },
                        Modifier.padding(10.dp), fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    )
                }
            }
            val winners = game.winners()
            game.standings().forEach { p ->
                PlayerCard(game, p, isWinner = p in winners, compact = game.players.size > 4,
                    onClick = { editing = p }, modifier = Modifier.weight(1f))
            }
        }
    }

    editing?.let { p ->
        EditPlayerDialog(game, p, onDismiss = { editing = null }) { name, phase ->
            change(game.rename(p.id, name).withPhase(p.id, phase)); editing = null
        }
    }
    if (showScore) ScoreDialog(game, onDismiss = { showScore = false }) { round ->
        change(game.copy(rounds = game.rounds + round)); showScore = false
    }
    if (showHistory) HistoryDialog(game) { showHistory = false }
    if (showPhases) PhasesDialog { showPhases = false }
    if (confirmNew) AlertDialog(
        onDismissRequest = { confirmNew = false },
        title = { Text("Start a new game?") },
        text = { Text("The current scores will be cleared.") },
        confirmButton = { TextButton(onClick = { confirmNew = false; onNewGame() }) { Text("New game") } },
        dismissButton = { TextButton(onClick = { confirmNew = false }) { Text("Cancel") } },
    )
}

@Composable
fun PlayerCard(game: Game, p: Player, isWinner: Boolean, compact: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val done = game.phasesDone(p.id)
    val finished = game.finished(p.id)
    val circle = if (compact) 46.dp else 64.dp
    Card(
        modifier.fillMaxWidth().clip(CardDefaults.shape).clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isWinner) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = if (compact) 4.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(p.name, fontSize = if (compact) 18.sp else 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(
                    if (finished) "All 10 phases complete" else PHASES[game.currentPhase(p.id) - 1],
                    fontSize = 14.sp, maxLines = 1,
                )
                LinearProgressIndicator(progress = { done / 10f }, modifier = Modifier.fillMaxWidth(0.8f))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(start = 12.dp)) {
                Box(
                    Modifier.size(circle).background(LocalAppTheme.current.accent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (finished) "✓" else "${game.currentPhase(p.id)}",
                        fontSize = if (compact) 24.sp else 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = LocalAppTheme.current.onAccent,
                    )
                }
                Text("${game.score(p.id)} pts", fontSize = if (compact) 15.sp else 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ScoreDialog(game: Game, onDismiss: () -> Unit, onSave: (Round) -> Unit) {
    val points = remember { mutableStateMapOf<Long, String>() }
    val completed = remember { mutableStateMapOf<Long, Boolean>() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Score round ${game.rounds.size + 1}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Enter the points left in each hand (0 for whoever went out) and tick who made their phase.", fontSize = 13.sp)
                game.players.forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = completed[p.id] == true,
                                    enabled = !game.finished(p.id),
                                    onCheckedChange = { completed[p.id] = it },
                                )
                                Text(
                                    if (game.finished(p.id)) "Done" else "Phase ${game.currentPhase(p.id)}",
                                    fontSize = 13.sp,
                                )
                            }
                        }
                        OutlinedTextField(
                            value = points[p.id] ?: "",
                            onValueChange = { v -> points[p.id] = v.filter(Char::isDigit).take(4) },
                            label = { Text("Pts") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(100.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    Round(
                        points = game.players.associate { it.id to (points[it.id]?.toIntOrNull() ?: 0) },
                        completed = game.players.filter { completed[it.id] == true && !game.finished(it.id) }.map { it.id }.toSet(),
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun HistoryDialog(game: Game, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Round history") },
        text = {
            if (game.rounds.isEmpty()) Text("No rounds scored yet.")
            else Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                game.rounds.forEachIndexed { i, r ->
                    Column {
                        Text("Round ${i + 1}", fontWeight = FontWeight.Bold)
                        game.players.forEach { p ->
                            val mark = if (p.id in r.completed) "  ✓ phase" else ""
                            Text("${p.name}: +${r.points[p.id] ?: 0}$mark", fontSize = 14.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun PhasesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("The 10 phases") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PHASES.forEachIndexed { i, s -> Text("${i + 1}.  $s") }
                Spacer(Modifier.height(8.dp))
                Text("Card points: 1–9 = 5, 10–12 = 10, Skip = 15, Wild = 25", fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun EditPlayerDialog(game: Game, p: Player, onDismiss: () -> Unit, onSave: (String, Int) -> Unit) {
    var name by remember { mutableStateOf(p.name) }
    var phase by remember { mutableIntStateOf(game.currentPhase(p.id)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit player") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, label = { Text("Name") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Text("Current phase", fontWeight = FontWeight.Bold)
                Row(
                    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(onClick = { phase = (phase - 1).coerceAtLeast(1) }, enabled = phase > 1) { Text("−", fontSize = 22.sp) }
                    Text("$phase", fontSize = 40.sp, fontWeight = FontWeight.Bold)
                    FilledTonalButton(onClick = { phase = (phase + 1).coerceAtMost(PHASES.size) }, enabled = phase < PHASES.size) { Text("+", fontSize = 22.sp) }
                }
                Text(PHASES[phase - 1], modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name.trim().ifEmpty { p.name }, phase) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
