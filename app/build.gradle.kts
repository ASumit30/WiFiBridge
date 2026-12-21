plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "org.wifibridge.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "org.wifibridge.app"
        minSdk = 29
        targetSdk = 35
        versionCode = 300
        versionName = "0.3.0-https-proxy-lab"
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:transport"))
    implementation(project(":core:connectivity"))
    implementation("com.google.zxing:core:3.5.4")
}
