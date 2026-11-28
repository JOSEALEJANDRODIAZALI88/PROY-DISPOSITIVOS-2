package com.pacefit.ai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pacefit.ai.ui.theme.PaceColors

@Composable
fun PaceButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
               content: @Composable RowScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val brush = Brush.linearGradient(if (enabled) listOf(Color(0xFFFF7A69), Color(0xFFED4B50))
        else listOf(PaceColors.SurfaceVariant, PaceColors.SurfaceVariant))
    Button(onClick, modifier.heightIn(min = 48.dp).background(brush, shape), enabled,
        shape = shape, contentPadding = PaddingValues(horizontal = 18.dp, vertical = 13.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent,
            contentColor = PaceColors.OnCoral, disabledContainerColor = Color.Transparent,
            disabledContentColor = PaceColors.Muted), content = content)
}

@Composable
fun PaceOutlinedButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
                       content: @Composable RowScope.() -> Unit) {
    OutlinedButton(onClick, modifier.heightIn(min = 48.dp), enabled,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (enabled) PaceColors.InteractiveOutline else PaceColors.Outline),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF2B2025),
            contentColor = PaceColors.OnBackground, disabledContentColor = PaceColors.Muted),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp), content = content)
}

@Composable
fun PaceFilterChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit,
                   modifier: Modifier = Modifier, enabled: Boolean = true) {
    FilterChip(selected, onClick, label, modifier.heightIn(min = 48.dp), enabled,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, if (selected) PaceColors.Apricot else PaceColors.InteractiveOutline),
        colors = FilterChipDefaults.filterChipColors(containerColor = Color(0xFF21181C),
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = Color(0xFF743236), selectedLabelColor = Color(0xFFFFF4F1)))
}
