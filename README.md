# Melodia

Aplicación Android **open-source**, nativa en **Kotlin + Jetpack Compose + Material You (Material 3 Expressive)** para controlar auriculares **OnePlus Buds** y **OPPO Enco** compatibles con HeyMelody directamente por Bluetooth RFCOMM (`enco_link`, sin root, sin cuenta y sin telemetría) y realizar actualizaciones manuales de firmware (`.bin`).

## Características principales

- **Control de ruido completo (ANC / Ambiente / Desactivado):** selector segmentado rápido, intensidad de cancelación (Ligero, Moderado, Profundo) y ANC adaptativo.
- **Batería en vivo:** anillos animados para auricular izquierdo (L), derecho (R) y estuche, con indicador de carga.
- **Ecualizador gráfico personalizado de 6 bandas:** hasta 3 perfiles propios guardados directamente en la memoria NV de los auriculares (`62 Hz`, `250 Hz`, `1 kHz`, `4 kHz`, `8 kHz`, `16 kHz`, `-6..+6 dB`), curva Bézier reactiva en tiempo real y los 4 preajustes de fábrica.
- **Audio avanzado:** **BassWave** (`-5..+5`), **Golden Sound** (interruptor + escaneo del canal auditivo + test auditivo), **Audio espacial** y **Audio de alta resolución (LHDC)**.
- **Controles táctiles por auricular:** pantalla dedicada con selector **Izquierdo (L) | Derecho (R)** para configurar un toque, doble toque, triple toque, pulsación larga y **gesto de deslizar en el vástago** (volumen o cambio de canción).
- **Conexión dual (multipunto):** interruptor maestro y lista en vivo de dispositivos vinculados con su estado de conexión.
- **Prueba de ajuste de almohadillas (Fit Test):** comprobación acústica del sellado en ambos oídos con notificaciones en vivo.
- **Integración nativa con Android:**
  - **Quick Settings Tile** (*Control de ruido*) para alternar ANC / Ambiente / Off desde la cortina de ajustes rápidos.
  - **Widget de escritorio Material You (4×2)** con colores dinámicos del sistema, cápsulas de batería con barras de progreso reales y dock segmentado de ANC.
- **Actualización manual de firmware (`.bin`):** accesible desde *Ajustes → Sistema*, con validación previa de integridad **CRC32 IEEE**, chip, cabecera LZMA y coincidencia de PID antes de transferir bloques OTA.
- **Modo Demo integrado:** emulador virtual completo de auriculares `enco_link` para probar toda la interfaz sin hardware emparejado.

## Requisitos y compilación

- Android 8.0 (API 26) o superior (colores dinámicos Material You en Android 12+).
- JDK 17 y Android SDK (`compileSdk 37.2`, Gradle 9.9.2).

```bash
gradle testDebugUnitTest assembleRelease
```

El APK Release optimizado con R8 (~1,6 MB) se genera en `app/build/outputs/apk/release/app-release.apk`.

## Licencia

Distribuido bajo licencia [MIT](LICENSE).
