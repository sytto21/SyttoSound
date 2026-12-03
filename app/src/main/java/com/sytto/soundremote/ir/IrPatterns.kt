package com.sytto.soundremote.ir

/**
 * Trama infrarroja lista para transmitir por ConsumerIrManager.
 * @property frequencyHz Frecuencia portadora en Hz (ej. 37000 para Panasonic Kaseikyo, 38000 para NEC/9012).
 * @property pattern Alternancia de duraciones [marca, espacio, marca, ...] en microsegundos.
 */
data class IrFrame(
    val frequencyHz: Int,
    val pattern: IntArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is IrFrame) return false
        return frequencyHz == other.frequencyHz && pattern.contentEquals(other.pattern)
    }

    override fun hashCode(): Int = 31 * frequencyHz + pattern.contentHashCode()
}

/**
 * Codificadores puros de protocolos IR en microsegundos (100% testeables sin Android).
 * Incluye todos los protocolos soportados por barras Panasonic y chips Actions ATS281x:
 * - Panasonic Kaseikyo 48-bit (con repetición opcional de trama)
 * - NEC estándar 32-bit y NEC extendido (16-bit address)
 * - TC9012 / 9012 (38 kHz, header 4500/4500 us)
 * - Decodificador Pronto Hex
 */
object IrPatterns {

    /**
     * Protocolo Panasonic / Kaseikyo 48-bit (37 kHz o 38 kHz, T = 432 us, LSB-first):
     * Header 8T/4T (3456/1728 us), bit 0 = 432/432 us, bit 1 = 432/1296 us, cierre 432 us.
     * Por defecto emite 2 tramas separadas por 74736 us (173T), como los mandos físicos Panasonic.
     */
    fun encodePanasonicKaseikyo(
        device: Int,
        subdevice: Int,
        function: Int,
        vendorLsb: Int = 0x02,
        vendorMsb: Int = 0x20,
        frequencyHz: Int = 37000,
        repeats: Int = 2
    ): IrFrame {
        val d = device and 0xFF
        val s = subdevice and 0xFF
        val f = function and 0xFF
        val checksum = (d xor s xor f) and 0xFF
        val bytes = intArrayOf(
            vendorLsb and 0xFF,
            vendorMsb and 0xFF,
            d,
            s,
            f,
            checksum
        )
        val singleFrameSize = 2 + 48 * 2 + 1 // 99
        val safeRepeats = repeats.coerceIn(1, 3)
        val totalSize = singleFrameSize * safeRepeats + (safeRepeats - 1)
        val pattern = IntArray(totalSize)
        var p = 0
        repeat(safeRepeats) { r ->
            pattern[p++] = 3456
            pattern[p++] = 1728
            for (b in bytes) {
                for (bitIdx in 0..7) {
                    val bit = (b shr bitIdx) and 1
                    pattern[p++] = 432
                    pattern[p++] = if (bit == 1) 1296 else 432
                }
            }
            pattern[p++] = 432
            if (r < safeRepeats - 1) {
                pattern[p++] = 74736
            }
        }
        return IrFrame(frequencyHz = frequencyHz, pattern = pattern)
    }

    /**
     * Protocolo NEC estándar 32-bit o NEC extendido (38 kHz, LSB-first):
     * Header 9000/4500 us, bit 0 = 562/562 us, bit 1 = 562/1687 us, cierre 562 us.
     * Si extendedAddress es null, el segundo byte es ~address (NEC clásico).
     */
    fun encodeStandardNec(
        address: Int,
        command: Int,
        extendedAddress: Int? = null
    ): IrFrame {
        val addr1 = address and 0xFF
        val addr2 = (extendedAddress ?: address.inv()) and 0xFF
        val cmd = command and 0xFF
        val cmdInv = command.inv() and 0xFF
        val bytes = intArrayOf(addr1, addr2, cmd, cmdInv)
        val pattern = IntArray(2 + 32 * 2 + 1)
        pattern[0] = 9000
        pattern[1] = 4500
        var p = 2
        for (b in bytes) {
            for (bitIdx in 0..7) {
                val bit = (b shr bitIdx) and 1
                pattern[p++] = 562
                pattern[p++] = if (bit == 1) 1687 else 562
            }
        }
        pattern[p] = 562
        return IrFrame(frequencyHz = 38000, pattern = pattern)
    }

    /**
     * Protocolo TC9012 / 9012 (38 kHz, LSB-first, soportado nativamente por chips Actions ATS281x):
     * Header 4500/4500 us, bit 0 = 560/560 us, bit 1 = 560/1690 us, cierre 560 us.
     * Bytes: [address, address2 (por defecto igual a address), command, ~command].
     */
    fun encodeTc9012(
        address: Int,
        command: Int,
        address2: Int = address
    ): IrFrame {
        val a1 = address and 0xFF
        val a2 = address2 and 0xFF
        val cmd = command and 0xFF
        val cmdInv = command.inv() and 0xFF
        val bytes = intArrayOf(a1, a2, cmd, cmdInv)
        val pattern = IntArray(2 + 32 * 2 + 1)
        pattern[0] = 4500
        pattern[1] = 4500
        var p = 2
        for (b in bytes) {
            for (bitIdx in 0..7) {
                val bit = (b shr bitIdx) and 1
                pattern[p++] = 560
                pattern[p++] = if (bit == 1) 1690 else 560
            }
        }
        pattern[p] = 560
        return IrFrame(frequencyHz = 38000, pattern = pattern)
    }

    /**
     * Decodifica una cadena Pronto Hex estándar (formato 0000 FREQ SEQ1 SEQ2 ...) a IrFrame en microsegundos.
     * Devuelve null si el formato no es válido.
     */
    fun parseProntoHex(prontoHex: String): IrFrame? {
        val tokens = prontoHex
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
        if (tokens.size < 6) return null

        val words = IntArray(tokens.size) { idx ->
            tokens[idx].toIntOrNull(16) ?: return null
        }
        if (words[0] != 0x0000) return null
        val freqCode = words[1]
        if (freqCode <= 0) return null

        val frequencyHz = (1_000_000.0 / (freqCode * 0.241246)).toInt()
        if (frequencyHz !in 20_000..60_000) return null

        val seq1Pairs = words[2]
        val seq2Pairs = words[3]
        val totalPairs = seq1Pairs + seq2Pairs
        if (totalPairs <= 0) return null
        val expectedWords = 4 + totalPairs * 2
        if (words.size < expectedWords) return null

        val periodUs = 1_000_000.0 / frequencyHz
        val pattern = IntArray(totalPairs * 2) { i ->
            val cycles = words[4 + i]
            if (cycles <= 0) return null
            (cycles * periodUs).toInt().coerceAtLeast(1)
        }
        return IrFrame(frequencyHz = frequencyHz, pattern = pattern)
    }
}
