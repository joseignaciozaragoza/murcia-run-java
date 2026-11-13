# MurciaRun — actualización visual y de fuentes

## Diseño nuevo
- Interfaz responsive con identidad visual moderna, cabecera compacta, bloque principal, estadísticas y filtros más claros.
- Tarjetas de pruebas con imagen o cartel cuando la fuente publica una imagen útil.
- Cuando no hay cartel, se muestra un icono ilustrativo según modalidad (asfalto, trail, triatlón, duatlón, natación, atletismo o ciclismo).
- Las fichas mantienen nombre, localidad, fecha, procedencia y enlace a la información oficial.
- La página valida los títulos antes de renderizarlos y escapa el texto para evitar inyección HTML.

## Fuentes oficiales/federativas incorporadas
- FAMU: calendario de atletismo y Running Challenge / Trail Tour.
- FTRM: calendario provisional de triatlón y duatlón 2027.
- FMRM: calendario de carreras por montaña 2027.
- FNRM: calendario regional de aguas abiertas.
- FCRM: web federativa de ciclismo y novedades de sus competiciones.
- Se conservan Alcanza Tu Meta, Asuspuestos y RockTheSport como fuentes complementarias.

## Recolector y Firebase
- Las imágenes disponibles en las tarjetas fuente se guardan como campo imagen en Firestore.
- FTRM y FNRM se leen desde las tablas oficiales.
- FMRM se consulta desde su calendario federativo.
- El recolector nunca vacía la colección antes de buscar eventos.
- Si obtiene menos de cinco pruebas válidas, termina sin sustituir los datos ya guardados.
- GitHub Actions ejecuta la compilación, la sincronización y la publicación de Firebase Hosting.

## Seguridad y despliegue
El secreto FIREBASE_SERVICE_ACCOUNT_BASE64 se utiliza para las tareas de Firebase. La credencial debe tener permisos Firestore y Hosting. No se incluye ninguna clave privada en el repositorio.