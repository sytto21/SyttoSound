package com.sytto.soundremote

import com.sytto.soundremote.ir.IrPatterns
import com.sytto.soundremote.ir.PanasonicSoundbarProfiles
import com.sytto.soundremote.ir.SamsungIr
import com.sytto.soundremote.ir.SoundbarCommand
import org.junit.Assert.assertEquals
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
    fun samsungNec_encodesHeaderFrequencyAndInvertedCommand() {
        val frame = IrPatterns.encodeSamsungNec(SamsungIr.Cmd.POWER)
        assertEquals(38000, frame.frequencyHz)
        assertEquals(67, frame.pattern.size)
        assertEquals(4500, frame.pattern[0])
        assertEquals(4500, frame.pattern[1])
        assertEquals(560, frame.pattern.last())

        val bytes = decodeLsbBytes(frame.pattern, startOffset = 2, byteCount = 4, oneSpaceThreshold = 1000)
        assertEquals(0x07, bytes[0])
        assertEquals(0x07, bytes[1])
        assertEquals(SamsungIr.Cmd.POWER, bytes[2])
        assertEquals(SamsungIr.Cmd.POWER.inv() and 0xFF, bytes[3])
    }

    @Test
    fun panasonicKaseikyo_encodes48BitsWithExactParityChecksum() {
        val device = 0xA0
        val subdevice = 0x00
        val function = 0x3D // Power
        val frame = IrPatterns.encodePanasonicKaseikyo(device, subdevice, function)

        assertEquals(37000, frame.frequencyHz)
        assertEquals(99, frame.pattern.size)
        assertEquals(3456, frame.pattern[0])
        assertEquals(1728, frame.pattern[1])
        assertEquals(432, frame.pattern.last())

        val bytes = decodeLsbBytes(frame.pattern, startOffset = 2, byteCount = 6, oneSpaceThreshold = 800)
        assertEquals(0x02, bytes[0])
        assertEquals(0x20, bytes[1])
        assertEquals(device, bytes[2])
        assertEquals(subdevice, bytes[3])
        assertEquals(function, bytes[4])
        assertEquals((device xor subdevice xor function) and 0xFF, bytes[5])
    }

    @Test
    fun standardNec_encodes32BitsWithInvertedAddressAndCommand() {
        val frame = IrPatterns.encodeStandardNec(address = 0x00, command = 0x45)
        assertEquals(38000, frame.frequencyHz)
        assertEquals(67, frame.pattern.size)
        assertEquals(9000, frame.pattern[0])
        assertEquals(4500, frame.pattern[1])

        val bytes = decodeLsbBytes(frame.pattern, startOffset = 2, byteCount = 4, oneSpaceThreshold = 1000)
        assertEquals(0x00, bytes[0])
        assertEquals(0xFF, bytes[1])
        assertEquals(0x45, bytes[2])
        assertEquals(0x45.inv() and 0xFF, bytes[3])
    }

    @Test
    fun parseProntoHex_decodesValidRawProntoAndRejectsInvalid() {
        // 006D ~= 38.0 kHz, 2 pares en seq1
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
    fun allBuiltInSoundbarProfiles_coverEverySoundbarCommandWithValidFrames() {
        assertTrue(PanasonicSoundbarProfiles.all.size >= 4)
        for (profile in PanasonicSoundbarProfiles.all) {
            for (cmd in SoundbarCommand.entries) {
                val spec = profile.commands[cmd]
                assertNotNull("Falta $cmd en perfil ${profile.id}", spec)
                val frame = spec!!.toFrame()
                assertNotNull("Trama nula para $cmd en ${profile.id}", frame)
                assertTrue(frame!!.frequencyHz in 36000..40000)
                assertTrue(frame.pattern.size >= 67)
                assertTrue(frame.pattern.all { it > 0 })
            }
        }
    }
}
