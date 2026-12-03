package com.sytto.soundremote.engine

import com.sytto.soundremote.ir.SoundbarCommand

enum class SoundbarControlMode(val key: String, val label: String) {
    DIRECT_IR("direct_ir", "IR directo"),
    BLUETOOTH_MEDIA("bluetooth_media", "Bluetooth móvil");

    companion object {
        fun fromKey(key: String?): SoundbarControlMode =
            entries.firstOrNull { it.key == key } ?: DIRECT_IR
    }
}

enum class DeliveryChannel {
    SOUNDBAR_IR,
    BLUETOOTH_MEDIA,
    UNAVAILABLE
}

/**
 * Lógica pura de selección de canal para la barra Panasonic SC-HTB100 (IR directo vs Bluetooth multimedia).
 */
object RoutingLogic {

    fun resolveSoundbarCommandChannel(
        command: SoundbarCommand,
        controlMode: SoundbarControlMode,
        hasIr: Boolean
    ): DeliveryChannel {
        if (controlMode == SoundbarControlMode.BLUETOOTH_MEDIA) {
            return when (command) {
                SoundbarCommand.VOL_UP,
                SoundbarCommand.VOL_DOWN,
                SoundbarCommand.MUTE,
                SoundbarCommand.PLAY_PAUSE,
                SoundbarCommand.PREV,
                SoundbarCommand.NEXT -> DeliveryChannel.BLUETOOTH_MEDIA
                else -> if (hasIr) DeliveryChannel.SOUNDBAR_IR else DeliveryChannel.UNAVAILABLE
            }
        }

        if (hasIr) return DeliveryChannel.SOUNDBAR_IR

        return when (command) {
            SoundbarCommand.VOL_UP,
            SoundbarCommand.VOL_DOWN,
            SoundbarCommand.MUTE,
            SoundbarCommand.PLAY_PAUSE,
            SoundbarCommand.PREV,
            SoundbarCommand.NEXT -> DeliveryChannel.BLUETOOTH_MEDIA
            else -> DeliveryChannel.UNAVAILABLE
        }
    }

    fun formatHardwareBadge(hasIr: Boolean, mode: SoundbarControlMode): String {
        return when {
            hasIr && mode == SoundbarControlMode.DIRECT_IR -> "IR listo"
            hasIr && mode == SoundbarControlMode.BLUETOOTH_MEDIA -> "IR + Bluetooth"
            else -> "Solo Bluetooth (sin IR)"
        }
    }
}
