plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.wdgts"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    defaultConfig {
        applicationId = "com.wdgts"
        minSdk = 33          // monochrome app icons, system dynamic colours
        targetSdk = 36
        // CI builds count upwards by themselves, so a newer APK always installs over an older one
        versionCode = (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0) + 100
        versionName = "1.0.0"
    }
    // Release builds are signed with a private key that lives in CI secrets, never in the repository. CI decodes the
    // keystore to a file and passes KEYSTORE_FILE, KEYSTORE_PASSWORD, KEY_ALIAS and KEY_PASSWORD as environment
    // variables (a local release build can pass them as gradle properties instead). Without them (forks, pull requests,
    // a fresh clone) the release build falls back to the standard Android debug key, so it still builds and installs.
    // KEYSTORE_TYPE is optional and defaults to pkcs12.
    fun secret(name: String): String? =
        (System.getenv(name) ?: providers.gradleProperty(name).orNull)?.takeIf { it.isNotBlank() }
    val keystore = secret("KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.exists() }
    val keystorePassword = secret("KEYSTORE_PASSWORD")
    val signingAlias = secret("KEY_ALIAS")
    val signingKeyPassword = secret("KEY_PASSWORD") ?: keystorePassword
    signingConfigs {
        if (keystore != null && keystorePassword != null && signingAlias != null) {
            create("release") {
                storeFile = keystore
                storeType = secret("KEYSTORE_TYPE") ?: "pkcs12"
                storePassword = keystorePassword
                keyAlias = signingAlias
                keyPassword = signingKeyPassword
            }
        }
    }
    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            // R8 strips the unused code (material-icons-extended alone is thousands of classes the app barely touches) and
            // the unused resources. If it ever breaks something, set both to false and everything is as it was.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // a debug build signed with the release key (when it is available) installs over release builds and the other way round
        getByName("debug") {
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    buildFeatures {
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
    // Fallback only: if the root build still compiles with Kotlin 2.2 and you can't raise it, uncomment this so the
    // compiler accepts the Smartspacer SDK's Kotlin 2.4 metadata. Not needed once Kotlin is 2.4.0.
    // compilerOptions { freeCompilerArgs.add("-Xskip-metadata-version-check") }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")   // PathParser for KanjiVG stroke paths
    // In-app UI (com.wdgts.ui): the same Compose versions as microtag and B-72.
    val compose = "1.13.0-beta02"
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.2")
    implementation("androidx.compose.ui:ui:$compose")
    implementation("androidx.compose.ui:ui-graphics:$compose")
    implementation("androidx.compose.foundation:foundation:$compose")
    implementation("androidx.compose.animation:animation:$compose")
    // Drawn, time-driven widgets (Android 15+ plays them in the launcher itself). Alpha: bump the version if it moves.
    implementation("androidx.compose.remote:remote-creation-compose:1.0.0-alpha24")
    implementation("androidx.compose.remote:remote-creation:1.0.0-alpha24")   // RcPlatformProfiles (the widget profile)
    // MaterialShapes (M3 Expressive), motion schemes and dynamic colour. Also gives RoundedPolygon.toPath().
    implementation("androidx.compose.material3:material3:1.5.0-beta02")
    implementation("androidx.graphics:graphics-shapes:1.1.0")
    // Icons for the home tiles (same artifact and version as B-72). R8 drops the ones that are not used.
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    // Real M3 Expressive wavy progress indicators (Views), drawn offscreen onto widget bitmaps.
    // Dynamic on purpose: pin the newest 1.14.x/1.15 you see on Maven once it builds.
    implementation("com.google.android.material:material:1.14.+")
    // HUD: Smartspacer targets. The SDK is built with Kotlin 2.4, so the build's Kotlin must be 2.4.0 too.
    implementation("com.kieronquinn.smartspacer:sdk-client:1.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    // HUD steps from Health Connect (the optional source next to the phone's own step sensor)
    implementation("androidx.health.connect:connect-client:1.1.0")
    testImplementation("junit:junit:4.13.2") // only for the HUD logic test
    // ML Kit subject segmentation (via Google Play services) for the depth-effect music widget
    implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")
    // reads the lettering printed on the cover, so the Depth widget can leave it alone (Play services delivers the model, like segmentation)
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.1")
}
