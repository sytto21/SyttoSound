package com.sytto.soundremote.engine

import com.sytto.soundremote.ir.SoundbarCommand

enum class RemoteTab(val key: String) {
    SOUNDBAR("soundbar"),
    TV("tv");

    companion object {
        fun fromKey(key: String?): RemoteTab = entries.firstOrNull { it.key == key } ?: SOUNDBAR
    }
}

enum class SoundbarControlMode(val key: String, val label: String) {
    DIRECT_IR("direct_ir", "IR directo"),
    HDMI_ARC_TV("hdmi_arc_tv", "HDMI ARC (Wi-Fi TV)"),
    BLUETOOTH_MEDIA("bluetooth_media", "Bluetooth móvil");

    companion object {
        fun fromKey(key: String?): SoundbarControlMode =
            entries.firstOrNull { it.key == key } ?: DIRECT_IR
    }
}

enum class VolumeTarget(val key: String, val label: String) {
    AUTO_SMART("auto_smart", "Inteligente (según pestaña y HDMI ARC)"),
    SOUNDBAR_IR("soundbar_ir", "Siempre Barra (IR directo)"),
    TV_HDMI_ARC("tv_hdmi_arc", "Siempre TV → Barra (HDMI ARC Wi-Fi)"),
    BLUETOOTH_MEDIA("bluetooth_media", "Siempre volumen Bluetooth del móvil");

    companion object {
        fun fromKey(key: String?): VolumeTarget =
            entries.firstOrNull { it.key == key } ?: AUTO_SMART
    }
}

enum class DeliveryChannel {
    SOUNDBAR_IR,
    TV_WS_ARC,
    TV_IR,
    BLUETOOTH_MEDIA,
    UNAVAILABLE
}

/**
 * Lógica pura de selección de canal (IR directo vs Wi-Fi TV HDMI-ARC vs Bluetooth).
 * Completamente desacoplada de Android para pruebas unitarias exhaustivas.
 */
object RoutingLogic {

    fun resolveSoundbarCommandChannel(
        command: SoundbarCommand,
        controlMode: SoundbarControlMode,
        hasIr: Boolean,
        isTvWsConnected: Boolean
    ): DeliveryChannel {
        // Comandos multimedia en modo Bluetooth móvil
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

        // Modo HDMI ARC vía Wi-Fi de la TV Samsung (sin tener que apuntar el móvil a la barra)
        if (controlMode == SoundbarControlMode.HDMI_ARC_TV) {
            return when (command) {
                SoundbarCommand.VOL_UP,
                SoundbarCommand.VOL_DOWN,
                SoundbarCommand.MUTE,
                SoundbarCommand.POWER -> {
                    when {
                        isTvWsConnected -> DeliveryChannel.TV_WS_ARC
                        hasIr -> DeliveryChannel.SOUNDBAR_IR
                        else -> DeliveryChannel.UNAVAILABLE
                    }
                }
                else -> if (hasIr) DeliveryChannel.SOUNDBAR_IR else DeliveryChannel.UNAVAILABLE
            }
        }

        // Modo por defecto: IR directo a la SC-HTB100, con respaldo inteligente vía HDMI ARC si no hubiera IR
        if (hasIr) return DeliveryChannel.SOUNDBAR_IR

        return when (command) {
            SoundbarCommand.VOL_UP,
            SoundbarCommand.VOL_DOWN,
            SoundbarCommand.MUTE,
            SoundbarCommand.POWER -> if (isTvWsConnected) DeliveryChannel.TV_WS_ARC else DeliveryChannel.UNAVAILABLE
            SoundbarCommand.PLAY_PAUSE,
            SoundbarCommand.PREV,
            SoundbarCommand.NEXT -> DeliveryChannel.BLUETOOTH_MEDIA
            else -> DeliveryChannel.UNAVAILABLE
        }
    }

    fun resolveVolumeChannel(
        activeTab: RemoteTab,
        volumeTarget: VolumeTarget,
        soundbarControlMode: SoundbarControlMode,
        hasIr: Boolean,
        isTvWsConnected: Boolean
    ): DeliveryChannel {
        return when (volumeTarget) {
            VolumeTarget.SOUNDBAR_IR -> when {
                hasIr -> DeliveryChannel.SOUNDBAR_IR
                isTvWsConnected -> DeliveryChannel.TV_WS_ARC
                else -> DeliveryChannel.UNAVAILABLE
            }
            VolumeTarget.TV_HDMI_ARC -> when {
                isTvWsConnected -> DeliveryChannel.TV_WS_ARC
                hasIr -> DeliveryChannel.TV_IR
                else -> DeliveryChannel.UNAVAILABLE
            }
            VolumeTarget.BLUETOOTH_MEDIA -> DeliveryChannel.BLUETOOTH_MEDIA
            VolumeTarget.AUTO_SMART -> when (activeTab) {
                RemoteTab.SOUNDBAR -> resolveSoundbarCommandChannel(
                    command = SoundbarCommand.VOL_UP,
                    controlMode = soundbarControlMode,
                    hasIr = hasIr,
                    isTvWsConnected = isTvWsConnected
                )
                RemoteTab.TV -> when {
                    isTvWsConnected -> DeliveryChannel.TV_WS_ARC
                    hasIr -> DeliveryChannel.SOUNDBAR_IR
                    else -> DeliveryChannel.UNAVAILABLE
                }
            }
        }
    }

    fun formatCapabilityBadge(hasIr: Boolean, wsStatus: WsStatus): String {
        val wsLabel = when (wsStatus) {
            WsStatus.CONNECTED -> "Wi-Fi ARC"
            WsStatus.WAITING_AUTH -> "Autoriza en TV"
            WsStatus.FAILED -> "Sin Wi-Fi TV"
        }
        return if (hasIr) "IR + $wsLabel" else "$wsLabel (sin IR)"
    }
}
