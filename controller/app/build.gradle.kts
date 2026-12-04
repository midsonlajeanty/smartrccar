plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.wire)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

android {
    namespace = "mbds.smartrccar.controller"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "mbds.smartrccar.controller"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Where the pairing server lives. 10.0.2.2 is the development machine
        // seen from the emulator; on a real phone, pass the Wi-Fi address:
        //   ./gradlew installDebug -Prc.gatewayUrl=http://192.168.1.20:8080
        val gatewayUrl = project.findProperty("rc.gatewayUrl") ?: "http://10.0.2.2:8080"
        
        buildConfigField("String", "GATEWAY_URL", "\"$gatewayUrl\"")

        // webrtc or mjpeg. WebRTC falls back on its own after five seconds;
        // this only says which one to try first.
        val videoPath = project.findProperty("rc.video") ?: "webrtc"
        buildConfigField("String", "VIDEO_PATH", "\"$videoPath\"")
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// The unit tests read the shared vectors of the contract, which live outside
// the module. This is the one place that knows where they are.
tasks.withType<Test>().configureEach {
    systemProperty("contract.vectors", rootProject.file("../contract/vectors.json").absolutePath)
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.webrtc)
    implementation(libs.okhttp)
    implementation(libs.zxing.android.embedded)
    ksp(libs.hilt.compiler)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.json)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
// Message classes come from contract/smartrccar/v1/rc.proto and are never hand-written.
wire {
    sourcePath {
        srcDir("../../contract")
    }
    kotlin {
        android = true
    }
}
