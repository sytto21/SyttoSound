package com.sytto.soundremote.ir

import android.content.Context
import android.hardware.ConsumerIrManager
import kotlinx.coroutines.delay

/**
 * Emisor infrarrojo modular sobre ConsumerIrManager (sin root).
 * Soporta Panasonic Kaseikyo, NEC estándar/extendido, TC9012 y tramas Pronto Hex.
 */
class IrTransmitter(context: Context) {
    private val ir = context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    val hasEmitter: Boolean
        get() = runCatching { ir?.hasIrEmitter() == true }.getOrDefault(false)

    private val supportedRanges: Array<ConsumerIrManager.CarrierFrequencyRange> by lazy {
        runCatching { ir?.carrierFrequencies ?: emptyArray() }.getOrDefault(emptyArray())
    }

    fun describeSupportedFrequencies(): String {
        if (!hasEmitter) return "Sin emisor IR"
        if (supportedRanges.isEmpty()) return "Emisor IR activo (38 kHz)"
        return supportedRanges.joinToString(", ") { "${it.minFrequency / 1000}-${it.maxFrequency / 1000} kHz" }
    }

    fun transmit(frame: IrFrame): Boolean {
        if (!hasEmitter || frame.pattern.isEmpty()) return false
        val safeFreq = resolveSupportedFrequency(frame.frequencyHz)
        return runCatching {
            ir?.transmit(safeFreq, frame.pattern)
            true
        }.getOrDefault(false)
    }

    /**
     * Emite una ráfaga repetida (p. ej. mantener pulsado BT ~3s o test visible con cámara de otro móvil).
     */
    suspend fun transmitBurst(
        frame: IrFrame,
        repeatCount: Int = 18,
        gapMs: Long = 110L
    ): Boolean {
        if (!hasEmitter || frame.pattern.isEmpty()) return false
        var anyOk = false
        repeat(repeatCount) { idx ->
            if (transmit(frame)) anyOk = true
            if (idx < repeatCount - 1) delay(gapMs)
        }
        return anyOk
    }

    private fun resolveSupportedFrequency(requestedHz: Int): Int {
        if (supportedRanges.isEmpty()) return requestedHz
        var closest = requestedHz
        var bestDist = Int.MAX_VALUE
        for (range in supportedRanges) {
            if (requestedHz in range.minFrequency..range.maxFrequency) {
                return requestedHz
            }
            val candidate = if (requestedHz < range.minFrequency) range.minFrequency else range.maxFrequency
            val dist = kotlin.math.abs(candidate - requestedHz)
            if (dist < bestDist) {
                bestDist = dist
                closest = candidate
            }
        }
        return closest
    }
}
