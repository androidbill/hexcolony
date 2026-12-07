package com.phase10.scorekeeper

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * [accent] is the bright brand color used for the phase circle and big buttons (with [onAccent] on top).
 * The color scheme's primary is a text-safe variant of it (differs only for Gold Rush light).
 */
class AppTheme(
    val name: String,
    val dark: Boolean,
    val accent: Color,
    val onAccent: Color,
    val scheme: ColorScheme,
    /** Bottom color of the screen's background gradient. */
    val bgEnd: Color = Color.Unspecified,
)

private fun c(v: Long) = Color(0xFF000000 or v)

private fun light(
    primary: Long, onPrimary: Long, container: Long, onContainer: Long,
    bg: Long, variant: Long, win: Long, onWin: Long,
) = lightColorScheme(
    primary = c(primary), onPrimary = c(onPrimary),
    primaryContainer = c(container), onPrimaryContainer = c(onContainer),
    secondary = c(primary), tertiaryContainer = c(win), onTertiaryContainer = c(onWin),
    background = c(bg), onBackground = c(0x1C1B1B), surface = c(bg), onSurface = c(0x1C1B1B),
    surfaceVariant = c(variant), onSurfaceVariant = c(0x2E2B2B),
    surfaceContainer = c(bg), surfaceContainerHigh = c(bg), surfaceContainerHighest = c(variant),
    outline = c(0x7A7474),
)

private fun dark(
    primary: Long, onPrimary: Long, container: Long, onContainer: Long,
    bg: Long, variant: Long, win: Long, onWin: Long, surf: Long,
) = darkColorScheme(
    primary = c(primary), onPrimary = c(onPrimary),
    primaryContainer = c(container), onPrimaryContainer = c(onContainer),
    secondary = c(primary), tertiaryContainer = c(win), onTertiaryContainer = c(onWin),
    background = c(bg), onBackground = c(0xEDE8E8), surface = c(bg), onSurface = c(0xEDE8E8),
    surfaceVariant = c(variant), onSurfaceVariant = c(0xE3DDDD),
    surfaceContainer = c(surf), surfaceContainerHigh = c(surf), surfaceContainerHighest = c(variant),
    outline = c(0x9A9393),
)

val THEMES: List<AppTheme> = listOf(
    // Light
    AppTheme("Gold Rush", false, c(0xFFC107), c(0x1F1600),
        light(0x8A6500, 0xFFFFFF, 0xFFE69A, 0x3B2A00, 0xFFFBF0, 0xFFF0C4, 0xBFE8C3, 0x0B2A10)),
    AppTheme("Crimson Pulse", false, c(0xC62828), c(0xFFFFFF),
        light(0xC62828, 0xFFFFFF, 0xFFDAD6, 0x410004, 0xFFF8F7, 0xF7DDDA, 0xBFE8C3, 0x0B2A10)),
    AppTheme("Ocean Drift", false, c(0x1565C0), c(0xFFFFFF),
        light(0x1565C0, 0xFFFFFF, 0xD3E4FF, 0x001C3A, 0xF8FAFF, 0xDCE6F5, 0xBFE8C3, 0x0B2A10)),
    AppTheme("Emerald Glow", false, c(0x2E7D32), c(0xFFFFFF),
        light(0x2E7D32, 0xFFFFFF, 0xC8F0CB, 0x00210A, 0xF7FBF6, 0xDDEBDC, 0xFFE69A, 0x3B2A00)),
    // Dark
    AppTheme("Gold Rush", true, c(0xFFC928), c(0x2B1F00),
        dark(0xFFC928, 0x2B1F00, 0x5A4300, 0xFFE69A, 0x15120A, 0x3A3320, 0x1F5A2A, 0xC8F0CB, 0x211D12)),
    AppTheme("Crimson Pulse", true, c(0xFF5A5F), c(0x3A0005),
        dark(0xFF5A5F, 0x3A0005, 0x7A1018, 0xFFDAD6, 0x180F10, 0x3D2A2B, 0x1F5A2A, 0xC8F0CB, 0x241A1B)),
    AppTheme("Ocean Drift", true, c(0x64B5F6), c(0x00243F),
        dark(0x64B5F6, 0x00243F, 0x0D4A82, 0xD3E4FF, 0x0E1319, 0x27333F, 0x1F5A2A, 0xC8F0CB, 0x182029)),
    AppTheme("Emerald Glow", true, c(0x66D36E), c(0x002A08),
        dark(0x66D36E, 0x002A08, 0x1B5E20, 0xC8F0CB, 0x0D140D, 0x263326, 0x5A4300, 0xFFE69A, 0x172117)),
    // Special
    AppTheme("Sunset", false, c(0xFF7A45), c(0x2B0F00),
        light(0xC2410C, 0xFFFFFF, 0xFFD9C7, 0x3A1200, 0xFFF6F0, 0xFFE3D6, 0xBFE8C3, 0x0B2A10), bgEnd = c(0xFFD6E4)),
    AppTheme("Aurora", true, c(0x5EEAD4), c(0x00302A),
        dark(0x5EEAD4, 0x00302A, 0x0F5E55, 0xB8FFF4, 0x0B1220, 0x1F2A44, 0x3B2A7A, 0xE5DBFF, 0x141C30), bgEnd = c(0x2A1250)),
    AppTheme("Midnight Neon", true, c(0xFF3DCB), c(0x2B001F),
        dark(0xFF6FD8, 0x2B001F, 0x7A0F5E, 0xFFD8F2, 0x0A0A12, 0x241632, 0x0F5C5C, 0xC8FFFB, 0x171022), bgEnd = c(0x2B0A3D)),
    AppTheme("OLED Black", true, c(0x00E5FF), c(0x00262B),
        dark(0x00E5FF, 0x00262B, 0x004D57, 0xB2F5FF, 0x000000, 0x1A1A1A, 0x1F5A2A, 0xC8F0CB, 0x0D0D0D), bgEnd = c(0x000000)),
)

/** Bottom of the background gradient: explicit, or a faint wash of the accent. */
val AppTheme.gradientEnd: Color
    get() = if (bgEnd != Color.Unspecified) bgEnd else androidx.compose.ui.graphics.lerp(scheme.background, accent, if (dark) 0.10f else 0.14f)

/** Maps the stored choice to the theme actually shown (the first 8 can follow the phone's light/dark mode). */
fun resolveTheme(idx: Int, follow: Boolean, systemDark: Boolean): Int =
    if (follow && idx < 8) (idx % 4) + (if (systemDark) 4 else 0) else idx

val LocalAppTheme = compositionLocalOf { THEMES[1] }

@Composable
fun ThemeDialog(selected: Int, follow: Boolean, onPick: (Int) -> Unit, onFollow: (Boolean) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Color theme") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Follow my phone's light / dark setting", Modifier.weight(1f), fontSize = 14.sp)
                    Switch(checked = follow, onCheckedChange = onFollow)
                }
                listOf("Light" to 0..3, "Dark" to 4..7, "Special" to 8..11).forEach { (label, range) ->
                    Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        range.forEach { i ->
                            val t = THEMES[i]
                            Column(
                                Modifier.width(62.dp).clip(MaterialTheme.shapes.small).clickable { onPick(i) }.padding(2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    Modifier.size(48.dp)
                                        .clip(CircleShape)
                                        .background(Brush.verticalGradient(listOf(t.scheme.background, t.gradientEnd)))
                                        .border(if (i == selected) 4.dp else 1.dp,
                                            if (i == selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                            CircleShape)
                                        .padding(10.dp)
                                        .background(t.accent, CircleShape),
                                )
                                Text(t.name, fontSize = 11.sp, maxLines = 2, lineHeight = 13.sp,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}
