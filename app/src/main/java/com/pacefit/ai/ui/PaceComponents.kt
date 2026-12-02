package com.pacefit.ai.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pacefit.ai.ui.components.HeartArtwork
import com.pacefit.ai.ui.theme.PaceColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val cardBrush = Brush.verticalGradient(listOf(PaceColors.SurfaceVariant, PaceColors.Surface))

internal fun Modifier.paceBackground() = drawWithCache {
    val glow = Brush.radialGradient(
        0f to PaceColors.DeepRed,
        .47f to PaceColors.Burgundy,
        1f to PaceColors.Background,
        center = Offset(size.width * .04f, 0f),
        radius = (size.width * .94f).coerceAtLeast(1f),
    )
    onDrawBehind {
        drawRect(PaceColors.Background)
        drawRect(glow)
    }
}

@Composable
fun Page(title: String, subtitle: String = "", padding: PaddingValues = PaddingValues(),
         content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()
        .padding(padding).imePadding().verticalScroll(rememberScrollState())
        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (title.isNotBlank()) Text(title, style = MaterialTheme.typography.headlineSmall)
        if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = PaceColors.Muted)
        content()
    }
}

/** Section heading with an optional trailing action, so groups never compete with the map or the main button. */
@Composable
fun SectionTitle(text: String, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold, color = PaceColors.OnBackground)
        action?.invoke()
    }
}

@Composable
fun SurfaceCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth().background(cardBrush, MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, PaceColors.Outline),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = PaceColors.OnBackground)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun HeroCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).paceBackground(),
        shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, PaceColors.Outline),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = PaceColors.OnBackground)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun FeatureLabel(icon: ImageVector, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, tint = PaceColors.Accent,
             modifier = Modifier.background(PaceColors.Burgundy, RoundedCornerShape(14.dp)).padding(10.dp).size(24.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = PaceColors.OnBackground)
    }
}

@Composable
fun HeroMetric(value: String, label: String) {
    if (LocalDensity.current.fontScale > 1.35f) Column {
        Text(value, style = MaterialTheme.typography.displaySmall)
        Text(label)
        HeartArtwork(Modifier.fillMaxWidth())
    } else Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.displaySmall)
            Text(label)
        }
        HeartArtwork(Modifier.weight(1.2f))
    }
}

@Composable
fun Notice(message: String, error: Boolean = false) {
    val accent = if (error) MaterialTheme.colorScheme.error else PaceColors.Accent
    Surface(Modifier.fillMaxWidth(), color = if (error) MaterialTheme.colorScheme.errorContainer else PaceColors.SurfaceVariant,
        contentColor = if (error) MaterialTheme.colorScheme.onErrorContainer else PaceColors.OnBackground,
        shape = RoundedCornerShape(13.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(accent))
            Row(Modifier.padding(13.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(if (error) Icons.Default.ErrorOutline else Icons.Default.Info, null,
                    tint = accent, modifier = Modifier.size(20.dp))
                Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun MenuCard(icon: ImageVector, title: String, subtitle: String, action: () -> Unit) {
    Card(onClick = action, Modifier.fillMaxWidth().background(cardBrush, MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, PaceColors.Outline),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = PaceColors.OnBackground)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(icon, null, tint = PaceColors.Accent,
                 modifier = Modifier.background(PaceColors.Burgundy, RoundedCornerShape(14.dp)).padding(10.dp).size(24.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = PaceColors.Muted, modifier = Modifier.size(20.dp))
        }
    }
}

/** Single card holding related rows; dividers keep the list readable without duplicating card borders. */
@Composable
fun GroupCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth().background(cardBrush, MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, PaceColors.Outline),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = PaceColors.OnBackground)) {
        Column(content = content)
    }
}

@Composable
fun GroupRow(icon: ImageVector, title: String, subtitle: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(icon, null, tint = PaceColors.Accent, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = PaceColors.Muted, modifier = Modifier.size(18.dp))
    }
}


@Composable
fun MetricGrid(items: List<Pair<String, String>>, highlightFirst: Boolean = false) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = maxWidth < 320.dp || LocalDensity.current.fontScale > 1.35f
        if (stacked) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items.forEachIndexed { index, (value, label) ->
                Metric(value, label, Modifier.fillMaxWidth(), highlightFirst && index == 0)
            }
        } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items.forEachIndexed { index, (value, label) ->
                Metric(value, label, Modifier.weight(1f), highlightFirst && index == 0)
            }
        }
    }
}

@Composable
private fun Metric(value: String, label: String, modifier: Modifier, highlighted: Boolean) {
    Column(modifier.background(if (highlighted) PaceColors.LightSurface else PaceColors.Surface,
        MaterialTheme.shapes.large)
        .padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(value, style = MaterialTheme.typography.displaySmall,
            color = if (highlighted) PaceColors.Background else PaceColors.OnBackground)
        if (highlighted) Spacer(Modifier.width(22.dp).height(2.dp).background(PaceColors.Red))
        Text(label, style = MaterialTheme.typography.bodySmall,
            color = if (highlighted) PaceColors.SurfaceVariant else PaceColors.Muted)
    }
}

internal fun historyDay(time: Long): LocalDate = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate()

private val shortMonth = DateTimeFormatter.ofPattern("MMM", Locale.forLanguageTag("es"))
private val spokenDay = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es"))

@Composable
internal fun HistoryDates(days: List<LocalDate>, selected: LocalDate?, choose: (LocalDate?) -> Unit) {
    if (days.isEmpty()) return
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (listOf(null) + days).forEach { day ->
            val active = selected == day
            val textColor = if (active) PaceColors.Background else PaceColors.OnBackground
            Column(Modifier.widthIn(min = 52.dp).heightIn(min = 52.dp).clip(CircleShape)
                .background(if (active) PaceColors.LightSurface else PaceColors.Surface)
                .selectable(active, role = Role.Tab, onClick = { choose(day) })
                .semantics { contentDescription = day?.format(spokenDay) ?: "Todas las fechas" }
                .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(day?.dayOfMonth?.toString() ?: "Todas", style = MaterialTheme.typography.labelMedium, color = textColor)
                if (day != null) Text(day.format(shortMonth), style = MaterialTheme.typography.labelSmall, color = textColor)
            }
        }
    }
}

@Composable
fun ConfirmDialog(title: String, description: String, dismiss: () -> Unit, confirm: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = { Text(description) },
        confirmButton = { TextButton(confirm) { Text("Eliminar", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(dismiss) { Text("Cancelar") } })
}
