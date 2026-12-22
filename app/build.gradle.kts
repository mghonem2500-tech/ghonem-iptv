import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

val signingPropsFile = localProps.getProperty("signing.properties")?.let { File(it) }
val signingProps = Properties().apply {
    if (signingPropsFile != null && signingPropsFile.exists()) {
        signingPropsFile.inputStream().use { load(it) }
    }
}
val hasReleaseKey = signingPropsFile != null && signingPropsFile.exists()

// The stable signing key that every build gets signed with, so an update always
// installs over the previous build. It lives outside the repo and its password is
// passed in through the environment, never written into the project.
val stableKeyFile = File("/workspace/keys/release.jks")
val stableKeyPass = System.getenv("IPTV_KS_PASS").orEmpty()
val hasStableKey = stableKeyFile.exists() && stableKeyPass.isNotBlank()

android {
    namespace = "com.ghonem.iptv"
    // Latest STABLE platform, pinned on purpose: a preview platform (37) built APKs his phone
    // refused to install with "package appears invalid". Do not raise this to a preview.
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ghonem.iptv"
        minSdk = 23
        targetSdk = 36 // stable only, same reason
        versionCode = 10086
        versionName = "1.0.86"
        resourceConfigurations += listOf("ar", "en")
    }

    signingConfigs {
        if (hasStableKey) {
            create("stable") {
                storeFile = stableKeyFile
                storePassword = stableKeyPass
                keyAlias = "ghonem"
                keyPassword = stableKeyPass
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
        if (hasReleaseKey) {
            create("release") {
                storeFile = File(signingProps.getProperty("storeFile"))
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            // No shrinking yet: nothing here can be tested on a device, and a broken
            // shrink would break the app in ways a build cannot reveal.
            isMinifyEnabled = false
            isShrinkResources = false
            when {
                hasStableKey -> signingConfig = signingConfigs.getByName("stable")
                hasReleaseKey -> signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            // Same packaging as before: debuggable, no minification. What changed in
            // 1.0.29 is the key: the debug key used to be generated per build machine,
            // so a fresh machine produced an APK that could not install over the last
            // one. Every build is now signed with the stable key above.
            if (hasStableKey) signingConfig = signingConfigs.getByName("stable")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "1536m"
                // The sandbox has no route to Maven Central, so use the cached runtime only.
                it.systemProperty("robolectric.offline", "true")
                it.systemProperty(
                    "robolectric.dependency.dir",
                    System.getProperty("user.home") +
                        "/.m2/repository/org/robolectric/android-all-instrumented/14-robolectric-10818077-i7"
                )
            }
        }
    }
    lint {
        // The release build is shipped by hand; the lint gate only slows it down here.
        checkReleaseBuilds = false
    }
    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}")
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.3")
    implementation("androidx.media3:media3-exoplayer:1.7.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.7.1")
    implementation("androidx.media3:media3-ui:1.7.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.1")
    testImplementation("org.json:json:20240303")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
