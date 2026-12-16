// build.gradle (Project: MisTareas)
// Aquí solo se declaran los plugins; se aplican en app/build.gradle.kts
plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    // Plugin de Google Services: lee el archivo app/google-services.json (cap. 14)
    id("com.google.gms.google-services") version "4.4.2" apply false
}
