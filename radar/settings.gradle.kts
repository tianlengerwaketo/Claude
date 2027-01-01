pluginManagement {
    repositories { mavenCentral(); gradlePluginPortal(); google() }
    plugins {
        id("com.android.application") version "8.11.1"
        kotlin("android") version "2.0.21"
        kotlin("jvm") version "2.0.21"
    }
}
dependencyResolutionManagement { repositories { mavenCentral(); google() } }
rootProject.name = "radar"
include(":core")
// Sin SDK de Android solo se compila y prueba la lógica (:core).
if (System.getenv("ANDROID_HOME") != null) include(":app")
