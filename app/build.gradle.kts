plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
val habitatPreview = providers.gradleProperty("habitatPreview").orNull == "true"
android {
    namespace = "io.github.capengineer.vrmhabitat"
    compileSdk = 35
    defaultConfig {
        applicationId = "io.github.capengineer.vrmhabitat"
        minSdk = 26
        targetSdk = 35
        manifestPlaceholders["habitatLabel"] = "@string/app_name"
        versionCode = 41
        versionName = "0.34.0"
    }
    buildTypes.named("debug") {
        if (habitatPreview) {
            applicationIdSuffix = ".preview29"
            versionNameSuffix = "-preview"
            manifestPlaceholders["habitatLabel"] = "VRM Habitat Preview 29"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies { testImplementation("junit:junit:4.13.2") }
