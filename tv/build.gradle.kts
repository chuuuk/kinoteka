import com.android.build.api.artifact.SingleArtifact
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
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

fun extractJsonString(raw: String, key: String): String {
    val match = Regex(""""$key"\s*:\s*"([^"]+)"""").find(raw)
    return match?.groupValues?.getOrNull(1)?.trim().orEmpty()
}

val googleServicesFile = listOf(
    rootProject.file("google-services.json"),
    rootProject.file("app/google-services.json"),
    file("google-services.json")
).firstOrNull { it.exists() }
val googleServicesRaw = googleServicesFile?.readText().orEmpty()

fun firebaseProp(propKey: String, jsonKey: String): String {
    val fromProps = (localProps.getProperty(propKey) ?: System.getenv(propKey) ?: "").trim()
    val resolved = fromProps.ifBlank { extractJsonString(googleServicesRaw, jsonKey) }
    return resolved.replace("\"", "\\\"")
}

fun signingProp(key: String): String =
    (signingProps.getProperty(key) ?: System.getenv(key) ?: "").trim()

android {
    namespace = "com.kinoteka.tv"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.kinoteka.tv"
        minSdk = 24
        targetSdk = 34
        versionCode = 44
        versionName = "1.3.3"

        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${firebaseProp("FIREBASE_PROJECT_ID", "project_id")}\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"${firebaseProp("FIREBASE_API_KEY", "current_key")}\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"${firebaseProp("FIREBASE_APP_ID", "mobilesdk_app_id")}\"")
        buildConfigField("String", "FIREBASE_STORAGE_BUCKET", "\"${firebaseProp("FIREBASE_STORAGE_BUCKET", "storage_bucket")}\"")
        buildConfigField("String", "APP_VERSION_NAME", "\"$versionName\"")
    }

    val releaseKeystorePath = signingProp("KEYSTORE_FILE").ifBlank { "kinoteka-release.jks" }
    val releaseKeystoreFile = listOf(
        file(releaseKeystorePath),
        rootProject.file("app/$releaseKeystorePath"),
        rootProject.file(releaseKeystorePath)
    ).firstOrNull { it.exists() }
    val releaseStorePassword = signingProp("KEYSTORE_PASSWORD")
    val releaseKeyAlias = signingProp("KEY_ALIAS")
    val releaseKeyPassword = signingProp("KEY_PASSWORD")
    val hasReleaseSigning = releaseKeystoreFile != null &&
        releaseStorePassword.isNotBlank() &&
        releaseKeyAlias.isNotBlank() &&
        releaseKeyPassword.isNotBlank()

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseKeystoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                signingConfig = signingConfigs.getByName("debug")
            }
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
            outputs.file(exportApkDir.file("kinoteka-tv-$appVersionName.apk"))
            doLast {
                val builtArtifacts = builtArtifactsLoader.load(apkDirProvider.get())
                    ?: error("Could not locate built TV APK for variant ${variant.name}")
                val builtApk = File(builtArtifacts.elements.first().outputFile)
                val targetDir = exportApkDir.asFile
                if (!targetDir.exists()) {
                    targetDir.mkdirs()
                }
                val targetFile = File(targetDir, "kinoteka-tv-$appVersionName.apk")
                builtApk.copyTo(targetFile, overwrite = true)
                logger.lifecycle("Kinoteka TV APK exported to: ${targetFile.absolutePath}")
            }
        }

        tasks.matching { it.name == "assemble$variantCap" }.configureEach {
            finalizedBy(exportTask)
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
}
