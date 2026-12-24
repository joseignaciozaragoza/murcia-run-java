# MurciaRun 1.0.5: auditoría de publicidad y correcciones

**No está demostrado que la publicidad ya funcione:** no he podido compilar ni probar en un Android real.

## 1. Por qué no aparecía la publicidad

**La causa definitiva no se puede demostrar sin el móvil. La más probable está en la configuración de AdMob, y el código la ocultaba.**

- En el proyecto Android de la versión 1056 que adjuntaste, el App ID, el permiso AD_ID, el registro del plugin y el paquete AdMob están bien.
- El código solo pide anuncios si UMP (el sistema de consentimiento de Google) lo autoriza. Si UMP fallaba, se abandonaba todo y el error solo salía en la consola.
- En España el formulario debería aparecer. Que no salga indica que UMP devolvió un error o "no requerido". La [documentación de Google](https://developers.google.com/admob/android/privacy?hl=de) señala como causas habituales que no haya un mensaje publicado para ese App ID o que la cuenta de AdMob no esté aprobada.
- Los huecos vacíos de la 1.0.1 no prueban que el SDK funcionara: esa versión pintaba los huecos sin esperar al SDK. Desde la 1.0.2 solo se pintan si arranca, y por eso desaparecieron.
- Aun con consentimiento, una app sin vincular a la tienda o sin revisar tiene [publicación de anuncios limitada](https://support.google.com/admob/answer/10564477).

## 2. Qué tienes que revisar en AdMob y Play Console (imprescindible)

1. AdMob > **Privacidad y mensajería** > Normativa europea: crear el mensaje, seleccionar MurciaRun (`ca-app-pub-8165768684421783~6395754357`), indicar la URL de tu política de privacidad y **Publicar**.
2. AdMob: cuenta aprobada, datos de pago completos y sin avisos en el Centro de políticas.
3. AdMob > Aplicaciones: estado de revisión de MurciaRun. En prueba cerrada puede que no aparezca al buscarla en la tienda; hasta que se apruebe puede haber pocos anuncios o ninguno.
4. Que los dos bloques (`/6151269822` banner, `/2452707129` nativo avanzado) pertenezcan a esa app.
5. `app-ads.txt` accesible en el dominio que figure como sitio web del desarrollador en Play (el archivo del repositorio es correcto).
6. Play Console: "Contiene anuncios" = Sí, declaración del ID de publicidad = Sí y Seguridad de los datos al día.

## 3. Fallos encontrados en el código y corregidos

| Problema | Corrección |
|---|---|
| Errores de consentimiento y de anuncios solo en consola | Panel "Diagnóstico de publicidad" al pie de la app |
| Un fallo de UMP cancelaba la publicidad sin reintentar | Recupera el permiso guardado por UMP, reintenta al volver la red o la app, y permite reintentar a mano |
| El arranque publicitario esperaba a Firestore | Arranca al abrir la app |
| Dos creaciones simultáneas del feed nativo podían fallar y dejarlo sin anuncios | Operaciones en serie y agrupadas |
| Banner sin reintentos suficientes y con posible doble solicitud | Cola única y reintentos a 15, 60 y 180 s |
| Banner y nativos podían tapar las ventanas emergentes | Se ocultan mientras hay una abierta |
| Los botones "ocultos" se veían igual (también en la web) | Corregido |
| La etiqueta de sincronización tapaba el pie de página | Ya no bloquea las pulsaciones |
| Modo inmersivo que chocaba con las barras del sistema | Eliminado; márgenes seguros de Capacitor 8 e iconos oscuros |
| Texto `\n` literal dentro del manifiesto | Eliminado |

La política de privacidad ya mencionaba AdMob y no la he cambiado. Firma, alias y secretos: sin cambios.

## 4. Archivos modificados

- Nuevos: `docs/AUDITORIA-ADMOB-1.0.5.md`, `public/ads.js`, `public/ads-config.js`, `scripts/configure-android.py`, `scripts/verify-android-artifacts.sh`, `package-lock.json` (el de tu ZIP)
- Modificados: `public/index.html`, `public/sw.js`, `capacitor.config.ts`, `.github/workflows/android-build.yml`, `scripts/test-frontend-dedup.cjs` (reconoce las nuevas variables de márgenes)

## 5. Compilación y firma

| | Pull Request | Push a `main` (al fusionar) | Manual (`workflow_dispatch`) |
|---|---|---|---|
| APK de diagnóstico (anuncios de prueba) | Sí | Sí | Sí |
| AAB de release (IDs reales) | Sí, **sin firmar** | Sí, **sin firmar** | Sí, **firmado** |
| Lee los secretos de la clave | No | No | Sí |
| Verificación del APK y del AAB | Sí | Sí | Sí |
| Permiso del token en la compilación | Solo lectura | Solo lectura | Solo lectura |
| Borrador de release | No | No | Sí, en un trabajo aparte |
| Artefacto | `…-SIN-FIRMAR` | `…-SIN-FIRMAR` | `…-FIRMADO` |

El APK de diagnóstico lleva siempre la firma de depuración automática de Android, no tu clave. El AAB sin firmar solo sirve para comprobar que compila.

**Al abrir la Pull Request** se ejecutan "Compilar MurciaRun para Android" (tabla) y "Verificación MurciaRun" (compilación Java con Maven y pruebas Node). No se publica nada en Firebase ni en Google Play.

**Al fusionar en `main`** se compila sin firmar y, por el workflow de Firebase que ya existía, **se publica la web**.

**Para el AAB publicable:** tras revisar, Actions > "Compilar MurciaRun para Android" > **Run workflow**, eligiendo la rama revisada o `main`. La versión queda fijada en el workflow: 1.0.5, código 1057. Para la siguiente publicación hay que subir ambos valores.

Las dependencias se instalan con `npm ci` (exactamente las del `package-lock.json`) sobre Node 22; el requisito más alto del archivo es `>=22`.

## 6. Cómo probar en el móvil

1. Descarga el artefacto de la ejecución e instala primero `app-debug.apk` (usa anuncios de prueba; convive con la app de Play).
2. Abre "Diagnóstico de publicidad" y copia el informe.
3. Para ver el formulario fuera de condiciones normales: "Simular usuario del EEE" con el ID de dispositivo que UMP escribe en Logcat.
4. En la versión de Play, "Probar con anuncios de prueba" sirve para separar fallos:
   - Salen los de prueba pero no los reales: la integración funciona; revisa AdMob.
   - No sale ninguno: envíame el informe del panel.
5. No pulses tus propios anuncios reales.

| El panel dice | Significa |
|---|---|
| UMP: Error, o `NOT_REQUIRED` estando en España | Falta publicar el mensaje o aprobar la cuenta |
| `[código 3] No fill` | La app pide anuncios y Google no entrega (revisión pendiente, bloque nuevo) |
| `[código 1]` | ID de bloque incorrecto |
| Banner "Cargado" | Funciona |

## 7. Comprobaciones hechas

- Revisado el código fuente del plugin AdMob 8.5.1 (compatible con Capacitor 8) y de Capacitor 8.7.2.
- Simulación en Chromium con el puente nativo oficial de Capacitor, tu paquete AdMob y **respuestas de Google simuladas**: consentimiento correcto, error de UMP, sin anuncios y versión web. Banner al entrar, salir y volver al calendario; ocultación con ventana abierta; carga del nativo; modo de prueba; IDs oficiales en producción.
- Las tres pruebas Node del repositorio pasan y la sintaxis JavaScript es válida.
- El script de configuración Android, aplicado dos veces sobre tu proyecto, produce XML válido.
- El verificador de APK/AAB se probó con archivos ficticios, no con binarios reales.

## 8. Pruebas que NO he podido hacer

La red de esta sesión bloquea los repositorios de Google y npm.

- Compilar Android, el APK o el AAB.
- Comprobar el manifiesto final y el SDK empaquetado (lo hará el nuevo paso de GitHub Actions).
- Cargar anuncios reales o de prueba, y ver el formulario, en un Android real.
- Comprobar visualmente los márgenes en un dispositivo.
- Compilar el proyecto Java con Maven (no lo he modificado).
- Revisar tu cuenta de AdMob y Play Console.

Limitación conocida del plugin: un deslizamiento que empiece sobre un anuncio nativo puede no desplazar la lista.
