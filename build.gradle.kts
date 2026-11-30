// Top-level build file where you can add configuration options common to all sub-projects/modules.
import io.gitlab.arturbosch.detekt.Detekt
import io.gitlab.arturbosch.detekt.DetektCreateBaselineTask
import io.gitlab.arturbosch.detekt.extensions.DetektExtension

plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.jetbrainsKotlinAndroid) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.google.play.services) apply false
    alias(libs.plugins.realm) apply false
    alias(libs.plugins.crashlytics) apply false
    alias(libs.plugins.firebaseAppDistribution) apply false
    alias(libs.plugins.firebasePerformance) apply false
    alias(libs.plugins.about.libraries) apply false
    alias(libs.plugins.sonarqube)
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt) apply false
}

subprojects {
    if (!projectDir.endsWith("feature")) {
        apply(plugin = "org.sonarqube")
        sonar {
            properties {
                property("sonar.sources", "src/main")
                property("sonar.tests", "src/test,src/androidTest")

                property(
                    "sonar.coverage.jacoco.xmlReportPaths",
                    "${projectDir}/build/reports/kover/reportDebug.xml"
                )
                property(
                    "sonar.coverage.exclusions",
                    "**/di/**/*.*,**/ui/**/*.*, **/navigation/**/*.*,**/*Activity.*,**/*Application.*,**/model/**/*.*"
                )
                property(
                    "sonar.androidLint.reportPaths",
                    "${projectDir}/build/reports/lint-results-debug.xml"
                )
            }
        }
    }

    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    apply(plugin = "io.gitlab.arturbosch.detekt")

    extensions.configure<DetektExtension> {
        config.setFrom(files("${rootProject.rootDir}/detekt/detekt.yml"))
        baseline = file("${projectDir}/detekt-baseline.xml")
        buildUponDefaultConfig = true
    }

    tasks.withType<Detekt>().configureEach {
        jvmTarget = "17"
        languageVersion = "1.9"
        reports {
            xml.required.set(true)
            xml.outputLocation.set(file("${projectDir}/build/reports/detekt/detekt.xml"))
            html.required.set(false)
            txt.required.set(false)
            sarif.required.set(false)
            md.required.set(false)
        }
    }

    tasks.withType<DetektCreateBaselineTask>().configureEach {
        jvmTarget = "17"
        languageVersion = "1.9"
    }
}

apply(from = "${project.rootDir}/sonar.gradle")
