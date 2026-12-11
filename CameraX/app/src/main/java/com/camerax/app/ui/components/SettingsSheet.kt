package com.camerax.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camerax.app.model.CameraUiState
import com.camerax.app.model.GridMode
import com.camerax.app.ui.theme.CameraPalette

@Composable
fun SettingsSheet(
    state: CameraUiState,
    onClose: () -> Unit,
    onSetGrid: (GridMode) -> Unit,
    onSetLeveler: (Boolean) -> Unit,
    onSetHistogram: (Boolean) -> Unit,
    onSetFocusPeaking: (Boolean) -> Unit,
    onSetClarityBoost: (Boolean) -> Unit,
    onSetMirrorFront: (Boolean) -> Unit,
    onSetShutterSound: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CameraPalette.PitchBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CAMERAX SETTINGS",
                color = CameraPalette.InkPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(CameraPalette.SurfaceElevated)
                    .border(1.dp, CameraPalette.Hairline, RoundedCornerShape(8.dp))
                    .clickable(onClick = onClose)
                    .padding(8.dp)
            ) {
                CloseIcon(tint = CameraPalette.InkPrimary, size = 18.dp)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        SectionHeader("COMPOSITION GRID")
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GridMode.entries.forEach { mode ->
                val selected = mode == state.gridMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) CameraPalette.OpticalAmber else CameraPalette.SurfaceElevated)
                        .border(
                            1.dp,
                            if (selected) CameraPalette.OpticalAmber else CameraPalette.Hairline,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { onSetGrid(mode) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        color = if (selected) CameraPalette.PitchBlack else CameraPalette.InkPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        SectionHeader("OPTICAL ASSISTS")
        SettingToggleRow("Horizon Leveler", "Real-time pitch balance guide", state.isLevelerEnabled, onSetLeveler)
        SettingToggleRow("Luminance Histogram", "Live exposure distribution HUD", state.isHistogramEnabled, onSetHistogram)
        SettingToggleRow("Focus Peaking Meter", "Edge sharpness score overlay", state.isFocusPeakingEnabled, onSetFocusPeaking)
        SettingToggleRow("HD Clarity Sharpening", "Adaptive unsharp mask post-pass", state.isClarityBoostEnabled, onSetClarityBoost)
        SettingToggleRow("Mirror Front Camera", "Save selfies un-flipped horizontally", state.isMirrorFrontEnabled, onSetMirrorFront)
        SettingToggleRow("Shutter Sound", "Acoustic feedback on capture", state.isShutterSoundEnabled, onSetShutterSound)

        Spacer(modifier = Modifier.height(22.dp))

        SectionHeader("HARDWARE ENGINE DIAGNOSTICS")
        Spacer(modifier = Modifier.height(8.dp))
        val caps = state.capabilities
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(CameraPalette.SurfaceDark)
                .border(1.dp, CameraPalette.Hairline, RoundedCornerShape(10.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DiagnosticRow(
                "0.5x Ultrawide",
                when {
                    caps.minZoomRatio <= 0.72f -> "Native Logical (${String.format("%.1fx", caps.minZoomRatio)})"
                    caps.physicalUltraWideCameraId != null -> "Physical Lens ID ${caps.physicalUltraWideCameraId}"
                    else -> "Full-FOV 16:9 Fallback"
                }
            )
            DiagnosticRow(
                "Night Engine",
                if (caps.hasHardwareNightExtension) "CameraX Hardware Night" else "Software 4-Frame Stack"
            )
            DiagnosticRow(
                "Day HDR Engine",
                if (caps.hasHardwareHdrExtension) "CameraX Hardware HDR" else "Software 3-EV Fusion"
            )
            DiagnosticRow(
                "Video Stabilization",
                when {
                    caps.hasOpticalStabilization && caps.hasHardwareVideoStabilization -> "OIS + Hardware EIS"
                    caps.hasHardwareVideoStabilization -> "Hardware EIS"
                    caps.hasGyroscope -> "Gyro Software EIS"
                    else -> "Digital Crop Assist"
                }
            )
            DiagnosticRow(
                "Live Photo",
                "Universal Ring-Buffer + XMP Motion Photo"
            )
            DiagnosticRow(
                "Manual Focus",
                if (caps.supportsManualFocus) "Camera2 Hardware MF" else "Tap & Macro Assist"
            )
            DiagnosticRow(
                "ISO Range",
                "${caps.isoRange.first} - ${caps.isoRange.last}"
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        color = CameraPalette.InkSecondary,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp
    )
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = CameraPalette.InkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = CameraPalette.InkSecondary,
                fontSize = 11.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CameraPalette.PitchBlack,
                checkedTrackColor = CameraPalette.OpticalAmber,
                uncheckedThumbColor = CameraPalette.InkSecondary,
                uncheckedTrackColor = CameraPalette.SurfaceElevated
            )
        )
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = CameraPalette.InkSecondary,
            fontSize = 12.sp
        )
        Text(
            text = value,
            color = CameraPalette.InkPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
