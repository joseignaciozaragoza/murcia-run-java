# MurciaRun — cambios incluidos

- El recolector ya no trata cualquier enlace de Alcanza Tu Meta como evento. Se limita a rutas específicas de pruebas y rechaza rutas de soporte, tickets, organizadores, privacidad, cookies, contacto y navegación.
- Java y la página web validan los títulos. También se ocultan en la interfaz las fichas basura que ya estaban guardadas en Firestore.
- Las tarjetas muestran nombre, municipio y fecha. Los datos no detectados se presentan como pendientes de confirmar.
- Se amplía la detección de municipios y pedanías/localidades, incluidas Calabardina y Los Arejos como localidades de Águilas.
- Los datos de Firestore se insertan en tarjetas mediante textContent, no como HTML dinámico.
- Se mantiene el identificador anterior de cada documento para actualizar eventos existentes sin duplicarlos.
- Firestore se actualiza sin vaciar la colección primero. La limpieza completa se condiciona a un rastreo íntegro y a un mínimo de resultados.
- Se usa Europe/Madrid para interpretar las fechas del recolector.
- GitHub Actions ejecuta la sincronización diaria y añade una verificación Maven en Pull Requests.
- Se incluye configuración versionada para Firebase Hosting en public/.

## Seguridad
El archivo serviceAccountKey.json no se incluye. La clave privada que venía en el RAR debe revocarse en Google Cloud IAM y sustituirse por una nueva. Guarda la nueva credencial en GitHub Secrets como FIREBASE_SERVICE_ACCOUNT_BASE64.

## Comprobaciones
Java y JavaScript se sometieron a comprobaciones sintácticas locales. La compilación Maven real se ejecutará en el workflow de verificación al abrir este Pull Request.
