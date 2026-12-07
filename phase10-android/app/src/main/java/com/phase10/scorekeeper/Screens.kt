package com.phase10.scorekeeper

import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

val NumFont = FontFamily(Typeface.create("sans-serif-rounded", Typeface.BOLD))

@Composable
fun SetupScreen(initial: List<String>, onTheme: () -> Unit, onStart: (List<String>) -> Unit) {
    var names by remember { mutableStateOf(if (initial.size >= 2) initial else listOf("", "")) }
    val theme = LocalAppTheme.current
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Phase 10", fontSize = 40.sp, fontFamily = NumFont, fontWeight = FontWeight.Black)
                Text("Scorekeeper", fontSize = 16.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = onTheme) { Text("Theme") }
        }
        Spacer(Modifier.height(8.dp))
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
        if (names.size < 6) OutlinedButton(onClick = { names = names + "" }) { Text("+ Add player") }
        Button(
            onClick = { onStart(names.mapIndexed { i, n -> n.trim().ifEmpty { "Player ${i + 1}" } }) },
            colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("Start game", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(
    game: Game,
    history: List<HistoryEntry>,
    fb: Feedback,
    change: (Game) -> Unit,
    onRecord: (HistoryEntry) -> Unit,
    onUnrecord: () -> Unit,
    onClearHistory: () -> Unit,
    onTheme: () -> Unit,
    onSettings: () -> Unit,
    onNewGame: () -> Unit,
) {
    val context = LocalContext.current
    val theme = LocalAppTheme.current
    var showScore by remember { mutableStateOf(false) }
    var showRounds by remember { mutableStateOf(false) }
    var showPhases by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }
    var confirmNew by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Player?>(null) }
    // Don't replay the celebration when reopening an already-finished game.
    var dismissed by remember { mutableStateOf(game.isOver) }
    val celebrate = game.isOver && !dismissed

    LaunchedEffect(game.isOver) {
        if (game.isOver && !game.recorded) { onRecord(game.summary()); change(game.copy(recorded = true)) }
        else if (!game.isOver && game.recorded) { onUnrecord(); change(game.copy(recorded = false)) }
        if (!game.isOver) dismissed = false
    }
    LaunchedEffect(celebrate) { if (celebrate) fb.fanfare() }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("Round ${game.rounds.size + 1}", fontFamily = NumFont, fontWeight = FontWeight.Black, fontSize = 22.sp) },
                actions = {
                    TextButton(onClick = { showPhases = true }) { Text("Phases") }
                    TextButton(onClick = { showStats = true }) { Text("Stats") }
                    Box {
                        TextButton(onClick = { menu = true }) { Text("⋮", fontSize = 22.sp) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            if (game.isOver) DropdownMenuItem(text = { Text("🏆 Final results") }, onClick = { menu = false; dismissed = false })
                            DropdownMenuItem(text = { Text("Round history") }, onClick = { menu = false; showRounds = true })
                            DropdownMenuItem(
                                text = { Text("Undo last round") }, enabled = game.rounds.isNotEmpty(),
                                onClick = { menu = false; change(game.copy(rounds = game.rounds.dropLast(1))) },
                            )
                            DropdownMenuItem(text = { Text("Share as image") }, onClick = { menu = false; shareImage(context, game, theme) })
                            DropdownMenuItem(text = { Text("Share as text") }, onClick = { menu = false; shareText(context, game) })
                            DropdownMenuItem(text = { Text("Color theme") }, onClick = { menu = false; onTheme() })
                            DropdownMenuItem(text = { Text("Settings & backup") }, onClick = { menu = false; onSettings() })
                            DropdownMenuItem(text = { Text("New game") }, onClick = { menu = false; confirmNew = true })
                        }
                    }
                },
            )
        },
        bottomBar = {
            Button(
                onClick = { showScore = true },
                colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 8.dp).height(54.dp),
            ) { Text("Score round", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        },
    ) { pad ->
        Board(game, fb, onEdit = { editing = it }, modifier = Modifier.padding(pad).padding(12.dp, 4.dp))
    }

    editing?.let { p ->
        EditPlayerDialog(game, p, onDismiss = { editing = null }, onDealer = { change(game.withDealer(p.id)); editing = null }) { name, phase ->
            change(game.rename(p.id, name).withPhase(p.id, phase)); editing = null
        }
    }
    if (showScore) ScoreDialog(game, onDismiss = { showScore = false }) { round ->
        fb.success(); change(game.copy(rounds = game.rounds + round)); showScore = false
    }
    if (showRounds) RoundsDialog(game) { showRounds = false }
    if (showPhases) PhasesDialog(game, onSave = { change(game.copy(phases = it)) }) { showPhases = false }
    if (showStats) StatsDialog(game, history, onClearHistory) { showStats = false }
    if (celebrate) CelebrationDialog(
        game, onDismiss = { dismissed = true },
        onRematch = { dismissed = false; change(game.rematch()) },
        onImage = { shareImage(context, game, theme) },
    )
    if (confirmNew) AlertDialog(
        onDismissRequest = { confirmNew = false },
        title = { Text("Start a new game?") },
        text = { Text("The current scores will be cleared. Finished games stay in your stats.") },
        confirmButton = { TextButton(onClick = { confirmNew = false; onNewGame() }) { Text("New game") } },
        dismissButton = { TextButton(onClick = { confirmNew = false }) { Text("Cancel") } },
    )
}

/** Cards are laid out by hand so they slide to their new rank; two columns in landscape / on tablets. */
@Composable
fun Board(game: Game, fb: Feedback, onEdit: (Player) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val n = game.players.size.coerceAtLeast(1)
        val gap = 8.dp
        val cols = if (maxWidth > maxHeight && n > 1) 2 else 1
        val rows = (n + cols - 1) / cols
        val cw = (maxWidth - gap * (cols - 1)) / cols
        val ch = (maxHeight - gap * (rows - 1)) / rows
        val order = game.standings()
        game.players.forEach { p ->
            key(p.id) {
                val rank = order.indexOf(p)
                val x by animateDpAsState((cw + gap) * (rank % cols), spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow), label = "x")
                val y by animateDpAsState((ch + gap) * (rank / cols), spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow), label = "y")
                PlayerCard(game, p, rank, ch, fb, onClick = { onEdit(p) }, modifier = Modifier.offset(x, y).size(cw, ch))
            }
        }
    }
}

@Composable
fun PlayerCard(game: Game, p: Player, rank: Int, h: Dp, fb: Feedback, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val theme = LocalAppTheme.current
    val cs = MaterialTheme.colorScheme
    val done = game.phasesDone(p.id)
    val finished = game.finished(p.id)
    val phase = game.currentPhase(p.id)
    val isWinner = p in game.winners()
    val leader = rank == 0 && game.rounds.isNotEmpty() && game.players.size > 1
    val compact = h < 100.dp
    val circle = if (h < 100.dp) 44.dp else if (h < 130.dp) 54.dp else 66.dp

    val score by animateIntAsState(game.score(p.id), tween(800), label = "score")
    val progress by animateFloatAsState(done / PHASE_COUNT.toFloat(), tween(800), label = "progress")
    val pop = remember { Animatable(1f) }
    var prev by remember { mutableIntStateOf(phase) }
    LaunchedEffect(phase) {
        if (phase != prev) {
            prev = phase
            fb.tick()
            pop.animateTo(1.35f, tween(120))
            pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
        }
    }

    val base = if (isWinner) cs.tertiaryContainer else cs.surfaceVariant
    val fg = if (isWinner) cs.onTertiaryContainer else cs.onSurfaceVariant
    val brush = Brush.horizontalGradient(listOf(base, lerp(base, theme.accent, 0.24f)))

    Box(
        modifier.clip(RoundedCornerShape(24.dp)).background(brush).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = if (compact) 4.dp else 8.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides fg) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (leader) Text("👑", fontSize = if (compact) 16.sp else 20.sp)
                        Text(p.name, fontSize = if (compact) 18.sp else 22.sp, fontWeight = FontWeight.Black, fontFamily = NumFont, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                        if (game.dealer()?.id == p.id) {
                            Box(Modifier.size(20.dp).background(theme.accent, CircleShape), contentAlignment = Alignment.Center) {
                                Text("D", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = theme.onAccent)
                            }
                        }
                    }
                    Text(if (finished) "All 10 phases complete" else game.phases[phase - 1], fontSize = 14.sp, maxLines = 1)
                    PhaseDots(done, finished, compact, theme.accent, fg)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(start = 12.dp)) {
                    Box(Modifier.size(circle + 12.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val stroke = 4.dp.toPx()
                            val inset = stroke / 2
                            val arc = Size(size.width - stroke, size.height - stroke)
                            drawArc(fg.copy(alpha = 0.18f), 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
                            drawArc(theme.accent, -90f, 360f * progress, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
                        }
                        Box(Modifier.size(circle).scale(pop.value).background(theme.accent, CircleShape), contentAlignment = Alignment.Center) {
                            Text(
                                if (finished) "✓" else "$phase",
                                fontSize = if (circle < 50.dp) 22.sp else if (circle < 60.dp) 26.sp else 32.sp,
                                fontFamily = NumFont, fontWeight = FontWeight.Black, color = theme.onAccent,
                            )
                        }
                    }
                    Text("$score pts", fontSize = if (compact) 15.sp else 18.sp, fontFamily = NumFont, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PhaseDots(done: Int, finished: Boolean, compact: Boolean, accent: Color, fg: Color) {
    val d = if (compact) 7.dp else 9.dp
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(PHASE_COUNT) { i ->
            val m = Modifier.size(d).clip(CircleShape)
            Box(
                when {
                    i < done -> m.background(accent)
                    i == done && !finished -> m.border(1.5.dp, accent, CircleShape)
                    else -> m.background(fg.copy(alpha = 0.2f))
                },
            )
        }
    }
}

@Composable
fun CelebrationDialog(game: Game, onDismiss: () -> Unit, onRematch: () -> Unit, onImage: () -> Unit) {
    val theme = LocalAppTheme.current
    val colors = listOf(theme.accent, Color(0xFFE53935), Color(0xFF1E88E5), Color(0xFF43A047), Color(0xFFFFC107), Color(0xFFAB47BC))
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
            Confetti(colors, Modifier.fillMaxSize())
            Card(
                Modifier.padding(24.dp).fillMaxWidth().widthIn(max = 420.dp),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("🏆", fontSize = 64.sp)
                    Text(game.winners().joinToString(" & ") { it.name }, fontSize = 30.sp, fontFamily = NumFont, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                    Text(if (game.winners().size > 1) "win it all!" else "wins the game!", fontSize = 16.sp)
                    Spacer(Modifier.height(4.dp))
                    game.standings().forEachIndexed { i, p ->
                        Row(Modifier.fillMaxWidth()) {
                            Text("${listOf("🥇", "🥈", "🥉").getOrElse(i) { "${i + 1}." }}  ${p.name}", Modifier.weight(1f))
                            Text("${game.score(p.id)} pts", fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = onRematch, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent),
                    ) { Text("Rematch", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = onImage) { Text("Share") }
                        TextButton(onClick = onDismiss) { Text("Close") }
                    }
                }
            }
        }
    }
}

@Composable
fun ScoreDialog(game: Game, onDismiss: () -> Unit, onSave: (Round) -> Unit) {
    val points = remember { mutableStateMapOf<Long, String>() }
    val completed = remember { mutableStateMapOf<Long, Boolean>() }
    val skipped = remember { mutableStateMapOf<Long, Boolean>() }
    fun add(id: Long, v: Int) { points[id] = (((points[id]?.toIntOrNull() ?: 0) + v).coerceAtMost(9999)).toString() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Score round ${game.rounds.size + 1}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Tap card chips to add up each hand. \"Went out\" sets 0 points and ticks the phase.", fontSize = 13.sp)
                game.players.forEach { p ->
                    val fin = game.finished(p.id)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.name + if (game.dealer()?.id == p.id) "  (dealer)" else "", fontWeight = FontWeight.Bold)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = completed[p.id] == true, enabled = !fin, onCheckedChange = { completed[p.id] = it })
                                    Text(if (fin) "Done" else "Phase ${game.currentPhase(p.id)}", fontSize = 13.sp)
                                }
                            }
                            OutlinedTextField(
                                value = points[p.id] ?: "",
                                onValueChange = { v -> points[p.id] = v.filter(Char::isDigit).take(4) },
                                label = { Text("Pts") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.width(96.dp),
                            )
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AssistChip(onClick = { points[p.id] = "0"; if (!fin) completed[p.id] = true }, label = { Text("Went out") })
                            listOf(5, 10, 15, 25).forEach { v -> AssistChip(onClick = { add(p.id, v) }, label = { Text("+$v") }) }
                            AssistChip(onClick = { points[p.id] = "" }, label = { Text("Clear") })
                            FilterChip(selected = skipped[p.id] == true, onClick = { skipped[p.id] = skipped[p.id] != true }, label = { Text("Skipped") })
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(Round(
                    points = game.players.associate { it.id to (points[it.id]?.toIntOrNull() ?: 0) },
                    completed = game.players.filter { completed[it.id] == true && !game.finished(it.id) }.map { it.id }.toSet(),
                    skipped = game.players.filter { skipped[it.id] == true }.map { it.id }.toSet(),
                ))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun RoundsDialog(game: Game, onDismiss: () -> Unit) {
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
                            val marks = (if (p.id in r.completed) "  ✓ phase" else "") + (if (p.id in r.skipped) "  ⏭ skipped" else "")
                            Text("${p.name}: +${r.points[p.id] ?: 0}$marks", fontSize = 14.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun PhasesDialog(game: Game, onSave: (List<String>) -> Unit, onDismiss: () -> Unit) {
    var edit by remember { mutableStateOf(false) }
    val texts = remember { mutableStateListOf(*game.phases.toTypedArray()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (edit) "Edit phases" else "The 10 phases") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (edit) {
                    texts.forEachIndexed { i, s ->
                        OutlinedTextField(s, { texts[i] = it }, label = { Text("Phase ${i + 1}") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    TextButton(onClick = { STANDARD_PHASES.forEachIndexed { i, s -> texts[i] = s } }) { Text("Reset to standard") }
                } else {
                    game.phases.forEachIndexed { i, s -> Text("${i + 1}.  $s") }
                    Spacer(Modifier.height(8.dp))
                    Text("Card points: 1–9 = 5, 10–12 = 10, Skip = 15, Wild = 25", fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            if (edit) TextButton(onClick = { onSave(texts.mapIndexed { i, s -> s.trim().ifEmpty { STANDARD_PHASES[i] } }); onDismiss() }) { Text("Save") }
            else TextButton(onClick = onDismiss) { Text("Close") }
        },
        dismissButton = { if (!edit) TextButton(onClick = { edit = true }) { Text("Edit") } else TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun EditPlayerDialog(game: Game, p: Player, onDismiss: () -> Unit, onDealer: () -> Unit, onSave: (String, Int) -> Unit) {
    var name by remember { mutableStateOf(p.name) }
    var phase by remember { mutableIntStateOf(game.currentPhase(p.id)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit player") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Current phase", fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(onClick = { phase = (phase - 1).coerceAtLeast(1) }, enabled = phase > 1) { Text("−", fontSize = 22.sp) }
                    Text("$phase", fontSize = 40.sp, fontFamily = NumFont, fontWeight = FontWeight.Black)
                    FilledTonalButton(onClick = { phase = (phase + 1).coerceAtMost(PHASE_COUNT) }, enabled = phase < PHASE_COUNT) { Text("+", fontSize = 22.sp) }
                }
                Text(game.phases[phase - 1], modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                OutlinedButton(onClick = onDealer, modifier = Modifier.fillMaxWidth(), enabled = game.dealer()?.id != p.id) {
                    Text(if (game.dealer()?.id == p.id) "Dealing this round" else "Make dealer this round")
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name.trim().ifEmpty { p.name }, phase) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun SettingsDialog(
    s: Settings, onChange: (Settings) -> Unit,
    onExport: () -> Unit, onImport: () -> Unit, onDismiss: () -> Unit,
) {
    @Composable
    fun row(label: String, v: Boolean, set: (Boolean) -> Unit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f)); Switch(checked = v, onCheckedChange = set)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                row("Sound effects", s.sound) { onChange(s.copy(sound = it)) }
                row("Haptic feedback", s.haptics) { onChange(s.copy(haptics = it)) }
                row("Keep screen on during play", s.keepAwake) { onChange(s.copy(keepAwake = it)) }
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Text("Backup", fontWeight = FontWeight.Bold)
                Text("Save the current game and your stats to a file, or restore one.", fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onExport) { Text("Export") }
                    OutlinedButton(onClick = onImport) { Text("Import") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}
