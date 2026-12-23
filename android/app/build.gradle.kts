plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "ir.ravand.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "ir.ravand.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "2.1.0"

        // فقط معماری اصلی گوشی‌های مدرن اندروید برای حذف ~50MB فایل‌های غیرضروری x86/x86_64/32-bit
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // امضا با کلید پیش‌فرض جهت نصب مستقیم و سریع APK (برای انتشار عمومی کلید اختصاصی جایگزین شود)
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    flavorDimensions += "edition"
    productFlavors {
        create("admin") {
            dimension = "edition"
            applicationId = "ir.ravand.admin"
            buildConfigField("boolean", "IS_ADMIN", "true")
            resValue("string", "app_name", "رَوَند مدیر")
        }
        create("employee") {
            dimension = "edition"
            applicationId = "ir.ravand.employee"
            buildConfigField("boolean", "IS_ADMIN", "false")
            resValue("string", "app_name", "رَوَند نیرو")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // تولید QR در اپ مدیر (فوق‌العاده سبک)
    implementation("com.google.zxing:core:3.5.3")

    // دوربین CameraX
    val cameraVersion = "1.4.0"
    implementation("androidx.camera:camera-core:$cameraVersion")
    implementation("androidx.camera:camera-camera2:$cameraVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraVersion")
    implementation("androidx.camera:camera-view:$cameraVersion")

    // اسکن QR و تشخیص چهره ML Kit (آفلاین)
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("com.google.mlkit:face-detection:16.1.7")
}
