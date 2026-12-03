package com.sytto.soundremote.ir

/**
 * Comandos del mando original de la Panasonic SC-HTB100 (+ acceso directo HDMI ARC).
 */
enum class SoundbarCommand(
    val label: String,
    val shortLabel: String,
    val requiresDirectIr: Boolean
) {
    POWER("Encendido", "POWER", requiresDirectIr = false),
    MUTE("Silencio", "MUTE", requiresDirectIr = false),
    VOL_UP("Volumen +", "VOL+", requiresDirectIr = false),
    VOL_DOWN("Volumen -", "VOL-", requiresDirectIr = false),
    LINE_IN("LINE (AUX)", "LINE", requiresDirectIr = true),
    BLUETOOTH("Bluetooth", "BT", requiresDirectIr = true),
    SOURCE("Source", "SOURCE", requiresDirectIr = true),
    EQ("EQ (Música/Cine/Noticias)", "EQ", requiresDirectIr = true),
    PLAY_PAUSE("Play / Pausa", "PLAY", requiresDirectIr = false),
    PREV("Anterior", "PREV", requiresDirectIr = false),
    NEXT("Siguiente", "NEXT", requiresDirectIr = false),
    HDMI_ARC("HDMI ARC", "ARC", requiresDirectIr = true)
}

enum class IrProtocolKind(val label: String) {
    NEC("NEC 32-bit"),
    NEC_EXT("NEC extendido"),
    TC9012("TC9012 / 9012"),
    KASEIKYO("Panasonic Kaseikyo")
}

/**
 * Dirección base de un mando IR (para el Escáner y el Mapeador de teclas 0x00..0xFF).
 */
data class IrAddressTarget(
    val protocol: IrProtocolKind,
    val byte1: Int,
    val byte2: Int,
    val label: String
) {
    fun specForCommand(commandByte: Int): IrCodeSpec {
        val cmd = commandByte and 0xFF
        return when (protocol) {
            IrProtocolKind.NEC -> IrCodeSpec.Nec(address = byte1 and 0xFF, command = cmd, extendedAddress = null)
            IrProtocolKind.NEC_EXT -> IrCodeSpec.Nec(address = byte1 and 0xFF, command = cmd, extendedAddress = byte2 and 0xFF)
            IrProtocolKind.TC9012 -> IrCodeSpec.Tc9012(address = byte1 and 0xFF, address2 = byte2 and 0xFF, command = cmd)
            IrProtocolKind.KASEIKYO -> IrCodeSpec.Kaseikyo(device = byte1 and 0xFF, subdevice = byte2 and 0xFF, function = cmd)
        }
    }

    fun shortHex(): String {
        val b1 = "%02X".format(byte1 and 0xFF)
        val b2 = "%02X".format(byte2 and 0xFF)
        return "${protocol.name} 0x$b1$b2"
    }
}

sealed class IrCodeSpec {
    data class Kaseikyo(
        val device: Int,
        val subdevice: Int,
        val function: Int,
        val frequencyHz: Int = 37000
    ) : IrCodeSpec()

    data class Nec(
        val address: Int,
        val command: Int,
        val extendedAddress: Int? = null
    ) : IrCodeSpec()

    data class Tc9012(
        val address: Int,
        val command: Int,
        val address2: Int = address
    ) : IrCodeSpec()

    data class Pronto(val hex: String) : IrCodeSpec()

    fun toFrame(): IrFrame? = when (this) {
        is Kaseikyo -> IrPatterns.encodePanasonicKaseikyo(
            device = device,
            subdevice = subdevice,
            function = function,
            frequencyHz = frequencyHz,
            repeats = 2
        )
        is Nec -> IrPatterns.encodeStandardNec(address, command, extendedAddress)
        is Tc9012 -> IrPatterns.encodeTc9012(address, command, address2)
        is Pronto -> IrPatterns.parseProntoHex(hex)
    }

    fun serialize(): String = when (this) {
        is Kaseikyo -> "KASEIKYO:%02X:%02X:%02X:%d".format(device and 0xFF, subdevice and 0xFF, function and 0xFF, frequencyHz)
        is Nec -> {
            val ext = (extendedAddress ?: (address.inv() and 0xFF)) and 0xFF
            "NEC:%02X:%02X:%02X".format(address and 0xFF, ext, command and 0xFF)
        }
        is Tc9012 -> "TC9012:%02X:%02X:%02X".format(address and 0xFF, address2 and 0xFF, command and 0xFF)
        is Pronto -> "PRONTO:${hex.trim()}"
    }

    fun displayShort(): String = when (this) {
        is Kaseikyo -> "Kaseikyo %02X.%02X cmd=%02X".format(device and 0xFF, subdevice and 0xFF, function and 0xFF)
        is Nec -> {
            val ext = (extendedAddress ?: (address.inv() and 0xFF)) and 0xFF
            "NEC %02X%02X cmd=%02X".format(address and 0xFF, ext, command and 0xFF)
        }
        is Tc9012 -> "9012 %02X%02X cmd=%02X".format(address and 0xFF, address2 and 0xFF, command and 0xFF)
        is Pronto -> "Pronto Hex"
    }

    companion object {
        fun deserialize(raw: String?): IrCodeSpec? {
            if (raw.isNullOrBlank()) return null
            val trimmed = raw.trim()
            if (trimmed.startsWith("PRONTO:")) {
                val hex = trimmed.removePrefix("PRONTO:").trim()
                return if (IrPatterns.parseProntoHex(hex) != null) Pronto(hex) else null
            }
            val parts = trimmed.split(":")
            return when (parts.firstOrNull()) {
                "KASEIKYO" -> {
                    if (parts.size < 4) return null
                    val d = parts[1].toIntOrNull(16) ?: return null
                    val s = parts[2].toIntOrNull(16) ?: return null
                    val f = parts[3].toIntOrNull(16) ?: return null
                    val freq = parts.getOrNull(4)?.toIntOrNull() ?: 37000
                    Kaseikyo(d, s, f, freq)
                }
                "NEC" -> {
                    if (parts.size < 4) return null
                    val a1 = parts[1].toIntOrNull(16) ?: return null
                    val a2 = parts[2].toIntOrNull(16) ?: return null
                    val cmd = parts[3].toIntOrNull(16) ?: return null
                    val isStandard = a2 == (a1.inv() and 0xFF)
                    Nec(a1, cmd, if (isStandard) null else a2)
                }
                "TC9012" -> {
                    if (parts.size < 4) return null
                    val a1 = parts[1].toIntOrNull(16) ?: return null
                    val a2 = parts[2].toIntOrNull(16) ?: return null
                    val cmd = parts[3].toIntOrNull(16) ?: return null
                    Tc9012(a1, cmd, a2)
                }
                else -> {
                    if (IrPatterns.parseProntoHex(trimmed) != null) Pronto(trimmed) else null
                }
            }
        }
    }
}

data class SoundbarIrProfile(
    val id: String,
    val name: String,
    val description: String,
    val commands: Map<SoundbarCommand, IrCodeSpec>
)

/**
 * Perfiles IR predefinidos y catálogo priorizado del Escáner Automático para SC-HTB100 (Actions ATS281x / OEM / Panasonic).
 */
object PanasonicSoundbarProfiles {

    const val DEFAULT_PROFILE_ID = "oem_nec_01fe"

    val all: List<SoundbarIrProfile> = listOf(
        SoundbarIrProfile(
            id = "oem_nec_01fe",
            name = "OEM Barra Compacta (NEC 0x01FE)",
            description = "Perfil NEC 38 kHz muy común en barras con chip Actions ATS281x.",
            commands = mapOf(
                SoundbarCommand.POWER to IrCodeSpec.Nec(0x01, 0x00),
                SoundbarCommand.MUTE to IrCodeSpec.Nec(0x01, 0x01),
                SoundbarCommand.VOL_UP to IrCodeSpec.Nec(0x01, 0x02),
                SoundbarCommand.VOL_DOWN to IrCodeSpec.Nec(0x01, 0x03),
                SoundbarCommand.SOURCE to IrCodeSpec.Nec(0x01, 0x04),
                SoundbarCommand.BLUETOOTH to IrCodeSpec.Nec(0x01, 0x05),
                SoundbarCommand.LINE_IN to IrCodeSpec.Nec(0x01, 0x06),
                SoundbarCommand.EQ to IrCodeSpec.Nec(0x01, 0x07),
                SoundbarCommand.PLAY_PAUSE to IrCodeSpec.Nec(0x01, 0x08),
                SoundbarCommand.PREV to IrCodeSpec.Nec(0x01, 0x09),
                SoundbarCommand.NEXT to IrCodeSpec.Nec(0x01, 0x0A),
                SoundbarCommand.HDMI_ARC to IrCodeSpec.Nec(0x01, 0x0B)
            )
        ),
        SoundbarIrProfile(
            id = "oem_nec_807f",
            name = "OEM Barra Audio (NEC 0x807F)",
            description = "Perfil NEC 38 kHz habitual en barras 2.0 (Sharp/Panasonic OEM).",
            commands = mapOf(
                SoundbarCommand.POWER to IrCodeSpec.Nec(0x80, 0x12),
                SoundbarCommand.MUTE to IrCodeSpec.Nec(0x80, 0x10),
                SoundbarCommand.VOL_UP to IrCodeSpec.Nec(0x80, 0x0A),
                SoundbarCommand.VOL_DOWN to IrCodeSpec.Nec(0x80, 0x0B),
                SoundbarCommand.SOURCE to IrCodeSpec.Nec(0x80, 0x14),
                SoundbarCommand.BLUETOOTH to IrCodeSpec.Nec(0x80, 0x15),
                SoundbarCommand.LINE_IN to IrCodeSpec.Nec(0x80, 0x16),
                SoundbarCommand.EQ to IrCodeSpec.Nec(0x80, 0x17),
                SoundbarCommand.PLAY_PAUSE to IrCodeSpec.Nec(0x80, 0x01),
                SoundbarCommand.PREV to IrCodeSpec.Nec(0x80, 0x02),
                SoundbarCommand.NEXT to IrCodeSpec.Nec(0x80, 0x03),
                SoundbarCommand.HDMI_ARC to IrCodeSpec.Nec(0x80, 0x18)
            )
        ),
        SoundbarIrProfile(
            id = "oem_nec_00ff",
            name = "OEM Barra Compacta (NEC 0x00FF)",
            description = "Perfil NEC estándar 0x00FF a 38 kHz.",
            commands = mapOf(
                SoundbarCommand.POWER to IrCodeSpec.Nec(0x00, 0x45),
                SoundbarCommand.MUTE to IrCodeSpec.Nec(0x00, 0x47),
                SoundbarCommand.VOL_UP to IrCodeSpec.Nec(0x00, 0x46),
                SoundbarCommand.VOL_DOWN to IrCodeSpec.Nec(0x00, 0x15),
                SoundbarCommand.SOURCE to IrCodeSpec.Nec(0x00, 0x44),
                SoundbarCommand.LINE_IN to IrCodeSpec.Nec(0x00, 0x43),
                SoundbarCommand.HDMI_ARC to IrCodeSpec.Nec(0x00, 0x16),
                SoundbarCommand.BLUETOOTH to IrCodeSpec.Nec(0x00, 0x40),
                SoundbarCommand.EQ to IrCodeSpec.Nec(0x00, 0x09),
                SoundbarCommand.PLAY_PAUSE to IrCodeSpec.Nec(0x00, 0x07),
                SoundbarCommand.PREV to IrCodeSpec.Nec(0x00, 0x19),
                SoundbarCommand.NEXT to IrCodeSpec.Nec(0x00, 0x0D)
            )
        ),
        SoundbarIrProfile(
            id = "panasonic_htb_kaseikyo",
            name = "Panasonic SC-HTB (Kaseikyo 160.0)",
            description = "Protocolo nativo Panasonic 48-bit (doble trama 37 kHz).",
            commands = mapOf(
                SoundbarCommand.POWER to IrCodeSpec.Kaseikyo(0xA0, 0x00, 0x3D),
                SoundbarCommand.MUTE to IrCodeSpec.Kaseikyo(0xA0, 0x00, 0x32),
                SoundbarCommand.VOL_UP to IrCodeSpec.Kaseikyo(0xA0, 0x00, 0x20),
                SoundbarCommand.VOL_DOWN to IrCodeSpec.Kaseikyo(0xA0, 0x00, 0x21),
                SoundbarCommand.SOURCE to IrCodeSpec.Kaseikyo(0xA0, 0x00, 0x90),
                SoundbarCommand.LINE_IN to IrCodeSpec.Kaseikyo(0xA0, 0x00, 0xA4),
                SoundbarCommand.HDMI_ARC to IrCodeSpec.Kaseikyo(0xA0, 0x02, 0x1C),
                SoundbarCommand.BLUETOOTH to IrCodeSpec.Kaseikyo(0xA0, 0x0C, 0x20),
                SoundbarCommand.EQ to IrCodeSpec.Kaseikyo(0xA0, 0x00, 0x95),
                SoundbarCommand.PLAY_PAUSE to IrCodeSpec.Kaseikyo(0xA0, 0x0C, 0x06),
                SoundbarCommand.PREV to IrCodeSpec.Kaseikyo(0xA0, 0x0C, 0x09),
                SoundbarCommand.NEXT to IrCodeSpec.Kaseikyo(0xA0, 0x0C, 0x0A)
            )
        )
    )

    fun findById(id: String?): SoundbarIrProfile {
        return all.firstOrNull { it.id == id } ?: all.first()
    }
}

/**
 * Catálogo del Escáner Automático IR para descubrir en segundos la dirección exacta de la SC-HTB100.
 */
object IrScannerCatalog {

    /**
     * Comandos Power / Mute / Vol+ más frecuentes en mandos NEC / Actions ATS281x / OEM.
     */
    val commonNecProbeCommands: IntArray = intArrayOf(
        0x00, 0x01, 0x02, 0x04, 0x08, 0x0C, 0x10, 0x12,
        0x14, 0x18, 0x1C, 0x40, 0x45, 0x47, 0x48, 0x80
    )

    val commonKaseikyoProbeCommands: IntArray = intArrayOf(
        0x3D, 0x32, 0x20, 0x21
    )

    /**
     * Bloque 1: Direcciones más probables de barras OEM (Actions ATS281x, NEC, NECext, TC9012 y Panasonic Kaseikyo).
     */
    val priorityTargets: List<IrAddressTarget> = listOf(
        // NEC estándar más habituales en barras de sonido chinas / Actions ATS281x
        IrAddressTarget(IrProtocolKind.NEC, 0x00, 0xFF, "NEC 0x00FF (OEM común)"),
        IrAddressTarget(IrProtocolKind.NEC, 0x01, 0xFE, "NEC 0x01FE (Actions ATS)"),
        IrAddressTarget(IrProtocolKind.NEC, 0x02, 0xFD, "NEC 0x02FD"),
        IrAddressTarget(IrProtocolKind.NEC, 0x04, 0xFB, "NEC 0x04FB"),
        IrAddressTarget(IrProtocolKind.NEC, 0x08, 0xF7, "NEC 0x08F7"),
        IrAddressTarget(IrProtocolKind.NEC, 0x10, 0xEF, "NEC 0x10EF (Audio OEM)"),
        IrAddressTarget(IrProtocolKind.NEC, 0x20, 0xDF, "NEC 0x20DF"),
        IrAddressTarget(IrProtocolKind.NEC, 0x40, 0xBF, "NEC 0x40BF (Audio OEM)"),
        IrAddressTarget(IrProtocolKind.NEC, 0x80, 0x7F, "NEC 0x807F (Barra OEM)"),
        IrAddressTarget(IrProtocolKind.NEC, 0xEF, 0x10, "NEC 0xEF10"),
        IrAddressTarget(IrProtocolKind.NEC, 0xFE, 0x01, "NEC 0xFE01"),
        IrAddressTarget(IrProtocolKind.NEC, 0xFF, 0x00, "NEC 0xFF00 (Actions)"),
        IrAddressTarget(IrProtocolKind.NEC, 0xBF, 0x40, "NEC 0xBF40"),
        IrAddressTarget(IrProtocolKind.NEC, 0xDF, 0x20, "NEC 0xDF20"),
        IrAddressTarget(IrProtocolKind.NEC, 0x7F, 0x80, "NEC 0x7F80"),
        IrAddressTarget(IrProtocolKind.NEC, 0xF7, 0x08, "NEC 0xF708"),
        IrAddressTarget(IrProtocolKind.NEC, 0xFD, 0x02, "NEC 0xFD02"),
        IrAddressTarget(IrProtocolKind.NEC, 0xFB, 0x04, "NEC 0xFB04"),
        IrAddressTarget(IrProtocolKind.NEC, 0x07, 0xF8, "NEC 0x07F8"),
        IrAddressTarget(IrProtocolKind.NEC, 0x0E, 0xF1, "NEC 0x0EF1"),
        IrAddressTarget(IrProtocolKind.NEC, 0x18, 0xE7, "NEC 0x18E7"),
        IrAddressTarget(IrProtocolKind.NEC, 0x48, 0xB7, "NEC 0x48B7"),
        IrAddressTarget(IrProtocolKind.NEC, 0x70, 0x8F, "NEC 0x708F"),
        IrAddressTarget(IrProtocolKind.NEC, 0x86, 0x79, "NEC 0x8679"),
        IrAddressTarget(IrProtocolKind.NEC, 0x62, 0x9D, "NEC 0x629D (Actions IRC)"),
        IrAddressTarget(IrProtocolKind.NEC, 0xC0, 0x3F, "NEC 0xC03F"),
        IrAddressTarget(IrProtocolKind.NEC, 0xE0, 0x1F, "NEC 0xE01F"),
        IrAddressTarget(IrProtocolKind.NEC, 0xF0, 0x0F, "NEC 0xF00F"),
        // NEC extendido 16-bit frecuentes en barras OEM y Panasonic/Sharp/JVC
        IrAddressTarget(IrProtocolKind.NEC_EXT, 0x00, 0xBF, "NECext 0x00BF"),
        IrAddressTarget(IrProtocolKind.NEC_EXT, 0x00, 0xBD, "NECext 0x00BD"),
        IrAddressTarget(IrProtocolKind.NEC_EXT, 0x00, 0x7F, "NECext 0x007F"),
        IrAddressTarget(IrProtocolKind.NEC_EXT, 0x00, 0xEF, "NECext 0x00EF"),
        IrAddressTarget(IrProtocolKind.NEC_EXT, 0xEF, 0x00, "NECext 0xEF00"),
        IrAddressTarget(IrProtocolKind.NEC_EXT, 0x80, 0x7E, "NECext 0x807E"),
        IrAddressTarget(IrProtocolKind.NEC_EXT, 0x40, 0xBE, "NECext 0x40BE"),
        IrAddressTarget(IrProtocolKind.NEC_EXT, 0x84, 0x79, "NECext 0x8479 (Soundbar)"),
        IrAddressTarget(IrProtocolKind.NEC_EXT, 0x86, 0x6B, "NECext 0x866B"),
        IrAddressTarget(IrProtocolKind.NEC_EXT, 0x01, 0xFD, "NECext 0x01FD"),
        IrAddressTarget(IrProtocolKind.NEC_EXT, 0x04, 0xF7, "NECext 0x04F7"),
        // TC9012 / 9012 (soportado por hardware en Actions ATS281x)
        IrAddressTarget(IrProtocolKind.TC9012, 0x00, 0x00, "TC9012 0x0000"),
        IrAddressTarget(IrProtocolKind.TC9012, 0x01, 0x01, "TC9012 0x0101"),
        IrAddressTarget(IrProtocolKind.TC9012, 0x02, 0x02, "TC9012 0x0202"),
        IrAddressTarget(IrProtocolKind.TC9012, 0x04, 0x04, "TC9012 0x0404"),
        IrAddressTarget(IrProtocolKind.TC9012, 0x07, 0x07, "TC9012 0x0707"),
        IrAddressTarget(IrProtocolKind.TC9012, 0x0E, 0x0E, "TC9012 0x0E0E"),
        IrAddressTarget(IrProtocolKind.TC9012, 0x40, 0x40, "TC9012 0x4040"),
        IrAddressTarget(IrProtocolKind.TC9012, 0x80, 0x80, "TC9012 0x8080"),
        // Panasonic Kaseikyo (doble trama repetida)
        IrAddressTarget(IrProtocolKind.KASEIKYO, 0xA0, 0x00, "Panasonic 160.0"),
        IrAddressTarget(IrProtocolKind.KASEIKYO, 0xA0, 0x04, "Panasonic 160.4"),
        IrAddressTarget(IrProtocolKind.KASEIKYO, 0xA0, 0x10, "Panasonic 160.16"),
        IrAddressTarget(IrProtocolKind.KASEIKYO, 0xA0, 0x1C, "Panasonic 160.28"),
        IrAddressTarget(IrProtocolKind.KASEIKYO, 0xB0, 0x00, "Panasonic 176.0"),
        IrAddressTarget(IrProtocolKind.KASEIKYO, 0xB0, 0x04, "Panasonic 176.4"),
        IrAddressTarget(IrProtocolKind.KASEIKYO, 0x90, 0x00, "Panasonic 144.0"),
        IrAddressTarget(IrProtocolKind.KASEIKYO, 0xA4, 0x00, "Panasonic 164.0"),
        IrAddressTarget(IrProtocolKind.KASEIKYO, 0xAC, 0x00, "Panasonic 172.0")
    )

    /**
     * Bloque 2: Las 256 direcciones NEC estándar (0x00..0xFF) para barrido exhaustivo si no aparece en Bloque 1.
     */
    fun allStandardNecTargets(): List<IrAddressTarget> = (0x00..0xFF).map { addr ->
        val inv = addr.inv() and 0xFF
        IrAddressTarget(
            protocol = IrProtocolKind.NEC,
            byte1 = addr,
            byte2 = inv,
            label = "NEC 0x%02X%02X".format(addr, inv)
        )
    }

    fun probeCommandsFor(target: IrAddressTarget): IntArray = when (target.protocol) {
        IrProtocolKind.KASEIKYO -> commonKaseikyoProbeCommands
        else -> commonNecProbeCommands
    }
}
