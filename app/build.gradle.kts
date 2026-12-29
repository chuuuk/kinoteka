import com.android.build.api.artifact.SingleArtifact
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

val signingProps = Properties().apply {
    listOf("keystore.properties", "signing.properties", "local.properties").forEach { name ->
        val file = rootProject.file(name)
        if (file.exists()) {
            file.inputStream().use { load(it) }
        }
    }
}

fun localProp(key: String, default: String = ""): String =
    (localProps.getProperty(key) ?: System.getenv(key) ?: default).replace("\"", "\\\"")

fun signingProp(key: String): String =
    (signingProps.getProperty(key) ?: System.getenv(key) ?: "").trim()

val isReleaseBuildRequested = gradle.startParameter.taskNames.any { taskName ->
    val normalized = taskName.substringAfterLast(':')
    normalized.contains("Release", ignoreCase = true) ||
        normalized == "build" || normalized == "assemble" || normalized == "bundle"
}

android {
    namespace = "ua.kinoteka.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "ua.kinoteka.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 81
        versionName = "1.5.8"

        buildConfigField("String", "DEFAULT_TMDB_API_KEY", "\"${localProp("TMDB_API_KEY")}\"")
        buildConfigField("String", "DEFAULT_OMDB_API_KEY", "\"${localProp("OMDB_API_KEY")}\"")
        buildConfigField("String", "DEFAULT_GEMINI_API_KEY", "\"${localProp("GEMINI_API_KEY")}\"")
        buildConfigField("String", "ADMIN_EMAIL", "\"${localProp("ADMIN_EMAIL")}\"")
        buildConfigField("String", "APP_VERSION_NAME", "\"$versionName\"")
    }

    val releaseKeystorePath = signingProp("KEYSTORE_FILE").ifBlank { "kinoteka-release.jks" }
    val releaseKeystoreFile = rootProject.file(releaseKeystorePath).takeIf { it.exists() }
        ?: file(releaseKeystorePath)
    val releaseStorePassword = signingProp("KEYSTORE_PASSWORD").ifBlank { signingProp("STORE_PASSWORD") }
    val releaseKeyAlias = signingProp("KEY_ALIAS")
    val releaseKeyPassword = signingProp("KEY_PASSWORD")

    if (isReleaseBuildRequested && (!releaseKeystoreFile.exists() || releaseStorePassword.isBlank() || releaseKeyAlias.isBlank() || releaseKeyPassword.isBlank())) {
        throw GradleException("Release signing configuration is incomplete or keystore file '${releaseKeystoreFile.absolutePath}' does not exist! Build failed strictly to prevent debug signing fallback.")
    }

    signingConfigs {
        create("release") {
            storeFile = releaseKeystoreFile
            storePassword = releaseStorePassword
            keyAlias = releaseKeyAlias
            keyPassword = releaseKeyPassword
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

androidComponents {
    onVariants { variant ->
        val appVersionName = android.defaultConfig.versionName ?: "0.0.1"
        val variantCap = variant.name.replaceFirstChar { it.uppercaseChar() }
        val apkDirProvider = variant.artifacts.get(SingleArtifact.APK)
        val builtArtifactsLoader = variant.artifacts.getBuiltArtifactsLoader()
        val exportApkDir = rootProject.layout.projectDirectory.dir("apk")

        val exportTask = tasks.register("export${variantCap}Apk") {
            inputs.files(apkDirProvider)
            outputs.file(exportApkDir.file("kinoteka-$appVersionName.apk"))
            doLast {
                val builtArtifacts = builtArtifactsLoader.load(apkDirProvider.get())
                    ?: error("Could not locate built APK for variant ${variant.name}")
                val builtApk = File(builtArtifacts.elements.first().outputFile)
                val targetDir = exportApkDir.asFile
                if (!targetDir.exists()) {
                    targetDir.mkdirs()
                }
                val targetFile = File(targetDir, "kinoteka-$appVersionName.apk")
                builtApk.copyTo(targetFile, overwrite = true)
                logger.lifecycle("Kinoteka APK exported to: ${targetFile.absolutePath}")
            }
        }

        tasks.matching { it.name == "assemble$variantCap" }.configureEach {
            finalizedBy(exportTask)
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)

    implementation(libs.coil.compose)
    implementation(libs.okhttp)
    implementation(libs.jsoup)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

implementation(platform(libs.firebase.bom))
implementation(libs.firebase.auth)
implementation(libs.firebase.firestore)
implementation(libs.androidx.work.runtime.ktx)

testImplementation(libs.junit)
testImplementation(libs.kotlin.test)
testImplementation(libs.kotlin.test.junit)
}
