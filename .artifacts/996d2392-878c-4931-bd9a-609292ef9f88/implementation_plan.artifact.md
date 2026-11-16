# Plan de Implementación: Reintento Automático y Claridad de Errores

Este plan detalla cómo agregar la funcionalidad de reintento automático cuando falla la conexión durante el análisis de enlaces de TikTok, así como mejorar la claridad de los mensajes de error.

## Cambios Propuestos

### Componente: ViewModel y Lógica de Negocio

#### [MODIFY] [TikTokDownloadViewModel.java](file:///C:/Users/Atermiter-X99/Desktop/PAGINA WEB/tiksaver_mobil/app/src/main/java/com/oswram/tiksaver_mobil/TikTokDownloadViewModel.java)
- Implementar lógica de reintento en el método `analyzeVideo`.
- Añadir un contador de reintentos (hasta 2 reintentos).
- Si ocurre un error de conexión, esperar un breve momento y reintentar automáticamente.
- Actualizar el mensaje de estado para informar al usuario que se está reintentando.

### Componente: Repositorio

#### [MODIFY] [TikWmRepository.java](file:///C:/Users/Atermiter-X99/Desktop/PAGINA WEB/tiksaver_mobil/app/src/main/java/com/oswram/tiksaver_mobil/TikWmRepository.java)
- Asegurar que los mensajes de error de red sean descriptivos y fáciles de identificar para la lógica de reintento.
- Añadir un método auxiliar para identificar si un error es de tipo "conexión" (reintentable).

### Componente: Actividad Principal

#### [MODIFY] [MainActivity.java](file:///C:/Users/Atermiter-X99/Desktop/PAGINA WEB/tiksaver_mobil/app/src/main/java/com/oswram/tiksaver_mobil/MainActivity.java)
- Mejorar la visualización de errores cuando falla la descarga mediante el `DownloadManager`.
- (Opcional) Implementar un reintento manual o automático simple si la descarga falla por red, aunque el `DownloadManager` ya maneja reintentos internos.

## Plan de Verificación

### Pruebas Manuales
1. **Error de Conexión (Simulado)**: Desactivar el Wi-Fi/Datos justo después de iniciar el análisis y verificar que el ViewModel intente reintentar cuando se restablezca (o muestre el mensaje de reintento).
2. **Límite de Reintentos**: Verificar que después de 2 fallos consecutivos de conexión, se detenga el proceso y se muestre el error final claramente.
3. **Claridad de Errores**: Verificar que los mensajes como "No hay conexión a Internet" o "Tiempo de espera agotado" se muestren correctamente en rojo en la UI.
