package com.pacefit.ai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.pacefit.ai.ui.theme.PaceColors

@Composable
fun PaceButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
               content: @Composable RowScope.() -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .98f else 1f, tween(140), label = "Button press")
    Button(onClick, modifier.heightIn(min = 48.dp).graphicsLayer { scaleX = scale; scaleY = scale }, enabled,
        shape = MaterialTheme.shapes.medium, contentPadding = PaddingValues(horizontal = 18.dp, vertical = 13.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PaceColors.ActionRed,
            contentColor = PaceColors.OnBackground, disabledContainerColor = PaceColors.SurfaceVariant,
            disabledContentColor = PaceColors.Disabled), interactionSource = interactions, content = content)
}

@Composable
fun PaceOutlinedButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
                       content: @Composable RowScope.() -> Unit) {
    OutlinedButton(onClick, modifier.heightIn(min = 48.dp), enabled,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, if (enabled) PaceColors.InteractiveOutline else PaceColors.Outline),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = PaceColors.SurfaceVariant,
            contentColor = PaceColors.OnBackground, disabledContentColor = PaceColors.Muted),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp), content = content)
}

@Composable
fun PaceFilterChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit,
                   modifier: Modifier = Modifier, enabled: Boolean = true) {
    FilterChip(selected, onClick, label, modifier.heightIn(min = 48.dp), enabled,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, if (selected) PaceColors.Accent else PaceColors.InteractiveOutline),
        colors = FilterChipDefaults.filterChipColors(containerColor = PaceColors.Surface,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = PaceColors.Burgundy, selectedLabelColor = PaceColors.OnBackground))
}
