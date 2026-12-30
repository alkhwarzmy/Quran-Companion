package org.qurancompanion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ink = Color(0xFF102D51)
private val blue = Color(0xFF1055B5)
private val mist = Color(0xFFE1EFFF)
internal val ocean = lightColorScheme(
    primary = blue, onPrimary = Color.White, primaryContainer = mist, onPrimaryContainer = ink,
    secondary = Color(0xFF255C86), secondaryContainer = mist, onSecondaryContainer = blue,
    background = Color(0xFFF2F7FE), onBackground = ink,
    surface = Color.White, onSurface = ink, surfaceTint = Color.Transparent,
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFEAF3FF), onSurfaceVariant = Color(0xFF435C78),
    outline = Color(0xFF718BAA), outlineVariant = Color(0xFFD1E2F6)
)

@Composable
internal fun BlueBanner(title: String, subtitle: String, icon: Int) {
    Row(Modifier.fillMaxWidth().background(
        Brush.linearGradient(listOf(Color(0xFF0878BC), blue, Color(0xFF092D69))),
        RoundedCornerShape(22.dp)
    ).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 32.sp)
            Text(subtitle, color = Color.White, style = MaterialTheme.typography.bodyMedium)
        }
        Icon(painterResource(icon), null, tint = Color.White, modifier = Modifier
            .padding(start = 8.dp).background(Color.White.copy(alpha = .15f), RoundedCornerShape(16.dp))
            .padding(12.dp).size(28.dp))
    }
}

internal enum class Section(val label: String, val icon: Int) {
    Read("المصحف", R.drawable.book),
    Record("التسجيل", R.drawable.mic),
    Review("المراجعة", R.drawable.review)
}

@Composable
internal fun Sections(current: Section, select: (Section) -> Unit) {
    NavigationBar(containerColor = Color.White) {
        Section.entries.forEach { page ->
            NavigationBarItem(selected = page == current, onClick = { select(page) },
                icon = { Icon(painterResource(page.icon), null) },
                label = { Text(page.label, fontWeight = FontWeight.Bold) })
        }
    }
}

@Composable
internal fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        color = Color.White, shadowElevation = 1.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}
