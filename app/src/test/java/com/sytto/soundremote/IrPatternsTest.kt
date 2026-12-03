package com.sytto.soundremote

import com.sytto.soundremote.ir.IrCodeSpec
import com.sytto.soundremote.ir.IrPatterns
import com.sytto.soundremote.ir.IrScanMode
import com.sytto.soundremote.ir.IrScannerCatalog
import com.sytto.soundremote.ir.PanasonicSoundbarProfiles
import com.sytto.soundremote.ir.SoundbarCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IrPatternsTest {

    private fun decodeLsbBytes(pattern: IntArray, startOffset: Int, byteCount: Int, oneSpaceThreshold: Int): IntArray {
        val out = IntArray(byteCount)
        var p = startOffset
        for (byteIdx in 0 until byteCount) {
            var value = 0
            for (bitIdx in 0..7) {
                val space = pattern[p + 1]
                if (space > oneSpaceThreshold) {
                    value = value or (1 shl bitIdx)
                }
                p += 2
            }
            out[byteIdx] = value
        }
        return out
    }

    @Test
    fun panasonicKaseikyo_encodesSingleAndRepeatedFramesWithParityChecksum() {
        val device = 0xA0
        val subdevice = 0x00
        val function = 0x3D

        val single = IrPatterns.encodePanasonicKaseikyo(device, subdevice, function, repeats = 1)
        assertEquals(37000, single.frequencyHz)
        assertEquals(99, single.pattern.size)
        assertEquals(3456, single.pattern[0])
        assertEquals(1728, single.pattern[1])
        assertEquals(432, single.pattern.last())

        val bytes = decodeLsbBytes(single.pattern, startOffset = 2, byteCount = 6, oneSpaceThreshold = 800)
        assertEquals(0x02, bytes[0])
        assertEquals(0x20, bytes[1])
        assertEquals(device, bytes[2])
        assertEquals(subdevice, bytes[3])
        assertEquals(function, bytes[4])
        assertEquals((device xor subdevice xor function) and 0xFF, bytes[5])

        val repeated = IrPatterns.encodePanasonicKaseikyo(device, subdevice, function, repeats = 2)
        assertEquals(199, repeated.pattern.size)
        assertEquals(74736, repeated.pattern[99])
    }

    @Test
    fun standardNec_andExtendedNec_encodeCorrectly() {
        val std = IrPatterns.encodeStandardNec(address = 0x01, command = 0x45)
        assertEquals(38000, std.frequencyHz)
        assertEquals(67, std.pattern.size)
        assertEquals(9000, std.pattern[0])
        assertEquals(4500, std.pattern[1])
        val stdBytes = decodeLsbBytes(std.pattern, startOffset = 2, byteCount = 4, oneSpaceThreshold = 1000)
        assertEquals(0x01, stdBytes[0])
        assertEquals(0xFE, stdBytes[1])
        assertEquals(0x45, stdBytes[2])
        assertEquals(0x45.inv() and 0xFF, stdBytes[3])

        val ext = IrPatterns.encodeStandardNec(address = 0x84, command = 0x12, extendedAddress = 0x79)
        val extBytes = decodeLsbBytes(ext.pattern, startOffset = 2, byteCount = 4, oneSpaceThreshold = 1000)
        assertEquals(0x84, extBytes[0])
        assertEquals(0x79, extBytes[1])
        assertEquals(0x12, extBytes[2])
        assertEquals(0xED, extBytes[3])
    }

    @Test
    fun tc9012_encodesHeaderAndRepeatedAddressBytes() {
        val frame = IrPatterns.encodeTc9012(address = 0x0E, command = 0x10)
        assertEquals(38000, frame.frequencyHz)
        assertEquals(67, frame.pattern.size)
        assertEquals(4500, frame.pattern[0])
        assertEquals(4500, frame.pattern[1])

        val bytes = decodeLsbBytes(frame.pattern, startOffset = 2, byteCount = 4, oneSpaceThreshold = 1000)
        assertEquals(0x0E, bytes[0])
        assertEquals(0x0E, bytes[1])
        assertEquals(0x10, bytes[2])
        assertEquals(0xEF, bytes[3])
    }

    @Test
    fun rc5_andRc6_encode36kHzManchesterAndRespondToToggleBit() {
        val rc5a = IrPatterns.encodeRc5(address = 16, command = 0x0C, toggle = false)
        val rc5b = IrPatterns.encodeRc5(address = 16, command = 0x0C, toggle = true)
        assertEquals(36000, rc5a.frequencyHz)
        assertTrue(rc5a.pattern.all { it == 889 || it == 1778 })
        assertNotEquals(rc5a, rc5b)

        val rc6a = IrPatterns.encodeRc6(address = 16, command = 0x0C, toggle = false)
        val rc6b = IrPatterns.encodeRc6(address = 16, command = 0x0C, toggle = true)
        assertEquals(36000, rc6a.frequencyHz)
        assertEquals(2666, rc6a.pattern[0])
        assertEquals(889, rc6a.pattern[1])
        assertTrue(rc6a.pattern.all { it > 0 })
        assertNotEquals(rc6a, rc6b)
    }

    @Test
    fun parseProntoHex_decodesValidRawProntoAndRejectsInvalid() {
        val frame = IrPatterns.parseProntoHex("0000 006D 0002 0000 0156 00AB 0016 0016")
        assertNotNull(frame)
        assertTrue(frame!!.frequencyHz in 37000..39000)
        assertEquals(4, frame.pattern.size)
        assertTrue(frame.pattern.all { it > 0 })

        assertNull(IrPatterns.parseProntoHex(""))
        assertNull(IrPatterns.parseProntoHex("0100 006D 0002 0000 0156 00AB 0016 0016"))
        assertNull(IrPatterns.parseProntoHex("0000 ZZZZ 0001 0000 0010 0010"))
    }

    @Test
    fun codeSpecSerialization_roundTripsAllProtocols() {
        val specs = listOf(
            IrCodeSpec.Nec(0x80, 0x12),
            IrCodeSpec.Nec(0x84, 0x12, extendedAddress = 0x79),
            IrCodeSpec.Tc9012(0x0E, 0x05),
            IrCodeSpec.Rc5(16, 0x0C),
            IrCodeSpec.Rc6(16, 0x0C),
            IrCodeSpec.Kaseikyo(0xA0, 0x00, 0x3D, 37000),
            IrCodeSpec.Pronto("0000 006D 0002 0000 0156 00AB 0016 0016")
        )
        for (spec in specs) {
            val serialized = spec.serialize()
            val restored = IrCodeSpec.deserialize(serialized)
            assertEquals("Falló round-trip para $serialized", spec, restored)
            assertNotNull(restored?.toFrame())
        }
    }

    @Test
    fun allScanModes_andBuiltInProfiles_produceValidFrames() {
        for (mode in IrScanMode.entries) {
            val targets = IrScannerCatalog.targetsFor(mode)
            assertTrue("Modo $mode vacío", targets.isNotEmpty())
            val firstTarget = targets.first()
            val probes = IrScannerCatalog.probeCommandsFor(mode, firstTarget)
            assertTrue(probes.isNotEmpty())
            val frame = firstTarget.specForCommand(probes.first()).toFrame()
            assertNotNull(frame)
            assertTrue(frame!!.pattern.all { it > 0 })
        }

        for (profile in PanasonicSoundbarProfiles.all) {
            for (cmd in SoundbarCommand.entries) {
                val frame = profile.commands[cmd]?.toFrame()
                assertNotNull("Falta $cmd en ${profile.id}", frame)
                assertTrue(frame!!.pattern.all { it > 0 })
            }
        }
    }
}
