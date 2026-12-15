import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
  alias(libs.plugins.hilt)
  alias(libs.plugins.ktlint)
}

// The MAL client ID is read from .secrets/mal (MAL_CLIENT_ID=...), which git ignores. A Gradle property or an
// environment variable of the same name works too (CI).
val malClientId: String =
  rootProject
    .file(".secrets/mal")
    .takeIf { it.isFile }
    ?.let { f -> Properties().apply { f.reader().use(::load) }.getProperty("MAL_CLIENT_ID") }
    ?: providers.gradleProperty("MAL_CLIENT_ID").orNull
    ?: providers.environmentVariable("MAL_CLIENT_ID").orNull
    ?: throw GradleException("MAL_CLIENT_ID missing: put MAL_CLIENT_ID=<id> in .secrets/mal")

val oauthScheme = "faharis"

// Release signing: .secrets/keystore.properties (storeFile, storePassword, keyAlias, keyPassword), which git ignores;
// the release workflow writes it from the repository's secrets. Without it, release builds are signed with the debug
// key: fine for testing, but phones won't update from one key to the other without uninstalling first.
val keystoreProperties =
  Properties().apply {
    rootProject
      .file(".secrets/keystore.properties")
      .takeIf { it.isFile }
      ?.reader()
      ?.use(::load)
  }

android {
  namespace = "io.github.amad3v.faharis"
  compileSdk =
    libs.versions.compileSdk
      .get()
      .toInt()

  defaultConfig {
    applicationId = "io.github.amad3v.faharis"
    minSdk =
      libs.versions.minSdk
        .get()
        .toInt()
    targetSdk =
      libs.versions.targetSdk
        .get()
        .toInt()
    versionCode = 13
    versionName = "1.0.0"

    buildConfigField("String", "MAL_CLIENT_ID", "\"$malClientId\"")
    buildConfigField("String", "MAL_REDIRECT_URI", "\"$oauthScheme://oauth\"")
    manifestPlaceholders["oauthScheme"] = oauthScheme
  }

  signingConfigs {
    if (!keystoreProperties.isEmpty) {
      create("release") {
        storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
        storePassword = keystoreProperties.getProperty("storePassword")
        keyAlias = keystoreProperties.getProperty("keyAlias")
        keyPassword = keystoreProperties.getProperty("keyPassword")
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
    }
  }

  lint {
    // Every warning fails the build, so none slips in unnoticed. Newer versions of dependencies are left to
    // GitHub's Dependabot, not the build: they would fail it whenever one comes out.
    warningsAsErrors = true
    disable += setOf("NewerVersionAvailable", "GradleDependency", "AndroidGradlePluginVersion")
  }

  buildFeatures {
    compose = true
    buildConfig = true
  }

  // No "dependency metadata" block in the APK: AGP otherwise embeds the dependency list encrypted with a Google
  // Play key, which only Play reads.
  dependenciesInfo {
    includeInApk = false
    includeInBundle = false
  }

  testOptions.unitTests.isReturnDefaultValues = true
}

kotlin {
  jvmToolchain(21)
  compilerOptions {
    optIn.addAll(
      "androidx.compose.material3.ExperimentalMaterial3Api",
      "kotlinx.coroutines.ExperimentalCoroutinesApi",
    )
  }
}

dependencies {
  implementation(platform(libs.compose.bom))
  implementation(libs.compose.ui)
  implementation(libs.compose.foundation)
  implementation(libs.compose.material3)
  implementation(libs.compose.material3.navigationSuite)
  implementation(libs.compose.material3.adaptive.navigation3)
  implementation(libs.compose.material.icons)
  implementation(libs.compose.ui.tooling.preview)
  debugImplementation(libs.compose.ui.tooling)

  implementation(libs.activity.compose)
  implementation(libs.core.ktx)
  implementation(libs.lifecycle.runtime.compose)
  implementation(libs.lifecycle.viewmodel.navigation3)
  implementation(libs.navigation3.runtime)
  implementation(libs.navigation3.ui)
  implementation(libs.browser)

  implementation(libs.room.runtime)
  implementation(libs.room.ktx)
  ksp(libs.room.compiler)

  implementation(libs.hilt.android)
  ksp(libs.hilt.compiler)
  implementation(libs.hilt.lifecycle.viewmodel.compose)

  implementation(libs.kotlinx.serialization.json)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.okhttp)
  implementation(libs.retrofit)
  implementation(libs.retrofit.converter.kotlinxSerialization)
  implementation(libs.coil.compose)
  implementation(libs.coil.network.okhttp)

  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.okhttp.mockwebserver3)
}
