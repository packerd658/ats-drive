plugins { id("com.android.application") }

android {
    namespace = "com.mason.atsdrive"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.mason.atsdrive"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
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
