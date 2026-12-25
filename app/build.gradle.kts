plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

val sazumi_supabase_url = System.getenv("SAZUMI_SUPABASE_URL").orEmpty().trim().trimEnd('/')
val sazumi_supabase_key = System.getenv("SAZUMI_SUPABASE_KEY").orEmpty().trim()
val sazumi_keystore_file = System.getenv("SAZUMI_KEYSTORE_FILE").orEmpty()

android {
    namespace = "com.sazumi.chatto"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    ndkVersion = "28.0.13004108"

    defaultConfig {
        applicationId = "com.sazumi.chatto"
        minSdk = 26
        targetSdk = 37
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = providers.gradleProperty("sazumi_version").get()
        buildConfigField("String", "SAZUMI_SUPABASE_URL", "\"$sazumi_supabase_url\"")
        buildConfigField("String", "SAZUMI_SUPABASE_KEY", "\"$sazumi_supabase_key\"")
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = true
        }
    }

    signingConfigs {
        if (sazumi_keystore_file.isNotEmpty()) {
            create("sazumi") {
                storeFile = file(sazumi_keystore_file)
                storePassword = System.getenv("SAZUMI_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("SAZUMI_KEY_ALIAS")
                keyPassword = System.getenv("SAZUMI_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("sazumi")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        localeFilters += "en"
    }

    packaging {
        resources {
            excludes += setOf("libsignal_jni*.dylib", "signal_jni*.dll", "libsignal_jni*.so", "META-INF/{AL2.0,LGPL2.1}", "META-INF/androidx/**", "DebugProbesKt.bin", "**/*.proto")
        }
        jniLibs {
            useLegacyPackaging = true
            excludes += setOf("**/libsignal_jni_testing.so", "**/x86/*.so", "**/x86_64/*.so", "**/riscv64/*.so")
        }
    }

    lint {
        checkReleaseBuilds = false
    }
}

kotlin {
    compilerOptions {
        optIn.addAll(
            "androidx.compose.ui.text.ExperimentalTextApi",
            "androidx.compose.foundation.ExperimentalFoundationApi",
            "kotlin.time.ExperimentalTime",
        )
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.exifinterface:exifinterface:1.4.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-process:2.11.1")
    implementation("androidx.media3:media3-transformer:1.11.2")
    implementation("androidx.media3:media3-effect:1.11.2")
    implementation("androidx.media3:media3-common:1.11.2")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("androidx.sqlite:sqlite:2.7.1")
    implementation("net.zetetic:sqlcipher-android:4.22.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation(platform("io.github.jan-tennert.supabase:bom:3.9.0"))
    implementation("io.github.jan-tennert.supabase:auth-kt")
    implementation("io.github.jan-tennert.supabase:postgrest-kt")
    implementation("io.github.jan-tennert.supabase:realtime-kt")
    implementation("io.github.jan-tennert.supabase:storage-kt")
    implementation("io.ktor:ktor-client-okhttp:3.6.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
    implementation("org.signal:libsignal-android:0.110.0")
    implementation("org.signal:libsignal-client:0.110.0")
    implementation("io.github.webrtc-sdk:android-prefixed-stripped:150.7871.10")
    implementation("com.google.firebase:firebase-messaging:26.0.3")
    implementation("com.google.zxing:core:3.6.0")
    implementation("io.coil-kt.coil3:coil-compose:3.7.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.7.0")
    testImplementation("junit:junit:4.13.2")
}
