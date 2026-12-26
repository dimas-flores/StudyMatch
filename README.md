# StudyMatch

App Android en Kotlin para encontrar compañeros y publicar sesiones de estudio. Usa Activities, XML, Firebase Authentication y Cloud Firestore.

## Recorrido de uso

1. Inicia sesión con Google o con correo y contraseña.
2. Completa tu perfil con campus, cursos y horarios disponibles.
3. Busca una sesión por tema, curso, campus o anfitrión.
4. Únete como participante o publica una sesión para encontrar compañeros.

## Tecnologías

| Área | Tecnología |
|---|---|
| Aplicación | Android, Kotlin, Activities y vistas XML |
| Autenticación | Firebase Authentication |
| Datos en tiempo real | Cloud Firestore |

## Funciones

- Inicio de sesión con Google o con correo y contraseña.
- Registro con aceptación de términos y condiciones.
- Recuperación de contraseña por correo.
- Perfil con nombre, campus, cursos y horarios disponibles.
- Sesiones de estudio en tiempo real, con búsqueda por tema, curso, campus o anfitrión.
- Publicar una sesión y unirse como participante.

## Cómo ejecutarla

1. Clona el repositorio y ábrelo en Android Studio.
2. Pide `google-services.json` a quien administra el proyecto y cópialo en la carpeta `app/`. No está en GitHub y sin él la app no compila.
3. En los ajustes de Gradle de Android Studio, elige **JDK 17**.
4. Ejecuta `app` en un emulador o teléfono con Android 8.1 (API 27) o superior.

El inicio con correo y contraseña funciona con estos pasos.

### Inicio de sesión con Google

Cada computadora firma la app con su propia clave, así que hay que registrar su huella SHA-1 en Firebase.

1. Después de compilar una vez, ejecuta:

   Linux o macOS:

   ```
   keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android
   ```

   Windows (PowerShell):

   ```
   keytool -list -v -keystore "$env:USERPROFILE\.android\debug.keystore" -alias androiddebugkey -storepass android
   ```

2. Envía la línea `SHA1` a quien administra el proyecto. Se agrega en Firebase Console → Configuración del proyecto → Tus apps → Agregar huella digital.
3. Agrega una cuenta de Google en el emulador o teléfono.

El identificador de la app en Firebase es `com.example.mistareas`.

## Reglas de Firestore

Las reglas están en `firestore.rules` y ya están publicadas en el proyecto `studymatch-51768`. Si las cambias, publícalas en Firebase Console → Firestore → Reglas.

## Datos

- `users/{uid}`: perfil del usuario.
- `users/{correo}`: registro de las cuentas creadas con correo (`user` y `dateRegister`).
- `sessions/{sessionId}`: tema, curso, horario, lugar, anfitrión, creador y fecha de publicación.
- `sessions/{sessionId}/participants/{uid}`: registro de cada usuario que se une.

Cada usuario solo puede modificar sus propios datos. Los perfiles y las sesiones los puede leer cualquier usuario que haya iniciado sesión.
