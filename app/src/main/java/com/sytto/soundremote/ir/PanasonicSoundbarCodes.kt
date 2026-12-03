package com.sytto.soundremote.ir

/**
 * Comandos del mando original de la Panasonic SC-HTB100 (+ acceso directo HDMI ARC).
 */
enum class SoundbarCommand(
    val label: String,
    val requiresDirectIr: Boolean
) {
    POWER("Encendido", requiresDirectIr = false),
    MUTE("Silencio", requiresDirectIr = false),
    VOL_UP("Volumen +", requiresDirectIr = false),
    VOL_DOWN("Volumen -", requiresDirectIr = false),
    LINE_IN("LINE (AUX)", requiresDirectIr = true),
    BLUETOOTH("Bluetooth", requiresDirectIr = true),
    SOURCE("Source", requiresDirectIr = true),
    EQ("EQ (Música/Cine/Noticias)", requiresDirectIr = true),
    PLAY_PAUSE("Play / Pausa", requiresDirectIr = false),
    PREV("Anterior", requiresDirectIr = false),
    NEXT("Siguiente", requiresDirectIr = false),
    HDMI_ARC("HDMI ARC", requiresDirectIr = true)
}

sealed class IrCodeSpec {
    data class Kaseikyo(
        val device: Int,
        val subdevice: Int,
        val function: Int
    ) : IrCodeSpec()

    data class Nec(
        val address: Int,
        val command: Int,
        val extendedAddress: Int? = null
    ) : IrCodeSpec()

    data class Pronto(val hex: String) : IrCodeSpec()

    fun toFrame(): IrFrame? = when (this) {
        is Kaseikyo -> IrPatterns.encodePanasonicKaseikyo(device, subdevice, function)
        is Nec -> IrPatterns.encodeStandardNec(address, command, extendedAddress)
        is Pronto -> IrPatterns.parseProntoHex(hex)
    }
}

data class SoundbarIrProfile(
    val id: String,
    val name: String,
    val description: String,
    val commands: Map<SoundbarCommand, IrCodeSpec>
)

/**
 * Catálogo de perfiles IR candidatos para Panasonic SC-HTB100.
 * Permite calibrar en 10 segundos frente a la barra real y admite sobrescritura con Pronto Hex.
 */
object PanasonicSoundbarProfiles {

    const val DEFAULT_PROFILE_ID = "panasonic_htb_kaseikyo"

    val all: List<SoundbarIrProfile> = listOf(
        // Perfil 1: Estándar Panasonic Soundbar Kaseikyo 48-bit (D=0xA0)
        SoundbarIrProfile(
            id = "panasonic_htb_kaseikyo",
            name = "Panasonic SC-HTB (Kaseikyo estándar)",
            description = "Protocolo nativo Panasonic 48-bit (37 kHz, dispositivo 160.0). Recomendado en primer lugar.",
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
        ),
        // Perfil 2: Panasonic HTB Serie 200/250/490 (subdirecciones AC/A4 verificadas en Flipper IRDB)
        SoundbarIrProfile(
            id = "panasonic_htb_flipper",
            name = "Panasonic HTB Serie 200/250/490",
            description = "Variante Kaseikyo con bloque BT/Media en 0xAC y ajustes en 0xA4.",
            commands = mapOf(
                SoundbarCommand.POWER to IrCodeSpec.Kaseikyo(0xA0, 0x00, 0x3D),
                SoundbarCommand.MUTE to IrCodeSpec.Kaseikyo(0xA0, 0x00, 0x32),
                SoundbarCommand.VOL_UP to IrCodeSpec.Kaseikyo(0xA0, 0x00, 0x20),
                SoundbarCommand.VOL_DOWN to IrCodeSpec.Kaseikyo(0xA0, 0x00, 0x21),
                SoundbarCommand.SOURCE to IrCodeSpec.Kaseikyo(0xA0, 0x00, 0x07),
                SoundbarCommand.LINE_IN to IrCodeSpec.Kaseikyo(0xA0, 0x02, 0xA4),
                SoundbarCommand.HDMI_ARC to IrCodeSpec.Kaseikyo(0xA0, 0x02, 0x1C),
                SoundbarCommand.BLUETOOTH to IrCodeSpec.Kaseikyo(0xAC, 0x02, 0x20),
                SoundbarCommand.EQ to IrCodeSpec.Kaseikyo(0xA4, 0x00, 0x95),
                SoundbarCommand.PLAY_PAUSE to IrCodeSpec.Kaseikyo(0xAC, 0x00, 0x06),
                SoundbarCommand.PREV to IrCodeSpec.Kaseikyo(0xAC, 0x01, 0x09),
                SoundbarCommand.NEXT to IrCodeSpec.Kaseikyo(0xAC, 0x01, 0x0A)
            )
        ),
        // Perfil 3: Panasonic Audio compacto / micro-sistema (subdispositivo 0x04 / 0xB0)
        SoundbarIrProfile(
            id = "panasonic_audio_alt",
            name = "Panasonic Audio Alternativo (160.4)",
            description = "Perfil alternativo Kaseikyo usado en equipos compactos Panasonic.",
            commands = mapOf(
                SoundbarCommand.POWER to IrCodeSpec.Kaseikyo(0xA0, 0x04, 0x3D),
                SoundbarCommand.MUTE to IrCodeSpec.Kaseikyo(0xA0, 0x04, 0x32),
                SoundbarCommand.VOL_UP to IrCodeSpec.Kaseikyo(0xA0, 0x04, 0x20),
                SoundbarCommand.VOL_DOWN to IrCodeSpec.Kaseikyo(0xA0, 0x04, 0x21),
                SoundbarCommand.SOURCE to IrCodeSpec.Kaseikyo(0xA0, 0x04, 0x90),
                SoundbarCommand.LINE_IN to IrCodeSpec.Kaseikyo(0xA0, 0x04, 0xA4),
                SoundbarCommand.HDMI_ARC to IrCodeSpec.Kaseikyo(0xA0, 0x04, 0x1C),
                SoundbarCommand.BLUETOOTH to IrCodeSpec.Kaseikyo(0xA0, 0x04, 0x0C),
                SoundbarCommand.EQ to IrCodeSpec.Kaseikyo(0xA0, 0x04, 0x83),
                SoundbarCommand.PLAY_PAUSE to IrCodeSpec.Kaseikyo(0xA0, 0x04, 0x0A),
                SoundbarCommand.PREV to IrCodeSpec.Kaseikyo(0xA0, 0x04, 0x49),
                SoundbarCommand.NEXT to IrCodeSpec.Kaseikyo(0xA0, 0x04, 0x4A)
            )
        ),
        // Perfil 4: OEM Compacto NEC 32-bit (38 kHz, dirección 0x00FF)
        SoundbarIrProfile(
            id = "oem_nec_compact",
            name = "Barra Compacta OEM (NEC 38 kHz)",
            description = "Perfil NEC 32-bit de respaldo por si tu lote SC-HTB100 usa receptor OEM.",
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
        )
    )

    fun findById(id: String?): SoundbarIrProfile {
        return all.firstOrNull { it.id == id } ?: all.first()
    }
}
