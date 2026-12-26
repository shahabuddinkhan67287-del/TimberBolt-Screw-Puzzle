package com.example.game.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.game.model.GameSettings
import com.example.game.model.GraphicsQuality
import com.example.game.ui.components.BrassPrimaryButton
import com.example.ui.theme.WorkshopBrass
import com.example.ui.theme.WorkshopBrassBright
import com.example.ui.theme.WorkshopCream
import com.example.ui.theme.WorkshopEspresso
import com.example.ui.theme.WorkshopMutedText

@Composable
fun SettingsDialog(
    settings: GameSettings,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 390.dp),
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFA2A180D),
            border = BorderStroke(1.5.dp, WorkshopBrass.copy(alpha = 0.65f))
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Text("Settings", style = MaterialTheme.typography.headlineMedium, color = WorkshopCream)
                Spacer(Modifier.height(12.dp))

                // Graphics Quality Selector (High / Balanced / Performance)
                Text("Graphics Mode", style = MaterialTheme.typography.bodyMedium, color = WorkshopCream)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GraphicsQuality.entries.forEach { quality ->
                        val selected = settings.graphicsQuality == quality
                        val shortLabel = when (quality) {
                            GraphicsQuality.HIGH -> "High"
                            GraphicsQuality.BALANCED -> "Balanced"
                            GraphicsQuality.PERFORMANCE -> "Fast"
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onUpdate { it.copy(graphicsQuality = quality) } }
                                .testTag("quality_${quality.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) WorkshopBrass else Color(0xFF3E2416),
                            border = BorderStroke(
                                1.dp,
                                if (selected) WorkshopBrassBright else Color.White.copy(alpha = 0.14f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 4.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = shortLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) WorkshopEspresso else WorkshopCream,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = settings.graphicsQuality.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = WorkshopBrassBright
                )

                Spacer(Modifier.height(12.dp))
                LabeledSlider("Sound Volume", settings.soundVolume) { v ->
                    onUpdate { it.copy(soundVolume = v) }
                }
                LabeledSlider("Music Volume", settings.musicVolume) { v ->
                    onUpdate { it.copy(musicVolume = v) }
                }
                LabeledSlider("VFX Intensity", settings.vfxIntensity) { v ->
                    onUpdate { it.copy(vfxIntensity = v) }
                }

                Spacer(Modifier.height(6.dp))
                ToggleRow("Mute All Audio", settings.muted) { v -> onUpdate { it.copy(muted = v) } }
                ToggleRow("ASMR Wood Profile", settings.asmrMode) { v -> onUpdate { it.copy(asmrMode = v) } }
                ToggleRow("Haptic Vibration", settings.vibrationEnabled) { v -> onUpdate { it.copy(vibrationEnabled = v) } }
                ToggleRow("Debug Inspector", settings.debugMode) { v -> onUpdate { it.copy(debugMode = v) } }

                Spacer(Modifier.height(16.dp))
                BrassPrimaryButton(
                    text = "Done",
                    onClick = onDismiss,
                    testTag = "settings_done_button",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun LabeledSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = WorkshopCream)
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = WorkshopBrassBright)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            colors = SliderDefaults.colors(
                thumbColor = WorkshopBrassBright,
                activeTrackColor = WorkshopBrass,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
            )
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = WorkshopMutedText)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = WorkshopEspresso,
                checkedTrackColor = WorkshopBrassBright
            )
        )
    }
}
