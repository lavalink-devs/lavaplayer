import com.vanniktech.maven.publish.JavaLibrary
import com.vanniktech.maven.publish.JavadocJar
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.util.Properties

plugins {
    `java-library`
    alias(libs.plugins.maven.publish.base)
}

base {
    archivesName.set("lavaplayer-natives")
}

mavenPublishing {
    configure(JavaLibrary(JavadocJar.Javadoc()))
}

// Native binaries are built by .github/workflows/build-natives.yml and downloaded into
// src/main/resources/natives before publishing. Local & JitPack builds without them
// bundle the natives of the last release instead, so lavaplayer still works.
val builtNativesDir = file("src/main/resources/natives")
val hasBuiltNatives = builtNativesDir.isDirectory
val requiredTargets = listOf(
    "darwin", "darwin-aarch64", "darwin-x86-64",
    "linux-aarch32", "linux-aarch64", "linux-arm", "linux-armhf", "linux-x86", "linux-x86-64",
    "linux-musl-aarch64", "linux-musl-x86-64",
    "linux-bionic-aarch64",
    "win-aarch64", "win-x86", "win-x86-64",
)

val fallbackNatives: Configuration by configurations.creating {
    isTransitive = false
}

dependencies {
    fallbackNatives(libs.lavaplayer.natives.fallback)
}

if (!hasBuiltNatives) {
    val fallbackVersion = libs.lavaplayer.natives.fallback.get().version
    logger.lifecycle("No natives in $builtNativesDir, bundling lavaplayer-natives $fallbackVersion instead")
    tasks.processResources {
        from(provider { zipTree(fallbackNatives.singleFile) }) {
            include("natives/**")
        }
    }
}

// Never publish a natives jar that is empty or misses a platform
tasks.withType<PublishToMavenRepository>().configureEach {
    doFirst {
        val missing = requiredTargets.filter { builtNativesDir.resolve(it).listFiles().isNullOrEmpty() }
        if (missing.isNotEmpty()) {
            throw GradleException("Refusing to publish lavaplayer-natives, missing natives for: $missing")
        }
    }
}

val versionProps = Properties().apply {
    file("$projectDir/versions.properties").inputStream().use { load(it) }
}

val opusVersion = versionProps["opus"] as String
val mpg123Version = versionProps["mpg123"] as String
val oggVersion = versionProps["ogg"] as String
val vorbisVersion = versionProps["vorbis"] as String
val sampleRateVersion = versionProps["samplerate"] as String
val fdkAacVersion = versionProps["fdkaac"] as String

// Source servers fail now and then (TLS handshakes, timeouts), so retry before failing the build
fun downloadFile(url: String, dest: String, attempts: Int = 3) {
    val destFile = file(dest)
    destFile.parentFile.mkdirs()
    for (attempt in 1..attempts) {
        try {
            val connection = URI(url).toURL().openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = true
            connection.connectTimeout = 30_000
            connection.readTimeout = 60_000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("HTTP ${connection.responseCode}")
            }
            connection.inputStream.use { input -> destFile.outputStream().use { input.copyTo(it) } }
            return
        } catch (e: IOException) {
            if (attempt == attempts) throw GradleException("Failed to download $url", e)
            logger.warn("Failed to download $url (attempt $attempt of $attempts): $e")
            Thread.sleep(attempt * 10_000L)
        }
    }
}

fun moveDir(from: String, to: String) {
    if (!file(from).renameTo(file(to))) {
        throw GradleException("Failed to move $from to $to")
    }
}

tasks.register("load") {
    doLast {
        if (!file("$projectDir/samplerate/src").exists()) {
            // Source archive as zip: Gradle unpacks it itself, unlike .tar.xz which needs an external xz
            val downloadPath = "${layout.buildDirectory.get()}/tmp/libsamplerate-$sampleRateVersion.zip"
            val unpackPath = "${layout.buildDirectory.get()}/tmp"

            downloadFile(
                "https://github.com/libsndfile/libsamplerate/archive/refs/tags/$sampleRateVersion.zip",
                downloadPath
            )

            copy {
                from(zipTree(file(downloadPath)))
                into(unpackPath)
            }

            copy {
                from("$unpackPath/libsamplerate-$sampleRateVersion/src")
                into("$projectDir/samplerate/src")
            }

            copy {
                from("$unpackPath/libsamplerate-$sampleRateVersion/include")
                into("$projectDir/samplerate/include")
            }
        }

        if (!file("$projectDir/fdk-aac/libAACdec").exists()) {
            val downloadPath = "${layout.buildDirectory.get()}/tmp/fdk-aac-v$fdkAacVersion.zip"
            val unpackPath = "${layout.buildDirectory.get()}"

            downloadFile(
                "https://github.com/mstorsjo/fdk-aac/archive/v$fdkAacVersion.zip",
                downloadPath
            )

            copy {
                from(zipTree(file(downloadPath)))
                into(unpackPath)
            }

            // fdk-aac keeps its libraries in cpp/ since 3.0.0
            copy {
                from("$unpackPath/fdk-aac-$fdkAacVersion/cpp")
                into("$projectDir/fdk-aac")
            }
        }

        if (!file("$projectDir/vorbis/libogg").exists()) {
            val downloadPath = "${layout.buildDirectory.get()}/tmp/temp.zip"

            downloadFile(
                "https://downloads.xiph.org/releases/ogg/libogg-$oggVersion.zip",
                downloadPath
            )

            copy {
                from(zipTree(file(downloadPath)))
                into("${layout.buildDirectory.get()}/tmp")
            }

            file("$projectDir/vorbis").mkdirs()
            moveDir("${layout.buildDirectory.get()}/tmp/libogg-$oggVersion", "$projectDir/vorbis/libogg")
        }

        if (!file("$projectDir/vorbis/libvorbis").exists()) {
            val downloadPath = "${layout.buildDirectory.get()}/tmp/temp.zip"

            downloadFile(
                "https://downloads.xiph.org/releases/vorbis/libvorbis-$vorbisVersion.zip",
                downloadPath
            )

            copy {
                from(zipTree(file(downloadPath)))
                into("${layout.buildDirectory.get()}/tmp")
            }

            file("$projectDir/vorbis").mkdirs()
            moveDir("${layout.buildDirectory.get()}/tmp/libvorbis-$vorbisVersion", "$projectDir/vorbis/libvorbis")
        }

        if (!file("$projectDir/opus/opus").exists()) {
            val downloadPath = "${layout.buildDirectory.get()}/tmp/temp.tar.gz"

            downloadFile(
                "https://downloads.xiph.org/releases/opus/opus-$opusVersion.tar.gz",
                downloadPath
            )

            copy {
                from(tarTree(file(downloadPath)))
                into("${layout.buildDirectory.get()}/tmp")
            }

            file("$projectDir/opus").mkdirs()
            moveDir("${layout.buildDirectory.get()}/tmp/opus-$opusVersion", "$projectDir/opus/opus")
        }

        if (!file("$projectDir/mp3/mpg123").exists()) {
            val downloadPath = "${layout.buildDirectory.get()}/tmp/temp.tar.bz2"

            downloadFile(
                "https://www.mpg123.de/download/mpg123-$mpg123Version.tar.bz2",
                downloadPath
            )

            copy {
                from(tarTree(file(downloadPath)))
                into("${layout.buildDirectory.get()}/tmp")
            }

            file("$projectDir/mp3").mkdirs()
            moveDir("${layout.buildDirectory.get()}/tmp/mpg123-$mpg123Version", "$projectDir/mp3/mpg123")
        }
    }
}
