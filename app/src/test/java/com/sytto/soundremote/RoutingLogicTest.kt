package com.sytto.soundremote

import com.sytto.soundremote.engine.DeliveryChannel
import com.sytto.soundremote.engine.RemoteTab
import com.sytto.soundremote.engine.RoutingLogic
import com.sytto.soundremote.engine.SoundbarControlMode
import com.sytto.soundremote.engine.VolumeTarget
import com.sytto.soundremote.engine.WsStatus
import com.sytto.soundremote.ir.SoundbarCommand
import org.junit.Assert.assertEquals
import org.junit.Test

class RoutingLogicTest {

    @Test
    fun directIrMode_withIrEmitter_alwaysUsesSoundbarIr() {
        for (cmd in SoundbarCommand.entries) {
            val ch = RoutingLogic.resolveSoundbarCommandChannel(
                command = cmd,
                controlMode = SoundbarControlMode.DIRECT_IR,
                hasIr = true,
                isTvWsConnected = true
            )
            assertEquals(DeliveryChannel.SOUNDBAR_IR, ch)
        }
    }

    @Test
    fun hdmiArcMode_routesVolumeMutePowerViaTvWifiAndOthersViaIr() {
        assertEquals(
            DeliveryChannel.TV_WS_ARC,
            RoutingLogic.resolveSoundbarCommandChannel(
                command = SoundbarCommand.VOL_UP,
                controlMode = SoundbarControlMode.HDMI_ARC_TV,
                hasIr = true,
                isTvWsConnected = true
            )
        )
        assertEquals(
            DeliveryChannel.SOUNDBAR_IR,
            RoutingLogic.resolveSoundbarCommandChannel(
                command = SoundbarCommand.EQ,
                controlMode = SoundbarControlMode.HDMI_ARC_TV,
                hasIr = true,
                isTvWsConnected = true
            )
        )
        // Si TV Wi-Fi se desconecta, cae a IR directo automáticamente
        assertEquals(
            DeliveryChannel.SOUNDBAR_IR,
            RoutingLogic.resolveSoundbarCommandChannel(
                command = SoundbarCommand.VOL_DOWN,
                controlMode = SoundbarControlMode.HDMI_ARC_TV,
                hasIr = true,
                isTvWsConnected = false
            )
        )
    }

    @Test
    fun phoneWithoutIr_usesTvArcAndBluetoothFallbacksTransparently() {
        assertEquals(
            DeliveryChannel.TV_WS_ARC,
            RoutingLogic.resolveSoundbarCommandChannel(
                command = SoundbarCommand.MUTE,
                controlMode = SoundbarControlMode.DIRECT_IR,
                hasIr = false,
                isTvWsConnected = true
            )
        )
        assertEquals(
            DeliveryChannel.BLUETOOTH_MEDIA,
            RoutingLogic.resolveSoundbarCommandChannel(
                command = SoundbarCommand.PLAY_PAUSE,
                controlMode = SoundbarControlMode.DIRECT_IR,
                hasIr = false,
                isTvWsConnected = true
            )
        )
        assertEquals(
            DeliveryChannel.UNAVAILABLE,
            RoutingLogic.resolveSoundbarCommandChannel(
                command = SoundbarCommand.SOURCE,
                controlMode = SoundbarControlMode.DIRECT_IR,
                hasIr = false,
                isTvWsConnected = true
            )
        )
    }

    @Test
    fun bluetoothMode_routesMediaAndVolumeToPhoneBluetooth() {
        assertEquals(
            DeliveryChannel.BLUETOOTH_MEDIA,
            RoutingLogic.resolveSoundbarCommandChannel(
                command = SoundbarCommand.VOL_UP,
                controlMode = SoundbarControlMode.BLUETOOTH_MEDIA,
                hasIr = true,
                isTvWsConnected = true
            )
        )
        assertEquals(
            DeliveryChannel.BLUETOOTH_MEDIA,
            RoutingLogic.resolveSoundbarCommandChannel(
                command = SoundbarCommand.NEXT,
                controlMode = SoundbarControlMode.BLUETOOTH_MEDIA,
                hasIr = true,
                isTvWsConnected = true
            )
        )
        assertEquals(
            DeliveryChannel.SOUNDBAR_IR,
            RoutingLogic.resolveSoundbarCommandChannel(
                command = SoundbarCommand.POWER,
                controlMode = SoundbarControlMode.BLUETOOTH_MEDIA,
                hasIr = true,
                isTvWsConnected = true
            )
        )
    }

    @Test
    fun smartVolumeRouting_adaptsToActiveTabAndTvConnection() {
        assertEquals(
            DeliveryChannel.TV_WS_ARC,
            RoutingLogic.resolveVolumeChannel(
                activeTab = RemoteTab.TV,
                volumeTarget = VolumeTarget.AUTO_SMART,
                soundbarControlMode = SoundbarControlMode.DIRECT_IR,
                hasIr = true,
                isTvWsConnected = true
            )
        )
        assertEquals(
            DeliveryChannel.SOUNDBAR_IR,
            RoutingLogic.resolveVolumeChannel(
                activeTab = RemoteTab.SOUNDBAR,
                volumeTarget = VolumeTarget.AUTO_SMART,
                soundbarControlMode = SoundbarControlMode.DIRECT_IR,
                hasIr = true,
                isTvWsConnected = true
            )
        )
    }

    @Test
    fun capabilityBadge_formatsHardwareAndWifiStateClearly() {
        assertEquals("IR + Wi-Fi ARC", RoutingLogic.formatCapabilityBadge(true, WsStatus.CONNECTED))
        assertEquals("Wi-Fi ARC (sin IR)", RoutingLogic.formatCapabilityBadge(false, WsStatus.CONNECTED))
        assertEquals("IR + Sin Wi-Fi TV", RoutingLogic.formatCapabilityBadge(true, WsStatus.FAILED))
    }
}
