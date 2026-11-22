# Propuesta de revisión de duplicados de MurciaRun
Fecha del análisis: 22/11/2026

## Alcance y seguridad

- Fuente: export local de Firestore con 111 documentos de la colección de eventos.
- Resultado de auditoría: 34 grupos duplicados, 82 documentos implicados y 48 documentos adicionales respecto a conservar uno por grupo.
- Los 34 grupos proceden de Alcanza Tu Meta. El patrón observado son fichas públicas junto a rutas internas `/panelmanager/` o `/inscripcion-previa`.
- Este documento es una propuesta de revisión basada en el informe local. **No se ha conectado a Firestore, no se ha escrito ni borrado ningún documento y no se ejecuta ninguna consolidación.**
- “Candidatos” significa únicamente IDs que podrían retirarse después de validar la fuente, el cartel, la fecha y la modalidad. No es una orden de borrado.
- La recomendación de conservación prioriza la ficha pública y la presencia de información útil/cartel. En los casos marcados como revisión manual, la propuesta de ID principal es provisional.

## Resumen

| Indicador | Resultado |
|---|---:|
| Documentos analizados | 111 |
| Grupos duplicados | 34 |
| Documentos dentro de grupos | 82 |
| Candidatos adicionales si se conserva uno por grupo | 48 |
| Grupos con conflicto de modalidad | 3 |
| Grupos con revisión especial adicional | 2 |
| Grupos que requieren revisión manual mínima | 5 |

## Plan por grupo

| # | Evento | Fecha · municipio | ID principal propuesto | Otros IDs candidatos | Decisión |
|---:|---|---|---|---|---|
| 1 | VII Milla Popular Bienvenida Universitaria 2026 | 18/11/2026 · Murcia | `carrera_1997538049` | `carrera_554487159` | Conservar propuesta; validar URL pública/cartel |
| 2 | IX Cross de Los Dolores | 20/11/2026 · Cartagena | `carrera_1331025931` | `carrera_1419669591`, `carrera_87367571` | **Revisión manual:** conflicto Campo a través / Asfalto |
| 3 | XI 10KCPC Carrera Solidaria Puerto de Cartagena 2026 | 21/11/2026 · Cartagena | `carrera_1085640537` | `carrera_383797729` | Conservar propuesta; validar cartel |
| 4 | Anibal Race 2026 | 21/11/2026 · Murcia | `carrera_1104584425` | `carrera_1140670561` | Conservar propuesta; validar cartel |
| 5 | VIII Carrera y Marcha Urbana Mueve la Vida | 22/11/2026 · Cartagena | `carrera_1824111182` | `carrera_1156117958` | Conservar propuesta; validar cartel |
| 6 | VIII Media Maratón Jumilla Ciudad del Vino 2026 | 22/11/2026 · Jumilla | `carrera_1027286648` | `carrera_715655440` | Conservar propuesta; validar cartel |
| 7 | V Carrera Solidaria Auxiliar Conservera | 22/11/2026 · Molina de Segura | `carrera_64493456` | `carrera_181870584` | Conservar propuesta; validar cartel |
| 8 | Cross Escolar Jumilla 2026_2027 | 24/11/2026 · Jumilla | `carrera_28822651` | `carrera_666569731` | **Revisión manual:** imagen parece logo genérico asuspuestos.png, no cartel |
| 9 | FalcoTrail 2026 | 28/11/2026 · Cehegín | `carrera_899346311` | `carrera_1868013567` | Conservar propuesta; validar cartel |
| 10 | Falquito 2026 | 28/11/2026 · Cehegín | `carrera_671828767` | `carrera_2140349273` | Conservar propuesta; validar cartel |
| 11 | XXIV Carrera Popular Ayuntamiento Fuente Álamo 2026 | 28/11/2026 · Fuente Álamo | `carrera_519878152` | `carrera_2066538896`, `carrera_935768262` | Conservar propuesta; validar cartel |
| 12 | 40 Subida al Castillo de Lorca 2026 | 28/11/2026 · Lorca | `carrera_329237101` | `carrera_9961995` | Conservar propuesta; validar cartel |
| 13 | XXXII Carrera Popular Estación del Puerto Lumbreras 2026 | 05/12/2026 · Puerto Lumbreras | `carrera_249340532` | `carrera_421686252`, `carrera_534795086` | Conservar propuesta; validar cartel |
| 14 | XX Media Maratón, XIII 11K Villa de Torre Pacheco y III 5K Saludables | 06/12/2026 · Torre-Pacheco | `carrera_892257165` | `carrera_1384507131` | Conservar propuesta; validar cartel |
| 15 | Carrera Popular Día de la Constitución Totana 2026 | 06/12/2026 · Totana | `carrera_1544532230` | `carrera_622332802` | Conservar propuesta; validar cartel |
| 16 | III Desafío Cimas de Blanca Trail | 13/12/2026 · Blanca | `carrera_2129712717` | `carrera_824333269`, `carrera_87029461` | Conservar propuesta; validar cartel |
| 17 | IX Mar Menor Running La Manga 2026 | 13/12/2026 · Cartagena | `carrera_482237341` | `carrera_1329819883` | Conservar propuesta; validar cartel |
| 18 | San Silvestre Bruja Alcantarilla 2026 | 19/12/2026 · Alcantarilla | `carrera_243828070` | `carrera_203355170`, `carrera_504607384` | Conservar propuesta; validar cartel |
| 19 | Carrera Popular de Navidad Subida al Castillo de Águilas 2026 | 20/12/2026 · Águilas | `carrera_1148390280` | `carrera_1473745648` | Conservar propuesta; validar cartel |
| 20 | X Caminata Solidaria Contra el Cáncer Cieza 2026 | 20/12/2026 · Cieza | `carrera_542379172` | `carrera_1949218004`, `carrera_609831270` | **Revisión manual:** conflicto Senderismo / Asfalto |
| 21 | XXXVII Media Maratón Ciudad de Cieza y XVII 11.3K Solidarios 2026 | 20/12/2026 · Cieza | `carrera_1011885457` | `carrera_468288281` | Conservar propuesta; validar cartel |
| 22 | XVIII Carrera Popular Solidaria Navideña de Jumilla 2026 | 26/12/2026 · Jumilla | `carrera_1642525101` | `carrera_1814870821` | Conservar propuesta; validar cartel |
| 23 | San Silvestre Trail de Pliego 2026 | 26/12/2026 · Pliego | `carrera_2000288330` | `carrera_482621742` | Conservar propuesta; validar cartel |
| 24 | Carrera Popular LA PARROQUIA EN MARCHA 2026 | 27/12/2026 · Lorca | `carrera_2056887218` | `carrera_1471033542`, `carrera_984046256` | Conservar propuesta; validar cartel |
| 25 | VI Trail Majal Blanco | 27/12/2026 · Murcia | `carrera_1290725103` | `carrera_2084671219`, `carrera_998928503` | Conservar propuesta; validar cartel |
| 26 | XVII San Silvestre Cieza 2026 | 31/12/2026 · Cieza | `carrera_426867398` | `carrera_1597047730` | Conservar propuesta; validar cartel |
| 27 | X San Silvestre Ciudad de Molina de Segura 2026 | 31/12/2026 · Molina de Segura | `carrera_244059619` | `carrera_1256663301`, `carrera_1498882469` | Conservar propuesta; validar cartel |
| 28 | VI Carrera Solidaria Virgen de los Dolores Ricote 2027 | 10/01/2027 · Ricote | `carrera_172882569` | `carrera_11809553`, `carrera_599233387` | **Revisión manual:** conflicto Trail / Asfalto |
| 29 | VI Media Maratón y 9K Paraíso Salado 2027 | 10/01/2027 · San Pedro del Pinatar | `carrera_774422676` | `carrera_2047861590`, `carrera_241781516` | Conservar propuesta; validar cartel |
| 30 | VIII Assota CXM 2027 | 14/03/2027 · Caravaca de la Cruz | `carrera_1632067951` | `carrera_21087241`, `carrera_545267729` | Conservar propuesta; validar cartel |
| 31 | Media Maratón Molina de Segura 2026 | 14/03/2027 · Molina de Segura | `carrera_1974407562` | `carrera_1981360638` | **Revisión manual:** año 2026 en el título, fecha 2027 |
| 32 | Oxox Vertical Chinte Trail 2027 | 16/04/2027 · Ricote | `carrera_658790943` | `carrera_1296538023`, `carrera_1317966397` | Conservar propuesta; validar cartel |
| 33 | V Chinte Trail 2027 | 17/04/2027 · Ojós | `carrera_195274566` | `carrera_1104979010` | Conservar propuesta; validar cartel |
| 34 | V Media Maratón, 10K y 5K Archena 2027 | 02/10/2027 · Archena | `carrera_1183743764` | `carrera_277819862`, `carrera_736560524` | Conservar propuesta; validar cartel |

## Revisiones obligatorias antes de cualquier consolidación

1. **IX Cross de Los Dolores:** comprobar la modalidad oficial. La ficha pública y la de panel apuntan a Campo a través; una ficha de inscripción previa aparece como Asfalto. El ID principal propuesto es provisional.
2. **X Caminata Solidaria Contra el Cáncer Cieza:** confirmar Senderismo frente a Asfalto. El ID principal propuesto es provisional.
3. **VI Carrera Solidaria Virgen de los Dolores Ricote:** confirmar Trail frente a Asfalto. El ID principal propuesto es provisional.
4. **Cross Escolar Jumilla:** inspeccionar la imagen del documento `carrera_28822651`; no tratar `asuspuestos.png` como cartel válido sin verificarlo. La ficha sigue siendo la principal candidata por su URL pública, no por la imagen.
5. **Media Maratón Molina de Segura:** consultar la fuente oficial y decidir si el año del nombre debe ser 2027 o si la fecha está equivocada.

## Procedimiento seguro recomendado

1. Revisar en la web pública cada grupo y confirmar título, fecha, municipio, modalidad, URL y cartel.
2. Guardar una copia íntegra del export y del informe de auditoría.
3. Aprobar expresamente, grupo por grupo, el ID que se conserva y los candidatos que se retirarían.
4. Antes de cualquier escritura, preparar un segundo plan con comprobación de cambios concurrentes y copia de seguridad.
5. Ejecutar cualquier consolidación solo tras autorización explícita. Este documento y el script de planificación no realizan escrituras ni eliminaciones.
