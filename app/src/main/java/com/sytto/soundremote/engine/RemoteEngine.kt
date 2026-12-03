package com.sytto.soundremote.engine

import android.content.Context
import android.content.SharedPreferences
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
 * Motor dedicado para la barra de sonido Panasonic SC-HTB100 (IR directo + control Bluetooth multimedia).
 */
object RemoteEngine {
    private const val PREFS_NAME = "sytto_sound_prefs"
    private const val KEY_IR_PROFILE = "soundbar_ir_profile"
    private const val KEY_SOUNDBAR_MODE = "soundbar_control_mode"
    private const val KEY_VOL_KEYS = "vol_keys_in_app"
    private const val KEY_HAPTICS = "haptics_enabled"
    private const val KEY_CUSTOM_PRONTO_PREFIX = "custom_pronto_"

    private lateinit var ir: IrTransmitter
    private lateinit var bt: BluetoothMediaController
    private lateinit var prefs: SharedPreferences

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    val hasIrEmitter: Boolean
        get() = ::ir.isInitialized && ir.hasEmitter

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
