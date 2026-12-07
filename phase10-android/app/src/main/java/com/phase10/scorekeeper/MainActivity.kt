package com.phase10.scorekeeper

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(applicationContext)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFFC62828))) {
                Surface(Modifier.fillMaxSize()) {
                    var game by remember { mutableStateOf(store.load()) }
                    var setupNames by remember { mutableStateOf(game.players.map { it.name }) }
                    var setup by remember { mutableStateOf(game.players.isEmpty()) }
                    val change: (Game) -> Unit = { game = it; store.save(it) }

                    if (setup) {
                        SetupScreen(
                            initial = setupNames,
                            onStart = { names ->
                                change(Game(names.mapIndexed { i, n -> Player(i + 1L, n) }))
                                setupNames = names
                                setup = false
                            },
                        )
                    } else {
                        GameScreen(game, change, onNewGame = {
                            setupNames = game.players.map { it.name }
                            setup = true
                        })
                    }
                }
            }
        }
    }
}

@Composable
fun SetupScreen(initial: List<String>, onStart: (List<String>) -> Unit) {
    var names by remember { mutableStateOf(if (initial.size >= 2) initial else listOf("", "")) }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Phase 10", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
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
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Start game", fontSize = 18.sp) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(game: Game, change: (Game) -> Unit, onNewGame: () -> Unit) {
    var showScore by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showPhases by remember { mutableStateOf(false) }
    var confirmNew by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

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
                            DropdownMenuItem(text = { Text("New game") }, onClick = { menu = false; confirmNew = true })
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { showScore = true }, containerColor = MaterialTheme.colorScheme.primary,
                contentColor = androidx.compose.ui.graphics.Color.White) {
                Text("Score round", fontSize = 16.sp)
            }
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (game.isOver) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Game over!", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            Text("Winner: " + game.winners().joinToString(" & ") { it.name }, fontSize = 18.sp)
                        }
                    }
                }
            }
            items(game.standings(), key = { it.id }) { p -> PlayerCard(game, p, isWinner = p in game.winners()) }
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
fun PlayerCard(game: Game, p: Player, isWinner: Boolean) {
    val done = game.phasesDone(p.id)
    val finished = game.finished(p.id)
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isWinner) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (finished) "All 10 phases complete" else PHASES[game.currentPhase(p.id) - 1],
                        fontSize = 14.sp,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(72.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (finished) "✓" else "${game.currentPhase(p.id)}",
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            color = androidx.compose.ui.graphics.Color.White,
                        )
                    }
                    Text("${game.score(p.id)} pts", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
            LinearProgressIndicator(progress = { done / 10f }, modifier = Modifier.fillMaxWidth())
            Text("$done / 10 phases done", fontSize = 12.sp)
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
