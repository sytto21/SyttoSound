package com.sytto.soundremote.engine

import android.content.Context
import android.content.SharedPreferences
import com.sytto.soundremote.ir.IrFrame
import com.sytto.soundremote.ir.IrPatterns
import com.sytto.soundremote.ir.IrTransmitter
import com.sytto.soundremote.ir.PanasonicSoundbarProfiles
import com.sytto.soundremote.ir.SamsungIr
import com.sytto.soundremote.ir.SoundbarCommand
import com.sytto.soundremote.ir.SoundbarIrProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Motor unificado de SyttoSound: coordina IR (Samsung + Panasonic SC-HTB100),
 * WebSocket TV Samsung (con HDMI-ARC/Anynet+) y control Bluetooth multimedia.
 */
object RemoteEngine {
    private const val PREFS_NAME = "sytto_sound_prefs"
    private const val KEY_LAST_IP = "last_ip"
    private const val KEY_ACTIVE_TAB = "active_tab"
    private const val KEY_IR_PROFILE = "soundbar_ir_profile"
    private const val KEY_SOUNDBAR_MODE = "soundbar_control_mode"
    private const val KEY_VOLUME_TARGET = "volume_target"
    private const val KEY_VOL_KEYS = "vol_keys_in_app"
    private const val KEY_HAPTICS = "haptics_enabled"
    private const val KEY_CUSTOM_PRONTO_PREFIX = "custom_pronto_"

    private lateinit var ir: IrTransmitter
    private lateinit var ws: SamsungWsClient
    private lateinit var bt: BluetoothMediaController
    private lateinit var prefs: SharedPreferences

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var powerReconnectJob: Job? = null
    @Volatile var currentIp: String? = null

    val hasIrEmitter: Boolean
        get() = ::ir.isInitialized && ir.hasEmitter

    val isWsConnected: Boolean
        get() = ::ws.isInitialized && ws.isConnected

    fun init(context: Context) {
        if (::ir.isInitialized) return
        val appCtx = context.applicationContext
        ir = IrTransmitter(appCtx)
        ws = SamsungWsClient(appCtx)
        bt = BluetoothMediaController(appCtx)
        prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    // --- Preferencias ---

    fun getSavedIp(): String {
        val saved = prefs.getString(KEY_LAST_IP, null)?.trim().orEmpty()
        return saved.ifBlank { NetworkUtils.DEFAULT_TV_IP }
    }

    fun getActiveTab(): RemoteTab = RemoteTab.fromKey(prefs.getString(KEY_ACTIVE_TAB, null))

    fun setActiveTab(tab: RemoteTab) {
        prefs.edit().putString(KEY_ACTIVE_TAB, tab.key).apply()
    }

    fun getSelectedProfile(): SoundbarIrProfile =
        PanasonicSoundbarProfiles.findById(prefs.getString(KEY_IR_PROFILE, PanasonicSoundbarProfiles.DEFAULT_PROFILE_ID))

    fun setSelectedProfileId(profileId: String) {
        prefs.edit().putString(KEY_IR_PROFILE, profileId).apply()
    }

    fun getSoundbarControlMode(): SoundbarControlMode {
        val saved = prefs.getString(KEY_SOUNDBAR_MODE, null)
        if (saved != null) return SoundbarControlMode.fromKey(saved)
        return if (hasIrEmitter) SoundbarControlMode.DIRECT_IR else SoundbarControlMode.HDMI_ARC_TV
    }

    fun setSoundbarControlMode(mode: SoundbarControlMode) {
        prefs.edit().putString(KEY_SOUNDBAR_MODE, mode.key).apply()
    }

    fun getVolumeTarget(): VolumeTarget =
        VolumeTarget.fromKey(prefs.getString(KEY_VOLUME_TARGET, VolumeTarget.AUTO_SMART.key))

    fun setVolumeTarget(target: VolumeTarget) {
        prefs.edit().putString(KEY_VOLUME_TARGET, target.key).apply()
    }

    fun isVolumeKeysEnabled(): Boolean = prefs.getBoolean(KEY_VOL_KEYS, true)

    fun setVolumeKeysEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VOL_KEYS, enabled).apply()
    }

    fun isHapticsEnabled(): Boolean = prefs.getBoolean(KEY_HAPTICS, true)

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()
    }

    fun getCustomProntoHex(command: SoundbarCommand): String? =
        prefs.getString("$KEY_CUSTOM_PRONTO_PREFIX${command.name}", null)?.takeIf { it.isNotBlank() }

    fun saveCustomProntoHex(command: SoundbarCommand, prontoHex: String?): Boolean {
        val clean = prontoHex?.trim().orEmpty()
        if (clean.isEmpty()) {
            prefs.edit().remove("$KEY_CUSTOM_PRONTO_PREFIX${command.name}").apply()
            return true
        }
        if (IrPatterns.parseProntoHex(clean) == null) return false
        prefs.edit().putString("$KEY_CUSTOM_PRONTO_PREFIX${command.name}", clean).apply()
        return true
    }

    // --- Conexión Wi-Fi TV Samsung ---

    fun connectToIp(
        ip: String,
        onUpdate: (ip: String, status: WsStatus) -> Unit
    ) {
        val cleanIp = ip.trim()
        if (cleanIp.isBlank()) return
        prefs.edit().putString(KEY_LAST_IP, cleanIp).apply()
        currentIp = cleanIp
        scope.launch {
            ws.connect(cleanIp) { status -> onUpdate(cleanIp, status) }
        }
    }

    fun connectOrDiscover(
        promptOnFail: Boolean = false,
        onUpdate: (ip: String, status: WsStatus, needsIpPrompt: Boolean) -> Unit
    ) {
        scope.launch {
            connectOrDiscoverInternal(
                promptOnFail = promptOnFail,
                retrySavedOnce = false,
                onUpdate = onUpdate
            )
        }
    }

    private suspend fun connectOrDiscoverInternal(
        promptOnFail: Boolean,
        retrySavedOnce: Boolean,
        onUpdate: (ip: String, status: WsStatus, needsIpPrompt: Boolean) -> Unit
    ) {
        val savedIp = getSavedIp()
        currentIp = savedIp

        val attempts = if (retrySavedOnce) 2 else 1
        repeat(attempts) { attempt ->
            if (attempt > 0) delay(2000)
            var probingSaved = true
            val initialStatus = ws.connectAndWait(savedIp, timeoutMs = 2000) { liveStatus ->
                if (!probingSaved || liveStatus != WsStatus.FAILED) {
                    onUpdate(savedIp, liveStatus, false)
                }
            }
            if (initialStatus == WsStatus.CONNECTED || initialStatus == WsStatus.WAITING_AUTH) {
                probingSaved = false
                return
            }
        }

        val discoveredIp = NetworkUtils.discoverTvIp { candidate ->
            ws.verifySamsungTv(candidate)
        }
        if (discoveredIp != null) {
            prefs.edit().putString(KEY_LAST_IP, discoveredIp).apply()
            currentIp = discoveredIp
            var probingDiscovered = true
            val discStatus = ws.connectAndWait(discoveredIp, timeoutMs = 2000) { liveStatus ->
                if (!probingDiscovered || liveStatus != WsStatus.FAILED) {
                    onUpdate(discoveredIp, liveStatus, false)
                }
            }
            if (discStatus == WsStatus.CONNECTED || discStatus == WsStatus.WAITING_AUTH) {
                probingDiscovered = false
                return
            }
        }

        onUpdate(savedIp, WsStatus.FAILED, promptOnFail)
    }

    fun scanNetworkAndConnect(
        onUpdate: (ip: String, status: WsStatus, needsIpPrompt: Boolean) -> Unit
    ) {
        scope.launch {
            val discoveredIp = NetworkUtils.discoverTvIp { candidate ->
                ws.verifySamsungTv(candidate)
            }
            val targetIp = discoveredIp ?: getSavedIp()
            if (discoveredIp != null) {
                prefs.edit().putString(KEY_LAST_IP, discoveredIp).apply()
            }
            currentIp = targetIp
            var probing = true
            val status = ws.connectAndWait(targetIp, timeoutMs = 2000) { liveStatus ->
                if (!probing || liveStatus != WsStatus.FAILED) {
                    onUpdate(targetIp, liveStatus, false)
                }
            }
            if (status == WsStatus.CONNECTED || status == WsStatus.WAITING_AUTH) {
                probing = false
            } else {
                onUpdate(targetIp, WsStatus.FAILED, true)
            }
        }
    }

    // --- Comandos TV Samsung ---

    fun powerTv(
        onReconnect: ((ip: String, status: WsStatus, needsIpPrompt: Boolean) -> Unit)? = null
    ) {
        if (ws.isConnected) {
            ws.sendKey("KEY_POWER")
            return
        }
        powerReconnectJob?.cancel()
        powerReconnectJob = scope.launch {
            val ip = currentIp ?: getSavedIp()
            if (ir.hasEmitter) {
                ir.transmit(SamsungIr.frameFor(SamsungIr.Cmd.POWER))
            }
            NetworkUtils.sendWol(hintIp = ip)
            if (onReconnect != null) {
                delay(4500)
                if (!ws.isConnected) {
                    connectOrDiscoverInternal(
                        promptOnFail = true,
                        retrySavedOnce = true,
                        onUpdate = onReconnect
                    )
                }
            }
        }
    }

    fun pressTvKey(wsKey: String, irCmd: Int) {
        if (!ws.sendKey(wsKey)) {
            scope.launch {
                ir.transmit(SamsungIr.frameFor(irCmd))
            }
        }
    }

    fun sendTvText(text: String) = ws.sendText(text)

    fun launchTvApp(appId: String) = ws.launchApp(appId)

    // --- Comandos Barra Panasonic SC-HTB100 ---

    fun resolveSoundbarFrame(
        command: SoundbarCommand,
        profileOverride: SoundbarIrProfile? = null
    ): IrFrame? {
        if (profileOverride == null) {
            val customHex = getCustomProntoHex(command)
            if (customHex != null) {
                IrPatterns.parseProntoHex(customHex)?.let { return it }
            }
        }
        val profile = profileOverride ?: getSelectedProfile()
        return profile.commands[command]?.toFrame()
    }

    fun pressSoundbar(
        command: SoundbarCommand,
        longHold: Boolean = false
    ): DeliveryChannel {
        val channel = RoutingLogic.resolveSoundbarCommandChannel(
            command = command,
            controlMode = getSoundbarControlMode(),
            hasIr = hasIrEmitter,
            isTvWsConnected = isWsConnected
        )
        executeOnChannel(channel, command, longHold)
        return channel
    }

    fun testSoundbarProfile(
        profile: SoundbarIrProfile,
        command: SoundbarCommand
    ): Boolean {
        if (!hasIrEmitter) return false
        val frame = resolveSoundbarFrame(command, profileOverride = profile) ?: return false
        scope.launch { ir.transmit(frame) }
        return true
    }

    fun testRawProntoHex(prontoHex: String): Boolean {
        if (!hasIrEmitter) return false
        val frame = IrPatterns.parseProntoHex(prontoHex) ?: return false
        scope.launch { ir.transmit(frame) }
        return true
    }

    // --- Volumen Inteligente (app + teclas físicas) ---

    fun pressVolumeUp(activeTab: RemoteTab): DeliveryChannel {
        val channel = RoutingLogic.resolveVolumeChannel(
            activeTab = activeTab,
            volumeTarget = getVolumeTarget(),
            soundbarControlMode = getSoundbarControlMode(),
            hasIr = hasIrEmitter,
            isTvWsConnected = isWsConnected
        )
        executeOnChannel(channel, SoundbarCommand.VOL_UP, longHold = false)
        return channel
    }

    fun pressVolumeDown(activeTab: RemoteTab): DeliveryChannel {
        val channel = RoutingLogic.resolveVolumeChannel(
            activeTab = activeTab,
            volumeTarget = getVolumeTarget(),
            soundbarControlMode = getSoundbarControlMode(),
            hasIr = hasIrEmitter,
            isTvWsConnected = isWsConnected
        )
        executeOnChannel(channel, SoundbarCommand.VOL_DOWN, longHold = false)
        return channel
    }

    fun pressVolumeMute(activeTab: RemoteTab): DeliveryChannel {
        val channel = RoutingLogic.resolveVolumeChannel(
            activeTab = activeTab,
            volumeTarget = getVolumeTarget(),
            soundbarControlMode = getSoundbarControlMode(),
            hasIr = hasIrEmitter,
            isTvWsConnected = isWsConnected
        )
        executeOnChannel(channel, SoundbarCommand.MUTE, longHold = false)
        return channel
    }

    private fun executeOnChannel(
        channel: DeliveryChannel,
        command: SoundbarCommand,
        longHold: Boolean
    ) {
        when (channel) {
            DeliveryChannel.SOUNDBAR_IR -> {
                val frame = resolveSoundbarFrame(command) ?: return
                scope.launch {
                    if (longHold) {
                        ir.transmitBurst(frame, repeatCount = 22, gapMs = 110L)
                    } else {
                        ir.transmit(frame)
                    }
                }
            }
            DeliveryChannel.TV_WS_ARC -> {
                val key = when (command) {
                    SoundbarCommand.VOL_UP -> "KEY_VOLUP"
                    SoundbarCommand.VOL_DOWN -> "KEY_VOLDOWN"
                    SoundbarCommand.MUTE -> "KEY_MUTE"
                    SoundbarCommand.POWER -> "KEY_POWER"
                    else -> return
                }
                if (!ws.sendKey(key) && hasIrEmitter) {
                    resolveSoundbarFrame(command)?.let { frame ->
                        scope.launch { ir.transmit(frame) }
                    }
                }
            }
            DeliveryChannel.TV_IR -> {
                val cmd = when (command) {
                    SoundbarCommand.VOL_UP -> SamsungIr.Cmd.VOL_UP
                    SoundbarCommand.VOL_DOWN -> SamsungIr.Cmd.VOL_DOWN
                    SoundbarCommand.MUTE -> SamsungIr.Cmd.MUTE
                    SoundbarCommand.POWER -> SamsungIr.Cmd.POWER
                    else -> return
                }
                scope.launch { ir.transmit(SamsungIr.frameFor(cmd)) }
            }
            DeliveryChannel.BLUETOOTH_MEDIA -> {
                when (command) {
                    SoundbarCommand.VOL_UP -> bt.volumeUp()
                    SoundbarCommand.VOL_DOWN -> bt.volumeDown()
                    SoundbarCommand.MUTE -> bt.toggleMute()
                    SoundbarCommand.PLAY_PAUSE -> bt.playPause()
                    SoundbarCommand.NEXT -> bt.next()
                    SoundbarCommand.PREV -> bt.previous()
                    else -> Unit
                }
            }
            DeliveryChannel.UNAVAILABLE -> Unit
        }
    }

    // --- Acciones desde el Widget ---

    suspend fun widgetPower(tab: RemoteTab) {
        if (tab == RemoteTab.SOUNDBAR) {
            if (hasIrEmitter) {
                resolveSoundbarFrame(SoundbarCommand.POWER)?.let { ir.transmit(it) }
                return
            }
        }
        if (ws.isConnected) {
            ws.sendKey("KEY_POWER")
            return
        }
        val ip = currentIp ?: getSavedIp()
        currentIp = ip
        if (hasIrEmitter) {
            ir.transmit(SamsungIr.frameFor(SamsungIr.Cmd.POWER))
            NetworkUtils.sendWol(hintIp = ip)
            return
        }
        if (NetworkUtils.isPortOpen(ip, timeoutMs = 450)) {
            val status = ws.connectAndWait(ip, timeoutMs = 2000)
            if (status == WsStatus.CONNECTED) {
                ws.sendKey("KEY_POWER")
                return
            }
        }
        NetworkUtils.sendWol(hintIp = ip)
    }

    suspend fun widgetVolume(tab: RemoteTab, command: SoundbarCommand) {
        if (tab == RemoteTab.SOUNDBAR && hasIrEmitter && getSoundbarControlMode() == SoundbarControlMode.DIRECT_IR) {
            resolveSoundbarFrame(command)?.let { ir.transmit(it) }
            return
        }
        val wsKey = when (command) {
            SoundbarCommand.VOL_UP -> "KEY_VOLUP"
            SoundbarCommand.VOL_DOWN -> "KEY_VOLDOWN"
            SoundbarCommand.MUTE -> "KEY_MUTE"
            else -> return
        }
        val irFallback = when (command) {
            SoundbarCommand.VOL_UP -> SamsungIr.Cmd.VOL_UP
            SoundbarCommand.VOL_DOWN -> SamsungIr.Cmd.VOL_DOWN
            SoundbarCommand.MUTE -> SamsungIr.Cmd.MUTE
            else -> return
        }
        if (ws.sendKey(wsKey)) return
        val ip = currentIp ?: getSavedIp()
        currentIp = ip
        if (hasIrEmitter) {
            ir.transmit(SamsungIr.frameFor(irFallback))
            ws.connect(ip)
        } else {
            val status = ws.connectAndWait(ip, timeoutMs = 2000)
            if (status == WsStatus.CONNECTED) {
                ws.sendKey(wsKey)
            }
        }
    }

    suspend fun widgetSourceOrChannel(tab: RemoteTab) {
        if (tab == RemoteTab.SOUNDBAR) {
            if (hasIrEmitter) {
                resolveSoundbarFrame(SoundbarCommand.SOURCE)?.let { ir.transmit(it) }
            }
            return
        }
        if (ws.sendKey("KEY_SOURCE")) return
        val ip = currentIp ?: getSavedIp()
        currentIp = ip
        if (hasIrEmitter) {
            ir.transmit(SamsungIr.frameFor(SamsungIr.Cmd.SOURCE))
            ws.connect(ip)
        } else {
            val status = ws.connectAndWait(ip, timeoutMs = 2000)
            if (status == WsStatus.CONNECTED) {
                ws.sendKey("KEY_SOURCE")
            }
        }
    }
}
