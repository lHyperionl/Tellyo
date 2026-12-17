plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

fun String.asBuildConfigString(): String = "\"" +
    replace("\\", "\\\\").replace("\"", "\\\"") + "\""

val tellyoConfigBaseUrl = providers.gradleProperty("tellyoConfigBaseUrl")
    .orElse(providers.environmentVariable("TELLYO_CONFIG_BASE_URL"))
    .getOrElse("")
val tellyoUpdateRepository = providers.gradleProperty("tellyoUpdateRepository")
    .orElse(providers.environmentVariable("TELLYO_UPDATE_REPOSITORY"))
    .getOrElse("lHyperionl/Tellyo")
require(tellyoUpdateRepository.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+"))) {
    "TELLYO_UPDATE_REPOSITORY must be owner/repository"
}
val tellyoVersionCode = providers.gradleProperty("tellyoVersionCode")
    .orElse(providers.environmentVariable("TELLYO_VERSION_CODE"))
    .getOrElse("1").toInt()
require(tellyoVersionCode in 1..2_100_000_000)
val tellyoVersionName = providers.gradleProperty("tellyoVersionName")
    .orElse(providers.environmentVariable("TELLYO_VERSION_NAME"))
    .getOrElse("0.1.0")
val releaseKeystorePath = providers.environmentVariable("TELLYO_KEYSTORE_PATH").orNull
val releaseKeystorePassword = providers.environmentVariable("TELLYO_KEYSTORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("TELLYO_KEY_ALIAS").orNull
val releaseKeyPassword = providers.environmentVariable("TELLYO_KEY_PASSWORD").orNull
val hasReleaseSigning = listOf(
    releaseKeystorePath,
    releaseKeystorePassword,
    releaseKeyAlias,
    releaseKeyPassword,
).all { !it.isNullOrBlank() }

android {
    namespace = "com.tellyo.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.tellyo.app"
        minSdk = 23
        targetSdk = 35
        versionCode = tellyoVersionCode
        versionName = tellyoVersionName

        buildConfigField("String", "TELLYO_CONFIG_BASE_URL", tellyoConfigBaseUrl.asBuildConfigString())
        buildConfigField("String", "TELLYO_UPDATE_REPOSITORY", tellyoUpdateRepository.asBuildConfigString())

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = file(requireNotNull(releaseKeystorePath))
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
                enableV4Signing = true
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

composeCompiler {
    // Let unchanged lazy rows and previews skip composition on D-pad repeats.
    enableStrongSkippingMode = true
}

dependencies {
    val composeVersion = "1.7.6"
    val lifecycleVersion = "2.8.7"
    val media3Version = "1.5.1"
    val roomVersion = "2.7.0"
    val hiltVersion = "2.54"

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.webkit:webkit:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:$lifecycleVersion")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:$lifecycleVersion")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:$lifecycleVersion")

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui:$composeVersion")
    implementation("androidx.compose.ui:ui-text:$composeVersion")
    implementation("androidx.compose.ui:ui-tooling-preview:$composeVersion")
    implementation("androidx.compose.foundation:foundation:$composeVersion")
    implementation("androidx.compose.animation:animation:$composeVersion")
    implementation("androidx.compose.material3:material3:1.3.1")
    implementation("androidx.compose.material:material-icons-extended:$composeVersion")
    debugImplementation("androidx.compose.ui:ui-tooling:$composeVersion")

    // Compose for TV foundation is included for TV-aware evolution; the shell
    // currently uses stable Compose focus primitives for maximum compatibility.
    implementation("androidx.tv:tv-foundation:1.0.0")

    implementation("androidx.media3:media3-exoplayer:$media3Version")
    // Protocol modules are required by DefaultMediaSourceFactory for stream
    // types exposed by the provider boundary.
    implementation("androidx.media3:media3-exoplayer-hls:$media3Version")
    implementation("androidx.media3:media3-exoplayer-dash:$media3Version")
    implementation("androidx.media3:media3-ui:$media3Version")
    implementation("androidx.media3:media3-session:$media3Version")

    implementation("com.google.dagger:hilt-android:$hiltVersion")
    ksp("com.google.dagger:hilt-compiler:$hiltVersion")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")

    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.18.3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-guava:1.9.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-svg:2.7.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")

    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:$composeVersion")
    debugImplementation("androidx.compose.ui:ui-test-manifest:$composeVersion")
}
