import java.util.Properties

plugins {
    id("com.android.application")
}

// 正式签名：keystore/keystore.properties（不入库）。缺失时回退 debug，仅用于本地开发。
val keystorePropsFile = rootProject.file("keystore/keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) {
        keystorePropsFile.inputStream().use { load(it) }
    }
}
val hasReleaseKey = keystorePropsFile.exists()

android {
    namespace = "com.z7ui.timeroff"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.z7ui.timeroff"
        minSdk = 31
        targetSdk = 36
        versionCode = 2
        versionName = "1.0.1"
    }

    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                val storePath = keystoreProps.getProperty("storeFile")
                storeFile = rootProject.file(storePath).takeIf { it.exists() }
                    ?: keystorePropsFile.parentFile.resolve(storePath)
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (hasReleaseKey) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // 由 LSPosed 在目标进程注入，绝不能打进 APK
    compileOnly("io.github.libxposed:api:102.0.0")
}
