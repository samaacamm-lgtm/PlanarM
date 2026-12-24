import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services)
}

// Kunci tanda tangan tetap supaya SHA-1 aplikasi tidak berubah di setiap build.
// - CI (GitHub Actions): PLANARM_KEYSTORE_PATH / _PASSWORD / PLANARM_KEY_ALIAS dari environment
// - Lokal: keystore.properties (tidak masuk git) berisi storeFile, storePassword, keyAlias, keyPassword
// Kalau keduanya tidak ada, build memakai debug key bawaan Android Studio (SHA-1 berbeda).
val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun signingValue(envName: String, propName: String): String? =
    System.getenv(envName)?.takeIf { it.isNotBlank() } ?: keystoreProps.getProperty(propName)

val planarmStoreFile = signingValue("PLANARM_KEYSTORE_PATH", "storeFile")
val planarmStorePassword = signingValue("PLANARM_KEYSTORE_PASSWORD", "storePassword")
val planarmKeyAlias = signingValue("PLANARM_KEY_ALIAS", "keyAlias")
val planarmKeyPassword = signingValue("PLANARM_KEY_PASSWORD", "keyPassword") ?: planarmStorePassword
val hasPlanarmSigning = planarmStoreFile != null &&
    file(planarmStoreFile).exists() &&
    planarmStorePassword != null &&
    planarmKeyAlias != null

// Web client ID untuk "Masuk dengan Google" (dari Google Cloud Console). Boleh kosong:
// tombol masuk akan menjelaskan bahwa belum dikonfigurasi.
val googleWebClientId: String = (System.getenv("GOOGLE_WEB_CLIENT_ID")?.takeIf { it.isNotBlank() }
    ?: keystoreProps.getProperty("googleWebClientId")
    ?: "")

android {
    namespace = "com.example.planarm"
    compileSdk = 35

    signingConfigs {
        if (hasPlanarmSigning) {
            create("planarm") {
                storeFile = file(planarmStoreFile!!)
                storePassword = planarmStorePassword
                keyAlias = planarmKeyAlias
                keyPassword = planarmKeyPassword
            }
        }
    }

    defaultConfig {
        // Harus sama dengan package yang didaftarkan di Firebase (google-services.json).
        // namespace tetap com.example.planarm (package kode Kotlin), keduanya boleh berbeda.
        applicationId = "com.planarm.planar"
        minSdk = 24
        targetSdk = 34
        versionCode = 600
        versionName = "0.6.0"

        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
        // Nama rilis; samakan dengan baris pertama RELEASE_NOTES.md.
        buildConfigField("String", "VERSION_CODENAME", "\"Berrylium\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            if (hasPlanarmSigning) signingConfig = signingConfigs.getByName("planarm")
        }
        release {
            if (hasPlanarmSigning) signingConfig = signingConfigs.getByName("planarm")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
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
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // Retrofit & Serialization
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    // Coil
    implementation(libs.coil.compose)

    // Firebase (BoM mengatur versi semua pustaka Firebase)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    // Firestore 25.1.1 membawa protolite-well-known-types 18.0.0 yang menyertakan DescriptorProtos dan
    // bentrok dengan protobuf-javalite 4.x milik NewPipeExtractor ("Duplicate class"). Versi 19.0.0
    // sudah membuang DescriptorProtos dan dibangun dengan Protobuf 4.36, tetapi tetap memuat
    // com.google.type.LatLng dkk yang dibutuhkan Firestore. Jangan di-exclude: aplikasi akan crash.
    implementation(libs.protolite.well.known.types)

    // Masuk dengan Google (Credential Manager)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)

    // Media3
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.ui)
    implementation(libs.media3.common)

    // NewPipeExtractor
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(libs.newpipe.extractor)

    // UI Effects & Palette
    implementation(libs.haze)
    implementation(libs.androidx.palette.ktx)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
