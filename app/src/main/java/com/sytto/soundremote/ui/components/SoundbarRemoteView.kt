package com.sytto.soundremote.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sytto.soundremote.engine.SoundbarControlMode
import com.sytto.soundremote.ir.SoundbarCommand
import com.sytto.soundremote.ui.theme.SyttoColors

/**
 * Réplica exacta botón por botón del mando físico original Panasonic TAW0012 (SC-HTB100)
 * en estética Morado y Oro:
 *  - Arriba centro: POWER (⏻ rojo)
 *  - Fila 2: LINE (izq) · BT (der, mantener = emparejar)
 *  - Rueda central circular: + arriba, ⏮ izq, ⏯ centro, ⏭ der, - abajo
 *  - Fila 4: EQ (izq) · SOURCE (der)
 *  - Abajo centro: MUTE (🔇)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SoundbarRemoteView(
    hasIr: Boolean,
    controlMode: SoundbarControlMode,
    activeProfileName: String,
    lastFeedback: String?,
    pulseTick: Int,
    onControlModeChange: (SoundbarControlMode) -> Unit,
    onCommand: (command: SoundbarCommand, longHold: Boolean) -> Unit,
    onOpenCalibration: () -> Unit
) {
    val irOnlyAlpha = if (hasIr) 1f else 0.45f
    var ledFlashing by remember { mutableStateOf(false) }

    LaunchedEffect(pulseTick) {
        if (pulseTick > 0) {
            ledFlashing = true
            delay(180L)
            ledFlashing = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Selector compacto de modo: IR directo (barra) o Bluetooth móvil (música)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SoundbarControlMode.entries.forEach { mode ->
                val selected = controlMode == mode
                val enabled = mode != SoundbarControlMode.DIRECT_IR || hasIr
                FilterChip(
                    selected = selected,
                    enabled = enabled,
                    onClick = { onControlModeChange(mode) },
                    label = {
                        Text(
                            text = mode.label,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = SyttoColors.SurfaceDark,
                        labelColor = SyttoColors.TextSecondary,
                        selectedContainerColor = SyttoColors.PurplePrimary.copy(alpha = 0.35f),
                        selectedLabelColor = SyttoColors.GoldBright
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = enabled,
                        selected = selected,
                        borderColor = SyttoColors.PurpleMuted,
                        selectedBorderColor = SyttoColors.GoldMetallic
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Chasis físico vertical réplica del mando Panasonic TAW0012 en Morado y Oro
        Surface(
            shape = RoundedCornerShape(44.dp),
            color = SyttoColors.SurfaceDark,
            border = BorderStroke(
                width = 1.6.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        SyttoColors.GoldBright.copy(alpha = 0.85f),
                        SyttoColors.PurplePrimary.copy(alpha = 0.65f),
                        SyttoColors.GoldMetallic.copy(alpha = 0.60f)
                    )
                )
            ),
            tonalElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Feedback superior + LED dorado de confirmación al pulsar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                if (ledFlashing) SyttoColors.GoldBright else SyttoColors.PurpleMuted.copy(alpha = 0.6f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (ledFlashing) Color.White else SyttoColors.GoldMetallic.copy(alpha = 0.5f),
                                shape = CircleShape
                            )
                    )
                    Text(
                        text = lastFeedback ?: activeProfileName,
                        color = if (ledFlashing) SyttoColors.GoldBright else if (lastFeedback != null) SyttoColors.GoldMetallic else SyttoColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (ledFlashing) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }

                // FILA 1 (Original TAW0012): POWER circular centrado arriba
                Button(
                    onClick = { onCommand(SoundbarCommand.POWER, false) },
                    enabled = hasIr,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SyttoColors.SurfaceElevated,
                        contentColor = SyttoColors.PowerRed
                    ),
                    border = BorderStroke(2.dp, SyttoColors.PowerRed.copy(alpha = 0.85f)),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(66.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = "Encender o apagar barra",
                        modifier = Modifier.size(34.dp)
                    )
                }

                // FILA 2 (Original TAW0012): LINE (izq) y BT (der, mantener = emparejar)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onCommand(SoundbarCommand.LINE_IN, false) },
                        enabled = hasIr,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SyttoColors.SurfaceElevated,
                            contentColor = SyttoColors.TextPrimary,
                            disabledContainerColor = SyttoColors.SurfaceElevated.copy(alpha = 0.45f)
                        ),
                        border = BorderStroke(1.2.dp, SyttoColors.PurpleBright.copy(alpha = 0.65f * irOnlyAlpha)),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(62.dp)
                    ) {
                        Text(
                            text = "LINE",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // BT con soporte de pulsación larga (3s = emparejar)
                    Surface(
                        shape = CircleShape,
                        color = SyttoColors.SurfaceElevated.copy(alpha = irOnlyAlpha),
                        border = BorderStroke(1.4.dp, SyttoColors.GoldMetallic.copy(alpha = 0.8f * irOnlyAlpha)),
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .combinedClickable(
                                enabled = hasIr,
                                onClick = { onCommand(SoundbarCommand.BLUETOOTH, false) },
                                onLongClick = { onCommand(SoundbarCommand.BLUETOOTH, true) }
                            )
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bluetooth,
                                contentDescription = "Bluetooth (mantener 3s para emparejar)",
                                tint = SyttoColors.GoldBright.copy(alpha = irOnlyAlpha),
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = "3s=Pair",
                                color = SyttoColors.GoldMetallic.copy(alpha = 0.9f * irOnlyAlpha),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // FILA 3 (Original TAW0012): Rueda circular central (+ arriba, ⏮ ⏯ ⏭ centro, - abajo)
                Surface(
                    shape = CircleShape,
                    color = SyttoColors.ObsidianBg,
                    border = BorderStroke(1.8.dp, SyttoColors.GoldMetallic.copy(alpha = 0.75f)),
                    modifier = Modifier.size(236.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        // Arco superior: + (VOL +)
                        Button(
                            onClick = { onCommand(SoundbarCommand.VOL_UP, false) },
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SyttoColors.PurplePrimary,
                                contentColor = SyttoColors.GoldBright
                            ),
                            border = BorderStroke(1.dp, SyttoColors.GoldBright.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .width(116.dp)
                                .height(50.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Subir volumen",
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        // Fila central: ⏮ | ⏯ | ⏭
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { onCommand(SoundbarCommand.PREV, false) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SyttoColors.SurfaceElevated,
                                    contentColor = SyttoColors.PurpleSoft
                                ),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Pista anterior",
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            Button(
                                onClick = { onCommand(SoundbarCommand.PLAY_PAUSE, false) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SyttoColors.GoldSurface,
                                    contentColor = SyttoColors.GoldBright
                                ),
                                border = BorderStroke(2.dp, SyttoColors.GoldMetallic),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(72.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Reproducir o pausar",
                                    modifier = Modifier.size(36.dp)
                                )
                            }

                            Button(
                                onClick = { onCommand(SoundbarCommand.NEXT, false) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SyttoColors.SurfaceElevated,
                                    contentColor = SyttoColors.PurpleSoft
                                ),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Pista siguiente",
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        // Arco inferior: - (VOL -)
                        Button(
                            onClick = { onCommand(SoundbarCommand.VOL_DOWN, false) },
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SyttoColors.PurplePrimary,
                                contentColor = SyttoColors.GoldBright
                            ),
                            border = BorderStroke(1.dp, SyttoColors.GoldBright.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .width(116.dp)
                                .height(50.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Bajar volumen",
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                // FILA 4 (Original TAW0012): EQ (izq) y SOURCE (der)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onCommand(SoundbarCommand.EQ, false) },
                        enabled = hasIr,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SyttoColors.SurfaceElevated,
                            contentColor = SyttoColors.GoldBright,
                            disabledContainerColor = SyttoColors.SurfaceElevated.copy(alpha = 0.45f)
                        ),
                        border = BorderStroke(1.2.dp, SyttoColors.GoldMetallic.copy(alpha = 0.7f * irOnlyAlpha)),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(62.dp)
                    ) {
                        Text(
                            text = "EQ",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = { onCommand(SoundbarCommand.SOURCE, false) },
                        enabled = hasIr,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SyttoColors.SurfaceElevated,
                            contentColor = SyttoColors.PurpleSoft,
                            disabledContainerColor = SyttoColors.SurfaceElevated.copy(alpha = 0.45f)
                        ),
                        border = BorderStroke(1.2.dp, SyttoColors.PurpleBright.copy(alpha = 0.65f * irOnlyAlpha)),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(62.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Input,
                            contentDescription = "Cambiar fuente / entrada",
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                // FILA 5 (Original TAW0012): MUTE circular centrado abajo
                Button(
                    onClick = { onCommand(SoundbarCommand.MUTE, false) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SyttoColors.GoldSurface,
                        contentColor = SyttoColors.GoldBright
                    ),
                    border = BorderStroke(1.6.dp, SyttoColors.GoldMetallic),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(66.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = "Silenciar barra",
                        modifier = Modifier.size(30.dp)
                    )
                }

                // Serigrafía inferior estilo mando original
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Text(
                        text = "Panasonic",
                        color = SyttoColors.GoldBright,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "THEATER SYSTEM · TAW0012",
                        color = SyttoColors.TextSecondary,
                        fontSize = 10.sp,
                        letterSpacing = 1.8.sp
                    )
                }
            }
        }

        // Botón rápido para abrir el Buscador / Calibrador IR
        OutlinedButton(
            onClick = onOpenCalibration,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, SyttoColors.GoldMetallic.copy(alpha = 0.75f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = SyttoColors.GoldBright),
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = "Buscador y calibrador IR",
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Buscador y Calibrador IR", fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }

        // Guía visual de los colores reales del LED frontal de la SC-HTB100
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SyttoColors.SurfaceCard,
            border = BorderStroke(1.dp, SyttoColors.PurpleMuted.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Guía LED de la barra SC-HTB100",
                    color = SyttoColors.GoldMetallic,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LedDotLabel(SyttoColors.LedArcPurple, "ARC")
                    LedDotLabel(SyttoColors.LedBluetoothBlue, "BT")
                    LedDotLabel(SyttoColors.LedOpticalYellow, "Óptico")
                    LedDotLabel(SyttoColors.LedAuxGreen, "LINE")
                    LedDotLabel(SyttoColors.LedUsbCyan, "USB")
                    LedDotLabel(SyttoColors.LedStandbyRed, "Standby")
                }
            }
        }
    }
}

@Composable
private fun LedDotLabel(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
                .border(0.5.dp, Color.White.copy(alpha = 0.35f), CircleShape)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = SyttoColors.TextSecondary,
            fontSize = 10.sp
        )
    }
}
