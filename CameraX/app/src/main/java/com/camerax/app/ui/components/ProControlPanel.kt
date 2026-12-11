package com.camerax.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camerax.app.model.CameraUiState
import com.camerax.app.model.FocusMode
import com.camerax.app.model.WhiteBalanceMode
import com.camerax.app.ui.theme.CameraPalette
import kotlin.math.roundToInt

private enum class ProTab(val label: String) {
    FOCUS("FOCUS"),
    EV("EV"),
    ISO("ISO"),
    WB("WB")
}

@Composable
fun ProControlPanel(
    state: CameraUiState,
    onCycleFocusMode: () -> Unit,
    onSetManualFocus: (Float) -> Unit,
    onSetEv: (Int) -> Unit,
    onSetIso: (Int) -> Unit,
    onResetAutoIso: () -> Unit,
    onSetWhiteBalance: (WhiteBalanceMode) -> Unit
) {
    var activeTab by remember { mutableStateOf(ProTab.FOCUS) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xCC0A0A0C))
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val valueHint = when (tab) {
                    ProTab.FOCUS -> state.focusMode.label
                    ProTab.EV -> {
                        val evVal = state.exposureCompensationIndex * state.capabilities.exposureStep
                        String.format("%+.1f", evVal)
                    }
                    ProTab.ISO -> if (state.useManualIso) "${state.manualIso}" else "AUTO"
                    ProTab.WB -> state.whiteBalanceMode.label
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) Color(0x26F5A623) else Color.Transparent)
                        .border(
                            width = 1.dp,
                            color = if (selected) CameraPalette.OpticalAmber else CameraPalette.Hairline,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { activeTab = tab }
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = tab.label,
                        color = if (selected) CameraPalette.OpticalAmber else CameraPalette.InkSecondary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = valueHint,
                        color = CameraPalette.InkPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (activeTab) {
            ProTab.FOCUS -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SmallProChip(
                        label = state.focusMode.label,
                        active = state.focusMode != FocusMode.CONTINUOUS,
                        onClick = onCycleFocusMode
                    )
                    Slider(
                        value = state.manualFocusNormalized,
                        onValueChange = onSetManualFocus,
                        valueRange = 0f..1f,
                        modifier = Modifier.weight(1f),
                        colors = proSliderColors()
                    )
                    Text(
                        text = if (state.manualFocusNormalized > 0.85f) "INF" else "${(state.manualFocusNormalized * 100).roundToInt()}%",
                        color = CameraPalette.InkSecondary,
                        fontSize = 10.sp
                    )
                }
            }
            ProTab.EV -> {
                val range = state.capabilities.exposureCompRange
                Slider(
                    value = state.exposureCompensationIndex.toFloat(),
                    onValueChange = { onSetEv(it.roundToInt()) },
                    valueRange = range.first.toFloat()..range.last.toFloat(),
                    colors = proSliderColors()
                )
            }
            ProTab.ISO -> {
                val range = state.capabilities.isoRange
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SmallProChip(
                        label = "AUTO",
                        active = !state.useManualIso,
                        onClick = onResetAutoIso
                    )
                    Slider(
                        value = state.manualIso.toFloat().coerceIn(range.first.toFloat(), range.last.toFloat()),
                        onValueChange = { onSetIso(it.roundToInt()) },
                        valueRange = range.first.toFloat()..range.last.toFloat(),
                        modifier = Modifier.weight(1f),
                        colors = proSliderColors()
                    )
                }
            }
            ProTab.WB -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    WhiteBalanceMode.entries.forEach { wb ->
                        SmallProChip(
                            label = wb.label,
                            active = state.whiteBalanceMode == wb,
                            onClick = { onSetWhiteBalance(wb) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallProChip(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) CameraPalette.OpticalAmber else CameraPalette.SurfaceElevated)
            .border(1.dp, if (active) CameraPalette.OpticalAmber else CameraPalette.Hairline, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) CameraPalette.PitchBlack else CameraPalette.InkPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun proSliderColors() = SliderDefaults.colors(
    thumbColor = CameraPalette.OpticalAmber,
    activeTrackColor = CameraPalette.OpticalAmber,
    inactiveTrackColor = CameraPalette.Hairline
)
