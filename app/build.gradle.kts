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
        versionCode = 39
        versionName = "0.33.1"
    }
    buildTypes.named("debug") {
        if (habitatPreview) {
            applicationIdSuffix = ".preview27"
            versionNameSuffix = "-preview"
            manifestPlaceholders["habitatLabel"] = "VRM Habitat Preview 27"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies { testImplementation("junit:junit:4.13.2") }
