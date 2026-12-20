plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.example.dinorunner"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.example.dinorunner"
        minSdk = 24
        targetSdk = 37
        versionCode = 9
        versionName = "1.6.0"
        buildConfigField("boolean", "FULL_UNLOCK", "false")
    }

    signingConfigs {
        create("release") {
            val ksPath = System.getenv("DINO_KEYSTORE_PATH") ?: (findProperty("DINO_KEYSTORE_PATH") as String?)
            val ksPass = System.getenv("DINO_KEYSTORE_PASSWORD") ?: (findProperty("DINO_KEYSTORE_PASSWORD") as String?)
            val keyAliasVal = System.getenv("DINO_KEY_ALIAS") ?: (findProperty("DINO_KEY_ALIAS") as String?)
            val keyPass = System.getenv("DINO_KEY_PASSWORD") ?: (findProperty("DINO_KEY_PASSWORD") as String?)
            if (ksPath != null) {
                storeFile = file(ksPath)
                storePassword = ksPass
                keyAlias = keyAliasVal
                keyPassword = keyPass
            }
        }
    }

    buildTypes {
        release {
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile != null) {
                signingConfig = releaseSigning
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
        }
        // Test-only build: everything unlocked (characters, coins, items, skill, books)
        // EXCEPT achievements, which stay empty. Separate app id so it coexists with the normal app.
        create("fulltest") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".fulltest"
            versionNameSuffix = "-fulltest"
            resValue("string", "app_name", "DinoRunner TEST")
            buildConfigField("boolean", "FULL_UNLOCK", "true")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

tasks.matching { it.name.startsWith("check") && it.name.endsWith("AarMetadata") }.configureEach {
    enabled = false
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    val composeVersion = "1.13.1"
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui:$composeVersion")
    implementation("androidx.compose.ui:ui-graphics:$composeVersion")
    implementation("androidx.compose.foundation:foundation:$composeVersion")
    implementation("androidx.compose.runtime:runtime:$composeVersion")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.datastore:datastore-preferences:1.2.1")
    testImplementation("junit:junit:4.13.2")
}
