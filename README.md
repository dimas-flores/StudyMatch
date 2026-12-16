# StudyMatch

App Android en Kotlin para encontrar compañeros y publicar sesiones de estudio. Proyecto independiente basado en Activities, XML, Firebase Authentication y Cloud Firestore.

## Funciones iniciales

- Inicio de sesión Google o correo con Firebase Authentication.
- Recuperación de contraseña por correo.
- Perfil con nombre, campus, cursos y horarios disponibles.
- Sesiones de estudio en tiempo real desde Firestore.
- Búsqueda por tema, curso, campus o anfitrión.
- Publicar una sesión y unirse como participante.

## Ejecutar

Abre esta carpeta en Android Studio y ejecuta `app`. El proyecto reutiliza por ahora la configuración Firebase y el identificador Android de MisTareas para facilitar la demostración en el emulador. Para instalar ambas apps a la vez o separar sus datos, registra `com.example.studymatch` como una app Android nueva en Firebase, descarga su `google-services.json` y cambia `namespace` / `applicationId` en `app/build.gradle.kts` junto con el paquete Kotlin.

Publica `firestore.rules` en Firebase Console → Firestore → Reglas antes de usar el perfil y las sesiones con la base de datos.

## Datos

- `users/{uid}`: perfil privado editable por su propietario; los perfiles autenticados se pueden leer para mostrar anfitriones.
- `sessions/{sessionId}`: tema, curso, horario, lugar, anfitrión, creador y fecha de publicación.
- `sessions/{sessionId}/participants/{uid}`: registro de cada usuario que se une.
