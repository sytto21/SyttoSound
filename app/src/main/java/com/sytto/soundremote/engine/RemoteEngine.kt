package com.sytto.soundremote.engine

import android.content.Context
import android.content.SharedPreferences
import com.sytto.soundremote.ir.IrCodeSpec
import com.sytto.soundremote.ir.IrFrame
import com.sytto.soundremote.ir.IrPatterns
import com.sytto.soundremote.ir.IrTransmitter
import com.sytto.soundremote.ir.PanasonicSoundbarProfiles
import com.sytto.soundremote.ir.SoundbarCommand
import com.sytto.soundremote.ir.SoundbarIrProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Motor dedicado para la barra de sonido Panasonic SC-HTB100 (IR directo + mapeo personalizado + Bluetooth).
 */
object RemoteEngine {
    private const val PREFS_NAME = "sytto_sound_prefs"
    private const val KEY_IR_PROFILE = "soundbar_ir_profile"
    private const val KEY_SOUNDBAR_MODE = "soundbar_control_mode"
    private const val KEY_VOL_KEYS = "vol_keys_in_app"
    private const val KEY_HAPTICS = "haptics_enabled"
    private const val KEY_CUSTOM_SPEC_PREFIX = "custom_spec_"

    private lateinit var ir: IrTransmitter
    private lateinit var bt: BluetoothMediaController
    private lateinit var prefs: SharedPreferences

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    @Volatile private var rcToggle: Boolean = false

    val hasIrEmitter: Boolean
        get() = ::ir.isInitialized && ir.hasEmitter

    fun describeIrHardware(): String =
        if (::ir.isInitialized) ir.describeSupportedFrequencies() else "Sin inicializar"

    fun init(context: Context) {
        if (::ir.isInitialized) return
        val appCtx = context.applicationContext
        ir = IrTransmitter(appCtx)
        bt = BluetoothMediaController(appCtx)
        prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    // --- Preferencias ---

    fun getSelectedProfile(): SoundbarIrProfile =
        PanasonicSoundbarProfiles.findById(
            prefs.getString(KEY_IR_PROFILE, PanasonicSoundbarProfiles.DEFAULT_PROFILE_ID)
        )

    fun setSelectedProfileId(profileId: String) {
        prefs.edit().putString(KEY_IR_PROFILE, profileId).apply()
    }

    fun getSoundbarControlMode(): SoundbarControlMode {
        val saved = prefs.getString(KEY_SOUNDBAR_MODE, null)
        if (saved != null) return SoundbarControlMode.fromKey(saved)
        return if (hasIrEmitter) SoundbarControlMode.DIRECT_IR else SoundbarControlMode.BLUETOOTH_MEDIA
    }

    fun setSoundbarControlMode(mode: SoundbarControlMode) {
        prefs.edit().putString(KEY_SOUNDBAR_MODE, mode.key).apply()
    }

    fun isVolumeKeysEnabled(): Boolean = prefs.getBoolean(KEY_VOL_KEYS, true)

    fun setVolumeKeysEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VOL_KEYS, enabled).apply()
    }

    fun isHapticsEnabled(): Boolean = prefs.getBoolean(KEY_HAPTICS, true)

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()
    }

    // --- Mapeo personalizado por tecla (desde Escáner o Pronto Hex) ---

    fun getCustomSpec(command: SoundbarCommand): IrCodeSpec? {
        val raw = prefs.getString("$KEY_CUSTOM_SPEC_PREFIX${command.name}", null)
        return IrCodeSpec.deserialize(raw)
    }

    fun saveCustomSpec(command: SoundbarCommand, spec: IrCodeSpec?) {
        val key = "$KEY_CUSTOM_SPEC_PREFIX${command.name}"
        if (spec == null) {
            prefs.edit().remove(key).apply()
        } else {
            prefs.edit().putString(key, spec.serialize()).apply()
        }
    }

    fun clearAllCustomSpecs() {
        val editor = prefs.edit()
        for (cmd in SoundbarCommand.entries) {
            editor.remove("$KEY_CUSTOM_SPEC_PREFIX${cmd.name}")
        }
        editor.apply()
    }

    fun countCustomSpecs(): Int = SoundbarCommand.entries.count { getCustomSpec(it) != null }

    fun exportCustomSpecsSummary(): String {
        val mapped = SoundbarCommand.entries.mapNotNull { cmd ->
            getCustomSpec(cmd)?.let { spec -> "${cmd.shortLabel}=${spec.serialize()}" }
        }
        return if (mapped.isEmpty()) "Sin teclas mapeadas manualmente" else mapped.joinToString("\n")
    }

    fun getCustomProntoHex(command: SoundbarCommand): String? {
        return (getCustomSpec(command) as? IrCodeSpec.Pronto)?.hex
    }

    fun saveCustomProntoHex(command: SoundbarCommand, prontoHex: String?): Boolean {
        val clean = prontoHex?.trim().orEmpty()
        if (clean.isEmpty()) {
            saveCustomSpec(command, null)
            return true
        }
        if (IrPatterns.parseProntoHex(clean) == null) return false
        saveCustomSpec(command, IrCodeSpec.Pronto(clean))
        return true
    }

    // --- Emisión IR ---

    fun resolveSoundbarFrame(
        command: SoundbarCommand,
        profileOverride: SoundbarIrProfile? = null
    ): IrFrame? {
        val toggle = nextRcToggle()
        if (profileOverride == null) {
            getCustomSpec(command)?.toFrame(toggle)?.let { return it }
        }
        val profile = profileOverride ?: getSelectedProfile()
        return profile.commands[command]?.toFrame(toggle)
    }

    fun transmitSpecNow(spec: IrCodeSpec): Boolean {
        if (!hasIrEmitter) return false
        val frame = spec.toFrame(nextRcToggle()) ?: return false
        return ir.transmit(frame)
    }

    fun transmitSpecAsync(spec: IrCodeSpec): Boolean {
        if (!hasIrEmitter) return false
        val frame = spec.toFrame(nextRcToggle()) ?: return false
        scope.launch { ir.transmit(frame) }
        return true
    }

    private fun nextRcToggle(): Boolean {
        val next = !rcToggle
        rcToggle = next
        return next
    }

    /**
     * Emite una ráfaga de prueba de 2 segundos para verificar visualmente el LED IR con la cámara de otro móvil.
     */
    fun emitCameraTestBurst(): Boolean {
        if (!hasIrEmitter) return false
        val frame = IrPatterns.encodeStandardNec(0x00, 0x45)
        scope.launch { ir.transmitBurst(frame, repeatCount = 20, gapMs = 80L) }
        return true
    }

    fun pressSoundbar(
        command: SoundbarCommand,
        longHold: Boolean = false
    ): DeliveryChannel {
        val channel = RoutingLogic.resolveSoundbarCommandChannel(
            command = command,
            controlMode = getSoundbarControlMode(),
            hasIr = hasIrEmitter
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

    fun executeFromWidget(command: SoundbarCommand) {
        val channel = RoutingLogic.resolveSoundbarCommandChannel(
            command = command,
            controlMode = getSoundbarControlMode(),
            hasIr = hasIrEmitter
        )
        when (channel) {
            DeliveryChannel.SOUNDBAR_IR -> {
                resolveSoundbarFrame(command)?.let { ir.transmit(it) }
            }
            DeliveryChannel.BLUETOOTH_MEDIA -> executeBluetooth(command)
            DeliveryChannel.UNAVAILABLE -> Unit
        }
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
            DeliveryChannel.BLUETOOTH_MEDIA -> executeBluetooth(command)
            DeliveryChannel.UNAVAILABLE -> Unit
        }
    }

    private fun executeBluetooth(command: SoundbarCommand) {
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
}
