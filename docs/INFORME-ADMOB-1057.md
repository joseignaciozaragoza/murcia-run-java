# Informe de auditoría AdMob + UMP — MurciaRun 1.0.5 (1057)

Alcance: copia local del ZIP v1056. **No se ha tocado GitHub, ni secretos, ni claves de firma.** No se incluyen contraseñas.

## 1. Resumen honesto

- **Causa raíz NO confirmada en un dispositivo.** En este entorno no hay Android SDK ni dispositivo, así que no he visto anuncios ni el formulario ni su ausencia. No afirmo que ahora se muestren anuncios.
- El código de integración era, en lo esencial, **correcto** (misma secuencia que el README del plugin 8.5.1, IDs oficiales, manifiesto final con `AD_ID`, `INTERNET` y `APPLICATION_ID`, plugin registrado en Gradle y en `capacitor.plugins.json`).
- La app era **ciega**: cualquier fallo (UMP, `initialize`, banner, nativo) iba solo a `console`, sin reintentos. Por eso no se podía distinguir entre "configuración de AdMob", "fallo de UMP" y "sin relleno".
- **Hipótesis principal (por verificar con el diagnóstico):** el usuario está en el EEE (España) y no hay un **mensaje de consentimiento (RGPD) publicado y asociado a la app** en AdMob. Con UMP, en ese caso `status=REQUIRED`, `isConsentFormAvailable=false` y `canRequestAds=false`. El código (correctamente) no inicializa ni solicita anuncios y **no muestra ningún formulario**: encaja exactamente con "ni formulario ni anuncios". Se arregla en la consola de AdMob (Privacidad y mensajes → Mensajes europeos de regulación → crear/publicar el mensaje y asociarlo a MurciaRun), no en el código.
- Hipótesis secundarias: `AdMob.initialize` rechazado (p. ej. "banner parent view never appeared"), "sin relleno" (error 3) en unidades nuevas, o unidades aún no activas.

## 2. Errores encontrados y corregidos (todos verificados con pruebas)

| # | Hallazgo | Corrección |
|---|---|---|
| 1 | `src/admob-runtime.js` **no estaba en el ZIP**; el bundle no se podía regenerar. | Recreado. El bundle regenerado coincide con el anterior (mismas exportaciones, +1 para depuración). |
| 2 | Botón "Opciones de privacidad": se mostraba con `includes('required')`, que también es verdadero para `NOT_REQUIRED`. | `isPrivacyOptionsRequired()` compara con `REQUIRED` exacto. Prueba incluida. |
| 3 | Un único intento de UMP/`initialize`; un fallo al arrancar (actividad aún nula, red lenta) desactivaba los anuncios toda la sesión, sin rastro. | Hasta 4 intentos con esperas crecientes (0 s, 4 s, 12 s, 30 s) y reintento al volver a primer plano. |
| 4 | Errores solo en consola. | Diagnóstico visible con estado y error exacto de cada paso (ver §4). |
| 5 | Banner: un solo reintento tras `FailedToLoad`. | Hasta 3 reintentos (15 s, 45 s, 2 min) mientras se esté en el calendario. |
| 6 | Formulario UMP solo si `status === REQUIRED`. | Se muestra si hay formulario y el consentimiento está pendiente (UNKNOWN/REQUIRED), como indica Google. |
| 7 | Manifiesto fuente con un texto `\n` suelto. | Eliminado. |
| 8 | Sin forma de usar anuncios de prueba. | Interruptor en el diagnóstico (`isTesting`, IDs de prueba del propio plugin). Producción conserva los IDs reales. |

## 3. Comprobado y descartado (sin cambios)

- Orden UMP → `initialize()` → banner/nativos: igual que el README del plugin.
- `NativeAdFeed.create/attach`, `NativeAdTemplate`, eventos y `visibleArea`: compatibles con 8.5.1 (prueba de contrato automática con el bundle real y el código Android del plugin).
- IDs: app `ca-app-pub-8165768684421783~6395754357`, banner `…/6151269822`, nativo `…/2452707129`; `strings.xml` y `app-ads.txt` correctos.
- Manifiesto final (build anterior): `AD_ID`, `INTERNET`, `ACCESS_NETWORK_STATE`, `APPLICATION_ID`, `MobileAdsInitProvider`.
- `window.Capacitor.isNativePlatform` **sí** existe antes de cargar el bundle (lo define `native-bridge.js`).
- El service worker es "red primero": no sirve código antiguo. No hay CSP. Los assets de Android coinciden con `public/`.
- El banner solo se solicita al abrir el **Calendario** y los nativos aparecen cada 8 eventos (9 o más resultados) en **Eventos**: es el diseño actual.

## 4. Diagnóstico visible

En la app Android, **pulsa 5 veces seguidas el pie de página** ("© … MurciaRun · Deporte en movimiento", al final de cualquier pantalla). Muestra: plataforma y plugin, bundle, intentos, UMP (estado, formulario disponible/mostrado, `canRequestAds`, motivo), AdMob, banner (solicitado/cargado/alto/error) y nativos (solicitados/cargados/fallidos/impresiones/error), más el registro con horas. Botones: copiar informe, reintentar, anuncios de prueba (reinicia) y simular región EEE (reinicia; requiere dispositivo de prueba UMP). No guarda ni muestra datos personales ni IDs de dispositivo.

## 5. Pruebas ejecutadas (`npm test`: 13/13 correctas)

Ejecutadas con el **bundle real** del plugin sobre un puente nativo simulado, más jsdom:
EEE con formulario y consentimiento; EEE **sin mensaje publicado** (motivo explicado, sin inicializar); fuera del EEE; reintentos tras fallo de UMP; fallo de `initialize`; símbolos de `index.html` frente al bundle y a los métodos Android; IDs oficiales conservados; panel de diagnóstico; ausencia de IDs en el informe; sintaxis de `index.html`; `cap sync` correcto.

**No probado (límites del entorno):** compilación de APK/AAB (no hay SDK/Gradle), ejecución en dispositivo, carga real de anuncios, aparición real del formulario, estado real de AdMob/UMP en tu cuenta, y el manifiesto final del **nuevo** build (hay que comprobarlo tras compilar).

## 6. Cómo generar APK y AAB

1. `PREPARAR-ANDROID.bat` (instala, regenera el bundle, ejecuta las pruebas y hace `cap sync`).
2. Android Studio → abrir la carpeta `android`.
3. **APK de diagnóstico:** `Build > Build APK(s)` (debug, id `com.murciarun.myapp.debug`). Instálalo, abre el diagnóstico y activa "anuncios de prueba": debe verse el banner de prueba en el Calendario y nativos de prueba en Eventos. Con tráfico real en dispositivos propios **no pulses anuncios**.
4. **AAB de publicación:** `Build > Generate Signed App Bundle` con tu clave de subida (no incluida). Versión 1.0.5 (1057).
5. Comprobar el manifiesto final: Android Studio → `Build > Analyze APK` → `AndroidManifest.xml` (o `aapt2 dump xmltree`), buscando `AD_ID`, `INTERNET` y `com.google.android.gms.ads.APPLICATION_ID`.

## 7. Qué hacer en AdMob (no se puede hacer desde el código)

1. Privacidad y mensajes → **Mensajes europeos de regulación** → publicar un mensaje y asociarlo a MurciaRun.
2. Con el diagnóstico en producción: si muestra `REQUIRED` + formulario `no`, es esto. Si muestra `NOT_REQUIRED`/`OBTAINED` y `puede solicitar anuncios: sí` pero el banner dice `código 3`, es falta de relleno (las unidades nuevas pueden tardar horas o días).

## 8. Archivos tocados

`public/index.html`, `public/ads-diagnostics.js` (nuevo), `public/ads-consent.js` (nuevo), `public/admob.bundle.js` (regenerado), `src/admob-runtime.js` (nuevo), `tests/*` (nuevo), `package.json`/`package-lock.json`, `PREPARAR-ANDROID.bat`, `android/app/build.gradle` (versión 1057 / 1.0.5), `AndroidManifest.xml` (línea suelta), y `android/app/src/main/assets/public/*` (sincronizados con `cap sync`).
