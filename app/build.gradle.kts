import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.sonora.mfxqkp"
    minSdk = 24
    targetSdk = 36
    versionCode = 26
    versionName = "2.8.0"
    buildConfigField("Boolean", "IS_EXPERIMENTAL", "false")
    buildConfigField("String", "BUILD_CHANNEL", "\"stable\"")

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
    create("experimental") {
      initWith(getByName("release"))
      matchingFallbacks += listOf("release", "debug")
      applicationIdSuffix = ".exp"
      versionNameSuffix = "-exp"
      buildConfigField("Boolean", "IS_EXPERIMENTAL", "true")
      buildConfigField("String", "BUILD_CHANNEL", "\"experimental\"")
    }
  }
  compileOptions {
    isCoreLibraryDesugaringEnabled = true
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

configurations.matching { it.name.endsWith("UnitTestRuntimeClasspath") }.configureEach {
  resolutionStrategy.dependencySubstitution {
    substitute(module("io.github.dokar3:quickjs-kt-android"))
      .using(module("io.github.dokar3:quickjs-kt-jvm:${libs.versions.quickjsKt.get()}"))
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.exoplayer.dash)
  implementation(libs.androidx.media3.exoplayer.hls)
  implementation(libs.androidx.media3.session)
  implementation(libs.androidx.media3.datasource.okhttp)
  implementation(libs.androidx.media3.common)
  implementation(libs.newpipe.extractor)
  implementation(libs.quickjs.kt)
  coreLibraryDesugaring(libs.desugar.jdk.libs.nio)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}

abstract class ExportLatestApkTask : org.gradle.api.DefaultTask() {
  @get:org.gradle.api.tasks.InputFile
  abstract val apkSource: org.gradle.api.file.RegularFileProperty

  @get:org.gradle.api.tasks.OutputDirectory
  abstract val latestDir: org.gradle.api.file.DirectoryProperty

  @get:org.gradle.api.tasks.Input
  abstract val appVersionName: org.gradle.api.provider.Property<String>

  @org.gradle.api.tasks.TaskAction
  fun export() {
    val src = apkSource.get().asFile
    val outDir = latestDir.get().asFile.apply { mkdirs() }
    val baseName = "mixa-v${appVersionName.get()}"
    var target = outDir.resolve("${baseName}.apk")
    if (target.exists()) {
      var buildNum = 2
      while (outDir.resolve("${baseName}-build${buildNum}.apk").exists()) {
        buildNum++
      }
      target = outDir.resolve("${baseName}-build${buildNum}.apk")
    }
    src.copyTo(target, overwrite = false)
    logger.lifecycle("Exported APK to: latest/${target.name}")
  }
}

val exportedVersionName = android.defaultConfig.versionName ?: "1.0"

tasks.register<ExportLatestApkTask>("exportLatestApk") {
  dependsOn("assembleDebug")
  apkSource.set(layout.buildDirectory.file("outputs/apk/debug/app-debug.apk"))
  latestDir.set(rootProject.layout.projectDirectory.dir("latest"))
  appVersionName.set(exportedVersionName)
}

tasks.register<ExportLatestApkTask>("exportReleaseApk") {
  dependsOn("assembleRelease")
  apkSource.set(layout.buildDirectory.file("outputs/apk/release/app-release.apk"))
  latestDir.set(rootProject.layout.projectDirectory.dir("latest"))
  appVersionName.set("${exportedVersionName}-release")
}

tasks.register<ExportLatestApkTask>("exportExperimentalApk") {
  dependsOn("assembleExperimental")
  apkSource.set(layout.buildDirectory.file("outputs/apk/experimental/app-experimental.apk"))
  latestDir.set(rootProject.layout.projectDirectory.dir("latest"))
  appVersionName.set("${exportedVersionName}-experimental")
}

tasks.register<Copy>("exportRootApk") {
  dependsOn("assembleDebug")
  from(layout.buildDirectory.file("outputs/apk/debug/app-debug.apk"))
  into(rootProject.layout.projectDirectory)
  rename { "mixa-v${exportedVersionName}.apk" }
}



