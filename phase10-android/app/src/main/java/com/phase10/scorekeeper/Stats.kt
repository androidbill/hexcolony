package com.phase10.scorekeeper

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.text.DateFormat
import java.util.Date

private val SERIES = listOf(0xFFE53935, 0xFF1E88E5, 0xFF43A047, 0xFFFB8C00, 0xFF8E24AA, 0xFF00ACC1).map { Color(it) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsDialog(game: Game, history: List<HistoryEntry>, onClearHistory: () -> Unit, onDismiss: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Stats", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
                TabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                    listOf("This game", "Wins", "History").forEachIndexed { i, t ->
                        Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
                    }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (tab) {
                        0 -> ScoreChart(game)
                        1 -> WinsTab(history)
                        else -> HistoryTab(history, onClearHistory)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreChart(game: Game) {
    if (game.rounds.isEmpty()) { Text("Score a round to see the chart."); return }
    val n = game.rounds.size
    val series = game.players.map { p -> (0..n).map { game.scoreAfter(p.id, it) } }
    val maxY = maxOf(10, series.maxOf { it.max() })
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    Text("Total points after each round (max $maxY)", fontSize = 13.sp)
    Canvas(Modifier.fillMaxWidth().height(260.dp)) {
        val pad = 8.dp.toPx()
        val w = size.width - pad * 2; val h = size.height - pad * 2
        for (g in 0..4) {
            val y = pad + h * g / 4f
            drawLine(grid, Offset(pad, y), Offset(pad + w, y), 1.dp.toPx())
        }
        series.forEachIndexed { si, vals ->
            val color = SERIES[si % SERIES.size]
            val path = Path()
            vals.forEachIndexed { i, v ->
                val x = pad + w * i / n.toFloat(); val y = pad + h - h * v / maxY.toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            vals.forEachIndexed { i, v ->
                drawCircle(color, 4.dp.toPx(), Offset(pad + w * i / n.toFloat(), pad + h - h * v / maxY.toFloat()))
            }
        }
    }
    Text("Round 0 → $n", fontSize = 12.sp)
    game.players.forEachIndexed { i, p ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(12.dp).background(SERIES[i % SERIES.size], CircleShape))
            Text(p.name, Modifier.weight(1f))
            Text("${game.score(p.id)} pts", fontWeight = FontWeight.Bold)
        }
    }
    val skips = game.players.associateWith { p -> game.rounds.count { p.id in it.skipped } }.filterValues { it > 0 }
    if (skips.isNotEmpty()) Text("Skipped: " + skips.entries.joinToString { "${it.key.name} ×${it.value}" }, fontSize = 13.sp)
}

@Composable
private fun WinsTab(history: List<HistoryEntry>) {
    if (history.isEmpty()) { Text("Finish a game and it will show up here."); return }
    val names = history.flatMap { h -> h.results.map { it.name } }.distinct()
    val rows = names.map { n ->
        Triple(n, history.count { h -> h.results.any { it.name == n } }, history.count { n in it.winners })
    }.sortedByDescending { it.third }
    Text("${history.size} games played", fontSize = 14.sp)
    rows.forEach { (name, games, wins) ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row {
                Text(name, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Text("$wins wins / $games games")
            }
            Box(Modifier.fillMaxWidth().height(10.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(5.dp))) {
                Box(Modifier.fillMaxWidth(if (games == 0) 0f else wins / games.toFloat()).fillMaxHeight()
                    .background(LocalAppTheme.current.accent, RoundedCornerShape(5.dp)))
            }
        }
    }
}

@Composable
private fun HistoryTab(history: List<HistoryEntry>, onClear: () -> Unit) {
    if (history.isEmpty()) { Text("No finished games yet."); return }
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    history.asReversed().forEach { h ->
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("🏆 " + h.winners.joinToString(" & "), fontWeight = FontWeight.Bold)
                Text("${fmt.format(Date(h.time))} · ${h.rounds} rounds", fontSize = 12.sp)
                h.results.forEach {
                    val where = if (it.phases >= PHASE_COUNT) "finished all 10" else "phase ${it.phases + 1}"
                    Text("${it.name}: $where, ${it.score} pts", fontSize = 14.sp)
                }
            }
        }
    }
    TextButton(onClick = onClear) { Text("Clear stats") }
}
