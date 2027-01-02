import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val rawVersionName = (findProperty("voicepadVersionName") as? String)
    ?.trim()
    ?.removePrefix("v")
    ?.takeIf { it.isNotEmpty() }
    ?: "1.9.0"

fun parseVersionCode(versionName: String): Int {
    val core = versionName.substringBefore("-").substringBefore("+")
    val parts = core.split(".")
    val major = parts.getOrNull(0)?.toIntOrNull() ?: return 10000
    val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
    val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
    if (major < 0 || minor < 0 || patch < 0) return 10000
    val code = major * 10000 + minor * 100 + patch
    return if (code > 0) code else 10000
}

fun signingProp(name: String): String? =
    (findProperty(name) as? String)?.takeIf { it.isNotBlank() }
        ?: System.getenv(name)?.takeIf { it.isNotBlank() }

val keystoreFilePath = signingProp("KEYSTORE_FILE")
val keystorePassword = signingProp("KEYSTORE_PASSWORD")
val keyAliasProp = signingProp("KEY_ALIAS")
val keyPasswordProp = signingProp("KEY_PASSWORD")
val releaseKeystoreFile = keystoreFilePath?.let { file(it) }
val hasReleaseSigning = releaseKeystoreFile != null &&
    releaseKeystoreFile.exists() &&
    keystorePassword != null &&
    keyAliasProp != null &&
    keyPasswordProp != null

android {
    namespace = "com.voicepad.app"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.voicepad.app"
        minSdk = 29
        targetSdk = 36
        versionCode = parseVersionCode(rawVersionName)
        versionName = rawVersionName

        ndk {
            abiFilters += listOf("arm64-v8a")
        }

        buildConfigField("String", "GITHUB_OWNER", "\"austin12363\"")
        buildConfigField("String", "GITHUB_REPO", "\"VoicePad\"")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseKeystoreFile
                storePassword = keystorePassword
                keyAlias = keyAliasProp
                keyPassword = keyPasswordProp
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
                "/META-INF/DEPENDENCIES",
            )
        }
        jniLibs {
            useLegacyPackaging = false
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "-opt-in=androidx.compose.animation.ExperimentalSharedTransitionApi",
            "-opt-in=dev.chrisbanes.haze.ExperimentalHazeApi",
        )
    }
}

val sherpaOnnxAarUrl =
    "https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/sherpa-onnx-static-link-onnxruntime-2.0.4.aar"
val sherpaOnnxAarFile = layout.projectDirectory
    .file("libs/sherpa-onnx-static-link-onnxruntime-2.0.4.aar")
    .asFile
val sherpaOnnxAarExpectedSize = 42076452L
val sherpaOnnxAarExpectedSha256 =
    "0a8a733aeec4da28f0a22375606ee1c7d8b9c7125babd707a9a0d4e3a3975087"

fun computeSha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().buffered(64 * 1024).use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

val downloadSherpaOnnxAar by tasks.registering {
    group = "setup"
    description = "Downloads and verifies sherpa-onnx-static-link-onnxruntime-2.0.4.aar"
    outputs.file(sherpaOnnxAarFile)
    outputs.upToDateWhen {
        sherpaOnnxAarFile.isFile &&
            sherpaOnnxAarFile.length() == sherpaOnnxAarExpectedSize &&
            computeSha256(sherpaOnnxAarFile) == sherpaOnnxAarExpectedSha256
    }

    doLast {
        if (
            sherpaOnnxAarFile.isFile &&
            sherpaOnnxAarFile.length() == sherpaOnnxAarExpectedSize &&
            computeSha256(sherpaOnnxAarFile) == sherpaOnnxAarExpectedSha256
        ) {
            logger.lifecycle("Verified existing ${sherpaOnnxAarFile.name}")
            return@doLast
        }

        sherpaOnnxAarFile.parentFile.mkdirs()
        val partFile = File(sherpaOnnxAarFile.parentFile, "${sherpaOnnxAarFile.name}.part")
        if (partFile.exists()) {
            partFile.delete()
        }

        try {
            var currentUrl = sherpaOnnxAarUrl
            val connection: HttpURLConnection
            var redirects = 0
            while (true) {
                val conn = (URI(currentUrl).toURL().openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 30_000
                    readTimeout = 120_000
                    setRequestProperty("User-Agent", "VoicePad-Gradle")
                }
                val code = conn.responseCode
                if (code in setOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location")
                        ?: error("HTTP $code redirect without Location header from $currentUrl")
                    conn.disconnect()
                    redirects++
                    if (redirects > 10) {
                        error("Too many HTTP redirects while downloading $sherpaOnnxAarUrl")
                    }
                    currentUrl = URI(currentUrl).resolve(location).toString()
                    continue
                }
                if (code != HttpURLConnection.HTTP_OK) {
                    conn.disconnect()
                    error("Failed to download $sherpaOnnxAarUrl (HTTP $code from $currentUrl)")
                }
                connection = conn
                break
            }

            logger.lifecycle("Downloading $sherpaOnnxAarUrl ...")
            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L
            try {
                connection.inputStream.buffered(64 * 1024).use { input ->
                    partFile.outputStream().buffered(64 * 1024).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            totalBytes += read
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }

            if (totalBytes != sherpaOnnxAarExpectedSize) {
                error(
                    "Size mismatch for ${sherpaOnnxAarFile.name}: " +
                        "expected $sherpaOnnxAarExpectedSize bytes, got $totalBytes bytes",
                )
            }

            val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
            if (actualSha256 != sherpaOnnxAarExpectedSha256) {
                error(
                    "SHA-256 mismatch for ${sherpaOnnxAarFile.name}: " +
                        "expected $sherpaOnnxAarExpectedSha256, got $actualSha256",
                )
            }

            try {
                Files.move(
                    partFile.toPath(),
                    sherpaOnnxAarFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(
                    partFile.toPath(),
                    sherpaOnnxAarFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
            logger.lifecycle("Downloaded and verified ${sherpaOnnxAarFile.name} ($totalBytes bytes)")
        } catch (t: Throwable) {
            if (partFile.exists()) {
                partFile.delete()
            }
            throw t
        }
    }
}

tasks.named("preBuild") {
    dependsOn(downloadSherpaOnnxAar)
}

val jump3rJarUrls = listOf(
    "https://repo1.maven.org/maven2/de/sciss/jump3r/1.0.5/jump3r-1.0.5.jar",
    "https://maven.aliyun.com/repository/public/de/sciss/jump3r/1.0.5/jump3r-1.0.5.jar",
    "https://repo.huaweicloud.com/repository/maven/de/sciss/jump3r/1.0.5/jump3r-1.0.5.jar",
)
val jump3rJarFile = layout.projectDirectory
    .file("libs/jump3r-1.0.5.jar")
    .asFile
val jump3rJarExpectedSize = 353082L
val jump3rJarExpectedSha256 =
    "89a5894eee514f9e86a61f01d59b2665af6eddcc25b01accc86514bae16f0054"

val downloadJump3rJar by tasks.registering {
    group = "setup"
    description = "Downloads and verifies jump3r-1.0.5.jar (pure-Java LAME MP3 encoder)"
    outputs.file(jump3rJarFile)
    outputs.upToDateWhen {
        jump3rJarFile.isFile &&
            jump3rJarFile.length() == jump3rJarExpectedSize &&
            computeSha256(jump3rJarFile) == jump3rJarExpectedSha256
    }

    doLast {
        if (
            jump3rJarFile.isFile &&
            jump3rJarFile.length() == jump3rJarExpectedSize &&
            computeSha256(jump3rJarFile) == jump3rJarExpectedSha256
        ) {
            logger.lifecycle("Verified existing ${jump3rJarFile.name}")
            return@doLast
        }

        jump3rJarFile.parentFile.mkdirs()
        val partFile = File(jump3rJarFile.parentFile, "${jump3rJarFile.name}.part")
        var lastError: Throwable? = null

        for (candidateUrl in jump3rJarUrls) {
            if (partFile.exists()) {
                partFile.delete()
            }
            try {
                var currentUrl = candidateUrl
                val connection: HttpURLConnection
                var redirects = 0
                while (true) {
                    val conn = (URI(currentUrl).toURL().openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = false
                        connectTimeout = 20_000
                        readTimeout = 60_000
                        setRequestProperty("User-Agent", "VoicePad-Gradle")
                    }
                    val code = conn.responseCode
                    if (code in setOf(301, 302, 303, 307, 308)) {
                        val location = conn.getHeaderField("Location")
                            ?: error("HTTP $code redirect without Location header from $currentUrl")
                        conn.disconnect()
                        redirects++
                        if (redirects > 10) {
                            error("Too many HTTP redirects while downloading $candidateUrl")
                        }
                        currentUrl = URI(currentUrl).resolve(location).toString()
                        continue
                    }
                    if (code != HttpURLConnection.HTTP_OK) {
                        conn.disconnect()
                        error("HTTP $code from $currentUrl")
                    }
                    connection = conn
                    break
                }

                logger.lifecycle("Downloading $candidateUrl ...")
                val digest = MessageDigest.getInstance("SHA-256")
                var totalBytes = 0L
                try {
                    connection.inputStream.buffered(64 * 1024).use { input ->
                        partFile.outputStream().buffered(64 * 1024).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                                totalBytes += read
                            }
                        }
                    }
                } finally {
                    connection.disconnect()
                }

                if (totalBytes != jump3rJarExpectedSize) {
                    error(
                        "Size mismatch for ${jump3rJarFile.name} from $candidateUrl: " +
                            "expected $jump3rJarExpectedSize bytes, got $totalBytes bytes",
                    )
                }

                val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                if (actualSha256 != jump3rJarExpectedSha256) {
                    error(
                        "SHA-256 mismatch for ${jump3rJarFile.name} from $candidateUrl: " +
                            "expected $jump3rJarExpectedSha256, got $actualSha256",
                    )
                }

                try {
                    Files.move(
                        partFile.toPath(),
                        jump3rJarFile.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE,
                    )
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(
                        partFile.toPath(),
                        jump3rJarFile.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                }
                logger.lifecycle("Downloaded and verified ${jump3rJarFile.name} ($totalBytes bytes)")
                return@doLast
            } catch (t: Throwable) {
                if (partFile.exists()) {
                    partFile.delete()
                }
                logger.warn("Failed fetching ${jump3rJarFile.name} from $candidateUrl: ${t.message}")
                lastError = t
            }
        }

        throw IllegalStateException(
            "Unable to download verified ${jump3rJarFile.name} from any configured mirror",
            lastError,
        )
    }
}

tasks.named("preBuild") {
    dependsOn(downloadJump3rJar)
}

val llamaAndroidAarUrl =
    "https://github.com/ffmpegkit-maintained/llama-android/releases/download/v0.1.1/library-release.aar"
val llamaAndroidAarFile = layout.projectDirectory
    .file("libs/llama-android-0.1.1.aar")
    .asFile
val llamaAndroidAarExpectedSize = 2062204L
val llamaAndroidAarExpectedSha256 =
    "fdccf04c77de470004d7e54679bb918074ee9dbf31ea75af8c014d19c31e7501"

val downloadLlamaAndroidAar by tasks.registering {
    group = "setup"
    description = "Downloads and verifies llama-android-0.1.1.aar (prebuilt llama.cpp Android runtime)"
    outputs.file(llamaAndroidAarFile)
    outputs.upToDateWhen {
        llamaAndroidAarFile.isFile &&
            llamaAndroidAarFile.length() == llamaAndroidAarExpectedSize &&
            computeSha256(llamaAndroidAarFile) == llamaAndroidAarExpectedSha256
    }

    doLast {
        if (
            llamaAndroidAarFile.isFile &&
            llamaAndroidAarFile.length() == llamaAndroidAarExpectedSize &&
            computeSha256(llamaAndroidAarFile) == llamaAndroidAarExpectedSha256
        ) {
            logger.lifecycle("Verified existing ${llamaAndroidAarFile.name}")
            return@doLast
        }

        llamaAndroidAarFile.parentFile.mkdirs()
        val partFile = File(llamaAndroidAarFile.parentFile, "${llamaAndroidAarFile.name}.part")
        if (partFile.exists()) {
            partFile.delete()
        }

        try {
            var currentUrl = llamaAndroidAarUrl
            val connection: HttpURLConnection
            var redirects = 0
            while (true) {
                val conn = (URI(currentUrl).toURL().openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 30_000
                    readTimeout = 120_000
                    setRequestProperty("User-Agent", "VoicePad-Gradle")
                }
                val code = conn.responseCode
                if (code in setOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location")
                        ?: error("HTTP $code redirect without Location header from $currentUrl")
                    conn.disconnect()
                    redirects++
                    if (redirects > 10) {
                        error("Too many HTTP redirects while downloading $llamaAndroidAarUrl")
                    }
                    currentUrl = URI(currentUrl).resolve(location).toString()
                    continue
                }
                if (code != HttpURLConnection.HTTP_OK) {
                    conn.disconnect()
                    error("Failed to download $llamaAndroidAarUrl (HTTP $code from $currentUrl)")
                }
                connection = conn
                break
            }

            logger.lifecycle("Downloading $llamaAndroidAarUrl ...")
            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L
            try {
                connection.inputStream.buffered(64 * 1024).use { input ->
                    partFile.outputStream().buffered(64 * 1024).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            totalBytes += read
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }

            if (totalBytes != llamaAndroidAarExpectedSize) {
                error(
                    "Size mismatch for ${llamaAndroidAarFile.name}: " +
                        "expected $llamaAndroidAarExpectedSize bytes, got $totalBytes bytes",
                )
            }

            val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
            if (actualSha256 != llamaAndroidAarExpectedSha256) {
                error(
                    "SHA-256 mismatch for ${llamaAndroidAarFile.name}: " +
                        "expected $llamaAndroidAarExpectedSha256, got $actualSha256",
                )
            }

            try {
                Files.move(
                    partFile.toPath(),
                    llamaAndroidAarFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(
                    partFile.toPath(),
                    llamaAndroidAarFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
            logger.lifecycle("Downloaded and verified ${llamaAndroidAarFile.name} ($totalBytes bytes)")
        } catch (t: Throwable) {
            if (partFile.exists()) {
                partFile.delete()
            }
            throw t
        }
    }
}

val sileroVadOnnxUrl =
    "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.int8.onnx"
val sileroVadOnnxFile = layout.projectDirectory
    .file("src/main/assets/silero_vad.int8.onnx")
    .asFile
val sileroVadOnnxExpectedSize = 212860L
val sileroVadOnnxExpectedSha256 =
    "c36d490aff5ab924ca6c7aeec4d8f6bd3d22db6fa17611b9c5b17eae58ac3a20"

val downloadSileroVadOnnx by tasks.registering {
    group = "setup"
    description = "Downloads and verifies silero_vad.int8.onnx (neural VAD model for speech alignment)"
    outputs.file(sileroVadOnnxFile)
    outputs.upToDateWhen {
        sileroVadOnnxFile.isFile &&
            sileroVadOnnxFile.length() == sileroVadOnnxExpectedSize &&
            computeSha256(sileroVadOnnxFile) == sileroVadOnnxExpectedSha256
    }

    doLast {
        if (
            sileroVadOnnxFile.isFile &&
            sileroVadOnnxFile.length() == sileroVadOnnxExpectedSize &&
            computeSha256(sileroVadOnnxFile) == sileroVadOnnxExpectedSha256
        ) {
            logger.lifecycle("Verified existing ${sileroVadOnnxFile.name}")
            return@doLast
        }

        sileroVadOnnxFile.parentFile.mkdirs()
        val partFile = File(sileroVadOnnxFile.parentFile, "${sileroVadOnnxFile.name}.part")
        if (partFile.exists()) {
            partFile.delete()
        }

        try {
            var currentUrl = sileroVadOnnxUrl
            val connection: HttpURLConnection
            var redirects = 0
            while (true) {
                val conn = (URI(currentUrl).toURL().openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 30_000
                    readTimeout = 120_000
                    setRequestProperty("User-Agent", "VoicePad-Gradle")
                }
                val code = conn.responseCode
                if (code in setOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location")
                        ?: error("HTTP $code redirect without Location header from $currentUrl")
                    conn.disconnect()
                    redirects++
                    if (redirects > 10) {
                        error("Too many HTTP redirects while downloading $sileroVadOnnxUrl")
                    }
                    currentUrl = URI(currentUrl).resolve(location).toString()
                    continue
                }
                if (code != HttpURLConnection.HTTP_OK) {
                    conn.disconnect()
                    error("Failed to download $sileroVadOnnxUrl (HTTP $code from $currentUrl)")
                }
                connection = conn
                break
            }

            logger.lifecycle("Downloading $sileroVadOnnxUrl ...")
            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L
            try {
                connection.inputStream.buffered(64 * 1024).use { input ->
                    partFile.outputStream().buffered(64 * 1024).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            totalBytes += read
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }

            if (totalBytes != sileroVadOnnxExpectedSize) {
                error(
                    "Size mismatch for ${sileroVadOnnxFile.name}: " +
                        "expected $sileroVadOnnxExpectedSize bytes, got $totalBytes bytes",
                )
            }

            val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
            if (actualSha256 != sileroVadOnnxExpectedSha256) {
                error(
                    "SHA-256 mismatch for ${sileroVadOnnxFile.name}: " +
                        "expected $sileroVadOnnxExpectedSha256, got $actualSha256",
                )
            }

            try {
                Files.move(
                    partFile.toPath(),
                    sileroVadOnnxFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(
                    partFile.toPath(),
                    sileroVadOnnxFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
            logger.lifecycle("Downloaded and verified ${sileroVadOnnxFile.name} ($totalBytes bytes)")
        } catch (t: Throwable) {
            if (partFile.exists()) {
                partFile.delete()
            }
            throw t
        }
    }
}

tasks.named("preBuild") {
    dependsOn(downloadLlamaAndroidAar)
    dependsOn(downloadSileroVadOnnx)
}

dependencies {
    implementation(files("libs/sherpa-onnx-static-link-onnxruntime-2.0.4.aar"))
    implementation(files("libs/jump3r-1.0.5.jar"))
    implementation(files("libs/llama-android-0.1.1.aar"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.haze)
    implementation(libs.haze.glass)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.common)

    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.work.testing)
}
