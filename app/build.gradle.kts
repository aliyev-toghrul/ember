plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

android {
    namespace = "dev.toghrul.ember"
    compileSdk = 35
    defaultConfig {
        applicationId = "dev.toghrul.ember"
        minSdk = 26
        targetSdk = 35
        versionCode = 12
        versionName = "1.1.0-rc4"
        manifestPlaceholders["appLabel"] = "Ember"
    }
    buildTypes {
        // Installs beside the 0.5.0 app, so its data is never migrated in place.
        create("preview") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".next"
            manifestPlaceholders["appLabel"] = "Ember 1.1"
            matchingFallbacks += listOf("debug")
        }
        create("verification") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".verify"
            versionNameSuffix = "-verify"
            manifestPlaceholders["appLabel"] = "Ember Verify"
            matchingFallbacks += listOf("debug")
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isIncludeAndroidResources = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.room:room-runtime:2.7.1")
    implementation("androidx.room:room-ktx:2.7.1")
    implementation("androidx.work:work-runtime:2.12.0")
    ksp("androidx.room:room-compiler:2.7.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    // Google Tasks sign-in only (Identity AuthorizationClient); no other Play services.
    implementation("com.google.android.gms:play-services-auth:21.3.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.work:work-testing:2.12.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}
tasks.withType<Test>().configureEach { maxHeapSize = "384m"; maxParallelForks = 1; forkEvery = 1 }
