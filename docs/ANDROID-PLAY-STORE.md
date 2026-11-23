# MurciaRun para Android y Google Play

## Identidad de la aplicación

- Nombre: MurciaRun
- Identificador de paquete: `com.murciarun.myapp`
- Versión inicial: 1.0.0 (versionCode 1)
- Aplicación web incluida: `public/`
- Icono oficial: `assets/icon.svg`, copia exacta del icono de torre, sol y zapatilla utilizado por la PWA.
- Datos: Firestore, colección pública `carreras`; favoritos y propuestas se guardan en el dispositivo.
- No se solicita permiso de ubicación ni se incorpora publicidad en esta versión.

## Tecnología

La aplicación Android se prepara con Capacitor 8. La web se empaqueta dentro de la aplicación; no se utiliza una URL remota como pantalla principal. La lectura del calendario sigue conectando con Firebase.

Capacitor 8 permite orientar la aplicación a Android 16 (API 36), requisito de Google Play para nuevas aplicaciones y actualizaciones a partir del 31 de agosto de 2026. El mínimo de Android compatible se mantiene en API 24 (Android 7.0), según la plataforma Capacitor.

## Compilación automática

El workflow `.github/workflows/android-build.yml`:

1. Instala Node.js 22, Java 21 y Android SDK API 36.
2. Crea el proyecto Android con Capacitor.
3. Genera los recursos Android a partir del icono oficial.
4. Sincroniza los archivos de `public/`.
5. Comprueba el identificador de paquete y el nivel de API.
6. Genera un APK debug instalable para pruebas y un AAB release sin firmar.
7. Publica también el proyecto Android completo como artefacto para abrirlo en Android Studio.

Los artefactos se descargan en GitHub Actions, en la ejecución del workflow, durante 30 días.

## Firma y envío a Google Play

El AAB generado por CI es un paquete release sin firmar. No debe subirse directamente a Play Console. Para publicarlo:

1. Abrir la carpeta `android/` del ZIP en Android Studio.
2. Seleccionar **Build > Generate Signed Bundle / APK**.
3. Elegir **Android App Bundle**.
4. Crear o seleccionar una *upload key* propia y guardar de forma segura el archivo y sus contraseñas.
5. Generar el AAB firmado.
6. Subirlo a la pista de prueba cerrada de Play Console para `com.murciarun.myapp`.

No se incluye ninguna clave privada ni contraseña en el repositorio.

## Revisión antes de producción

Antes de enviar la aplicación a revisión:

- Instalar el APK debug y probar navegación, filtros, calendario, favoritos, fichas, enlaces externos y formulario.
- Comprobar la lectura de Firestore y la presentación de carteles.
- Probar en varios tamaños de Android y con navegación por gestos y botones.
- Completar en Play Console Seguridad de los datos, clasificación de contenido, acceso a la aplicación, ficha de tienda y declaración de anuncios.
- Confirmar que la política de privacidad publicada contiene datos de contacto y domicilio correctos.
- Completar el requisito de pruebas cerradas que Play Console aplique a la cuenta desarrolladora.

## Limitaciones conocidas

La compilación automática no puede firmar el AAB sin una clave de subida controlada por el propietario. Tampoco puede completar formularios, aceptar declaraciones legales, crear la pista de pruebas ni enviar la aplicación a revisión en nombre del titular.
