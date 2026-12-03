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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sytto.soundremote.engine.RemoteEngine
import com.sytto.soundremote.ir.IrScanMode
import com.sytto.soundremote.ir.IrScannerCatalog
import com.sytto.soundremote.ir.PanasonicSoundbarProfiles
import com.sytto.soundremote.ir.SoundbarCommand
import com.sytto.soundremote.ir.SoundbarIrProfile
import com.sytto.soundremote.ui.theme.SyttoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class CalibTab(val title: String) {
    SCANNER("Buscador"),
    MAPPER("Mapear"),
    PROFILES("Perfiles")
}

/**
 * Calibrador y Buscador Automático IR multiprotocolo para Panasonic SC-HTB100 (Actions ATS281x):
 * Cubre RC5, RC6, TC9012, NEC, NEC extendido y Panasonic Kaseikyo.
 */
@Composable
fun IrCalibrationDialog(
    hasIr: Boolean,
    currentProfile: SoundbarIrProfile,
    onSelectProfile: (SoundbarIrProfile) -> Unit,
    onTestProfile: (SoundbarIrProfile, SoundbarCommand) -> Unit,
    onCustomMappingChanged: () -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var activeTab by remember { mutableStateOf(CalibTab.SCANNER) }
    var scanMode by remember { mutableStateOf(IrScanMode.RC5_ALL) }
    var statusMsg by remember {
        mutableStateOf(
            if (hasIr) {
                "Apunta el aro del flash trasero del POCO F8 Pro hacia la barra encendida. Empieza por RC5 (25s), luego RC6, OEM, 9012 y NEC."
            } else {
                "Este teléfono no dispone de emisor IR."
            }
        )
    }

    val scanTargets = remember(scanMode) { IrScannerCatalog.targetsFor(scanMode) }
    var scanRunning by remember { mutableStateOf(false) }
    var scanTargetIdx by remember { mutableIntStateOf(0) }
    var scanCmdByte by remember { mutableIntStateOf(0x0C) }
    var lastHitTarget by remember { mutableStateOf(scanTargets.first()) }

    // Bucle de escaneo con separación anti-rebote (180 ms) para receptores Actions ATS281x
    LaunchedEffect(scanRunning, scanMode) {
        if (!scanRunning || !hasIr) return@LaunchedEffect
        val targets = scanTargets
        var idx = scanTargetIdx.coerceIn(0, (targets.size - 1).coerceAtLeast(0))
        while (scanRunning && idx < targets.size) {
            val target = targets[idx]
            scanTargetIdx = idx
            lastHitTarget = target
            val probes = IrScannerCatalog.probeCommandsFor(scanMode, target)
            for (cmd in probes) {
                if (!scanRunning) break
                scanCmdByte = cmd
                val spec = target.specForCommand(cmd)
                withContext(Dispatchers.IO) {
                    RemoteEngine.transmitSpecNow(spec)
                }
                delay(180L)
            }
            if (!scanRunning) break
            delay(200L)
            idx++
        }
        if (scanRunning) {
            scanRunning = false
            statusMsg = "Fin de ${scanMode.shortTitle}. Prueba el siguiente protocolo arriba."
        }
    }

    // --- Estado del Mapeador de teclas ---
    var mapTarget by remember { mutableStateOf(lastHitTarget) }
    var mapCmdByte by remember { mutableIntStateOf(0x00) }
    var mapAutoRunning by remember { mutableStateOf(false) }
    var mappedRefreshTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(mapAutoRunning, mapTarget) {
        if (!mapAutoRunning || !hasIr) return@LaunchedEffect
        val maxByte = mapTarget.maxCommandByte
        var c = mapCmdByte.coerceIn(0, maxByte)
        while (mapAutoRunning && c <= maxByte) {
            mapCmdByte = c
            val spec = mapTarget.specForCommand(c)
            withContext(Dispatchers.IO) {
                RemoteEngine.transmitSpecNow(spec)
            }
            delay(650L)
            c++
        }
        mapAutoRunning = false
    }

    // --- Estado de Perfiles / Pronto ---
    var selectedProfile by remember { mutableStateOf(currentProfile) }
    var selectedProntoCmd by remember { mutableStateOf(SoundbarCommand.POWER) }
    var prontoInput by remember(selectedProntoCmd, mappedRefreshTick) {
        mutableStateOf(RemoteEngine.getCustomProntoHex(selectedProntoCmd).orEmpty())
    }

    AlertDialog(
        onDismissRequest = {
            scanRunning = false
            mapAutoRunning = false
            onDismiss()
        },
        containerColor = SyttoColors.SurfaceDark,
        titleContentColor = SyttoColors.GoldBright,
        title = {
            Column {
                Text(
                    text = "Buscador IR Multiprotocolo",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    text = "Hardware: ${RemoteEngine.describeIrHardware()}",
                    color = SyttoColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Pestañas principales
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CalibTab.entries.forEach { tab ->
                        val active = tab == activeTab
                        Button(
                            onClick = {
                                scanRunning = false
                                mapAutoRunning = false
                                if (tab == CalibTab.MAPPER) {
                                    mapTarget = lastHitTarget
                                    mapCmdByte = scanCmdByte.coerceIn(0, mapTarget.maxCommandByte)
                                }
                                activeTab = tab
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (active) SyttoColors.PurplePrimary else SyttoColors.ObsidianBg,
                                contentColor = if (active) SyttoColors.GoldBright else SyttoColors.TextSecondary
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (active) SyttoColors.GoldMetallic else SyttoColors.PurpleMuted
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                        ) {
                            Text(tab.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }

                Text(
                    text = statusMsg,
                    color = SyttoColors.GoldMetallic,
                    fontSize = 12.sp
                )

                when (activeTab) {
                    CalibTab.SCANNER -> {
                        // Selector de los 5 modos de protocolo (fila 1: RC5, RC6, OEM; fila 2: 9012, NEC)
                        val row1 = listOf(IrScanMode.RC5_ALL, IrScanMode.RC6_AUDIO, IrScanMode.OEM_DEEP)
                        val row2 = listOf(IrScanMode.TC9012_ALL, IrScanMode.NEC_ALL_DEEP)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            row1.forEach { mode ->
                                val selected = mode == scanMode
                                OutlinedButton(
                                    onClick = {
                                        scanRunning = false
                                        scanMode = mode
                                        scanTargetIdx = 0
                                        statusMsg = mode.description
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) SyttoColors.GoldBright else SyttoColors.PurpleMuted
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (selected) SyttoColors.GoldSurface else Color.Transparent,
                                        contentColor = if (selected) SyttoColors.GoldBright else SyttoColors.TextSecondary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                ) { Text(mode.shortTitle, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row2.forEach { mode ->
                                val selected = mode == scanMode
                                OutlinedButton(
                                    onClick = {
                                        scanRunning = false
                                        scanMode = mode
                                        scanTargetIdx = 0
                                        statusMsg = mode.description
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) SyttoColors.GoldBright else SyttoColors.PurpleMuted
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (selected) SyttoColors.GoldSurface else Color.Transparent,
                                        contentColor = if (selected) SyttoColors.GoldBright else SyttoColors.TextSecondary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                ) { Text(mode.shortTitle, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                            }
                        }

                        // Tarjeta en vivo del código que se está probando
                        val currentTarget = scanTargets.getOrElse(scanTargetIdx) { scanTargets.first() }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SyttoColors.ObsidianBg,
                            border = BorderStroke(1.2.dp, SyttoColors.GoldMetallic.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Text(
                                    text = "${scanTargetIdx + 1} / ${scanTargets.size} · ${currentTarget.label}",
                                    color = SyttoColors.GoldBright,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "${currentTarget.shortHex()}  ·  cmd 0x%02X".format(scanCmdByte),
                                    color = SyttoColors.PurpleSoft,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp
                                )
                                LinearProgressIndicator(
                                    progress = { (scanTargetIdx + 1).toFloat() / scanTargets.size.coerceAtLeast(1) },
                                    color = SyttoColors.GoldBright,
                                    trackColor = SyttoColors.SurfaceElevated,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // Botón grande INICIAR / ¡REACCIONÓ! PARAR
                        Button(
                            enabled = hasIr,
                            onClick = {
                                if (scanRunning) {
                                    scanRunning = false
                                    lastHitTarget = scanTargets.getOrElse(scanTargetIdx) { scanTargets.first() }
                                    statusMsg = "Pausado en ${lastHitTarget.label}. Usa ◀ / Reenviar y pulsa «Mapear teclas»."
                                } else {
                                    if (scanTargetIdx >= scanTargets.size - 1) scanTargetIdx = 0
                                    scanRunning = true
                                    statusMsg = "Escaneando ${scanMode.shortTitle}... En cuanto la barra parpadee o cambie el LED, pulsa PARAR."
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (scanRunning) SyttoColors.PowerRed else SyttoColors.PurplePrimary,
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.5.dp, SyttoColors.GoldBright),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text(
                                text = if (scanRunning) "⏹ ¡REACCIONÓ! PARAR" else "▶ INICIAR ESCÁNER (${scanMode.shortTitle})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        // Paso manual fino
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                enabled = hasIr && !scanRunning && scanTargetIdx > 0,
                                onClick = {
                                    scanTargetIdx = (scanTargetIdx - 1).coerceAtLeast(0)
                                    val t = scanTargets[scanTargetIdx]
                                    lastHitTarget = t
                                    val probe = IrScannerCatalog.probeCommandsFor(scanMode, t).first()
                                    scanCmdByte = probe
                                    RemoteEngine.transmitSpecAsync(t.specForCommand(probe))
                                    statusMsg = "Probando ${t.label} (cmd 0x%02X)".format(probe)
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("◀ Anterior", fontSize = 11.sp) }

                            OutlinedButton(
                                enabled = hasIr && !scanRunning,
                                onClick = {
                                    val t = scanTargets.getOrElse(scanTargetIdx) { scanTargets.first() }
                                    lastHitTarget = t
                                    RemoteEngine.transmitSpecAsync(t.specForCommand(scanCmdByte))
                                    statusMsg = "Reenviado ${t.shortHex()} cmd 0x%02X".format(scanCmdByte)
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("Reenviar", fontSize = 11.sp) }

                            OutlinedButton(
                                enabled = hasIr && !scanRunning && scanTargetIdx < scanTargets.size - 1,
                                onClick = {
                                    scanTargetIdx = (scanTargetIdx + 1).coerceAtMost(scanTargets.size - 1)
                                    val t = scanTargets[scanTargetIdx]
                                    lastHitTarget = t
                                    val probe = IrScannerCatalog.probeCommandsFor(scanMode, t).first()
                                    scanCmdByte = probe
                                    RemoteEngine.transmitSpecAsync(t.specForCommand(probe))
                                    statusMsg = "Probando ${t.label} (cmd 0x%02X)".format(probe)
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("Siguiente ▶", fontSize = 11.sp) }
                        }

                        Button(
                            enabled = hasIr && !scanRunning,
                            onClick = {
                                mapTarget = scanTargets.getOrElse(scanTargetIdx) { scanTargets.first() }
                                mapCmdByte = scanCmdByte.coerceIn(0, mapTarget.maxCommandByte)
                                activeTab = CalibTab.MAPPER
                                statusMsg = "Mapeador listo para ${mapTarget.label}."
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SyttoColors.GoldSurface,
                                contentColor = SyttoColors.GoldBright
                            ),
                            border = BorderStroke(1.dp, SyttoColors.GoldMetallic),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Mapear teclas de ${currentTarget.shortHex()} →", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        HorizontalDivider(color = SyttoColors.PurpleMuted.copy(alpha = 0.45f))

                        OutlinedButton(
                            enabled = hasIr && !scanRunning,
                            onClick = {
                                RemoteEngine.emitCameraTestBurst()
                                statusMsg = "Ráfaga IR 2s activa en el aro del flash trasero."
                            },
                            border = BorderStroke(1.dp, SyttoColors.PurpleMuted),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Test LED IR (ráfaga 2s)", fontSize = 11.sp, color = SyttoColors.PurpleSoft)
                        }
                    }

                    CalibTab.MAPPER -> {
                        val maxByte = mapTarget.maxCommandByte
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SyttoColors.ObsidianBg,
                            border = BorderStroke(1.dp, SyttoColors.GoldMetallic.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Text(
                                    text = "Dirección: ${mapTarget.label}",
                                    color = SyttoColors.GoldBright,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Comando actual: 0x%02X  ($mapCmdByte / $maxByte)".format(mapCmdByte),
                                    color = SyttoColors.PurpleSoft,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                LinearProgressIndicator(
                                    progress = { (mapCmdByte + 1).toFloat() / (maxByte + 1) },
                                    color = SyttoColors.GoldBright,
                                    trackColor = SyttoColors.SurfaceElevated,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                enabled = hasIr && !mapAutoRunning,
                                onClick = {
                                    mapCmdByte = (mapCmdByte - 1).coerceAtLeast(0)
                                    RemoteEngine.transmitSpecAsync(mapTarget.specForCommand(mapCmdByte))
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("◀ -1", fontSize = 12.sp) }

                            Button(
                                enabled = hasIr,
                                onClick = {
                                    mapAutoRunning = !mapAutoRunning
                                    statusMsg = if (mapAutoRunning) {
                                        "Probando comandos. Cuando la barra haga algo, pulsa Parar y asigna la tecla."
                                    } else {
                                        "Pausado en 0x%02X. Pulsa la tecla abajo para guardarla.".format(mapCmdByte)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (mapAutoRunning) SyttoColors.PowerRed else SyttoColors.PurplePrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                modifier = Modifier.weight(1.4f)
                            ) {
                                Text(
                                    text = if (mapAutoRunning) "⏹ Parar" else "▶ Barrer",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedButton(
                                enabled = hasIr && !mapAutoRunning,
                                onClick = {
                                    mapCmdByte = (mapCmdByte + 1).coerceAtMost(maxByte)
                                    RemoteEngine.transmitSpecAsync(mapTarget.specForCommand(mapCmdByte))
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("+1 ▶", fontSize = 12.sp) }
                        }

                        OutlinedButton(
                            enabled = hasIr && !mapAutoRunning,
                            onClick = {
                                RemoteEngine.transmitSpecAsync(mapTarget.specForCommand(mapCmdByte))
                                statusMsg = "Reenviado ${mapTarget.shortHex()} cmd 0x%02X".format(mapCmdByte)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Reenviar 0x%02X ahora".format(mapCmdByte), fontSize = 12.sp, color = SyttoColors.GoldBright)
                        }

                        Text(
                            text = "Guardar 0x%02X en la tecla:".format(mapCmdByte),
                            color = SyttoColors.GoldMetallic,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        val tick = mappedRefreshTick
                        SoundbarCommand.entries.chunked(3).forEach { rowCmds ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowCmds.forEach { cmd ->
                                    val savedSpec = remember(cmd, tick) { RemoteEngine.getCustomSpec(cmd) }
                                    val hasSaved = savedSpec != null
                                    OutlinedButton(
                                        onClick = {
                                            mapAutoRunning = false
                                            val spec = mapTarget.specForCommand(mapCmdByte)
                                            RemoteEngine.saveCustomSpec(cmd, spec)
                                            mappedRefreshTick++
                                            onCustomMappingChanged()
                                            statusMsg = "Guardado ${cmd.shortLabel} = ${spec.displayShort()}"
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (hasSaved) SyttoColors.GoldBright else SyttoColors.PurpleMuted
                                        ),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = if (hasSaved) SyttoColors.GoldSurface else Color.Transparent,
                                            contentColor = if (hasSaved) SyttoColors.GoldBright else SyttoColors.TextPrimary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                    ) {
                                        Text(
                                            text = if (hasSaved) "✓ ${cmd.shortLabel}" else cmd.shortLabel,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val summary = RemoteEngine.exportCustomSpecsSummary()
                                    clipboard.setText(AnnotatedString(summary))
                                    statusMsg = "Resumen copiado al portapapeles."
                                },
                                border = BorderStroke(1.dp, SyttoColors.GoldMetallic),
                                modifier = Modifier.weight(1f)
                            ) { Text("Copiar códigos", fontSize = 11.sp, color = SyttoColors.GoldBright) }

                            OutlinedButton(
                                onClick = {
                                    RemoteEngine.clearAllCustomSpecs()
                                    mappedRefreshTick++
                                    onCustomMappingChanged()
                                    statusMsg = "Mapeos borrados."
                                },
                                border = BorderStroke(1.dp, SyttoColors.PowerRed.copy(alpha = 0.7f)),
                                modifier = Modifier.weight(1f)
                            ) { Text("Borrar todos", fontSize = 11.sp, color = SyttoColors.PowerRed) }
                        }
                    }

                    CalibTab.PROFILES -> {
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
                                        statusMsg = "Perfil seleccionado: ${profile.name}"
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
                                            statusMsg = "Perfil seleccionado: ${profile.name}"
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                enabled = hasIr,
                                onClick = {
                                    onTestProfile(selectedProfile, SoundbarCommand.POWER)
                                    statusMsg = "Enviado POWER (${selectedProfile.name})"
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
                                    statusMsg = "Enviado VOL + (${selectedProfile.name})"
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
                                    statusMsg = "Enviado MUTE (${selectedProfile.name})"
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

                        Text(
                            text = "Código Pronto Hex manual (opcional):",
                            color = SyttoColors.PurpleSoft,
                            fontSize = 12.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                SoundbarCommand.POWER,
                                SoundbarCommand.VOL_UP,
                                SoundbarCommand.VOL_DOWN,
                                SoundbarCommand.MUTE
                            ).forEach { cmd ->
                                val active = cmd == selectedProntoCmd
                                OutlinedButton(
                                    onClick = { selectedProntoCmd = cmd },
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (active) SyttoColors.GoldBright else SyttoColors.PurpleMuted
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = cmd.shortLabel,
                                        fontSize = 10.sp,
                                        color = if (active) SyttoColors.GoldBright else SyttoColors.TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = prontoInput,
                            onValueChange = { prontoInput = it },
                            label = { Text("Pronto Hex para ${selectedProntoCmd.label}", fontSize = 11.sp) },
                            placeholder = { Text("0000 006D ...", fontSize = 11.sp) },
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
                                    statusMsg = if (ok) "Pronto Hex emitido." else "Pronto Hex no válido."
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Probar", fontSize = 12.sp) }

                            Button(
                                onClick = {
                                    val saved = RemoteEngine.saveCustomProntoHex(selectedProntoCmd, prontoInput)
                                    mappedRefreshTick++
                                    onCustomMappingChanged()
                                    statusMsg = when {
                                        prontoInput.isBlank() -> "Restaurado código por defecto."
                                        saved -> "Guardado Pronto Hex para ${selectedProntoCmd.shortLabel}."
                                        else -> "Formato Pronto Hex no válido."
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SyttoColors.PurplePrimary),
                                modifier = Modifier.weight(1f)
                            ) { Text("Guardar", fontSize = 12.sp) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    scanRunning = false
                    mapAutoRunning = false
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
