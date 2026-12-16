import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.time.Duration
import java.util.Base64
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.roborazzi)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

val googleServicesFile = file("google-services.json")
val googleServicesBase64File = file("google-services.json.base64")
if (!googleServicesFile.exists() && googleServicesBase64File.exists()) {
  runCatching {
    val cleanBase64 = googleServicesBase64File.readText().replace("\\s".toRegex(), "")
    googleServicesFile.writeBytes(Base64.getDecoder().decode(cleanBase64))
  }
}

val khatawiseDebugKeystoreFile = file("khatawise-debug.keystore")
val khatawiseDebugKeystoreB64 = file("khatawise-debug.keystore.base64")
if (khatawiseDebugKeystoreB64.exists()) {
  runCatching {
    val cleanBase64 = khatawiseDebugKeystoreB64.readText().replace("\\s".toRegex(), "")
    val decoded = Base64.getDecoder().decode(cleanBase64)
    if (!khatawiseDebugKeystoreFile.exists() || !khatawiseDebugKeystoreFile.readBytes().contentEquals(decoded)) {
      khatawiseDebugKeystoreFile.writeBytes(decoded)
    }
  }
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  val versionPropsFile = rootProject.file("version.properties")
  val versionProps = Properties().apply {
    if (versionPropsFile.exists()) {
      versionPropsFile.inputStream().use { load(it) }
    }
  }
  val appVersionMajor = (providers.gradleProperty("versionMajor").orNull
    ?: providers.environmentVariable("APP_VERSION_MAJOR").orNull
    ?: versionProps.getProperty("VERSION_MAJOR", "0")).trim().toInt()
  val appVersionMinor = (providers.gradleProperty("versionMinor").orNull
    ?: providers.environmentVariable("APP_VERSION_MINOR").orNull
    ?: versionProps.getProperty("VERSION_MINOR", "1")).trim().toInt()
  val appVersionPatch = (providers.gradleProperty("versionPatch").orNull
    ?: providers.environmentVariable("APP_VERSION_PATCH").orNull
    ?: versionProps.getProperty("VERSION_PATCH", "0")).trim().toInt()
  val appBuildNumber = (providers.gradleProperty("buildNumber").orNull
    ?: providers.environmentVariable("APP_BUILD_NUMBER").orNull
    ?: versionProps.getProperty("BUILD_NUMBER", "0")).trim().toInt().coerceIn(0, 9999)

  val resolvedVersionName = (providers.gradleProperty("versionName").orNull
    ?: providers.environmentVariable("APP_VERSION_NAME").orNull)
    ?.trim()
    ?.takeIf { it.isNotEmpty() }
    ?: "$appVersionMajor.$appVersionMinor.$appVersionPatch"

  val resolvedVersionCode = (providers.gradleProperty("versionCode").orNull
    ?: providers.environmentVariable("APP_VERSION_CODE").orNull)
    ?.trim()
    ?.toIntOrNull()
    ?: (appVersionMajor * 100_000_000 + appVersionMinor * 1_000_000 + appVersionPatch * 10_000 + appBuildNumber)
      .coerceAtLeast(1)

  defaultConfig {
    applicationId = "in.khatawise.store"
    minSdk = 24
    targetSdk = 36
    versionCode = resolvedVersionCode
    versionName = resolvedVersionName

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  val releasePackagingTasks = setOf("assembleRelease", "bundleRelease", "packageRelease", "publishRelease")
  val isReleaseBuildRequested = gradle.startParameter.taskNames.any { taskName ->
    val simpleName = taskName.substringAfterLast(':')
    releasePackagingTasks.any { simpleName.equals(it, ignoreCase = true) }
  }

  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
        ?: "${rootDir}/my-upload-key.jks"
      val releaseStorePassword = System.getenv("STORE_PASSWORD")?.takeIf { it.isNotBlank() }
      val releaseKeyAlias = System.getenv("KEY_ALIAS")?.takeIf { it.isNotBlank() } ?: "upload"
      val releaseKeyPassword = System.getenv("KEY_PASSWORD")?.takeIf { it.isNotBlank() }

      if (isReleaseBuildRequested) {
        if (!file(keystorePath).exists() || releaseStorePassword == null || releaseKeyPassword == null) {
          throw GradleException(
            "Release builds require a valid release keystore and STORE_PASSWORD / KEY_PASSWORD environment variables."
          )
        }
      }

      storeFile = file(keystorePath)
      storePassword = releaseStorePassword
      keyAlias = releaseKeyAlias
      keyPassword = releaseKeyPassword
    }
    create("debugConfig") {
      storeFile = if (khatawiseDebugKeystoreFile.exists()) khatawiseDebugKeystoreFile else file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("release")
    }
    debug { signingConfig = signingConfigs.getByName("debugConfig") }
  }
  compileOptions {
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
  implementation(platform(libs.firebase.bom))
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
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  implementation(libs.androidx.biometric)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.androidx.fragment.ktx)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  implementation(libs.firebase.firestore)
  implementation(libs.firebase.auth)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  implementation(libs.firebase.appcheck.recaptcha)
  implementation(libs.firebase.appcheck.playintegrity)
  debugImplementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation(libs.zxing.core)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.roborazzi.junit.rule)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
}

tasks.withType<Test> {
  failFast = true
  timeout.set(Duration.ofMinutes(2))
  testLogging { events("passed", "failed", "skipped") }
}
