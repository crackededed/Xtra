plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.baselineprofile)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.navigation.safeargs)
    alias(libs.plugins.apollo)
}

kotlin {
    jvmToolchain(21)
}

val releaseKeystore = file("release-keystore.jks")
val releaseStorePassword = providers.environmentVariable("KEYSTORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("KEY_ALIAS").orNull
val releaseKeyPassword = providers.environmentVariable("KEY_PASSWORD").orNull
val hasReleaseSigning = releaseKeystore.isFile && listOf(
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword,
).all { !it.isNullOrBlank() }

android {
    signingConfigs {
        getByName("debug") {
            keyAlias = "debug"
            keyPassword = "123456"
            storeFile = file("debug-keystore.jks")
            storePassword = "123456"
        }
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }
    namespace = "com.github.andreyasadchy.xtra"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.tzii.thysttv"
        minSdk = 23
        targetSdk = 36
        versionCode = 24
        versionName = "1.8.2"
        // The in-app APK updater. F-Droid builds update through F-Droid instead.
        buildConfigField("boolean", "SELF_UPDATER", "true")
    }

    // Two versions of the app with the same package name. The release workflow publishes only
    // full; F-Droid builds foss from source and signs it with its own key.
    flavorDimensions += "distribution"
    productFlavors {
        // Every feature, including the Google libraries: ML Kit translation, Cast and Cronet.
        create("full") {
            dimension = "distribution"
            isDefault = true
            proguardFile("proguard-full.pro")
        }
        // No Google libraries and no in-app updater, for F-Droid.
        create("foss") {
            dimension = "distribution"
            buildConfigField("boolean", "SELF_UPDATER", "false")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-DEBUG"
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isShrinkResources = true
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // META-INF/version-control-info.textproto changes with every commit and isn't needed.
            vcsInfo.include = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    // Google's encrypted dependency report in the signing block: app stores flag it and
    // nothing reads it for apps distributed outside Play.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    buildFeatures {
        buildConfig = true
        viewBinding = true
    }
    testOptions.unitTests {
        isIncludeAndroidResources = true
        // The unit tests load Robolectric sandboxes for five SDK levels in one JVM, which no
        // longer fits Gradle's 512 MB default test heap (an OutOfMemoryError on CI).
        all {
            it.maxHeapSize = "1g"
            // Robolectric downloads its Android jars itself, and Maven Central often refuses
            // GitHub's shared runners (429). This is Google's mirror of it.
            it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
            it.systemProperty("robolectric.dependency.repo.id", "maven-central-mirror")
        }
    }
    androidResources {
        generateLocaleConfig = true
    }
    lint {
        disable += "ContentDescription"
    }
    // ML Kit's translation libraries only run on arm64 (see BuildFeatures.chatTranslation).
    // Foss has none of them, so these patterns match nothing there.
    packaging.jniLibs.excludes.addAll(listOf(
        "lib/x86/libtranslate_jni.so",
        "lib/x86/liblanguage_id_l2c_jni.so",
        "lib/x86_64/libtranslate_jni.so",
        "lib/x86_64/liblanguage_id_l2c_jni.so",
        "lib/armeabi-v7a/libtranslate_jni.so",
        "lib/armeabi-v7a/liblanguage_id_l2c_jni.so",
    ))
}

dependencies {
    // Google libraries, full only. CI fails if one of them reaches foss's runtime classpath.
    "fullImplementation"("com.google.android.gms:play-services-cronet:18.1.0")
    "fullImplementation"("com.google.mlkit:language-id:17.0.6")
    "fullImplementation"("com.google.mlkit:translate:17.0.3")
    "fullImplementation"(libs.media3.cast)

    implementation(libs.material)
    implementation(libs.zxing.core)
    implementation(libs.markwon.core)
    implementation(libs.markwon.linkify)

    implementation(libs.activity)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.coordinatorlayout)
    implementation(libs.core.ktx)
    implementation(libs.fragment.ktx)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.navigation.fragment)
    implementation(libs.navigation.ui)
    implementation(libs.paging.runtime)
    implementation(libs.preference.ktx)
    implementation(libs.recyclerview)
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.room.paging)
    implementation(libs.security.crypto)
    implementation(libs.swiperefreshlayout)
    implementation(libs.transition)
    implementation(libs.viewpager2)
    implementation(libs.webkit)
    implementation(libs.window)
    implementation(libs.work.runtime)

    implementation(libs.cronet.api)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.conscrypt)
    implementation(libs.serialization.json)
    implementation(libs.apollo.api)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.ui)
    implementation(libs.media3.session)

    implementation(libs.coil)
    implementation(libs.coil.gif)
    implementation(libs.coil.okhttp)

    implementation(libs.hilt)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.work)
    ksp(libs.hilt.extension.compiler)

    implementation(libs.coroutines)

    // Baseline Profile installer for faster app startup
    implementation(libs.profileinstaller)
    baselineProfile(project(":baselineprofile"))

    // Debug tools - LeakCanary for memory leak detection
    debugImplementation("com.squareup.leakcanary:leakcanary-android:2.14")

    // Testing dependencies
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("org.mockito.kotlin:mockito-kotlin:5.2.1")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.0")
    testImplementation("org.mockito:mockito-core:5.10.0")
    testImplementation("org.mockito:mockito-inline:5.2.0")
    testImplementation("androidx.arch.core:core-testing:2.2.0")
}

baselineProfile {
    automaticGenerationDuringBuild = false
    saveInSrc = true
    mergeIntoMain = true
}

// Profile tooling installs only these disposable variants, with the local debug key.
// Keep the ordinary release package and conditional release signing unchanged.
androidComponents.finalizeDsl { extension ->
    extension.buildTypes.filter {
        it.name.startsWith("nonMinified") || it.name.startsWith("benchmark")
    }.forEach {
        it.applicationIdSuffix = ".benchmark"
        it.signingConfig = extension.signingConfigs.getByName("debug")
    }
}

apollo {
    service("service") {
        packageName.set("com.github.andreyasadchy.xtra.graphql")
    }
}

// Keep the authoritative Room schema alongside migration fixtures after compilation.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Delete large build log files from ~/.gradle/daemon/X.X/daemon-XXX.out.log
// Source: https://discuss.gradle.org/t/gradle-daemon-produces-a-lot-of-logs/9905
File("${project.gradle.gradleUserHomeDir.absolutePath}/daemon/${project.gradle.gradleVersion}").listFiles()?.forEach {
    if (it.name.endsWith(".out.log")) {
        // println("Deleting gradle log file: $it") // Optional debug output
        it.delete()
    }
}
