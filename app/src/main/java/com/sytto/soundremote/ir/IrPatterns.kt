package com.sytto.soundremote.ir

/**
 * Trama infrarroja lista para transmitir por ConsumerIrManager.
 * @property frequencyHz Frecuencia portadora en Hz (36000 RC5/RC6, 37000 Kaseikyo, 38000 NEC/TC9012).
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
 * Cubre los 4 protocolos hardware del chip Actions ATS281x + Panasonic Kaseikyo + Pronto Hex:
 * - NEC estándar 32-bit y NEC extendido 16-bit (38 kHz)
 * - TC9012 / 9012 (38 kHz)
 * - RC5 (36 kHz, Manchester)
 * - RC6 Modo 0 (36 kHz, Manchester)
 * - Panasonic Kaseikyo 48-bit (37 kHz, doble trama)
 * - Pronto Hex
 */
object IrPatterns {

    /**
     * Protocolo Panasonic / Kaseikyo 48-bit (37 kHz o 38 kHz, T = 432 us, LSB-first).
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
     * Protocolo NEC estándar 32-bit o NEC extendido (38 kHz, LSB-first).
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
     * Protocolo TC9012 / 9012 (38 kHz, LSB-first, header 4500/4500 us).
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
     * Protocolo Philips RC5 (36 kHz, T = 889 us, codificación Manchester bi-fase, 14 bits MSB-first):
     * - Bit 1 = espacio(889) + marca(889)
     * - Bit 0 = marca(889) + espacio(889)
     * - Soporta comandos 0..127 (RC5 extendido usando bit de campo S2 invertido).
     */
    fun encodeRc5(
        address: Int,
        command: Int,
        toggle: Boolean = false
    ): IrFrame {
        val addr = address and 0x1F
        val cmd = command and 0x7F
        val fieldBit = if (cmd >= 64) 0 else 1
        val toggleBit = if (toggle) 1 else 0
        val cmd6 = cmd and 0x3F

        val bits = IntArray(14)
        bits[0] = 1 // S1
        bits[1] = fieldBit // S2
        bits[2] = toggleBit
        for (i in 0..4) bits[3 + i] = (addr shr (4 - i)) and 1
        for (i in 0..5) bits[8 + i] = (cmd6 shr (5 - i)) and 1

        val builder = PulseBuilder()
        for (bit in bits) {
            if (bit == 1) {
                builder.add(isMark = false, durationUs = 889)
                builder.add(isMark = true, durationUs = 889)
            } else {
                builder.add(isMark = true, durationUs = 889)
                builder.add(isMark = false, durationUs = 889)
            }
        }
        return IrFrame(frequencyHz = 36000, pattern = builder.build())
    }

    /**
     * Protocolo Philips RC6 Modo 0 (36 kHz, T = 444 us, codificación Manchester bi-fase):
     * - Leader: marca 2666 us (6T) + espacio 889 us (2T)
     * - Start bit (1), 3 bits de modo (000), Trailer bit doble (2T+2T), 8 bits dirección, 8 bits comando.
     * - En RC6: Bit 1 = marca + espacio, Bit 0 = espacio + marca.
     */
    fun encodeRc6(
        address: Int,
        command: Int,
        toggle: Boolean = false
    ): IrFrame {
        val addr = address and 0xFF
        val cmd = command and 0xFF
        val builder = PulseBuilder()
        // Leader 6T mark, 2T space
        builder.add(isMark = true, durationUs = 2666)
        builder.add(isMark = false, durationUs = 889)

        fun appendRc6Bit(bit: Int, unitUs: Int = 444) {
            if (bit == 1) {
                builder.add(isMark = true, durationUs = unitUs)
                builder.add(isMark = false, durationUs = unitUs)
            } else {
                builder.add(isMark = false, durationUs = unitUs)
                builder.add(isMark = true, durationUs = unitUs)
            }
        }

        // Start bit = 1
        appendRc6Bit(1)
        // Mode 0 = 0, 0, 0
        appendRc6Bit(0)
        appendRc6Bit(0)
        appendRc6Bit(0)
        // Trailer bit (doble ancho: 889 us por semiciclo)
        appendRc6Bit(if (toggle) 1 else 0, unitUs = 889)
        // 8-bit address (MSB first)
        for (i in 7 downTo 0) appendRc6Bit((addr shr i) and 1)
        // 8-bit command (MSB first)
        for (i in 7 downTo 0) appendRc6Bit((cmd shr i) and 1)

        return IrFrame(frequencyHz = 36000, pattern = builder.build())
    }

    /**
     * Decodifica una cadena Pronto Hex estándar (formato 0000 FREQ SEQ1 SEQ2 ...) a IrFrame en microsegundos.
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

    /**
     * Fusiona pulsos consecutivos del mismo estado (marca+marca o espacio+espacio),
     * descartando cualquier espacio inicial porque ConsumerIrManager siempre inicia en marca.
     */
    private class PulseBuilder {
        private val durations = ArrayList<Int>(48)
        private var lastWasMark: Boolean? = null

        fun add(isMark: Boolean, durationUs: Int) {
            if (durations.isEmpty() && !isMark) return
            if (lastWasMark == isMark && durations.isNotEmpty()) {
                durations[durations.lastIndex] = durations.last() + durationUs
            } else {
                durations.add(durationUs)
                lastWasMark = isMark
            }
        }

        fun build(): IntArray {
            // ConsumerIrManager acepta longitud impar o par, pero asegurar fin limpio sin espacio extra innecesario
            if (durations.size > 1 && lastWasMark == false) {
                // Mantener espacio final pequeño solo si hace falta o dejarlo; en Android par/impar funciona,
                // preferimos terminar en marca o conservar el par completo.
            }
            return durations.toIntArray()
        }
    }
}
