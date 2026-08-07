# Plan de Implementación: Historial de Descargas

Este plan detalla la creación de una nueva pantalla de "Historial de descargas" que permitirá a los usuarios ver, abrir y compartir los videos descargados con la aplicación.

## Cambios Propuestos

### Interfaz de Usuario (UI)

#### [NEW] [activity_history.xml](file:///C:/Users/Atermiter-X99/Desktop/PAGINA WEB/tiksaver_mobil/app/src/main/res/layout/activity_history.xml)
- Pantalla con un `RecyclerView` para mostrar la lista de videos.
- Barra superior con botón de regreso.
- Estado vacío (Empty State) si no hay descargas.

#### [NEW] [item_history.xml](file:///C:/Users/Atermiter-X99/Desktop/PAGINA WEB/tiksaver_mobil/app/src/main/res/layout/item_history.xml)
- Diseño de tarjeta para cada video.
- Miniatura (thumbnail) generada automáticamente.
- Nombre del archivo y fecha de descarga.
- Botones de acción: "Abrir" y "Compartir".

#### [MODIFY] [activity_main.xml](file:///C:/Users/Atermiter-X99/Desktop/PAGINA WEB/tiksaver_mobil/app/src/main/res/layout/activity_main.xml)
- Agregar un icono de historial en el encabezado para navegar a la nueva pantalla.

### Lógica de Negocio

#### [NEW] [HistoryActivity.java](file:///C:/Users/Atermiter-X99/Desktop/PAGINA WEB/tiksaver_mobil/app/src/main/java/com/oswram/tiksaver_mobil/HistoryActivity.java)
- Actividad principal del historial.
- Consultará el `MediaStore` para encontrar archivos de video guardados en la carpeta de descargas que coincidan con el patrón de la app (ej. "TikTok_*").

#### [NEW] [HistoryAdapter.java](file:///C:/Users/Atermiter-X99/Desktop/PAGINA WEB/tiksaver_mobil/app/src/main/java/com/oswram/tiksaver_mobil/HistoryAdapter.java)
- Adaptador para el `RecyclerView`.
- Usará Glide para cargar las miniaturas de los videos de forma eficiente.

#### [NEW] [DownloadedVideo.java](file:///C:/Users/Atermiter-X99/Desktop/PAGINA WEB/tiksaver_mobil/app/src/main/java/com/oswram/tiksaver_mobil/DownloadedVideo.java)
- Clase de modelo simple para representar un video descargado (URI, nombre, fecha, etc.).

### Integración y Permisos

#### [MODIFY] [AndroidManifest.xml](file:///C:/Users/Atermiter-X99/Desktop/PAGINA WEB/tiksaver_mobil/app/src/main/AndroidManifest.xml)
- Registrar `HistoryActivity`.
- Asegurar permisos necesarios (aunque en Android 10+ para MediaStore no se requieren permisos de lectura para archivos propios, es buena práctica tenerlos para mayor compatibilidad).

## Plan de Verificación

### Pruebas Manuales
1.  Descargar un video de TikTok desde la pantalla principal.
2.  Navegar a la pantalla de Historial.
3.  Verificar que el video aparezca con su miniatura, nombre y fecha.
4.  Presionar el botón "Abrir" y confirmar que se reproduce en el reproductor del sistema.
5.  Presionar el botón "Compartir" y verificar que se abra el diálogo de compartir de Android.
6.  Probar el comportamiento cuando no hay descargas.
