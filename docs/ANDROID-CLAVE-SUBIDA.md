# MurciaRun — restablecimiento de clave de subida

El certificado de subida anterior de MurciaRun no se pudo recuperar. Se ha preparado un nuevo certificado para solicitar a Google Play el restablecimiento de la clave de subida.

**Nueva huella SHA1:** `7B:98:7F:FC:80:2D:B4:27:B7:6B:20:8F:47:56:98:8E:F3:3B:EB:22`  
**Alias:** `murciarun-upload`

El archivo privado JKS y su contraseña se entregan al propietario fuera del repositorio. No se deben subir a GitHub.

## Paso obligatorio en Play Console

1. Seleccionar MurciaRun en Google Play Console.
2. Abrir la página **Firma de aplicaciones / App signing**.
3. En **Certificado de clave de subida**, pulsar **Solicitar restablecimiento de clave de subida**.
4. Subir el archivo `upload_certificate.pem` entregado con el proyecto.
5. Esperar la confirmación de Google antes de subir el nuevo AAB.

Este proceso solo está disponible si la aplicación está inscrita en Play App Signing y se accede con permisos suficientes. El restablecimiento de la clave de subida no cambia la clave de firma de aplicación que Google Play usa para distribuir la app.

## Firma en GitHub Actions

Tras la aprobación de Google, actualizar en **Settings → Secrets and variables → Actions** estos secretos del repositorio:

- `ANDROID_KEYSTORE_BASE64`: contenido Base64 del archivo `murciarun-upload.jks`.
- `ANDROID_KEYSTORE_PASSWORD`: contraseña del almacén JKS.
- `ANDROID_KEY_ALIAS`: `murciarun-upload`.

El workflow valida la huella SHA1 del certificado antes de firmar y vuelve a comprobar la huella del AAB resultante. Si no coincide con la huella indicada arriba, el flujo falla y no publica un AAB firmado con una clave distinta.

## Firma local en Android Studio

El proyecto Android preparado lee `android/keystore.properties` y `firma/murciarun-upload.jks`. Ambos contienen información privada y están excluidos de Git mediante `.gitignore`. Conservar una copia de seguridad cifrada de ambos archivos y de la contraseña.
