# SyttoSound — Mando Panasonic SC-HTB100 + TV Samsung

Aplicación Android independiente (`com.sytto.soundremote`) en **Kotlin + Jetpack Compose + Material 3 Dark (Morado y Oro)**, sin root obligatorio, lista para instalarse en paralelo junto a otras apps.

## Características principales

- **Réplica fiel del mando de la Panasonic SC-HTB100:**
  - `POWER` y `MUTE` superiores.
  - `LINE (AUX)`, `BT` *(toque corto = Bluetooth; pulsación larga 3s = emparejar/desconectar)* y `SOURCE`.
  - Pad central con `VOL +`, `⏮`, `⏯`, `⏭` y `VOL -`.
  - `EQ` (Música / Cine / Noticias), acceso directo `HDMI ARC` y guía visual de los colores del LED de la barra.
- **Selector superior `Barra HTB100 ↔ TV Samsung`** con memoria del último dispositivo.
- **Mando completo TV Samsung (QN93A)** vía Wi-Fi WebSocket + IR de respaldo, descubrimiento automático sin root (SSDP + escaneo local), Wake-on-LAN, teclado, numpad, colores y apps rápidas (Netflix, Prime, Max, SkyShowtime).
- **Calibrador IR rápido (10 segundos):** incluye 4 perfiles Panasonic/OEM listos para probar delante de la barra y soporte avanzado para pegar códigos **Pronto Hex** por botón.
- **Enrutamiento inteligente de volumen y teclas físicas:** IR directo a la barra, HDMI ARC vía Wi-Fi de la TV (sin tener que apuntar el móvil) o volumen/reproducción Bluetooth.
- **Icono adaptativo y Widget de escritorio en Morado y Oro** con cambio rápido `BARRA ↔ TV`.

## Compilación y descarga del APK (GitHub Actions)

1. Sube esta carpeta a tu repositorio en GitHub.
2. GitHub Actions ejecutará automáticamente `.github/workflows/build.yml`:
   - Corre los tests unitarios (`gradle testDebugUnitTest`).
   - Compila `app-debug.apk`.
3. En la pestaña **Actions** del repositorio descarga el artefacto **`SyttoSound-APK`** e instálalo en ambos teléfonos.
