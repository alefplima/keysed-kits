plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "br.com.keysed.kits.exemplo"
    compileSdk { version = release(37) }
    defaultConfig {
        applicationId = "br.com.keysed.kits.exemplo"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures { viewBinding = true }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    // quem usa de fora: implementation("br.com.keysed:devicekit:1.0.0") e ("br.com.keysed:utilkit:1.0.0")
    implementation(project(":devicekit"))
    implementation(project(":utilkit"))
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.espresso.core)   // 3.5.x (que vem junto) quebra na API 37
    testImplementation(libs.roborazzi)   // prints reais da tela para o README (docs/)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(libs.androidx.test.junit.ktx)
}
