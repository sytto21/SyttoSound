package com.sytto.soundremote.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sytto.soundremote.ir.SamsungIr
import com.sytto.soundremote.ui.theme.SyttoColors

/**
 * Mando completo de TV Samsung QN93A integrado en SyttoSound con estética Morado y Oro.
 * Volumen y Mute se enrutan mediante el motor inteligente (HDMI ARC hacia la barra o IR directo).
 */
@Composable
fun TvRemoteView(
    onPowerTv: () -> Unit,
    onPressTv: (wsKey: String, irCmd: Int) -> Unit,
    onVolumeUp: () -> Unit,
    onVolumeDown: () -> Unit,
    onMute: () -> Unit,
    onLaunchApp: (appId: String) -> Unit
) {
    var showNumpad by remember { mutableStateOf(false) }
    val btnShape = RoundedCornerShape(16.dp)

    val mainBtnColors = ButtonDefaults.buttonColors(
        containerColor = SyttoColors.SurfaceElevated,
        contentColor = SyttoColors.TextPrimary
    )
    val purpleBtnColors = ButtonDefaults.buttonColors(
        containerColor = SyttoColors.PurplePrimary,
        contentColor = Color.White
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Fila 1: POWER, HDMI, HOME, 123
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onPowerTv,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SyttoColors.PowerRed,
                    contentColor = Color.White
                ),
                border = BorderStroke(1.dp, SyttoColors.GoldBright.copy(alpha = 0.45f)),
                shape = btnShape,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
            ) { Text("POWER", fontSize = 14.sp, fontWeight = FontWeight.Bold) }

            Button(
                onClick = { onPressTv("KEY_SOURCE", SamsungIr.Cmd.SOURCE) },
                colors = mainBtnColors,
                border = BorderStroke(1.dp, SyttoColors.PurpleBright.copy(alpha = 0.4f)),
                shape = btnShape,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
            ) { Text("HDMI", fontSize = 14.sp, fontWeight = FontWeight.Bold) }

            Button(
                onClick = { onPressTv("KEY_HOME", SamsungIr.Cmd.HOME) },
                colors = mainBtnColors,
                border = BorderStroke(1.dp, SyttoColors.PurpleBright.copy(alpha = 0.4f)),
                shape = btnShape,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
            ) { Text("HOME", fontSize = 14.sp, fontWeight = FontWeight.Bold) }

            OutlinedButton(
                onClick = { showNumpad = !showNumpad },
                shape = btnShape,
                border = BorderStroke(
                    1.dp,
                    if (showNumpad) SyttoColors.GoldBright else SyttoColors.GoldMetallic.copy(alpha = 0.6f)
                ),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SyttoColors.GoldBright),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
            ) { Text("123", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        }

        // Teclado numérico desplegable
        if (showNumpad) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val rows = listOf(
                    listOf(
                        "1" to ("KEY_1" to SamsungIr.Cmd.NUM_1),
                        "2" to ("KEY_2" to SamsungIr.Cmd.NUM_2),
                        "3" to ("KEY_3" to SamsungIr.Cmd.NUM_3)
                    ),
                    listOf(
                        "4" to ("KEY_4" to SamsungIr.Cmd.NUM_4),
                        "5" to ("KEY_5" to SamsungIr.Cmd.NUM_5),
                        "6" to ("KEY_6" to SamsungIr.Cmd.NUM_6)
                    ),
                    listOf(
                        "7" to ("KEY_7" to SamsungIr.Cmd.NUM_7),
                        "8" to ("KEY_8" to SamsungIr.Cmd.NUM_8),
                        "9" to ("KEY_9" to SamsungIr.Cmd.NUM_9)
                    )
                )
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { (label, cmd) ->
                            Button(
                                onClick = { onPressTv(cmd.first, cmd.second) },
                                colors = mainBtnColors,
                                shape = btnShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                            ) { Text(label, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showNumpad = false },
                        shape = btnShape,
                        border = BorderStroke(1.dp, SyttoColors.GoldMetallic.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SyttoColors.GoldBright),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) { Text("Cerrar", fontSize = 14.sp) }
                    Button(
                        onClick = { onPressTv("KEY_0", SamsungIr.Cmd.NUM_0) },
                        colors = mainBtnColors,
                        shape = btnShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) { Text("0", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { onPressTv("KEY_ENTER", SamsungIr.Cmd.ENTER) },
                        colors = purpleBtnColors,
                        shape = btnShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) { Text("OK", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }

        // Cruceta D-Pad grande
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { onPressTv("KEY_UP", SamsungIr.Cmd.UP) },
                colors = mainBtnColors,
                border = BorderStroke(1.dp, SyttoColors.PurpleMuted),
                shape = btnShape,
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
            ) { Text("▲", fontSize = 22.sp, color = SyttoColors.PurpleSoft) }
            Spacer(Modifier.weight(1f))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onPressTv("KEY_LEFT", SamsungIr.Cmd.LEFT) },
                colors = mainBtnColors,
                border = BorderStroke(1.dp, SyttoColors.PurpleMuted),
                shape = btnShape,
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
            ) { Text("◀", fontSize = 22.sp, color = SyttoColors.PurpleSoft) }

            Button(
                onClick = { onPressTv("KEY_ENTER", SamsungIr.Cmd.ENTER) },
                colors = purpleBtnColors,
                border = BorderStroke(1.5.dp, SyttoColors.GoldMetallic),
                shape = btnShape,
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
            ) { Text("OK", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = SyttoColors.GoldBright) }

            Button(
                onClick = { onPressTv("KEY_RIGHT", SamsungIr.Cmd.RIGHT) },
                colors = mainBtnColors,
                border = BorderStroke(1.dp, SyttoColors.PurpleMuted),
                shape = btnShape,
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
            ) { Text("▶", fontSize = 22.sp, color = SyttoColors.PurpleSoft) }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onPressTv("KEY_RETURN", SamsungIr.Cmd.RETURN) },
                colors = mainBtnColors,
                border = BorderStroke(1.dp, SyttoColors.PurpleMuted),
                shape = btnShape,
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
            ) { Text("Atrás", fontSize = 16.sp, fontWeight = FontWeight.Bold) }

            Button(
                onClick = { onPressTv("KEY_DOWN", SamsungIr.Cmd.DOWN) },
                colors = mainBtnColors,
                border = BorderStroke(1.dp, SyttoColors.PurpleMuted),
                shape = btnShape,
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
            ) { Text("▼", fontSize = 22.sp, color = SyttoColors.PurpleSoft) }

            Button(
                onClick = onMute,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SyttoColors.GoldSurface,
                    contentColor = SyttoColors.GoldBright
                ),
                border = BorderStroke(1.dp, SyttoColors.GoldMetallic),
                shape = btnShape,
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
            ) { Text("Mute", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        }

        // Volumen (enrutado al audio activo / HDMI ARC) y Canales
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onVolumeUp,
                colors = purpleBtnColors,
                border = BorderStroke(1.dp, SyttoColors.GoldMetallic.copy(alpha = 0.6f)),
                shape = btnShape,
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
            ) { Text("Vol +", fontSize = 19.sp, fontWeight = FontWeight.Bold) }

            Button(
                onClick = { onPressTv("KEY_CHUP", SamsungIr.Cmd.CH_UP) },
                colors = mainBtnColors,
                border = BorderStroke(1.dp, SyttoColors.PurpleBright.copy(alpha = 0.45f)),
                shape = btnShape,
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
            ) { Text("Ch +", fontSize = 19.sp, fontWeight = FontWeight.Bold) }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onVolumeDown,
                colors = purpleBtnColors,
                border = BorderStroke(1.dp, SyttoColors.GoldMetallic.copy(alpha = 0.6f)),
                shape = btnShape,
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
            ) { Text("Vol -", fontSize = 19.sp, fontWeight = FontWeight.Bold) }

            Button(
                onClick = { onPressTv("KEY_CHDOWN", SamsungIr.Cmd.CH_DOWN) },
                colors = mainBtnColors,
                border = BorderStroke(1.dp, SyttoColors.PurpleBright.copy(alpha = 0.45f)),
                shape = btnShape,
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
            ) { Text("Ch -", fontSize = 19.sp, fontWeight = FontWeight.Bold) }
        }

        // Botones de colores
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onPressTv("KEY_RED", SamsungIr.Cmd.RED) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                shape = btnShape,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
            ) { Text("R", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            Button(
                onClick = { onPressTv("KEY_GREEN", SamsungIr.Cmd.GREEN) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF388E3C)),
                shape = btnShape,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
            ) { Text("V", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            Button(
                onClick = { onPressTv("KEY_YELLOW", SamsungIr.Cmd.YELLOW) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFBC02D)),
                shape = btnShape,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
            ) { Text("A", color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            Button(
                onClick = { onPressTv("KEY_BLUE", SamsungIr.Cmd.BLUE) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2)),
                shape = btnShape,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
            ) { Text("Az", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        }

        // Apps rápidas (2x2)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { onLaunchApp("3201907018807") },
                shape = btnShape,
                border = BorderStroke(1.dp, SyttoColors.GoldMetallic.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SyttoColors.TextPrimary),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) { Text("Netflix", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = { onLaunchApp("3201910019365") },
                shape = btnShape,
                border = BorderStroke(1.dp, SyttoColors.GoldMetallic.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SyttoColors.TextPrimary),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) { Text("Prime", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { onLaunchApp("3202301029760") },
                shape = btnShape,
                border = BorderStroke(1.dp, SyttoColors.GoldMetallic.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SyttoColors.TextPrimary),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) { Text("Max (HBO)", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = { onLaunchApp("3202208028071") },
                shape = btnShape,
                border = BorderStroke(1.dp, SyttoColors.GoldMetallic.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SyttoColors.TextPrimary),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) { Text("SkyShowtime", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        }
    }
}
