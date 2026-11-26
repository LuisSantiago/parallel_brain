# Parallel Brain

Recordatorios personales para Android, sin Internet, publicidad ni registro. Kotlin, vistas XML y SQLite nativos; sin dependencias externas de interfaz.

## 0.3.0
- Paleta negro y rojo, tema oscuro por defecto en instalaciones nuevas; se respetan los ajustes anteriores.
- Descripción con enlaces HTTP/HTTPS, enlaces Markdown, listas de viñetas y casillas `[ ]` / `[x]`. Los botones del editor insertan formatos y la vista previa permite marcar tareas. Las casillas de las tarjetas se guardan directamente en SQLite sin archivar automáticamente la nota.
- Importar a Google Calendar desde la tarjeta o editor si hay fecha y hora. Abre un evento de 30 minutos con título y descripción para confirmar en Google Calendar; si no está instalada, abre su página de creación de eventos. Sin permisos de calendario, sin API ni sincronización automática. Cada exportación puede crear otro evento si se confirma.
- Corrección de contexto Kotlin en el diálogo de intervalo.

## 0.2.0
- Pantalla principal con pestañas Actuales y Hechos, botón flotante + y gesto de deslizamiento a la derecha para archivar o recuperar. También disponible mediante pulsación larga.
- Editor de pantalla completa: título obligatorio, descripción, fecha/hora límite opcionales y fecha/hora de inicio de avisos (ahora por defecto).
- Ajustes de tema claro, oscuro o sistema, intervalo global de avisos (30 min por defecto, personalizable entre 1 y 1440), resumen en bloqueo y acceso a permisos.
- Un único despertador del sistema coordina los avisos. Cada vencimiento de intervalo genera un aviso audible agrupado, que vuelve a alertar aunque el anterior siga visible. Se mantiene el recordatorio activo hasta archivarlo. Una fecha límite con hora también puede disparar un aviso independiente desde el inicio elegido. La fecha sin hora es informativa.
- Migración de SQLite 1 a 2 sin borrar notas. Se recupera la programación tras reiniciar.
- Icono vectorial con dos cerebros y transiciones nativas.

Android controla el contenido visible en la pantalla de bloqueo. Los avisos requieren permiso de notificaciones; sin acceso a alarmas exactas pueden retrasarse, incluso con permiso Android limita avisos frecuentes en reposo. El sonido depende del canal y del modo No molestar. El ajuste del resumen afecta a la notificación persistente, no a los avisos individuales.

## Compilación
Android 8 o superior. JDK 17, SDK 35, Gradle 8.9. Abre el proyecto en Android Studio o ejecuta `gradle assembleDebug`. El workflow de GitHub Actions instala el SDK, compila, analiza con lint y publica la APK en Artifacts. La APK de depuración no tiene una clave de distribución permanente, por lo que versiones de distintos runners pueden no actualizarse sobre una instalación anterior.
