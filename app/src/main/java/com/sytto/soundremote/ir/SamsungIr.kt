package com.sytto.soundremote.ir

object SamsungIr {
    object Cmd {
        const val POWER = 0x02
        const val SOURCE = 0x01
        const val VOL_UP = 0x07
        const val VOL_DOWN = 0x0B
        const val MUTE = 0x0F
        const val CH_UP = 0x12
        const val CH_DOWN = 0x10
        const val UP = 0x60
        const val DOWN = 0x61
        const val LEFT = 0x65
        const val RIGHT = 0x62
        const val ENTER = 0x68
        const val RETURN = 0x58
        const val HOME = 0x79
        const val SETTINGS = 0x1A
        const val RED = 0x6C
        const val GREEN = 0x14
        const val YELLOW = 0x15
        const val BLUE = 0x16
        const val NUM_0 = 0x11
        const val NUM_1 = 0x04
        const val NUM_2 = 0x05
        const val NUM_3 = 0x06
        const val NUM_4 = 0x08
        const val NUM_5 = 0x09
        const val NUM_6 = 0x0A
        const val NUM_7 = 0x0C
        const val NUM_8 = 0x0D
        const val NUM_9 = 0x0E
    }

    fun frameFor(cmdHex: Int): IrFrame = IrPatterns.encodeSamsungNec(cmdHex)
}
