# Parallel Brain

Aplicación Android offline de recordatorios. Kotlin, vistas XML y SQLite nativos; sin dependencias de interfaz externas.

- Activos y archivados; título obligatorio, descripción y fecha/hora opcionales.
- Notificación agrupada y avisos programados. Android puede ocultar o contraer el contenido en la pantalla de bloqueo. Autoriza las notificaciones y revisa la privacidad de la pantalla bloqueada.
- Android 8 o superior. Las alarmas pueden ser aproximadas sin permiso de alarmas exactas; se reprograman las futuras tras reinicio.
- Abre la raíz en Android Studio con JDK 17 y SDK 35. Usa Gradle 8.9 (no se incluye wrapper binario). Alternativamente, ejecuta `gradle assembleDebug`.
- El workflow de GitHub Actions genera una APK de depuración descargable en Artifacts. No es una versión de distribución firmada con una clave permanente.
