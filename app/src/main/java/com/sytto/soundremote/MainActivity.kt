package com.sytto.soundremote

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.sytto.soundremote.engine.DeliveryChannel
import com.sytto.soundremote.engine.RemoteEngine
import com.sytto.soundremote.engine.RemoteTab
import com.sytto.soundremote.engine.RoutingLogic
import com.sytto.soundremote.engine.SoundbarControlMode
import com.sytto.soundremote.engine.VolumeTarget
import com.sytto.soundremote.engine.WsStatus
import com.sytto.soundremote.ir.SoundbarCommand
import com.sytto.soundremote.ui.components.IrCalibrationDialog
import com.sytto.soundremote.ui.components.SoundbarRemoteView
import com.sytto.soundremote.ui.components.TvRemoteView
import com.sytto.soundremote.ui.theme.SyttoColors
import com.sytto.soundremote.ui.theme.SyttoHaptics
import com.sytto.soundremote.ui.theme.SyttoSoundTheme

class MainActivity : ComponentActivity() {

    @Volatile
    private var currentActiveTab: RemoteTab = RemoteTab.SOUNDBAR

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (RemoteEngine.isVolumeKeysEnabled()) {
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    SyttoHaptics.click(this, RemoteEngine.isHapticsEnabled())
                    RemoteEngine.pressVolumeUp(currentActiveTab)
                    return true
                }
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    SyttoHaptics.click(this, RemoteEngine.isHapticsEnabled())
                    RemoteEngine.pressVolumeDown(currentActiveTab)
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
        currentActiveTab = RemoteEngine.getActiveTab()

        setContent {
            SyttoSoundTheme {
                val hasIr = remember { RemoteEngine.hasIrEmitter }
                var activeTab by remember { mutableStateOf(RemoteEngine.getActiveTab()) }
                var ipText by remember { mutableStateOf(RemoteEngine.getSavedIp()) }
                var wsStatus by remember { mutableStateOf(WsStatus.FAILED) }
                var statusSubtitle by remember { mutableStateOf("Conectando a TV ($ipText)...") }

                var soundbarMode by remember { mutableStateOf(RemoteEngine.getSoundbarControlMode()) }
                var selectedProfile by remember { mutableStateOf(RemoteEngine.getSelectedProfile()) }
                var volumeTarget by remember { mutableStateOf(RemoteEngine.getVolumeTarget()) }
                var volKeysEnabled by remember { mutableStateOf(RemoteEngine.isVolumeKeysEnabled()) }
                var hapticsEnabled by remember { mutableStateOf(RemoteEngine.isHapticsEnabled()) }
                var lastSoundbarFeedback by remember { mutableStateOf<String?>(null) }

                var inputText by remember { mutableStateOf("") }
                var showKeyboard by remember { mutableStateOf(false) }
                var showSettings by remember { mutableStateOf(false) }
                var showCalibration by remember { mutableStateOf(false) }
                var showIpPrompt by remember { mutableStateOf(false) }
                var ipPromptMessage by remember { mutableStateOf("") }

                fun haptic(heavy: Boolean = false) {
                    SyttoHaptics.click(this@MainActivity, hapticsEnabled, heavy)
                }

                val handleConnectionResult: (String, WsStatus, Boolean) -> Unit = { ip, status, needsPrompt ->
                    runOnUiThread {
                        ipText = ip
                        wsStatus = status
                        statusSubtitle = when (status) {
                            WsStatus.CONNECTED -> "TV conectada ($ip)"
                            WsStatus.WAITING_AUTH -> "Acepta SyttoSound en la TV ($ip)"
                            WsStatus.FAILED -> if (hasIr) "TV offline ($ip) · IR listo" else "TV offline ($ip)"
                        }
                        if (needsPrompt) {
                            ipPromptMessage =
                                "No se pudo conectar a la TV en $ip. Si cambió de IP introdúcela aquí, o pulsa Cerrar para encender por IR."
                            showIpPrompt = true
                        } else if (status == WsStatus.CONNECTED || status == WsStatus.WAITING_AUTH) {
                            showIpPrompt = false
                        }
                    }
                }

                LaunchedEffect(Unit) {
                    RemoteEngine.connectOrDiscover(
                        promptOnFail = false,
                        onUpdate = handleConnectionResult
                    )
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
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Barra superior: marca SyttoSound + estado hardware + botones Teclado y Ajustes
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
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    CapabilityPill(
                                        text = RoutingLogic.formatCapabilityBadge(hasIr, wsStatus),
                                        isActive = wsStatus == WsStatus.CONNECTED || hasIr
                                    )
                                }
                                Text(
                                    text = statusSubtitle,
                                    color = SyttoColors.TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        haptic()
                                        showKeyboard = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, SyttoColors.PurpleMuted),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SyttoColors.PurpleSoft),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Keyboard,
                                        contentDescription = "Teclado TV",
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

                        // Selector superior segmentado: Barra HTB100 ↔ TV Samsung
                        DeviceSegmentedSelector(
                            activeTab = activeTab,
                            onSelect = { tab ->
                                haptic()
                                activeTab = tab
                                currentActiveTab = tab
                                RemoteEngine.setActiveTab(tab)
                            }
                        )

                        // Contenido principal según pestaña activa
                        when (activeTab) {
                            RemoteTab.SOUNDBAR -> {
                                SoundbarRemoteView(
                                    hasIr = hasIr,
                                    controlMode = soundbarMode,
                                    activeProfileName = selectedProfile.name,
                                    lastFeedback = lastSoundbarFeedback,
                                    onControlModeChange = { mode ->
                                        haptic()
                                        soundbarMode = mode
                                        RemoteEngine.setSoundbarControlMode(mode)
                                        lastSoundbarFeedback = "Canal: ${mode.label}"
                                    },
                                    onCommand = { cmd, longHold ->
                                        haptic(heavy = cmd == SoundbarCommand.POWER || longHold)
                                        val channel = RemoteEngine.pressSoundbar(cmd, longHold)
                                        lastSoundbarFeedback = formatCommandFeedback(cmd, channel, longHold)
                                    },
                                    onOpenCalibration = {
                                        haptic()
                                        showCalibration = true
                                    }
                                )
                            }

                            RemoteTab.TV -> {
                                TvRemoteView(
                                    onPowerTv = {
                                        haptic(heavy = true)
                                        if (!RemoteEngine.isWsConnected) {
                                            statusSubtitle = "Encendiendo TV y conectando Wi-Fi..."
                                        }
                                        RemoteEngine.powerTv(handleConnectionResult)
                                    },
                                    onPressTv = { wsKey, irCmd ->
                                        haptic()
                                        RemoteEngine.pressTvKey(wsKey, irCmd)
                                    },
                                    onVolumeUp = {
                                        haptic()
                                        RemoteEngine.pressVolumeUp(RemoteTab.TV)
                                    },
                                    onVolumeDown = {
                                        haptic()
                                        RemoteEngine.pressVolumeDown(RemoteTab.TV)
                                    },
                                    onMute = {
                                        haptic()
                                        RemoteEngine.pressVolumeMute(RemoteTab.TV)
                                    },
                                    onLaunchApp = { appId ->
                                        haptic()
                                        RemoteEngine.launchTvApp(appId)
                                    }
                                )
                            }
                        }
                    }

                    // Diálogo: Calibración rápida IR SC-HTB100
                    if (showCalibration) {
                        IrCalibrationDialog(
                            hasIr = hasIr,
                            currentProfile = selectedProfile,
                            onSelectProfile = { profile ->
                                selectedProfile = profile
                                RemoteEngine.setSelectedProfileId(profile.id)
                                lastSoundbarFeedback = "Perfil IR: ${profile.name}"
                            },
                            onTestProfile = { profile, cmd ->
                                haptic(heavy = cmd == SoundbarCommand.POWER)
                                RemoteEngine.testSoundbarProfile(profile, cmd)
                            },
                            onDismiss = { showCalibration = false }
                        )
                    }

                    // Diálogo: Teclado para escribir en la TV Samsung
                    if (showKeyboard) {
                        AlertDialog(
                            onDismissRequest = { showKeyboard = false },
                            containerColor = SyttoColors.SurfaceDark,
                            titleContentColor = SyttoColors.GoldBright,
                            title = { Text("Escribir en TV Samsung", fontWeight = FontWeight.Bold) },
                            text = {
                                OutlinedTextField(
                                    value = inputText,
                                    onValueChange = { inputText = it },
                                    label = { Text("Texto para el buscador") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        if (inputText.isNotBlank()) {
                                            RemoteEngine.sendTvText(inputText)
                                            inputText = ""
                                        }
                                        showKeyboard = false
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SyttoColors.PurplePrimary)
                                ) { Text("Enviar") }
                            },
                            dismissButton = {
                                TextButton(onClick = { showKeyboard = false }) { Text("Cerrar") }
                            }
                        )
                    }

                    // Diálogo: Solicitar nueva IP si la TV no responde
                    if (showIpPrompt) {
                        AlertDialog(
                            onDismissRequest = { showIpPrompt = false },
                            containerColor = SyttoColors.SurfaceDark,
                            titleContentColor = SyttoColors.GoldBright,
                            title = { Text("IP de la TV Samsung", fontWeight = FontWeight.Bold) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(ipPromptMessage, color = SyttoColors.TextSecondary, fontSize = 13.sp)
                                    OutlinedTextField(
                                        value = ipText,
                                        onValueChange = { ipText = it },
                                        label = { Text("IP de la TV") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            showIpPrompt = false
                                            statusSubtitle = "Buscando TV en la red..."
                                            RemoteEngine.scanNetworkAndConnect(handleConnectionResult)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("Buscar TV automáticamente") }
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        val target = ipText.trim()
                                        if (target.isNotBlank()) {
                                            showIpPrompt = false
                                            statusSubtitle = "Conectando a $target..."
                                            RemoteEngine.connectToIp(target) { ip, st ->
                                                handleConnectionResult(ip, st, false)
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SyttoColors.PurplePrimary)
                                ) { Text("Conectar") }
                            },
                            dismissButton = {
                                TextButton(onClick = { showIpPrompt = false }) { Text("Cerrar") }
                            }
                        )
                    }

                    // Diálogo: Ajustes completos
                    if (showSettings) {
                        AlertDialog(
                            onDismissRequest = { showSettings = false },
                            containerColor = SyttoColors.SurfaceDark,
                            titleContentColor = SyttoColors.GoldBright,
                            title = { Text("Ajustes de SyttoSound", fontWeight = FontWeight.Bold) },
                            text = {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedTextField(
                                        value = ipText,
                                        onValueChange = { ipText = it },
                                        label = { Text("IP TV Samsung") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                val target = ipText.trim()
                                                if (target.isNotBlank()) {
                                                    statusSubtitle = "Conectando a $target..."
                                                    RemoteEngine.connectToIp(target) { ip, st ->
                                                        handleConnectionResult(ip, st, false)
                                                    }
                                                    showSettings = false
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = SyttoColors.PurplePrimary),
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Conectar", fontSize = 13.sp) }

                                        OutlinedButton(
                                            onClick = {
                                                showSettings = false
                                                statusSubtitle = "Buscando TV en la red..."
                                                RemoteEngine.scanNetworkAndConnect(handleConnectionResult)
                                            },
                                            border = BorderStroke(1.dp, SyttoColors.GoldMetallic.copy(alpha = 0.7f)),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = SyttoColors.GoldBright),
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Buscar TV", fontSize = 13.sp) }
                                    }

                                    HorizontalDivider(color = SyttoColors.PurpleMuted.copy(alpha = 0.5f))

                                    Text(
                                        text = "Enrutamiento de Volumen (y teclas físicas)",
                                        color = SyttoColors.GoldBright,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    VolumeTarget.entries.forEach { target ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    volumeTarget = target
                                                    RemoteEngine.setVolumeTarget(target)
                                                }
                                        ) {
                                            RadioButton(
                                                selected = volumeTarget == target,
                                                onClick = {
                                                    volumeTarget = target
                                                    RemoteEngine.setVolumeTarget(target)
                                                },
                                                colors = RadioButtonDefaults.colors(
                                                    selectedColor = SyttoColors.GoldBright,
                                                    unselectedColor = SyttoColors.PurpleSoft
                                                )
                                            )
                                            Text(
                                                text = target.label,
                                                color = SyttoColors.TextPrimary,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = SyttoColors.PurpleMuted.copy(alpha = 0.5f))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Teclas físicas de volumen (app abierta)",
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
            DeliveryChannel.TV_WS_ARC -> "$actionName · vía TV HDMI ARC"
            DeliveryChannel.TV_IR -> "$actionName · vía IR TV"
            DeliveryChannel.BLUETOOTH_MEDIA -> "$actionName · vía Bluetooth"
            DeliveryChannel.UNAVAILABLE -> "$actionName · requiere emisor IR o TV Wi-Fi"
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

@Composable
private fun DeviceSegmentedSelector(
    activeTab: RemoteTab,
    onSelect: (RemoteTab) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SyttoColors.SurfaceDark,
        border = BorderStroke(1.2.dp, SyttoColors.GoldMetallic.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SegmentTabButton(
                title = "Barra HTB100",
                icon = Icons.Rounded.Speaker,
                selected = activeTab == RemoteTab.SOUNDBAR,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(RemoteTab.SOUNDBAR) }
            )
            SegmentTabButton(
                title = "TV Samsung",
                icon = Icons.Rounded.Tv,
                selected = activeTab == RemoteTab.TV,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(RemoteTab.TV) }
            )
        }
    }
}

@Composable
private fun SegmentTabButton(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) SyttoColors.PurplePrimary else Color.Transparent,
            contentColor = if (selected) SyttoColors.GoldBright else SyttoColors.TextSecondary
        ),
        border = if (selected) BorderStroke(1.dp, SyttoColors.GoldBright.copy(alpha = 0.7f)) else null,
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp),
        modifier = modifier.height(46.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
