package com.sytto.soundremote.ui.theme

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object SyttoColors {
    val ObsidianBg = Color(0xFF121018)
    val SurfaceDark = Color(0xFF1B1726)
    val SurfaceElevated = Color(0xFF262038)
    val SurfaceCard = Color(0xFF201A30)

    val PurplePrimary = Color(0xFF7C3AED)
    val PurpleBright = Color(0xFFA855F7)
    val PurpleSoft = Color(0xFFD0BCFF)
    val PurpleMuted = Color(0xFF45366B)

    val GoldMetallic = Color(0xFFD4AF37)
    val GoldBright = Color(0xFFF5C542)
    val GoldSurface = Color(0xFF2B2316)

    val PowerRed = Color(0xFFE53935)
    val PowerRedDark = Color(0xFFB71C1C)

    val TextPrimary = Color(0xFFF6F2FF)
    val TextSecondary = Color(0xFFB8ADC9)
    val SuccessGreen = Color(0xFF4CAF50)
    val WarningAmber = Color(0xFFFFB74D)

    // Colores reales de los LEDs de la Panasonic SC-HTB100
    val LedStandbyRed = Color(0xFFE53935)
    val LedArcPurple = Color(0xFFA855F7)
    val LedBluetoothBlue = Color(0xFF2979FF)
    val LedOpticalYellow = Color(0xFFFFD600)
    val LedAuxGreen = Color(0xFF43A047)
    val LedUsbCyan = Color(0xFF00E5FF)
}

private val SyttoDarkColorScheme = darkColorScheme(
    primary = SyttoColors.PurplePrimary,
    onPrimary = Color.White,
    primaryContainer = SyttoColors.SurfaceElevated,
    onPrimaryContainer = SyttoColors.PurpleSoft,
    secondary = SyttoColors.GoldMetallic,
    onSecondary = SyttoColors.ObsidianBg,
    secondaryContainer = SyttoColors.GoldSurface,
    onSecondaryContainer = SyttoColors.GoldBright,
    tertiary = SyttoColors.PurpleBright,
    onTertiary = Color.White,
    background = SyttoColors.ObsidianBg,
    onBackground = SyttoColors.TextPrimary,
    surface = SyttoColors.SurfaceDark,
    onSurface = SyttoColors.TextPrimary,
    surfaceVariant = SyttoColors.SurfaceElevated,
    onSurfaceVariant = SyttoColors.TextSecondary,
    outline = SyttoColors.GoldMetallic.copy(alpha = 0.45f),
    outlineVariant = SyttoColors.PurpleMuted,
    error = SyttoColors.PowerRed,
    onError = Color.White
)

@Composable
fun SyttoSoundTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SyttoDarkColorScheme,
        content = content
    )
}

object SyttoHaptics {
    /**
     * Vibración táctil nítida compatible con HyperOS/POCO y Android 10–15.
     * Usa pulso one-shot con amplitud explícita y VibrationAttributes.USAGE_TOUCH
     * para que se note claramente al pulsar cada tecla del mando.
     */
    fun click(context: Context, enabled: Boolean, heavy: Boolean = false) {
        if (!enabled) return
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vibrator.hasVibrator()) return

            val durationMs = if (heavy) 50L else 30L
            val amplitude = if (vibrator.hasAmplitudeControl()) {
                if (heavy) 255 else 200
            } else {
                VibrationEffect.DEFAULT_AMPLITUDE
            }
            val effect = VibrationEffect.createOneShot(durationMs, amplitude)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_TOUCH)
                    .build()
                vibrator.vibrate(effect, attrs)
            } else {
                vibrator.vibrate(effect)
            }
        }
    }
}
