# Parallel Brain

Recordatorios personales para Android, sin Internet, publicidad ni registro. Kotlin, vistas XML y SQLite nativos; sin dependencias externas de interfaz.

## 0.6.1
- Elimina las etiquetas y prioridades de la interfaz, búsqueda y filtros. Mantiene sus campos históricos en SQLite y copias para no perder datos. Desactiva el comportamiento urgente por prioridad y ordenación asociada; se conserva la frecuencia individual explícita.

## 0.6.0
- Editor único para crear y editar, inspirado en un compositor: título y descripción en una superficie, iconos de adjuntos, listas, vista previa y dictado, fecha y hora accesibles, guardar en cabecera, opciones avanzadas plegadas con resumen.
- Se elimina la interfaz y la creación de plantillas de descripción; no se modifican notas existentes.
- Sugerencia explícita de fecha detectada en el título, sin cambiarlo hasta confirmarla. Confirmación al salir con cambios sin guardar. Se conservan las funciones existentes y la base de datos.

## 0.5.0
- Deslizamiento parcial con acciones, papelera, recuperación, borrado definitivo, selección múltiple, reordenación, deshacer (no recurrentes), prioridades, etiquetas, filtros, modo compacto, historial y calendario por día, duplicar.
- Modo urgente con canal propio y frecuencia por defecto de 5 minutos. Modo privado de notificaciones y widget, sin bloquear la app.
- Creación rápida con parser local de fechas en español (hoy, mañana, día de semana, dentro de N minutos/horas, cada día 1–28 del mes), plantillas y accesos rápidos de Android.
- Fotos y audio mediante selector de archivos o grabadora instalada; máximo 10 MB por adjunto. Exportación Markdown textual.
- Copia cifrada manual AES-256-GCM, PBKDF2-HMAC-SHA256 600000 iteraciones, salt e IV aleatorios. El selector de documentos permite elegir Google Drive si está disponible. Sin sincronización automática ni OAuth. Contraseña no guardada; sin recuperación de contraseña. Copia de notas y adjuntos hasta 20 MB de medios y 30 MB de JSON; las copias JSON/Markdown normales no están cifradas. No cifra la base SQLite local.
- Calendario mensual con días que tienen notas, gestos que interceptan movimientos horizontales sobre controles, vista previa de fechas detectadas, descripciones largas plegadas, deshacer disponible 10 segundos. Pruebas JVM del cifrado (contraseña incorrecta y manipulación) y parser.
- Sin biometría ni estadísticas/gráficas. Migración SQLite 3 a 4.

## 0.4.0
- Buscador global, fijados, agrupación por fecha, progreso de tareas, negro AMOLED, gesto y animaciones anteriores.
- Notificaciones por nota con Hecho, Posponer (10 min, 1 h, mañana 09:00) y Abrir. Android puede exigir desbloquear para abrir el selector. Completar una nota recurrente archiva la ocurrencia y programa la siguiente.
- Frecuencia individual opcional, repetición diaria/semanal/mensual/días seleccionados y horario silencioso configurable; los avisos pendientes se aplazan al final del descanso.
- Compartir texto y enlaces desde otras apps, dictado mediante el servicio de voz instalado (puede usar Internet), widget nativo de hasta tres notas con acciones de completar y crear.
- Exportar/importar JSON mediante selector de archivos de Android; añade notas y omite registros idénticos, no reemplaza ni borra notas existentes. No incluye ajustes globales. La copia contiene texto sin cifrar.
- Migración SQLite 2 a 3 sin borrar notas.

### Firma permanente
Genera una clave privada en Android Studio o con `keytool -genkeypair -v -keystore parallel-brain.jks -alias parallelbrain -keyalg RSA -keysize 2048 -validity 10000`. Guarda la clave y contraseñas fuera de GitHub. Configura los secrets de Actions: PB_KEYSTORE_B64 (archivo JKS en Base64), PB_STORE_PASSWORD, PB_KEY_ALIAS, PB_KEY_PASSWORD. Nunca publiques estos valores. El workflow Signed release genera un APK verificado y publica Releases al crear un tag v*. La firma de una APK debug anterior no coincide necesariamente: exporta una copia antes de desinstalar y restáurala tras instalar la primera release. Conserva siempre la misma clave para futuras actualizaciones.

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
