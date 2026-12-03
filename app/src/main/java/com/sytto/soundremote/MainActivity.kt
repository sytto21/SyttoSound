package com.sytto.soundremote

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sytto.soundremote.engine.DeliveryChannel
import com.sytto.soundremote.engine.RemoteEngine
import com.sytto.soundremote.engine.RoutingLogic
import com.sytto.soundremote.ir.SoundbarCommand
import com.sytto.soundremote.ui.components.IrCalibrationDialog
import com.sytto.soundremote.ui.components.SoundbarRemoteView
import com.sytto.soundremote.ui.theme.SyttoColors
import com.sytto.soundremote.ui.theme.SyttoHaptics
import com.sytto.soundremote.ui.theme.SyttoSoundTheme

class MainActivity : ComponentActivity() {

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (RemoteEngine.isVolumeKeysEnabled()) {
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    SyttoHaptics.click(this, RemoteEngine.isHapticsEnabled())
                    RemoteEngine.pressSoundbar(SoundbarCommand.VOL_UP)
                    return true
                }
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    SyttoHaptics.click(this, RemoteEngine.isHapticsEnabled())
                    RemoteEngine.pressSoundbar(SoundbarCommand.VOL_DOWN)
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (RemoteEngine.isVolumeKeysEnabled() &&
            (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
        ) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RemoteEngine.init(this)

        setContent {
            SyttoSoundTheme {
                val hasIr = remember { RemoteEngine.hasIrEmitter }
                var soundbarMode by remember { mutableStateOf(RemoteEngine.getSoundbarControlMode()) }
                var selectedProfile by remember { mutableStateOf(RemoteEngine.getSelectedProfile()) }
                var customMappedCount by remember { mutableStateOf(RemoteEngine.countCustomSpecs()) }
                var volKeysEnabled by remember { mutableStateOf(RemoteEngine.isVolumeKeysEnabled()) }
                var hapticsEnabled by remember { mutableStateOf(RemoteEngine.isHapticsEnabled()) }
                var lastFeedback by remember { mutableStateOf<String?>(null) }
                var pulseTick by remember { mutableStateOf(0) }

                var showSettings by remember { mutableStateOf(false) }
                var showCalibration by remember { mutableStateOf(false) }

                fun haptic(heavy: Boolean = false) {
                    SyttoHaptics.click(this@MainActivity, hapticsEnabled, heavy)
                }

                Surface(
                    color = SyttoColors.ObsidianBg,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Cabecera limpia: SyttoSound + estado IR + Calibrar + Ajustes
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "SyttoSound",
                                        color = SyttoColors.GoldBright,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    CapabilityPill(
                                        text = RoutingLogic.formatHardwareBadge(hasIr, soundbarMode),
                                        isActive = hasIr
                                    )
                                }
                                Text(
                                    text = "Mando Panasonic SC-HTB100",
                                    color = SyttoColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        haptic()
                                        showCalibration = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, SyttoColors.PurpleMuted),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SyttoColors.PurpleSoft),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = "Calibrar IR",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        haptic()
                                        showSettings = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, SyttoColors.GoldMetallic.copy(alpha = 0.65f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SyttoColors.GoldBright),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Settings,
                                        contentDescription = "Ajustes",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // Mando directo de la barra Panasonic SC-HTB100
                        SoundbarRemoteView(
                            hasIr = hasIr,
                            controlMode = soundbarMode,
                            activeProfileName = if (customMappedCount > 0) {
                                "Personalizado ($customMappedCount teclas)"
                            } else {
                                selectedProfile.name
                            },
                            lastFeedback = lastFeedback,
                            pulseTick = pulseTick,
                            onControlModeChange = { mode ->
                                haptic()
                                soundbarMode = mode
                                RemoteEngine.setSoundbarControlMode(mode)
                                lastFeedback = "Modo: ${mode.label}"
                            },
                            onCommand = { cmd, longHold ->
                                haptic(heavy = cmd == SoundbarCommand.POWER || longHold)
                                pulseTick++
                                val channel = RemoteEngine.pressSoundbar(cmd, longHold)
                                lastFeedback = formatCommandFeedback(cmd, channel, longHold)
                            },
                            onOpenCalibration = {
                                haptic()
                                showCalibration = true
                            }
                        )
                    }

                    // Diálogo: Calibración rápida IR SC-HTB100
                    if (showCalibration) {
                        IrCalibrationDialog(
                            hasIr = hasIr,
                            currentProfile = selectedProfile,
                            onSelectProfile = { profile ->
                                selectedProfile = profile
                                RemoteEngine.setSelectedProfileId(profile.id)
                                lastFeedback = "Perfil IR: ${profile.name}"
                            },
                            onTestProfile = { profile, cmd ->
                                haptic(heavy = cmd == SoundbarCommand.POWER)
                                RemoteEngine.testSoundbarProfile(profile, cmd)
                            },
                            onCustomMappingChanged = {
                                customMappedCount = RemoteEngine.countCustomSpecs()
                            },
                            onDismiss = { showCalibration = false }
                        )
                    }

                    // Diálogo: Ajustes sencillos de la barra
                    if (showSettings) {
                        AlertDialog(
                            onDismissRequest = { showSettings = false },
                            containerColor = SyttoColors.SurfaceDark,
                            titleContentColor = SyttoColors.GoldBright,
                            title = { Text("Ajustes de SyttoSound", fontWeight = FontWeight.Bold) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Teclas físicas de volumen controlan la barra",
                                            color = SyttoColors.TextPrimary,
                                            fontSize = 13.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Switch(
                                            checked = volKeysEnabled,
                                            onCheckedChange = { enabled ->
                                                volKeysEnabled = enabled
                                                RemoteEngine.setVolumeKeysEnabled(enabled)
                                            },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = SyttoColors.ObsidianBg,
                                                checkedTrackColor = SyttoColors.GoldMetallic
                                            )
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Vibración háptica al pulsar",
                                            color = SyttoColors.TextPrimary,
                                            fontSize = 13.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Switch(
                                            checked = hapticsEnabled,
                                            onCheckedChange = { enabled ->
                                                hapticsEnabled = enabled
                                                RemoteEngine.setHapticsEnabled(enabled)
                                            },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = SyttoColors.ObsidianBg,
                                                checkedTrackColor = SyttoColors.GoldMetallic
                                            )
                                        )
                                    }

                                    HorizontalDivider(color = SyttoColors.PurpleMuted.copy(alpha = 0.5f))

                                    OutlinedButton(
                                        onClick = {
                                            showSettings = false
                                            showCalibration = true
                                        },
                                        border = BorderStroke(1.dp, SyttoColors.GoldMetallic),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SyttoColors.GoldBright),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Calibrar perfil IR de la SC-HTB100")
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { showSettings = false }) {
                                    Text("Cerrar", color = SyttoColors.GoldBright)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    private fun formatCommandFeedback(
        command: SoundbarCommand,
        channel: DeliveryChannel,
        longHold: Boolean
    ): String {
        val actionName = if (command == SoundbarCommand.BLUETOOTH && longHold) {
            "BT Emparejamiento (3s)"
        } else {
            command.label
        }
        return when (channel) {
            DeliveryChannel.SOUNDBAR_IR -> "$actionName · enviado por IR"
            DeliveryChannel.BLUETOOTH_MEDIA -> "$actionName · vía Bluetooth"
            DeliveryChannel.UNAVAILABLE -> "$actionName · requiere emisor IR"
        }
    }
}

@Composable
private fun CapabilityPill(text: String, isActive: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (isActive) SyttoColors.SurfaceElevated else SyttoColors.SurfaceDark,
        border = BorderStroke(
            1.dp,
            if (isActive) SyttoColors.GoldMetallic.copy(alpha = 0.7f) else SyttoColors.PurpleMuted
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (isActive) SyttoColors.GoldBright else SyttoColors.WarningAmber)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = text,
                color = SyttoColors.TextPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
