# Walkthrough: Historial de Descargas

Se ha implementado una nueva sección de historial de descargas para que el usuario pueda gestionar sus videos de TikTok descargados.

## Cambios realizados

### Pantalla de Historial
- **Nueva Actividad:** [HistoryActivity.java](file:///C:/Users/Atermiter-X99/Desktop/PAGINA WEB/tiksaver_mobil/app/src/main/java/com/oswram/tiksaver_mobil/HistoryActivity.java) que consulta el `MediaStore` de Android para encontrar videos que comiencen con el prefijo `TikTok_`.
- **Adaptador y Modelo:** [HistoryAdapter.java](file:///C:/Users/Atermiter-X99/Desktop/PAGINA WEB/tiksaver_mobil/app/src/main/java/com/oswram/tiksaver_mobil/HistoryAdapter.java) y [DownloadedVideo.java](file:///C:/Users/Atermiter-X99/Desktop/PAGINA WEB/tiksaver_mobil/app/src/main/java/com/oswram/tiksaver_mobil/DownloadedVideo.java) para manejar la lista y la visualización.
- **Diseño moderno:** Uso de tarjetas (`MaterialCardView`) con miniaturas cargadas eficientemente mediante Glide.

### Integración en la App
- **Acceso rápido:** Se agregó un botón de reloj (icono de historial) en el encabezado de la pantalla principal, junto al selector de idioma.
- **Funciones de acción:** Cada elemento en el historial tiene botones para **Abrir** el video en el reproductor del sistema o **Compartir** mediante otras aplicaciones.

## Cómo probar
1. Abre la aplicación y descarga un video de TikTok.
2. Toca el nuevo icono de historial (reloj) en la parte superior derecha.
3. Verás el video recién descargado con su nombre, fecha y una miniatura.
4. Prueba los botones "Abrir" y "Compartir".

## Nuevas funciones inteligentes
- **Detección automática:** Al abrir la app (o volver a ella), si tienes un enlace de TikTok en el portapapeles, la app lo detectará e iniciará el análisis automáticamente.
- **Control de privacidad:** Se agregó un interruptor (Switch) para activar o desactivar la detección automática del portapapeles según prefiera el usuario.
- **Compartir desde TikTok:** Ahora puedes ir a TikTok, darle a "Compartir" > "Más" y elegir **TikSaver**. La app se abrirá y cargará el video directamente.
- **Modo Oscuro:** Soporte completo para el tema oscuro del sistema. La app cambiará sus colores automáticamente para una mejor experiencia visual en ambientes con poca luz.
