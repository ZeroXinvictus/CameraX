package com.camerax.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camerax.app.camera.CameraMode
import com.camerax.app.camera.CameraUiState
import com.camerax.app.camera.FocusMode
import com.camerax.app.camera.Lens
import com.camerax.app.camera.ProSettings
import com.camerax.app.camera.WhiteBalance
import com.camerax.app.ui.theme.CameraXPalette
import kotlin.math.roundToInt

@Composable
fun ControlSheet(
    visible: Boolean,
    state: CameraUiState,
    onFocusModeChange: (FocusMode) -> Unit,
    onWhiteBalanceChange: (WhiteBalance) -> Unit,
    onProSettingsChange: (ProSettings) -> Unit,
    onLensChange: (Lens) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrimAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(220),
        label = "sheetScrim"
    )
    val sheetOffset by animateDpAsState(
        targetValue = if (visible) 0.dp else 520.dp,
        animationSpec = tween(280),
        label = "sheetOffset"
    )

    Box(modifier = modifier.fillMaxSize()) {
        if (scrimAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(CameraXPalette.Scrim.copy(alpha = scrimAlpha))
                    .clickable(onClick = onDismiss)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .offset(y = sheetOffset)
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .background(CameraXPalette.Panel)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(top = 12.dp, bottom = 18.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.22f))
                    .align(Alignment.CenterHorizontally)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Camera controls",
                    color = CameraXPalette.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close",
                    tint = CameraXPalette.TextSecondary,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(onClick = onDismiss)
                )
            }

            SectionTitle("Lens")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OptionChip(
                    label = "Ultra wide",
                    selected = state.lens == Lens.ULTRA_WIDE,
                    enabled = state.hasUltraWide,
                    onClick = { onLensChange(Lens.ULTRA_WIDE) }
                )
                OptionChip(
                    label = "Wide",
                    selected = state.lens == Lens.WIDE,
                    enabled = true,
                    onClick = { onLensChange(Lens.WIDE) }
                )
                OptionChip(
                    label = "Tele",
                    selected = state.lens == Lens.TELE,
                    enabled = state.hasTele,
                    onClick = { onLensChange(Lens.TELE) }
                )
            }

            SectionTitle("Focus")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FocusMode.entries.forEach { mode ->
                    OptionChip(
                        label = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                        selected = state.focusMode == mode,
                        enabled = true,
                        onClick = { onFocusModeChange(mode) }
                    )
                }
            }

            SectionTitle("White balance")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WhiteBalance.entries.forEach { wb ->
                    OptionChip(
                        label = wb.name.lowercase().replaceFirstChar { it.uppercase() },
                        selected = state.pro.whiteBalance == wb,
                        enabled = true,
                        onClick = { onWhiteBalanceChange(wb) }
                    )
                }
            }

            if (state.mode == CameraMode.PRO) {
                SectionTitle("Pro")
                LabeledSlider(
                    label = "ISO",
                    value = (state.pro.iso ?: 100).toFloat(),
                    valueRange = 50f..3200f,
                    steps = 0,
                    valueLabel = (state.pro.iso ?: 100).toString(),
                    onValueChange = { value ->
                        onProSettingsChange(state.pro.copy(iso = value.roundToInt()))
                    }
                )
                LabeledSlider(
                    label = "Shutter",
                    value = (state.pro.shutterNanos ?: 33_333_333L).toFloat(),
                    valueRange = 1_000_000f..1_000_000_000f,
                    steps = 0,
                    valueLabel = formatShutter(state.pro.shutterNanos ?: 33_333_333L),
                    onValueChange = { value ->
                        onProSettingsChange(state.pro.copy(shutterNanos = value.toLong()))
                    }
                )
                if (state.focusMode == FocusMode.MANUAL) {
                    LabeledSlider(
                        label = "Focus distance",
                        value = state.pro.focusDistance ?: 0f,
                        valueRange = 0f..10f,
                        steps = 0,
                        valueLabel = String.format("%.1f", state.pro.focusDistance ?: 0f),
                        onValueChange = { value ->
                            onProSettingsChange(state.pro.copy(focusDistance = value))
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title.uppercase(),
        color = CameraXPalette.TextSecondary,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.6.sp,
        modifier = Modifier.padding(top = 18.dp, bottom = 8.dp)
    )
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(percent = 50)
    Text(
        text = label,
        color = when {
            !enabled -> CameraXPalette.TextTertiary
            selected -> Color(0xFF08090B)
            else -> CameraXPalette.TextPrimary.copy(alpha = 0.85f)
        },
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.6.sp,
        modifier = Modifier
            .clip(shape)
            .background(
                when {
                    !enabled -> Color.Transparent
                    selected -> CameraXPalette.Accent
                    else -> CameraXPalette.Pill
                }
            )
            .border(
                width = 1.dp,
                color = if (selected) Color.Transparent else CameraXPalette.Hairline,
                shape = shape
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueLabel: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = CameraXPalette.TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueLabel,
                color = CameraXPalette.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = CameraXPalette.Accent,
                activeTrackColor = CameraXPalette.Accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
            )
        )
    }
}

private fun formatShutter(nanos: Long): String {
    val seconds = nanos / 1_000_000_000.0
    return if (seconds >= 1.0) {
        String.format("%.1fs", seconds)
    } else {
        String.format("1/%d", Math.round(1.0 / seconds).coerceAtLeast(1))
    }
}
