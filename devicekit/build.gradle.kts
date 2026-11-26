plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.maven.publish)
    signing
}

android {
    namespace = "br.com.keysed.devicekit"
    compileSdk { version = release(37) }
    defaultConfig {
        minSdk = 24
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    api(libs.androidx.activity.ktx)
    api(libs.androidx.fragment.ktx)
    api(libs.play.services.location)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(libs.androidx.test.junit.ktx)
    testImplementation(libs.kotlinx.coroutines.test)
}

// Publicação no Maven Central. Credenciais e chave ficam em ~/.gradle/gradle.properties (fora do projeto).
mavenPublishing {
    publishToMavenCentral()
    // -PskipSigning: gera localmente sem pedir a senha da chave
    if (providers.gradleProperty("signing.gnupg.keyName").isPresent && !providers.gradleProperty("skipSigning").isPresent) signAllPublications()
    coordinates("br.com.keysed", "devicekit", "1.1.0")
    pom {
        name.set("DeviceKit")
        description.set("Camera, gallery, runtime permissions, location, notifications, network status and Bluetooth LE scan for Android without boilerplate.")
        inceptionYear.set("2026")
        url.set("https://github.com/alefplima/keysed-kits")
        licenses {
            license {
                name.set("Apache License, Version 2.0")
                url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                distribution.set("repo")
            }
        }
        developers {
            developer {
                id.set("alefplima")
                name.set("Alessandro Lima")
                email.set("alessandro@keysed.com.br")
                organization.set("Keysed")
                organizationUrl.set("https://keysed.com.br/")
            }
        }
        scm {
            url.set("https://github.com/alefplima/keysed-kits")
            connection.set("scm:git:git://github.com/alefplima/keysed-kits.git")
            developerConnection.set("scm:git:ssh://git@github.com/alefplima/keysed-kits.git")
        }
    }
}

signing { useGpgCmd() }
