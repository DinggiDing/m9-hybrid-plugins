plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.android")
  id("org.jetbrains.kotlin.plugin.serialization")
  id("com.google.dagger.hilt.android")
  id("org.jetbrains.kotlin.kapt")
}
android {
  namespace = "com.example.m9"; compileSdk = 34
  defaultConfig { applicationId = "com.example.m9"; minSdk = 26; targetSdk = 34; versionCode = 1; versionName = "1.0" }
  buildFeatures { compose = true }
  composeOptions { kotlinCompilerExtensionVersion = "1.5.15" }
  kotlinOptions { jvmTarget = "17" }
  packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
}
dependencies {
  val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
  implementation(composeBom); androidTestImplementation(composeBom)
  implementation("androidx.activity:activity-compose:1.9.0")
  implementation("androidx.compose.ui:ui")
  implementation("androidx.compose.material3:material3:1.3.0")
  implementation("androidx.compose.ui:ui-tooling-preview"); debugImplementation("androidx.compose.ui:ui-tooling")
  implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
  implementation("com.google.dagger:hilt-android:2.51.1"); kapt("com.google.dagger:hilt-compiler:2.51.1")
  implementation("androidx.navigation:navigation-compose:2.7.7")

  implementation(project(":core:plugin-api"))
  implementation(project(":core:registry"))
  implementation(project(":core:repo"))
  implementation(project(":core:store"))

  implementation(project(":plugins:healthconnect"))
  implementation(project(":plugins:samsunghealth"))
  implementation(project(":plugins:sensor"))
  implementation(project(":plugins:external-sample"))
  implementation(project(":plugins:manual"))
}
