import com.android.build.api.dsl.AgpTestSuiteInputParameters
import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt.gradle)
    alias(libs.plugins.ksp)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.baselineprofile)
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties()

if (keystorePropertiesFile.exists()) {
    keystoreProperties.load(FileInputStream(keystorePropertiesFile))
}

android {
    namespace = "com.ivzb.urgat"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.ivzb.urgat"
        minSdk = 26
        targetSdk = 37
        versionCode = 26_11_24
        versionName = "26.11.24"

        testInstrumentationRunner = "com.ivzb.urgat.HiltTestRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        // screenshot tests
        testInstrumentationRunnerArguments["useTestStorageService"] = "true"
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = file(keystoreProperties["storeFile"] as String)
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = keystoreProperties["keyPassword"] as String
                storePassword = keystoreProperties["storePassword"] as String
            }
        }
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }

            isDebuggable = false

            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }

        debug {
            applicationIdSuffix = ".debug"
            isMinifyEnabled = false
        }

        // Declared here so the baselineprofile plugin doesn't copy release's R8 optimization into it, which would
        // record the baseline profile with obfuscated class names.
        create("nonMinifiedRelease")

        // Release build with Compose composition tracing, for profiling composables with Perfetto. Kept out of the
        // production release because runtime-tracing adds an exported receiver that any app can use to start tracing.
        create("profiling") {
            initWith(getByName("release"))
            isProfileable = true
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        aidl = false
        buildConfig = true
        shaders = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        warningsAsErrors = true
    }

    testOptions {
        customSuites {
            // Journeys (src/journeysTest/*.journey.xml) run from Android Studio as an AGP test suite.
            create("journeysTest") {
                assets {}
                targetVariants += "debug"
                targets { create("default") }
                useJunitEngine {
                    inputs += AgpTestSuiteInputParameters.TESTED_APKS
                    includeEngines += "journeys-test-engine"
                    enginesDependencies.add(libs.journeys.junit.engine)
                    enginesDependencies.add(libs.junit.platform.launcher)
                }
            }
        }
    }

    sourceSets {
        // Adds exported schema location as test app assets.
        getByName("androidTest").assets.directories.add("$projectDir/schemas")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// The baseline profile generator and benchmarks seed sample data through SeedSampleDataReceiver, which is only added to
// the build types created by the baselineprofile plugin (not to the production release build).
val sampleDataBuildTypes = setOf("nonMinifiedRelease", "benchmarkRelease")

androidComponents {
    onVariants { variant ->
        if (variant.buildType in sampleDataBuildTypes) {
            variant.sources.java?.addStaticSourceDirectory("src/sampleData/java")
            variant.sources.manifests.addStaticManifestFile("src/sampleData/AndroidManifest.xml")
        }
    }
}

dependencies {

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    // Core Android dependencies
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    // Hilt Dependency Injection
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    // Hilt and instrumented tests.
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.android.compiler)
    // Hilt and Robolectric tests.
    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.android.compiler)

    // Arch Components
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)

    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    androidTestImplementation(libs.androidx.room.testing)

    // Data store
    implementation(libs.androidx.datastore.preferences)

    // Compose
    implementation(libs.androidx.compose.ui)
    "profilingImplementation"(libs.androidx.compose.runtime.tracing)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.ui.text.google.fonts)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.compose.material3.adaptive.layout)
    implementation(libs.androidx.compose.material3.adaptive.navigation)

    // Json Serialization
    implementation(libs.kotlinx.serialization.json)

    // Glance App Widgets
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.glance.preview)
    debugImplementation(libs.androidx.glance.appwidget.preview)

    // In-App Updates
    implementation(libs.play.app.update)
    implementation(libs.play.app.update.ktx)
    implementation(libs.kotlinx.coroutines.play.services)

    // WorkManager
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // Networking
    implementation(libs.okhttp)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converterKotlinxSerialization)

    // Tooling
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Instrumented tests
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Local tests: jUnit, coroutines, Android runner
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(kotlin("test"))
    testImplementation(libs.mockk)

    // Instrumented tests: jUnit rules and runners
    androidTestImplementation(libs.junit.ktx)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)

    // Espresso
    androidTestImplementation(libs.androidx.espresso.core)

    // Screenshot tests
    androidTestUtil(libs.androidx.test.services)

    // Baseline profile
    implementation(libs.androidx.profileinstaller)
    "baselineProfile"(project(":baselineprofile"))
}

// Hilt's processors bundle a kotlin-metadata-jvm that can't read metadata from newer Kotlin compilers, so align it
// with the Kotlin version until Hilt catches up.
// NOTE: Workaround for Hilt 2.60.1 + Kotlin 2.5.0 ("Provided Metadata instance has version 2.5.0, while maximum
// supported version is 2.4.0"). TODO: remove once Hilt ships with a kotlin-metadata-jvm that supports Kotlin 2.5.0
// (tracked in TODO.md).
// See https://github.com/google/dagger/issues/5190
configurations.configureEach {
    resolutionStrategy {
        force(libs.kotlin.metadata.jvm)
    }
}

kotlin {
    compilerOptions {
        extraWarnings.set(true)
        allWarningsAsErrors.set(true)
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

tasks {
    withType<Test> {
        // always re-run tests
        outputs.upToDateWhen { false }

        // tests are still running very fast
        // adding more cores is adding unnecessary JVM startup overhead
        maxParallelForks = 1 // Runtime.getRuntime().availableProcessors()
        forkEvery = 0

        // print tests executing time
        addTestListener(object : TestListener {
            override fun beforeSuite(suite: TestDescriptor) {}
            override fun beforeTest(testDescriptor: TestDescriptor) {}
            override fun afterTest(testDescriptor: TestDescriptor, result: TestResult) {}
            override fun afterSuite(suite: TestDescriptor, result: TestResult) {
                if (suite.parent == null) {
                    val timeMs = result.endTime - result.startTime
                    println("✅ Tests executed in $timeMs ms")
                }
            }
        })
    }

    // Room's generated *_Impl.kt files trigger extraWarnings that can't be fixed at the source,
    // so suppress them in the generated files only.
    configureEach {
        if (name.startsWith("ksp") && name.endsWith("Kotlin")) {
            val roomGeneratedFiles = outputs.files.asFileTree.matching { include("**/*_Impl.kt") }

            doLast {
                val suppress = "@file:Suppress(\"CAN_BE_VAL\", \"REDUNDANT_VISIBILITY_MODIFIER\")"

                roomGeneratedFiles.forEach { file ->
                    val content = file.readText()

                    if (!content.startsWith(suppress)) {
                        file.writeText("$suppress\n\n$content")
                    }
                }
            }
        }
    }
}
