package com.phase10.scorekeeper

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import java.io.File

private fun Game.rankLines(): List<String> = standings().mapIndexed { i, p ->
    val tag = if (finished(p.id)) "finished all 10" else "phase ${currentPhase(p.id)}"
    "${i + 1}. ${p.name} — $tag, ${score(p.id)} pts"
}

fun shareText(context: Context, game: Game) {
    val title = if (game.isOver) "🏆 Phase 10 — ${game.winners().joinToString(" & ") { it.name }} wins!" else "Phase 10 — round ${game.rounds.size + 1}"
    val text = title + "\n" + game.rankLines().joinToString("\n")
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text)
    }, "Share scoreboard"))
}

private fun shareFile(context: Context, file: File, mime: String, chooserTitle: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
        type = mime; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }, chooserTitle))
}

private fun shareDir(context: Context) = File(context.cacheDir, "share").apply { mkdirs() }

fun shareImage(context: Context, game: Game, theme: AppTheme) {
    val rows = game.standings()
    val w = 1080
    val rowH = 170
    val h = 330 + rows.size * rowH + 90
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val cs = theme.scheme
    c.drawColor(cs.background.toArgb())
    paint.shader = android.graphics.LinearGradient(0f, 0f, 0f, h.toFloat(),
        cs.background.toArgb(), theme.gradientEnd.toArgb(), android.graphics.Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint); paint.shader = null

    paint.typeface = Typeface.create("sans-serif-rounded", Typeface.BOLD)
    paint.color = cs.onSurface.toArgb(); paint.textSize = 96f
    c.drawText("Phase 10", 60f, 140f, paint)
    paint.textSize = 52f; paint.color = theme.accent.toArgb().let { if (theme.dark) it else cs.primary.toArgb() }
    c.drawText(if (game.isOver) "🏆 " + game.winners().joinToString(" & ") { it.name } + " wins!" else "After ${game.rounds.size} rounds", 60f, 225f, paint)

    rows.forEachIndexed { i, p ->
        val top = 290f + i * rowH
        paint.color = cs.surfaceVariant.toArgb()
        c.drawRoundRect(40f, top, w - 40f, top + rowH - 22f, 44f, 44f, paint)
        paint.color = theme.accent.toArgb()
        c.drawCircle(130f, top + (rowH - 22f) / 2, 52f, paint)
        paint.color = theme.onAccent.toArgb(); paint.textSize = 60f; paint.textAlign = Paint.Align.CENTER
        c.drawText(if (game.finished(p.id)) "✓" else "${game.currentPhase(p.id)}", 130f, top + (rowH - 22f) / 2 + 21f, paint)
        paint.textAlign = Paint.Align.LEFT
        paint.color = cs.onSurface.toArgb(); paint.textSize = 54f
        c.drawText("${i + 1}. ${p.name}".take(18), 215f, top + 70f, paint)
        paint.typeface = Typeface.create("sans-serif", Typeface.NORMAL); paint.textSize = 36f
        c.drawText(if (game.finished(p.id)) "All 10 phases complete" else game.phases[game.currentPhase(p.id) - 1], 215f, top + 118f, paint)
        paint.typeface = Typeface.create("sans-serif-rounded", Typeface.BOLD); paint.textSize = 64f; paint.textAlign = Paint.Align.RIGHT
        c.drawText("${game.score(p.id)}", w - 90f, top + 92f, paint)
        paint.textAlign = Paint.Align.LEFT
    }
    paint.textSize = 32f; paint.color = cs.onSurface.toArgb(); paint.alpha = 140
    c.drawText("Phase 10 Score", 60f, h - 40f, paint)

    val f = File(shareDir(context), "phase10-scoreboard.png")
    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    shareFile(context, f, "image/png", "Share scoreboard")
}

fun exportBackup(context: Context, game: Game, history: List<HistoryEntry>) {
    val f = File(shareDir(context), "phase10-backup.json")
    f.writeText(Store.backupJson(game, history))
    shareFile(context, f, "application/json", "Save backup")
}
