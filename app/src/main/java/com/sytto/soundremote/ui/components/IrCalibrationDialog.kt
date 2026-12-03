package com.sytto.soundremote.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sytto.soundremote.engine.RemoteEngine
import com.sytto.soundremote.ir.PanasonicSoundbarProfiles
import com.sytto.soundremote.ir.SoundbarCommand
import com.sytto.soundremote.ir.SoundbarIrProfile
import com.sytto.soundremote.ui.theme.SyttoColors

/**
 * Calibrador IR rápido (10 segundos) para la Panasonic SC-HTB100.
 * Permite probar cada perfil candidato delante de la barra y, si hiciera falta,
 * asignar un código Pronto Hex personalizado a cualquier tecla sin recompilar la app.
 */
@Composable
fun IrCalibrationDialog(
    hasIr: Boolean,
    currentProfile: SoundbarIrProfile,
    onSelectProfile: (SoundbarIrProfile) -> Unit,
    onTestProfile: (SoundbarIrProfile, SoundbarCommand) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedProfile by remember { mutableStateOf(currentProfile) }
    var testNotice by remember {
        mutableStateOf(
            if (hasIr) {
                "Apunta el móvil hacia la barra SC-HTB100, elige un perfil y pulsa los botones de prueba."
            } else {
                "Este teléfono no dispone de emisor IR. Puedes usar HDMI ARC por Wi-Fi."
            }
        )
    }
    var showAdvancedPronto by remember { mutableStateOf(false) }
    var selectedCmd by remember { mutableStateOf(SoundbarCommand.POWER) }
    var prontoInput by remember(selectedCmd) {
        mutableStateOf(RemoteEngine.getCustomProntoHex(selectedCmd).orEmpty())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SyttoColors.SurfaceDark,
        titleContentColor = SyttoColors.GoldBright,
        title = {
            Text(
                text = "Calibrador IR · SC-HTB100",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = testNotice,
                    color = SyttoColors.TextSecondary,
                    fontSize = 12.sp
                )

                PanasonicSoundbarProfiles.all.forEach { profile ->
                    val isSelected = profile.id == selectedProfile.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) SyttoColors.SurfaceElevated else SyttoColors.ObsidianBg,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) SyttoColors.GoldMetallic else SyttoColors.PurpleMuted
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedProfile = profile
                                onSelectProfile(profile)
                                testNotice = "Perfil seleccionado: ${profile.name}"
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    selectedProfile = profile
                                    onSelectProfile(profile)
                                    testNotice = "Perfil seleccionado: ${profile.name}"
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = SyttoColors.GoldBright,
                                    unselectedColor = SyttoColors.PurpleSoft
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.name,
                                    color = SyttoColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = profile.description,
                                    color = SyttoColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                // Botones de prueba en vivo
                Text(
                    text = "Probar perfil activo ahora:",
                    color = SyttoColors.GoldMetallic,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        enabled = hasIr,
                        onClick = {
                            onTestProfile(selectedProfile, SoundbarCommand.POWER)
                            testNotice = "Enviado POWER (${selectedProfile.name})"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SyttoColors.PowerRed),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) { Text("Power", fontSize = 12.sp, fontWeight = FontWeight.Bold) }

                    Button(
                        enabled = hasIr,
                        onClick = {
                            onTestProfile(selectedProfile, SoundbarCommand.VOL_UP)
                            testNotice = "Enviado VOL + (${selectedProfile.name})"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SyttoColors.PurplePrimary),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) { Text("Vol +", fontSize = 12.sp, fontWeight = FontWeight.Bold) }

                    Button(
                        enabled = hasIr,
                        onClick = {
                            onTestProfile(selectedProfile, SoundbarCommand.MUTE)
                            testNotice = "Enviado MUTE (${selectedProfile.name})"
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SyttoColors.GoldSurface,
                            contentColor = SyttoColors.GoldBright
                        ),
                        border = BorderStroke(1.dp, SyttoColors.GoldMetallic),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) { Text("Mute", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }

                HorizontalDivider(color = SyttoColors.PurpleMuted.copy(alpha = 0.5f))

                TextButton(
                    onClick = { showAdvancedPronto = !showAdvancedPronto },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (showAdvancedPronto) {
                            "Ocultar ajuste avanzado Pronto Hex ▲"
                        } else {
                            "Avanzado: pegar código Pronto Hex por botón ▼"
                        },
                        color = SyttoColors.PurpleSoft,
                        fontSize = 12.sp
                    )
                }

                if (showAdvancedPronto) {
                    val quickCommands = listOf(
                        SoundbarCommand.POWER,
                        SoundbarCommand.VOL_UP,
                        SoundbarCommand.VOL_DOWN,
                        SoundbarCommand.MUTE,
                        SoundbarCommand.SOURCE,
                        SoundbarCommand.BLUETOOTH,
                        SoundbarCommand.EQ
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        quickCommands.take(4).forEach { cmd ->
                            val active = cmd == selectedCmd
                            OutlinedButton(
                                onClick = { selectedCmd = cmd },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (active) SyttoColors.GoldBright else SyttoColors.PurpleMuted
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = cmd.name.replace("_", " "),
                                    fontSize = 9.sp,
                                    color = if (active) SyttoColors.GoldBright else SyttoColors.TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        quickCommands.drop(4).forEach { cmd ->
                            val active = cmd == selectedCmd
                            OutlinedButton(
                                onClick = { selectedCmd = cmd },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (active) SyttoColors.GoldBright else SyttoColors.PurpleMuted
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = cmd.name,
                                    fontSize = 9.sp,
                                    color = if (active) SyttoColors.GoldBright else SyttoColors.TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = prontoInput,
                        onValueChange = { prontoInput = it },
                        label = { Text("Pronto Hex para ${selectedCmd.label}", fontSize = 11.sp) },
                        placeholder = { Text("0000 0070 0000 0032 ...", fontSize = 11.sp) },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            enabled = hasIr && prontoInput.isNotBlank(),
                            onClick = {
                                val ok = RemoteEngine.testRawProntoHex(prontoInput)
                                testNotice = if (ok) {
                                    "Código Pronto Hex emitido correctamente."
                                } else {
                                    "Formato Pronto Hex no válido."
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Probar", fontSize = 12.sp) }

                        Button(
                            onClick = {
                                val saved = RemoteEngine.saveCustomProntoHex(selectedCmd, prontoInput)
                                testNotice = when {
                                    prontoInput.isBlank() -> "Restaurado código por defecto para ${selectedCmd.label}."
                                    saved -> "Guardado código personalizado para ${selectedCmd.label}."
                                    else -> "Formato Pronto Hex no válido (no guardado)."
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SyttoColors.PurplePrimary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        ) { Text("Guardar", fontSize = 12.sp) }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSelectProfile(selectedProfile)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = SyttoColors.GoldMetallic,
                    contentColor = SyttoColors.ObsidianBg
                )
            ) {
                Text("Listo", fontWeight = FontWeight.Bold)
            }
        }
    )
}
