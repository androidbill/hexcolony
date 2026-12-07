package com.phase10.scorekeeper

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Haptics and simple tones, switchable from Settings. */
class Feedback(private val haptic: HapticFeedback) {
    var settings: Settings = Settings()
    private val handler = Handler(Looper.getMainLooper())
    private val tone: ToneGenerator? = try { ToneGenerator(AudioManager.STREAM_MUSIC, 55) } catch (e: Exception) { null }

    private fun beep(type: Int, ms: Int, delay: Long = 0) {
        if (!settings.sound) return
        handler.postDelayed({ try { tone?.startTone(type, ms) } catch (_: Exception) {} }, delay)
    }

    fun tick() {
        if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        beep(ToneGenerator.TONE_PROP_BEEP, 60)
    }

    fun success() {
        if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        beep(ToneGenerator.TONE_PROP_ACK, 120)
    }

    fun fanfare() {
        if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        beep(ToneGenerator.TONE_DTMF_1, 120)
        beep(ToneGenerator.TONE_DTMF_5, 120, 160)
        beep(ToneGenerator.TONE_DTMF_9, 260, 320)
    }

    fun release() { handler.removeCallbacksAndMessages(null); tone?.release() }
}

private class Particle(
    val x: Float, val y0: Float, val cycles: Int, val rot: Float, val spins: Int,
    val w: Float, val h: Float, val color: Color,
)

@Composable
fun Confetti(colors: List<Color>, modifier: Modifier = Modifier) {
    val parts = remember {
        List(80) {
            Particle(
                Random.nextFloat(), Random.nextFloat(), 1 + Random.nextInt(3), Random.nextFloat() * 360f,
                Random.nextInt(-2, 3), 6f + Random.nextFloat() * 8f, 10f + Random.nextFloat() * 10f,
                colors[Random.nextInt(colors.size)],
            )
        }
    }
    val t by rememberInfiniteTransition(label = "confetti").animateFloat(
        0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    Canvas(modifier) {
        parts.forEach { p ->
            val y = ((p.y0 + t * p.cycles) % 1f) * (size.height + 40f) - 20f
            val x = (p.x + 0.025f * sin(2.0 * PI * t * p.cycles + p.y0 * 6.0).toFloat()) * size.width
            rotate(p.rot + 360f * p.spins * t, Offset(x, y)) {
                drawRect(p.color, Offset(x - p.w * density / 2, y - p.h * density / 2), Size(p.w * density, p.h * density))
            }
        }
    }
}
