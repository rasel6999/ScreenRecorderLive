import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.androidApplication)
  alias(libs.plugins.composeCompiler)
}

android {
  namespace = "com.macwap.screenrecorder"
  compileSdk = libs.versions.android.compileSdk.get().toInt()

  defaultConfig {
    applicationId = "com.macwap.screenrecorder"
    minSdk = libs.versions.android.minSdk.get().toInt()
    targetSdk = libs.versions.android.targetSdk.get().toInt()
    versionCode = 7
    versionName = "1.4.2"
  }
  buildFeatures {
    buildConfig = true
  }
  packaging {
    resources {
      excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/versions/9/OSGI-INF/MANIFEST.MF")
    }
  }
  buildTypes {
    getByName("release") {
      isMinifyEnabled = false
      // Signed with the debug key so the release APK installs directly.
      // Replace with your own keystore before publishing on Play Store.
      signingConfig = signingConfigs.getByName("debug")
    }
  }
  lint {
    abortOnError = false
    checkReleaseBuilds = false
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
}

kotlin {
  compilerOptions {
    jvmTarget = JvmTarget.JVM_17
  }
}

dependencies {
  implementation(projects.shared)
  implementation(libs.rootencoder)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.service)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.bundles.camerax)
  implementation(libs.mlkit.segmentation)
  implementation(libs.bundles.media3)
}
