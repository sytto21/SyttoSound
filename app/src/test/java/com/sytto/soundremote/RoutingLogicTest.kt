package com.sytto.soundremote

import com.sytto.soundremote.engine.DeliveryChannel
import com.sytto.soundremote.engine.RoutingLogic
import com.sytto.soundremote.engine.SoundbarControlMode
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
                hasIr = true
            )
            assertEquals(DeliveryChannel.SOUNDBAR_IR, ch)
        }
    }

    @Test
    fun bluetoothMode_routesMediaAndVolumeToPhoneBluetoothAndPowerToIr() {
        assertEquals(
            DeliveryChannel.BLUETOOTH_MEDIA,
            RoutingLogic.resolveSoundbarCommandChannel(
                command = SoundbarCommand.VOL_UP,
                controlMode = SoundbarControlMode.BLUETOOTH_MEDIA,
                hasIr = true
            )
        )
        assertEquals(
            DeliveryChannel.BLUETOOTH_MEDIA,
            RoutingLogic.resolveSoundbarCommandChannel(
                command = SoundbarCommand.PLAY_PAUSE,
                controlMode = SoundbarControlMode.BLUETOOTH_MEDIA,
                hasIr = true
            )
        )
        assertEquals(
            DeliveryChannel.SOUNDBAR_IR,
            RoutingLogic.resolveSoundbarCommandChannel(
                command = SoundbarCommand.POWER,
                controlMode = SoundbarControlMode.BLUETOOTH_MEDIA,
                hasIr = true
            )
        )
    }

    @Test
    fun phoneWithoutIr_usesBluetoothForMediaAndMarksIrOnlyUnavailable() {
        assertEquals(
            DeliveryChannel.BLUETOOTH_MEDIA,
            RoutingLogic.resolveSoundbarCommandChannel(
                command = SoundbarCommand.MUTE,
                controlMode = SoundbarControlMode.DIRECT_IR,
                hasIr = false
            )
        )
        assertEquals(
            DeliveryChannel.UNAVAILABLE,
            RoutingLogic.resolveSoundbarCommandChannel(
                command = SoundbarCommand.SOURCE,
                controlMode = SoundbarControlMode.DIRECT_IR,
                hasIr = false
            )
        )
    }

    @Test
    fun hardwareBadge_formatsStateClearly() {
        assertEquals("IR listo", RoutingLogic.formatHardwareBadge(true, SoundbarControlMode.DIRECT_IR))
        assertEquals("IR + Bluetooth", RoutingLogic.formatHardwareBadge(true, SoundbarControlMode.BLUETOOTH_MEDIA))
        assertEquals("Solo Bluetooth (sin IR)", RoutingLogic.formatHardwareBadge(false, SoundbarControlMode.DIRECT_IR))
    }
}
