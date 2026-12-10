package com.camerax.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camerax.app.camera.CameraMode
import com.camerax.app.ui.theme.CameraXPalette

@Composable
fun ModeSelector(
    selectedMode: CameraMode,
    onModeSelected: (CameraMode) -> Unit,
    modifier: Modifier = Modifier,
    modes: List<CameraMode> = listOf(
        CameraMode.PHOTO,
        CameraMode.VIDEO,
        CameraMode.NIGHT,
        CameraMode.PRO
    )
) {
    val scrollState = rememberScrollState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.Bottom
    ) {
        modes.forEach { mode ->
            ModeItem(
                mode = mode,
                selected = mode == selectedMode,
                onClick = { onModeSelected(mode) }
            )
        }
    }
}

@Composable
private fun ModeItem(
    mode: CameraMode,
    selected: Boolean,
    onClick: () -> Unit
) {
    val labelAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0.55f,
        animationSpec = tween(200),
        label = "modeLabelAlpha"
    )
    val labelScale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1f,
        animationSpec = tween(200),
        label = "modeLabelScale"
    )
    val underlineHeight by animateDpAsState(
        targetValue = if (selected) 2.dp else 0.dp,
        animationSpec = tween(220),
        label = "modeUnderline"
    )

    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = mode.name,
            color = CameraXPalette.TextPrimary.copy(alpha = labelAlpha),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            letterSpacing = 2.4.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.scale(labelScale)
        )
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .height(underlineHeight)
                .background(CameraXPalette.Accent)
        )
    }
}
