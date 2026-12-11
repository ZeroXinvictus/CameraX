package com.camerax.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camerax.app.model.FilterPreset
import com.camerax.app.ui.theme.CameraPalette

@Composable
fun FilterStrip(
    selected: FilterPreset,
    onSelect: (FilterPreset) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xCC0A0A0C))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FilterPreset.entries.forEach { preset ->
            val isSelected = preset == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelect(preset) }
                    .padding(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 52.dp, height = 36.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(filterSwatchBrush(preset))
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) CameraPalette.OpticalAmber else CameraPalette.Hairline,
                            shape = RoundedCornerShape(6.dp)
                        )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = preset.label,
                    color = if (isSelected) CameraPalette.OpticalAmber else CameraPalette.InkSecondary,
                    fontSize = 9.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    letterSpacing = 0.6.sp
                )
            }
        }
    }
}

private fun filterSwatchBrush(preset: FilterPreset): Brush {
    val colors = when (preset) {
        FilterPreset.NATURAL -> listOf(Color(0xFF4A4A4F), Color(0xFF8C8C92))
        FilterPreset.VIVID -> listOf(Color(0xFF1E88E5), Color(0xFFFF7043))
        FilterPreset.CINEMATIC -> listOf(Color(0xFF173642), Color(0xFFB56E3E))
        FilterPreset.TEAL_ORANGE -> listOf(Color(0xFF0E4D5C), Color(0xFFD97B38))
        FilterPreset.WARM_FILM -> listOf(Color(0xFF6B4226), Color(0xFFD7A86E))
        FilterPreset.MATTE -> listOf(Color(0xFF3E4047), Color(0xFF7B7D85))
        FilterPreset.FUJI_CLASSIC -> listOf(Color(0xFF284B3E), Color(0xFFC5B49A))
        FilterPreset.MONOCHROME -> listOf(Color(0xFF141414), Color(0xFFD2D2D2))
    }
    return Brush.linearGradient(colors)
}
