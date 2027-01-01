plugins {
    id("com.android.application")
    kotlin("android")
}
android {
    namespace = "radar.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "ar.radaraviso"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "0.4"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(project(":core"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.car.app:app:1.7.0")
    implementation("androidx.car.app:app-projected:1.7.0")
}
