plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val homePreview = providers.gradleProperty("homePreview").orNull == "true"

android {
    namespace = "com.lexicon"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.lexicon"
        manifestPlaceholders["launcherLabel"] = "@string/app_name"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }

        // ── Native build (liblexicon-engine.so) ───────────────────────────
        // The C++ engine + JNI bridge are compiled by CMake. ABIs are
        // limited to the two that ship with modern devices plus the
        // simulator slice — emulators/arm64-v8a covers physical devices,
        // x86_64 covers the Android Studio emulator.
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
        externalNativeBuild {
            cmake {
                // C++17 with the LLVM libc++ runtime (NDK default).
                targets += listOf("lexicon-engine", "lexora_translate")
                cppFlags += listOf("-std=c++17", "-fexceptions", "-frtti")
                arguments += listOf(
                    "-DANDROID_STL=c++_shared",
                    "-DANDROID_PLATFORM=android-24"
                )
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = if (homePreview) ".debug.home" else ".debug"
            versionNameSuffix = if (homePreview) "-preview-21" else "-debug"
            if (homePreview) manifestPlaceholders["launcherLabel"] = "Lexora Preview 21"
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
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

    // ── CMake entry point for liblexicon-engine.so ───────────────────────────
    // Agp's externalNativeBuild block tells Gradle where the CMakeLists.txt
    // lives; AGP runs the NDK's cmake during assembleDebug/assembleRelease and
    // packages the resulting .so files under jniLibs/<abi>/.
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.material)

    // Bundled script-specific OCR: no image upload or model download at runtime.
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")
    implementation("com.google.mlkit:text-recognition-devanagari:16.0.1")
    implementation("com.google.mlkit:text-recognition-japanese:16.0.1")
    implementation("com.google.mlkit:text-recognition-korean:16.0.1")
    // Bundled language identification; no model download or network permission.
    implementation("com.google.mlkit:language-id:17.0.6")

    debugImplementation(libs.androidx.ui.tooling)

    // Native dictionary contract regressions run under testReleaseUnitTest.
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test:runner:1.5.2")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

abstract class WriteLibraryIndex : DefaultTask() {
    @get:Input abstract val coordinates: ListProperty<String>
    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction fun writeIndex() {
        outputDir.file("lexora-libraries.txt").get().asFile.apply {
            parentFile.mkdirs()
            writeText(coordinates.get().joinToString("\n"))
        }
    }
}

androidComponents.onVariants { variant ->
    val names = variant.runtimeConfiguration.incoming.artifacts.resolvedArtifacts.map { artifacts ->
        artifacts.mapNotNull {
            val module = it.id.componentIdentifier as? org.gradle.api.artifacts.component.ModuleComponentIdentifier
            module?.let { id -> "${id.group}:${id.module}:${id.version}" }
        }.distinct().sorted()
    }
    val writer = tasks.register<WriteLibraryIndex>("write${variant.name.replaceFirstChar { it.uppercaseChar() }}LibraryIndex") {
        coordinates.set(names)
    }
    variant.sources.assets?.addGeneratedSourceDirectory(writer, WriteLibraryIndex::outputDir)
}
