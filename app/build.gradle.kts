import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Google Maps key lives in local.properties (never commit it):  MAPS_API_KEY=AIza...
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val mapsKey: String = localProps.getProperty("MAPS_API_KEY", "")
// MAP_PROVIDER in local.properties: google | osm | drawn   (empty = Google if a key exists, otherwise OpenStreetMap)
val mapProvider: String = localProps.getProperty("MAP_PROVIDER", "")
val useGoogle = mapsKey.isNotBlank() && mapProvider != "osm" && mapProvider != "drawn"
val useOsm = !useGoogle && mapProvider != "drawn"

android {
    namespace = "ph.edu.ciit.shuttletracker"
    compileSdk = 35

    defaultConfig {
        applicationId = "ph.edu.ciit.shuttletracker"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        manifestPlaceholders["MAPS_API_KEY"] = mapsKey
        // false -> the app uses the built-in drawn campus map instead of Google Maps
        buildConfigField("boolean", "USE_GOOGLE_MAPS", useGoogle.toString())
        buildConfigField("boolean", "USE_OSM_MAPS", useOsm.toString())
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Firebase (Auth for login + Realtime Database for live shuttle location / queue)
    implementation(platform("com.google.firebase:firebase-bom:33.5.1"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-database")
    // Google Maps + GPS
    implementation("com.google.android.gms:play-services-maps:19.0.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("com.google.maps.android:maps-compose:6.2.1")
    // OpenStreetMap (free, no key)
    implementation("org.osmdroid:osmdroid-android:6.1.20")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")
    // QR code for the Google Authenticator setup screen (generated on the phone, never uploaded)
    implementation("com.google.zxing:core:3.5.3")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}

// Firebase is switched on automatically once you drop google-services.json into the app/ folder.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}
