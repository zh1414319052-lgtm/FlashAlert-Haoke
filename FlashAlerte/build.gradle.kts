plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.devtools.ksp)
    jacoco
}

android {
    namespace = "fr.jnda.android.flashalert"

    compileSdk = 37
    defaultConfig {
        applicationId = "fr.jnda.android.flashalert.haoke"
        minSdk = 24
        targetSdk = 37
        versionCode = 23384380
        versionName = "3.0.3-haoke.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "HAOKE_UPDATE_SOFTWARE_ID", "\"63ae1a5a70b72c77\"")

        javaCompileOptions {
            annotationProcessorOptions {
                arguments += mapOf(
                    "room.schemaLocation" to "$projectDir/schemas",
                    "room.incremental" to "true",
                    "room.expandProjection" to "true"
                )
            }
        }
    }
    signingConfigs {
        create("release") {
            val ksPath = System.getenv("FLASHALERT_KEYSTORE_PATH")
            val ksAlias = System.getenv("FLASHALERT_KEYSTORE_ALIAS")
            val ksStorePass = System.getenv("FLASHALERT_STORE_PASS")
            val ksKeyPass = System.getenv("FLASHALERT_KEY_PASS")
            if (!ksPath.isNullOrBlank() && !ksAlias.isNullOrBlank() &&
                !ksStorePass.isNullOrBlank() && !ksKeyPass.isNullOrBlank()
            ) {
                storeFile = file(ksPath)
                storeType = "PKCS12"
                keyAlias = ksAlias
                storePassword = ksStorePass
                keyPassword = ksKeyPass
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }
    androidResources {
        localeFilters += listOf("en", "zh")
    }
    lint {
        // Upstream values-fr/values-de are retained in source while APK packages en/zh per Haoke l10n contract
        warning += "MissingTranslation"
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            if (!System.getenv("FLASHALERT_KEYSTORE_PATH").isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("release")
            }
            buildConfigField("String", "HAOKE_UPDATE_CHANNEL", "\"stable\"")
            // Public SHA-256 fingerprint of FlashAlert independent formal signing certificate
            buildConfigField(
                "String",
                "HAOKE_CERT_SHA256",
                "\"49e50f7101fe5488ae768038bd82a0591f72e195cb77c8f277bc0adf13ce4a70\""
            )
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        getByName("debug") {
            applicationIdSuffix = ".qa"
            versionNameSuffix = "-qa"
            enableUnitTestCoverage = true
            buildConfigField("String", "HAOKE_UPDATE_CHANNEL", "\"qa\"")
            buildConfigField("String", "HAOKE_CERT_SHA256", "\"\"")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    packaging {
        resources {
            excludes += listOf(
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
                "META-INF/BCKEY.DSA",
                "META-INF/BCKEY.SF"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.preference.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)
    implementation(libs.material)
    implementation(libs.androidx.work.runtime.ktx)
    implementation("org.bouncycastle:bcprov-jdk18on:1.78.1")

    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.kotlin)
    testImplementation("org.robolectric:robolectric:4.17")
    testImplementation("androidx.fragment:fragment-testing:1.9.1")
    testImplementation("org.json:json:20240303")
}
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

tasks.register<JacocoReport>("jacocoTestReport") {
    dependsOn("testDebugUnitTest")
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
    val fileFilter = listOf(
        "**/R.class", "**/R$*.class", "**/BuildConfig.*", "**/Manifest*.*",
        "**/*Test*.*", "android/**/*"
    )
    val debugTree = fileTree("${project.layout.buildDirectory.get()}/intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes") {
        exclude(fileFilter)
    }
    val mainSrc = "${project.projectDir}/src/main/java"
    sourceDirectories.setFrom(files(mainSrc))
    classDirectories.setFrom(files(debugTree))
    executionData.setFrom(fileTree(project.layout.buildDirectory).include("**/testDebugUnitTest.exec", "**/outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec"))
}
