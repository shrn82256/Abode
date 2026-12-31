// Configure isolated transport flavours and require local SDK inputs for live packaging.
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val local =
    Properties().apply {
        rootProject
            .file("abode.local.properties")
            .takeIf { it.isFile }
            ?.inputStream()
            ?.use { load(it) }
    }

fun setting(key: String) = local.getProperty(key).orEmpty().trim()

val smartLifeVersion = "7.11.0"

val security =
    setting("ABODE_TUYA_SECURITY_AAR").takeIf { it.isNotEmpty() }?.let { rootProject.file(it) }
val verifyLive by
    tasks.registering {
        doLast {
            check(
                setting("ABODE_TUYA_APP_KEY").isNotBlank() &&
                    setting("ABODE_TUYA_APP_SECRET").isNotBlank() &&
                    security?.isFile == true &&
                    security.extension == "aar"
            ) {
                "Live requires ABODE_TUYA_APP_KEY, ABODE_TUYA_APP_SECRET and ABODE_TUYA_SECURITY_AAR (matching security-algorithm.aar) in ignored abode.local.properties. See README.md."
            }
        }
    }

android {
    namespace = "abode.app"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    defaultConfig {
        applicationId = setting("ABODE_LIVE_APPLICATION_ID").ifBlank { "in.shrn82256.abode" }
        minSdk = 26
        targetSdk = 36
        versionCode = 17
        versionName = "0.5.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // Keep updates installable from any workstation without replacing its default debug keystore.
    setting("ABODE_DEBUG_KEYSTORE")
        .takeIf { it.isNotEmpty() }
        ?.let { signingConfigs.getByName("debug").storeFile = rootProject.file(it) }
    flavorDimensions += "provider"
    productFlavors {
        create("demo") {
            dimension = "provider"
            applicationIdSuffix = ".demo"
            buildConfigField("String", "SMART_LIFE_VERSION", "\"\"")
        }
        create("live") {
            versionCode = 17
            versionName = "0.5.0"
            buildConfigField("String", "SMART_LIFE_VERSION", "\"$smartLifeVersion\"")
            dimension = "provider"
            ndk.abiFilters += "arm64-v8a"
            manifestPlaceholders["tuyaKey"] = setting("ABODE_TUYA_APP_KEY")
            manifestPlaceholders["tuyaSecret"] = setting("ABODE_TUYA_APP_SECRET")
            proguardFile("tuya.pro")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging.jniLibs.pickFirsts += "lib/*/libc++_shared.so"
    sourceSets.getByName("test").resources.srcDir("src/demo/assets")
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

tasks.configureEach {
    if (
        name.startsWith("preLive") &&
            name.endsWith("Build") &&
            !providers.gradleProperty("typecheckSdk").isPresent
    )
        dependsOn(verifyLive)
    if (name.matches(Regex("(package|bundle|sign)Live(Debug|Release)(Bundle)?")))
        dependsOn(verifyLive)
}

configurations.configureEach {
    if (name.contains("live", true)) exclude("com.thingclips.smart", "thingsmart-modularCampAnno")
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material3.adaptive:adaptive:1.1.0")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.navigation:navigation-compose:2.9.5")
    implementation("androidx.window:window:1.4.0")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("androidx.work:work-runtime-ktx:2.10.5")
    implementation("androidx.room:room-runtime:2.8.3")
    implementation("androidx.room:room-ktx:2.8.3")
    ksp("androidx.room:room-compiler:2.8.3")
    "liveImplementation"("com.thingclips.smart:thingsmart:$smartLifeVersion")
    // Device data statistics. Tuya's thingsmart-expansion-sdk pulls this in with many unused kits.
    "liveImplementation"(
        "com.thingclips.smart:thingsmart-businessapiextensionkit:$smartLifeVersion"
    )
    // Smart Life 7.11.0 references these from its native loader and Matter TLV adapter.
    "liveImplementation"("com.facebook.soloader:soloader:0.12.1")
    "liveImplementation"("com.google.code.gson:gson:2.11.0")
    "liveImplementation"("com.alibaba:fastjson:1.1.67.android")
    "liveImplementation"("com.squareup.okhttp3:okhttp-urlconnection:3.14.9")
    if (security != null && security.isFile) "liveImplementation"(files(security))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.10.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
