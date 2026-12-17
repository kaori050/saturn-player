import java.util.zip.ZipFile
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.github.kaori050.xplayer"
    compileSdk = 37
    defaultConfig {
        applicationId = "io.github.kaori050.xplayer"
        minSdk = 29
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        targetSdk = 37
        versionCode = 3
        versionName = "0.3-beta"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    buildTypes {
        release {
            isDebuggable = false
            // Keep JNI and extractor reflection intact until a minified build passes device tests.
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}


// Nextlib's JNI bridge loads FFmpeg 9 via DT_NEEDED. FFmpegKit loads FFmpeg 8
// by its original names. Give Nextlib private, equal-length SONAMEs so that
// the ELF string table offsets, sections and page alignment stay unchanged.
abstract class IsolateNextlib : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val inputsAar: ConfigurableFileCollection
    @get:OutputFile abstract val outputAar: RegularFileProperty

    @TaskAction fun isolate() {
        val mappings = listOf("avcodec", "avformat", "avutil", "avfilter", "avdevice",
            "swscale", "swresample", "postproc").associate {
            "lib$it.so" to "libxx${it.drop(2)}.so"
        }
        // Latin-1 is a byte-for-byte mapping, including NUL and non-ASCII bytes.
        fun relocate(bytes: ByteArray): ByteArray {
            var raw = bytes.toString(Charsets.ISO_8859_1)
            for ((before, after) in mappings) {
                require(before.length == after.length)
                raw = raw.replace(before + '\u0000', after + '\u0000')
            }
            return raw.toByteArray(Charsets.ISO_8859_1).also { check(it.size == bytes.size) }
        }
        ZipFile(inputsAar.singleFile).use { input ->
            val entries = input.entries().asSequence().filterNot { it.isDirectory }.toList()
            check(entries.any { it.name.endsWith("/libavcodec.so") })
            ZipOutputStream(outputAar.get().asFile.outputStream().buffered()).use { out ->
                for (entry in entries) {
                    val native = entry.name.startsWith("jni/") && entry.name.endsWith(".so")
                    val name = entry.name.substringAfterLast('/')
                    val target = if (native && name in mappings)
                        entry.name.substringBeforeLast('/') + "/" + mappings.getValue(name) else entry.name
                    out.putNextEntry(ZipEntry(target).apply { time = 0L })
                    input.getInputStream(entry).use { stream ->
                        if (native) out.write(relocate(stream.readBytes())) else stream.copyTo(out)
                    }
                    out.closeEntry()
                }
            }
        }
    }
}

val nextlibInput by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}
val isolatedNextlib = tasks.register<IsolateNextlib>("isolateNextlib") {
    inputsAar.from(nextlibInput)
    outputAar.set(layout.buildDirectory.file("isolated/nextlib.aar"))
}

dependencies {
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("junit:junit:4.13.2")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.navigation3:navigation3-runtime:1.2.1")
    implementation("androidx.navigation3:navigation3-ui:1.2.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-guava:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.5")
    implementation("com.github.TeamNewPipe:NewPipeExtractor:v0.27.1")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")

    val media3 = "1.11.1"
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    implementation("androidx.media3:media3-datasource-okhttp:$media3")
    implementation("androidx.media3:media3-session:$media3")
    implementation("androidx.media3:media3-ui:$media3")
    // Nextlib publishes current releases under io.github on Maven Central.
    add(nextlibInput.name, "io.github.anilbeesetti:nextlib-media3ext:$media3-0.19.0@aar")
    implementation(files(isolatedNextlib.flatMap { it.outputAar }))
    implementation("dev.ffmpegkit-maintained:ffmpeg-kit-min:8.1.7")
}
