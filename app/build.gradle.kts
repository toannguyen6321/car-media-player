import java.util.Properties
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
}

android {
    namespace = "com.carmedia.player"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.carmedia.player"
        minSdk = 28
        targetSdk = 35
        versionCode = 20
        versionName = "1.0.12"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Only ship the languages the app supports (D3: VI + EN).
        resourceConfigurations += listOf("en", "vi")
    }

    // P06-05: release key is git-ignored (project root, never committed). keystore.properties (git-ignored) or the file named
    // by CMP_KEYSTORE_PROPERTIES holds storeFile/storePassword/keyAlias/keyPassword. Always sign
    // updates with the same key, or Android refuses to install over the existing app and its DB.
    val keystoreProps = (System.getenv("CMP_KEYSTORE_PROPERTIES")?.let(::file) ?: rootProject.file("keystore.properties"))
        .takeIf { it.isFile }
        ?.let { f -> Properties().apply { f.inputStream().use(::load) } }
    signingConfigs {
        if (keystoreProps != null) {
            create("release") {
                // Relative paths are from the project root (where keystore.properties sits).
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // Without keystore.properties the release APK is built unsigned (not installable).
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    // MigrationTestHelper reads the exported schemas (docs/04: every migration has a test).
    sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

/**
 * Default themes (2026-12-29, user decision): every theme .zip in design_UI/themes/v2 is shipped in
 * the APK as assets/themes/<id>/ (theme.json + images, unpacked so images are read straight from
 * the APK) plus assets/themes/index.txt listing the ids. Dropping a zip in that folder and
 * rebuilding adds / updates a default theme; nothing to copy by hand. Fails on a zip without a
 * theme.json, a bad or duplicate id, or dark/light (those two are written in code).
 */
abstract class BundleThemesTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val zips: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun bundle() {
        val root = File(outputDir.get().asFile, "themes")
        outputDir.get().asFile.deleteRecursively()
        root.mkdirs()
        val idPattern = Regex("\"id\"\\s*:\\s*\"([^\"]*)\"")
        val ids = mutableListOf<String>()
        zips.files.sortedBy { it.name }.forEach { zip ->
            ZipFile(zip).use { z ->
                val entries = z.entries().toList().filter { !it.isDirectory && !it.name.startsWith("__MACOSX/") }
                val json = entries.singleOrNull { it.name.substringAfterLast('/') == "theme.json" && it.name.count { c -> c == '/' } <= 1 }
                    ?: throw GradleException("${zip.name}: needs exactly one theme.json (at the root or in one folder)")
                val prefix = json.name.removeSuffix("theme.json")
                val id = idPattern.find(z.getInputStream(json).bufferedReader().readText())?.groupValues?.get(1)
                if (id == null || !Regex("[a-z0-9-]{3,40}").matches(id) || id in setOf("dark", "light", "default")) {
                    throw GradleException("${zip.name}: bad theme id '$id'")
                }
                if (id in ids) throw GradleException("${zip.name}: theme id '$id' used by two zips")
                ids += id
                for (e in entries.filter { it.name.startsWith(prefix) }) {
                    val rel = e.name.removePrefix(prefix)
                    val ext = rel.substringAfterLast('.', "").lowercase()
                    if (rel != "theme.json" && ext !in setOf("png", "jpg", "jpeg", "webp")) continue // other files: skipped
                    if (rel.split('/').any { it == ".." || it.isEmpty() }) throw GradleException("${zip.name}: unsafe path ${e.name}")
                    val f = File(root, "$id/$rel")
                    f.parentFile.mkdirs()
                    z.getInputStream(e).use { input -> f.outputStream().use { input.copyTo(it) } }
                }
            }
        }
        File(root, "index.txt").writeText(ids.joinToString("\n", postfix = "\n"))
        logger.lifecycle("Bundled ${ids.size} default themes: $ids")
    }
}

val themeZips = rootProject.fileTree("design_UI/themes/v2") { include("*.zip") }
// AGP picks the APK copy's output folder itself (per variant).
val bundleThemes = tasks.register<BundleThemesTask>("bundleThemes") { zips.from(themeZips) }
androidComponents {
    onVariants { variant -> variant.sources.assets?.addGeneratedSourceDirectory(bundleThemes, BundleThemesTask::outputDir) }
}
// Same unpacking at a fixed place for the unit tests (TestThemes reads build/generated/themeAssets).
val bundleThemesForTests = tasks.register<BundleThemesTask>("bundleThemesForTests") {
    zips.from(themeZips)
    outputDir.set(layout.buildDirectory.dir("generated/themeAssets"))
}
tasks.withType<Test>().configureEach { dependsOn(bundleThemesForTests) }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.ui)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.datastore.preferences)
    implementation(libs.coil.compose)
    implementation(libs.coil.video)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
