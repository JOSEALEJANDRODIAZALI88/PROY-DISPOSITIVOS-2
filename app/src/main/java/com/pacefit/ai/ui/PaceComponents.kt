package com.pacefit.ai.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pacefit.ai.ui.components.HeartArtwork
import com.pacefit.ai.ui.theme.PaceColors

private val cardBrush = Brush.linearGradient(listOf(Color(0xFF261A1E), Color(0xFF1A1417)))
private val heroBrush = Brush.linearGradient(listOf(Color(0xFF8D2D35), Color(0xFF4C202A), Color(0xFF28161C)))

@Composable
fun Page(title: String, subtitle: String = "", padding: PaddingValues = PaddingValues(),
         content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(
        listOf(Color(0xFF211116), PaceColors.Background), endY = 650f))
        .padding(padding).imePadding().verticalScroll(rememberScrollState())
        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (title.isNotBlank()) Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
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
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun HeroCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth().background(heroBrush, MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, Color(0xFF8D4145)),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun FeatureLabel(icon: ImageVector, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, tint = PaceColors.Apricot,
            modifier = Modifier.background(Color(0xFF442329), RoundedCornerShape(13.dp)).padding(10.dp).size(24.dp))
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
    val accent = if (error) MaterialTheme.colorScheme.error else PaceColors.Apricot
    Surface(Modifier.fillMaxWidth(), color = if (error) MaterialTheme.colorScheme.errorContainer else Color(0xFF40262C),
        contentColor = if (error) MaterialTheme.colorScheme.onErrorContainer else Color(0xFFF4D3D0),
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
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(icon, null, tint = PaceColors.Apricot,
                modifier = Modifier.background(Color(0xFF442329), RoundedCornerShape(13.dp)).padding(10.dp).size(24.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = PaceColors.Apricot, modifier = Modifier.size(20.dp))
        }
    }
}

/** Single card holding related rows; dividers keep the list readable without duplicating card borders. */
@Composable
fun GroupCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth().background(cardBrush, MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, PaceColors.Outline),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)) {
        Column(content = content)
    }
}

@Composable
fun GroupRow(icon: ImageVector, title: String, subtitle: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(icon, null, tint = PaceColors.Apricot, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = PaceColors.Muted, modifier = Modifier.size(18.dp))
    }
}


@Composable
fun MetricGrid(items: List<Pair<String, String>>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = maxWidth < 320.dp || LocalDensity.current.fontScale > 1.35f
        if (stacked) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items.forEach { (value, label) -> Metric(value, label, Modifier.fillMaxWidth()) }
        } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items.forEach { (value, label) -> Metric(value, label, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun Metric(value: String, label: String, modifier: Modifier) {
    Column(modifier.clip(MaterialTheme.shapes.large).background(cardBrush)
        .padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = PaceColors.Apricot)
        Text(label, style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
    }
}

@Composable
fun ConfirmDialog(title: String, description: String, dismiss: () -> Unit, confirm: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = { Text(description) },
        confirmButton = { TextButton(confirm) { Text("Eliminar", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(dismiss) { Text("Cancelar") } })
}
