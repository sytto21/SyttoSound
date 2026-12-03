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
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.GraphicEq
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
 * Réplica fiel del mando físico original de la Panasonic SC-HTB100 en acabado Morado y Oro.
 * Disposición original:
 *  - Fila superior: POWER (izq) · MUTE (der)
 *  - Entradas: LINE · BT (mantener 3s = emparejar) · SOURCE
 *  - Pad circular/táctil central: VOL+ arriba, ⏮ / ⏯ / ⏭ centro, VOL- abajo
 *  - Inferior: EQ (Música / Cine / Noticias) + acceso HDMI ARC + Calibrar IR
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SoundbarRemoteView(
    hasIr: Boolean,
    controlMode: SoundbarControlMode,
    activeProfileName: String,
    lastFeedback: String?,
    onControlModeChange: (SoundbarControlMode) -> Unit,
    onCommand: (command: SoundbarCommand, longHold: Boolean) -> Unit,
    onOpenCalibration: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Selector de canal activo para la barra (IR directo / HDMI ARC Wi-Fi / Bluetooth)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                            text = when (mode) {
                                SoundbarControlMode.DIRECT_IR -> "IR directo"
                                SoundbarControlMode.HDMI_ARC_TV -> "HDMI ARC"
                                SoundbarControlMode.BLUETOOTH_MEDIA -> "Bluetooth"
                            },
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = SyttoColors.SurfaceDark,
                        labelColor = SyttoColors.TextSecondary,
                        selectedContainerColor = SyttoColors.PurplePrimary.copy(alpha = 0.30f),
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

        // Aviso transparente si no hubiera emisor IR
        if (!hasIr) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SyttoColors.GoldSurface,
                border = BorderStroke(1.dp, SyttoColors.GoldMetallic.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Este teléfono no tiene emisor IR: Volumen, Mute y Encendido funcionan vía TV (HDMI ARC) o Bluetooth. Source, LINE y EQ requieren IR.",
                    color = SyttoColors.GoldBright,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Chasis físico del mando SC-HTB100 (Morado oscuro + borde Oro metálico)
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = SyttoColors.SurfaceDark,
            border = BorderStroke(
                width = 1.5.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        SyttoColors.GoldBright.copy(alpha = 0.75f),
                        SyttoColors.PurplePrimary.copy(alpha = 0.55f),
                        SyttoColors.GoldMetallic.copy(alpha = 0.50f)
                    )
                )
            ),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Cabecera estilo serigrafía del mando original
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "PANASONIC · SC-HTB100",
                        color = SyttoColors.GoldBright,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = lastFeedback ?: "Perfil IR: $activeProfileName",
                        color = if (lastFeedback != null) SyttoColors.GoldMetallic else SyttoColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                // FILA 1 (Original): POWER a la izquierda, MUTE a la derecha
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Button(
                            onClick = { onCommand(SoundbarCommand.POWER, false) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SyttoColors.PowerRed,
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.5.dp, SyttoColors.GoldBright.copy(alpha = 0.55f)),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(64.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PowerSettingsNew,
                                contentDescription = "Encender o apagar barra",
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Text(
                            text = "POWER",
                            color = SyttoColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    // Indicador central decorativo dorado (LED emisor)
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        SyttoColors.PurplePrimary,
                                        SyttoColors.GoldBright,
                                        SyttoColors.PurplePrimary
                                    )
                                )
                            )
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Button(
                            onClick = { onCommand(SoundbarCommand.MUTE, false) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SyttoColors.SurfaceElevated,
                                contentColor = SyttoColors.GoldBright
                            ),
                            border = BorderStroke(1.5.dp, SyttoColors.GoldMetallic),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(64.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = "Silenciar barra",
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = "MUTE",
                            color = SyttoColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                // FILA 2 (Original): LINE · BT (pulsación larga = Pair) · SOURCE
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val irOnlyAlpha = if (hasIr) 1f else 0.45f

                    SoundbarPillButton(
                        label = "LINE",
                        subtitle = "AUX",
                        icon = Icons.Rounded.Cable,
                        enabled = hasIr,
                        alpha = irOnlyAlpha,
                        modifier = Modifier.weight(1f),
                        onClick = { onCommand(SoundbarCommand.LINE_IN, false) }
                    )

                    // Botón BT con soporte de pulsación larga (3s = emparejar/desconectar)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SyttoColors.SurfaceElevated.copy(alpha = irOnlyAlpha),
                        border = BorderStroke(1.2.dp, SyttoColors.GoldMetallic.copy(alpha = 0.7f * irOnlyAlpha)),
                        modifier = Modifier
                            .weight(1f)
                            .height(66.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .combinedClickable(
                                enabled = hasIr,
                                onClick = { onCommand(SoundbarCommand.BLUETOOTH, false) },
                                onLongClick = { onCommand(SoundbarCommand.BLUETOOTH, true) }
                            )
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bluetooth,
                                contentDescription = "Bluetooth",
                                tint = SyttoColors.GoldBright.copy(alpha = irOnlyAlpha),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "BT",
                                color = SyttoColors.TextPrimary.copy(alpha = irOnlyAlpha),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Mantén=Pair",
                                color = SyttoColors.GoldMetallic.copy(alpha = 0.9f * irOnlyAlpha),
                                fontSize = 9.sp
                            )
                        }
                    }

                    SoundbarPillButton(
                        label = "SOURCE",
                        subtitle = "Entrada",
                        icon = Icons.Rounded.Input,
                        enabled = hasIr,
                        alpha = irOnlyAlpha,
                        modifier = Modifier.weight(1f),
                        onClick = { onCommand(SoundbarCommand.SOURCE, false) }
                    )
                }

                // BLOQUE CENTRAL (Réplica del pad táctil de la SC-HTB100: VOL+ / ⏮ ⏯ ⏭ / VOL-)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(40.dp),
                        color = SyttoColors.ObsidianBg,
                        border = BorderStroke(1.5.dp, SyttoColors.GoldMetallic.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // VOL + (arriba)
                            Button(
                                onClick = { onCommand(SoundbarCommand.VOL_UP, false) },
                                shape = RoundedCornerShape(22.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SyttoColors.PurplePrimary,
                                    contentColor = Color.White
                                ),
                                border = BorderStroke(1.dp, SyttoColors.GoldBright.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth(0.72f)
                                    .height(58.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Subir volumen",
                                    tint = SyttoColors.GoldBright,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("VOL +", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }

                            // Fila central: ⏮ Anterior | ⏯ Play/Pausa | ⏭ Siguiente
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { onCommand(SoundbarCommand.PREV, false) },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SyttoColors.SurfaceElevated,
                                        contentColor = SyttoColors.PurpleSoft
                                    ),
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(62.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipPrevious,
                                        contentDescription = "Pista anterior",
                                        modifier = Modifier.size(30.dp)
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
                                        modifier = Modifier.size(34.dp)
                                    )
                                }

                                Button(
                                    onClick = { onCommand(SoundbarCommand.NEXT, false) },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SyttoColors.SurfaceElevated,
                                        contentColor = SyttoColors.PurpleSoft
                                    ),
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(62.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = "Pista siguiente",
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            // VOL - (abajo)
                            Button(
                                onClick = { onCommand(SoundbarCommand.VOL_DOWN, false) },
                                shape = RoundedCornerShape(22.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SyttoColors.PurplePrimary,
                                    contentColor = Color.White
                                ),
                                border = BorderStroke(1.dp, SyttoColors.GoldBright.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth(0.72f)
                                    .height(58.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = "Bajar volumen",
                                    tint = SyttoColors.GoldBright,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("VOL -", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // FILA INFERIOR (Original EQ + acceso rápido HDMI ARC + Calibrar IR)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val irAlpha = if (hasIr) 1f else 0.45f
                    Button(
                        onClick = { onCommand(SoundbarCommand.EQ, false) },
                        enabled = hasIr,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SyttoColors.SurfaceElevated,
                            contentColor = SyttoColors.GoldBright,
                            disabledContainerColor = SyttoColors.SurfaceElevated.copy(alpha = 0.4f),
                            disabledContentColor = SyttoColors.TextSecondary.copy(alpha = 0.5f)
                        ),
                        border = BorderStroke(1.dp, SyttoColors.GoldMetallic.copy(alpha = 0.6f * irAlpha)),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Modo EQ",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("EQ", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { onCommand(SoundbarCommand.HDMI_ARC, false) },
                        enabled = hasIr,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SyttoColors.SurfaceElevated,
                            contentColor = SyttoColors.PurpleSoft,
                            disabledContainerColor = SyttoColors.SurfaceElevated.copy(alpha = 0.4f),
                            disabledContentColor = SyttoColors.TextSecondary.copy(alpha = 0.5f)
                        ),
                        border = BorderStroke(1.dp, SyttoColors.PurpleBright.copy(alpha = 0.55f * irAlpha)),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    ) {
                        Text("HDMI ARC", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onOpenCalibration,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SyttoColors.GoldMetallic.copy(alpha = 0.75f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = SyttoColors.GoldBright
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Calibrar IR",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("IR", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Leyenda compacta de los colores reales del LED frontal de la SC-HTB100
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
private fun SoundbarPillButton(
    label: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    alpha: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SyttoColors.SurfaceElevated,
            contentColor = SyttoColors.TextPrimary,
            disabledContainerColor = SyttoColors.SurfaceElevated.copy(alpha = 0.45f),
            disabledContentColor = SyttoColors.TextSecondary.copy(alpha = 0.45f)
        ),
        border = BorderStroke(1.dp, SyttoColors.PurpleBright.copy(alpha = 0.55f * alpha)),
        contentPadding = PaddingValues(4.dp),
        modifier = modifier.height(66.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = SyttoColors.PurpleSoft.copy(alpha = alpha),
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = SyttoColors.TextSecondary.copy(alpha = alpha),
                fontSize = 9.sp
            )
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
