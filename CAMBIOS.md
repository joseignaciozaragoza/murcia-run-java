## 2026-12-10 · Carteles y clasificación de disciplinas

- App: nueva categoría Natación; la disciplina se decide por modalidad y nombre (palabras completas), la descripción solo cuenta para triatlón, duatlón, acuatlón, natación y trail; "carretera" ya no implica ciclismo; "ciclocross" pasa a ciclismo.
- App: los carteles `http://` se convierten a `https://` (el WebView de Android bloquea contenido mixto); se leen también `cartel_url`, `imagen_url`, `image_url` y `og_image`; un cartel que no carga deja aviso en consola.
- Scraper: `detectarModalidad` clasifica por título y usa el texto de la tarjeta solo para acuatlón, triatlón, duatlón y natación; "travesía" sin "a nado" ya no es Natación; `esImagenCartelValida` busca logo/avatar/etc. por palabras completas solo en la ruta de la imagen.
- Pendiente: los eventos ya guardados en Firestore conservan su `modalidad` anterior hasta que el scraper los vuelva a escribir.

# MurciaRun — Cambios del proyecto

## Aplicación web
- Interfaz responsive renovada y conectada directamente a Firestore.
- Al entrar se muestran todos los eventos; el buscador y los desplegables son los filtros.
- Carreras, Trail y Senderismo aparecen como opciones diferenciadas del filtro.
- Incluye acuatlón, ciclismo de carretera y MTB cuando estén publicados por las fuentes autorizadas.
- El listado, el inicio y el calendario se construyen con los datos de Firestore, no con una lista fija en el HTML.
- Las pruebas sin cartel propio utilizan el icono de su disciplina.
- No se reutiliza la misma imagen de cartel en distintas fichas.
- PWA actualizada con icono MurciaRun y nueva versión de caché.

## Fuentes y recopilación
MurciaRun consulta exclusivamente:
- AsusPuestos
- Cruzando la Meta
- Dorsal21
- Alcanza tu Meta

Se han retirado del proceso activo FAMU, FTRM, FMRM, FNRM, FCRM, RockTheSport, HYROX y cualquier otro portal externo. No se usan para completar eventos que falten.

El recolector:
- solo admite eventos cuya localidad se identifica dentro de la Región de Murcia;
- excluye fechas pasadas;
- deduplica por URL y por nombre, fecha y municipio;
- actualiza o reutiliza documentos de eventos de las cuatro fuentes autorizadas;
- no elimina automáticamente documentos de Firestore, incluidos registros históricos de fuentes anteriores;
- la web solo representa eventos que superan la validación de fuente, fecha, localidad y URL;
- cualquier limpieza histórica se mantiene como proceso separado, basado en export, informe y autorización expresa.

## Automatización
- GitHub Actions ejecuta el recolector a las 06:00 de Europe/Madrid durante todo el año.
- Se utiliza un par de cron UTC (04:00 y 05:00) con validación de hora local para compensar el horario de verano e invierno.
- Los datos se sincronizan con Firestore, colección `carreras`.
- La web lee la colección al abrirse; no necesita un redeploy diario para reflejar nuevas pruebas.
- Los cambios en `public/` siguen activando el despliegue automático en Firebase Hosting.
