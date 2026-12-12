import groovy.json.JsonBuilder
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jlleitschuh.gradle.ktlint.reporter.ReporterType

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.android.legacy.kapt)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.navigation.safeargs)
    alias(libs.plugins.google.services)
    alias(libs.plugins.hilt)
    alias(libs.plugins.firebase.crashlytics)
    alias(libs.plugins.firebase.perf)
    alias(libs.plugins.apollo)
    alias(libs.plugins.ktlint)
}

val appVersionCode = 25
val appVersionName = "1.3.0"

val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}

android {
    namespace = "com.kl3jvi.animity"
    compileSdk = 37

    // Signs only where local.properties carries the keystore passwords; CI signs the APKs itself.
    signingConfigs {
        if (localProperties.getProperty("storePassword") != null) {
            create("release") {
                storeFile = file("animity")
                storePassword = localProperties.getProperty("storePassword")
                keyPassword = localProperties.getProperty("keyPassword")
                keyAlias = localProperties.getProperty("storeKey.alias")
            }
        }
    }

    defaultConfig {
        applicationId = "com.kl3jvi.animity"
        minSdk = 24
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "secretKey", "\"${localProperties.getProperty("secretKey", "")}\"")
        buildConfigField("String", "FUNCTIONS_EMULATOR_HOST", "\"\"")
    }

    androidResources {
        localeFilters += listOf("en", "es", "fr", "hi", "ja")
    }

    buildTypes {
        debug {
            isDebuggable = true
            isMinifyEnabled = false
            versionNameSuffix = "-debug"
            // functionsEmulatorHost=10.0.2.2 in local.properties sends Cloud Functions calls to
            // `firebase emulators:start` on this machine (firebase/).
            buildConfigField("String", "FUNCTIONS_EMULATOR_HOST", "\"${localProperties.getProperty("functionsEmulatorHost", "")}\"")
            // Analytics, Crashlytics and Performance stay off so test runs don't reach production data.
            manifestPlaceholders["analyticsEnabled"] = "false"
            configure<com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension> {
                mappingFileUploadEnabled = false
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
            manifestPlaceholders["analyticsEnabled"] = "true"
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    externalNativeBuild {
        ndkBuild {
            path = file("src/main/jni/Android.mk")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
        dataBinding = true
    }

    packaging {
        resources {
            excludes += "META-INF/atomicfu.kotlin_module"
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("x86", "armeabi-v7a", "arm64-v8a", "x86_64")
            isUniversalApk = true
        }
    }
}

base {
    archivesName = "Animity-v$appVersionName"
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

kapt {
    correctErrorTypes = true
}

ktlint {
    android = true
    ignoreFailures = false
    reporters {
        reporter(ReporterType.PLAIN)
        reporter(ReporterType.CHECKSTYLE)
        reporter(ReporterType.SARIF)
    }
}

apollo {
    service("service") {
        packageName = "com.kl3jvi.animity"
        excludes.add("**/schema.json.graphql")
    }
}

val generateVersionJson by tasks.registering {
    val projectDir = layout.projectDirectory
    val apkDir = layout.buildDirectory.dir("outputs/apk/release")
    doLast {
        val archivesBaseName = "Animity-v$appVersionName"
        // Keys match the app's AnimityInfo fields; values name the APK files the splits produce.
        val abis = mapOf(
            "x86" to "x86",
            "armeabi_v7a" to "armeabi-v7a",
            "arm64_v8a" to "arm64-v8a",
            "x86_64" to "x86_64",
            "universal" to "universal",
        )
        val animityInfo = abis.mapValues { (_, abi) ->
            val apkFile = apkDir.get().file("$archivesBaseName-$abi-release.apk").asFile
            val apkSize = if (apkFile.exists()) "%.2fMB".format(apkFile.length() / 1024.0 / 1024.0) else "Unknown size"
            mapOf(
                "versionCode" to appVersionCode,
                "versionName" to appVersionName,
                "direct_link" to "https://github.com/kl3jvi/animity/releases/download/v$appVersionName/$archivesBaseName-$abi-release.apk",
                "update_message" to "New update available",
                "apkSize" to apkSize,
            )
        }
        projectDir.file("versionInfo.json").asFile
            .writeText(JsonBuilder(mapOf("Animity" to animityInfo)).toPrettyString())
    }
}

tasks.matching { it.name.startsWith("assemble") }.configureEach { dependsOn(generateVersionJson) }

dependencies {
    implementation(libs.androidx.activity)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.coordinatorlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.legacy.support.v4)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.runtime.ktx)
    implementation(libs.androidx.navigation.ui.ktx)
    implementation(libs.androidx.paging.runtime.ktx)
    implementation(libs.androidx.preference.ktx)
    implementation(libs.androidx.startup.runtime)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.material)
    implementation(libs.flexbox)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.config)
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.functions)
    implementation(libs.quickjs.kt)
    implementation(libs.firebase.perf)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.okhttp.dnsoverhttps)
    implementation(libs.gson)
    implementation(libs.jsoup)
    implementation(libs.apollo.runtime)

    implementation(libs.glide)
    ksp(libs.glide.ksp)
    implementation(libs.glide.okhttp3.integration) {
        exclude(group = "glide-parent")
    }

    implementation(libs.epoxy)
    implementation(libs.epoxy.databinding)
    implementation(libs.epoxy.paging3)
    kapt(libs.epoxy.processor)
    kapt(libs.kotlin.metadata.jvm)

    implementation(libs.animity.player)
    implementation(libs.media3.cast)
    implementation(libs.media3.common)
    implementation(libs.media3.database)
    implementation(libs.media3.datasource)
    implementation(libs.media3.datasource.cronet)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.ui)
    implementation(libs.play.services.cast.framework)
    implementation(libs.nanohttpd)

    implementation(libs.expandableTextView) {
        exclude(group = "com.android.support")
    }
    implementation(libs.lottie)
    implementation(libs.commons.text)
    implementation(libs.avatarview.coil)
    implementation(libs.markwon.core)
    implementation(libs.android.joda)
    implementation(libs.appupdate)
    implementation(libs.insightoid)
    implementation(libs.onesignal)
    debugImplementation(libs.chucker)
    releaseImplementation(libs.chucker.no.op)

    testImplementation(libs.junit)
    testImplementation(libs.turbine)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.apollo.testing.support)
}
