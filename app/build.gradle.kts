import java.util.Properties

plugins { id("com.android.application") }

// Play Store upload key. It lives outside the repo; without it, release builds are unsigned.
val uploadKey = Properties().apply {
    val f = File(System.getProperty("user.home"), ".play-signing/upload.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.mason.atsdrive"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.mason.atsdrive"
        minSdk = 29
        targetSdk = 36
        versionCode = 2
        versionName = "1.1"
    }
    if (uploadKey.isNotEmpty()) {
        signingConfigs.create("upload") {
            storeFile = file(uploadKey.getProperty("storeFile"))
            storePassword = uploadKey.getProperty("storePassword")
            keyAlias = uploadKey.getProperty("keyAlias")
            keyPassword = uploadKey.getProperty("keyPassword")
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("upload")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.car.app:app:1.7.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
