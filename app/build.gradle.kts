import com.google.firebase.appdistribution.gradle.firebaseAppDistribution
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.jetbrainsKotlinAndroid)
    alias(libs.plugins.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.play.services)
    alias(libs.plugins.crashlytics)
    alias(libs.plugins.firebaseAppDistribution)
    alias(libs.plugins.firebasePerformance)
    alias(libs.plugins.kover)
    alias(libs.plugins.screenshot)
}

val majorVersion = "1"
val minorVersion = "16"
val buildNumber = System.getenv("VERSION_CODE")?.toInt()
    ?: System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1

val privacyPolicyUrl: String by project

android {
    namespace = "uk.gov.govuk"
    compileSdk = Version.COMPILE_SDK

    defaultConfig {
        applicationId = "uk.gov.govuk"
        minSdk = Version.MIN_SDK
        targetSdk = Version.TARGET_SDK
        versionCode = buildNumber
        versionName = "$majorVersion.$minorVersion"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        vectorDrawables {
            useSupportLibrary = true
        }

        buildConfigField("String", "VERSION_NAME_USER_FACING", "\"$versionName ($versionCode)\"")
        buildConfigField("String", "PRIVACY_POLICY_URL", privacyPolicyUrl)
    }

    signingConfigs {
        create("alpha") {
            storeFile = file("${project.rootDir}/alpha.jks")
            storePassword = System.getenv("ALPHA_KEY_PASSWORD")
            keyAlias = System.getenv("ALPHA_KEY_ALIAS")
            keyPassword = System.getenv("ALPHA_KEY_PASSWORD")
        }

        create("release") {
            storeFile = file("${project.rootDir}/release.jks")
            storePassword = System.getenv("RELEASE_KEY_PASSWORD")
            keyAlias = System.getenv("RELEASE_KEY_ALIAS")
            keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
        }
    }

    buildTypes {
        create("alpha") {
            applicationIdSuffix = ".dev"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            matchingFallbacks += listOf("debug")

            signingConfig = if (System.getenv("ALPHA_KEYSTORE") != null) {
                signingConfigs.getByName("alpha")
            } else {
                signingConfigs.getByName("debug")
            }

            firebaseAppDistribution {
                artifactType = "APK"
                releaseNotesFile = "${project.rootDir}/releasenotes.txt"
                groups = "android-alpha-testers"
            }
        }

        debug {
            applicationIdSuffix = ".dev"
            enableUnitTestCoverage = true
            enableAndroidTestCoverage = true
        }

        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )

            signingConfig = if (System.getenv("RELEASE_KEYSTORE") != null) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }

            ndk {
                debugSymbolLevel = "FULL"
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "META-INF/LICENSE.md"
            excludes += "META-INF/LICENSE-notice.md"
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    experimentalProperties["android.experimental.enableScreenshotTest"] = true
}

dependencies {
    implementation(projects.analytics)
    implementation(projects.config)
    implementation(projects.design)
    implementation(projects.data)
    implementation(projects.govkit)
    implementation(projects.feature.chat)
    implementation(projects.feature.home)
    implementation(projects.feature.local)
    implementation(projects.feature.messages)
    implementation(projects.feature.settings)
    implementation(projects.feature.search)
    implementation(projects.feature.topics)
    implementation(projects.feature.travelalerts)
    implementation(projects.feature.visited)
    implementation(projects.feature.dvla)
    implementation(projects.notifications)

    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.browser)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.adaptive.android)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.ui.tooling)
    implementation(libs.hilt.android)
    implementation(libs.androidx.datastore.preferences)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.appcheck.play)

    implementation(libs.google.accompanist)

    implementation(libs.lottie.compose)

    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.retrofit.scalars)

    implementation(libs.qualtrics.digital.sdk)
    implementation(libs.about.libraries.compose)

    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.mockwebserver)
    testImplementation(libs.coroutine.test)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    androidTestImplementation(libs.mockk)
    androidTestImplementation(libs.androidx.hilt.navigation.compose)
    androidTestImplementation(libs.hilt.android)

    debugImplementation(libs.androidx.ui.test.manifest)
    testImplementation(kotlin("test"))

    screenshotTestImplementation(libs.screenshot.validation.api) {
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
    }
    screenshotTestImplementation(libs.androidx.compose.ui.tooling)
}

tasks.register("collectArtifacts") {
    group = "build"
    description = "Copies APK, AAB, and mapping file into build-output with a versioned filename."
    doLast {
        val base = "GovUKApp-$majorVersion.$minorVersion-$buildNumber"
        val out = File(rootDir, "build-output").also { it.mkdirs() }

        fileTree("build/outputs/apk").matching { include("**/*.apk") }
            .files.firstOrNull()?.copyTo(File(out, "$base.apk"), overwrite = true)

        fileTree("build/outputs/bundle").matching { include("**/*.aab") }
            .files.firstOrNull()?.copyTo(File(out, "$base.aab"), overwrite = true)

        fileTree("build/outputs/mapping").matching { include("**/mapping.txt") }
            .files.firstOrNull()?.copyTo(File(out, "$base-mapping.txt"), overwrite = true)
    }
}
