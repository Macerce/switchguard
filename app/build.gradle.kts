import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Yayın imzası keystore.properties'ten okunur (git'e girmez). Yoksa debug anahtarı kullanılır.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.macerce.switchguard"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.macerce.switchguard"
        minSdk = 26
        targetSdk = 37
        versionCode = 156
        versionName = "2.84.0"
        // Cihaz üstü testler (Keystore, bildirimler, ses): ./gradlew connectedDebugAndroidTest
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystoreProps.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // 3B motorun yerel kitaplıkları: GitHub APK'sı yalnız telefon/TV işlemcileri (boyut). Play paketi
            // (-PallAbis) x86/x86_64'ü de taşır: Play cihaza yalnız kendi ABI'sini indirir, Chromebook'lar dışarıda kalmaz.
            ndk {
                abiFilters += if (project.hasProperty("allAbis")) listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
                else listOf("arm64-v8a", "armeabi-v7a")
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Uygulama içinden dil seçilebildiği için tüm diller her kurulumda olmalı; Play dile göre bölmesin.
    bundle {
        language { enableSplit = false }
    }

    androidResources {
        generateLocaleConfig = true
        // Kütüphanelerin getirdiği başka dilleri at; uygulamanın kendi 20 dili kalsın.
        localeFilters += listOf(
            "en", "tr", "de", "es", "pt-rBR", "fr", "it", "nl", "pl", "ru", "uk",
            "ar", "hi", "in", "vi", "th", "zh-rCN", "zh-rTW", "ja", "ko",
        )
    }

    // Yerleşik Kotlin, jvmTarget'ı targetCompatibility'den alır.
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.09.00")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")

    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // TV'de telefondan anahtar girme için QR kodu (yalnızca üretme).
    implementation("com.google.zxing:core:3.5.4")
    // QR komutlarını uygulama içinden okutma: Play hizmetlerinin tarayıcısı (kamera izni gerekmez).
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    // Cihaz kartlarını basılı tutup sürükleyerek sıralama (masaüstüyle aynı kütüphane).
    implementation("sh.calvin.reorderable:reorderable:3.1.0")
    // play-services-base eski fragment 1.1.0'ı çekiyor; Play Console "eski SDK" uyarısı veriyor.
    implementation("androidx.fragment:fragment:1.9.1")
    // Uygulama içinden Play değerlendirme penceresi (bir kez, uygun anda).
    implementation("com.google.android.play:review:2.0.2")
    implementation("com.google.android.play:app-update:2.1.0")
    // Bölge otomasyonları: alana giriş/çıkış bildirimi (pil dostu, sistem izler).
    implementation("com.google.android.gms:play-services-location:21.3.0")
    // Kameralar: RTSP canlı izleme (ExoPlayer; TCP üzerinden RTP, H.264/H.265 cihaz çözücüsüyle).
    implementation("androidx.media3:media3-exoplayer:1.8.0")
    // media3-exoplayer-rtsp 1.8.0 kaynak olarak app/src/main/java/androidx/media3/exoplayer/rtsp altında (Apache 2.0).
    // Değişiklik: RtspSessionTiming esnek (Uniview "npt=0Z-" gibi standart dışı Range değerleri).
    compileOnly("org.checkerframework:checker-qual:3.49.0")
    compileOnly("com.google.errorprone:error_prone_annotations:2.36.0")
    implementation("androidx.media3:media3-ui:1.8.0")
    // Gerçek 3B ev görünümü (Filament: ışık, gölge, ortam kapatması).
    implementation("io.github.sceneview:sceneview:4.79.0")

    testImplementation("junit:junit:4.13.2")
    // android.jar içindeki org.json JVM testlerinde boş stub; gerçeğini ekliyoruz.
    testImplementation("org.json:json:20260814")

    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
    androidTestImplementation("androidx.test:core:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
