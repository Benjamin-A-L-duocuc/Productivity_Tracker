import com.android.build.api.artifact.SingleArtifact
import org.gradle.api.GradleException

plugins {
    id("com.android.application") version "9.3.3"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10"
    id("com.android.legacy-kapt") version "9.3.3"
}

android {
    namespace = "com.benchmon.productivity"
    compileSdk = 37
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.benchmon.productivity"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.02.01"))
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    kapt("androidx.room:room-compiler:2.8.5")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")

    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test:runner:1.5.2")
    androidTestImplementation(platform("androidx.compose:compose-bom:2026.02.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
}

val networkModuleGroups = setOf(
    "com.squareup.okhttp3",
    "com.squareup.okhttp",
    "com.squareup.retrofit2",
    "com.android.volley",
    "io.ktor",
    "io.grpc",
    "io.netty",
    "org.apache.httpcomponents",
    "org.apache.httpcomponents.client5",
    "org.apache.httpcomponents.core5",
    "org.java-websocket",
    "com.github.kittinunf.fuel",
    "io.socket",
    "com.google.firebase",
)

androidComponents {
    onVariants { variant ->
        val cap = variant.name.replaceFirstChar { it.uppercase() }
        val runtimeClasspath = configurations.getByName("${variant.name}RuntimeClasspath")
        val noInternet = tasks.register("checkNoInternet$cap") {
            val mergedManifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
            inputs.file(mergedManifest)
            doLast {
                val file = mergedManifest.get().asFile
                val text = file.readText()
                if (text.contains("android.permission.INTERNET")) {
                    throw GradleException(
                        "Merged manifest declares android.permission.INTERNET: ${file.path}",
                    )
                }
            }
        }
        val noNetworkDependencies = tasks.register("checkNoNetworkDependencies$cap") {
            inputs.files(runtimeClasspath)
            doLast {
                val offenders = runtimeClasspath.resolvedConfiguration.resolvedArtifacts
                    .map { it.moduleVersion.id }
                    .filter { it.group in networkModuleGroups }
                    .map { "${it.group}:${it.name}" }
                    .distinct()
                    .sorted()
                if (offenders.isNotEmpty()) {
                    throw GradleException(
                        "Runtime classpath contains network libraries: ${offenders.joinToString()}",
                    )
                }
            }
        }
        tasks.matching {
            it.name == "check" || it.name == "assemble$cap" || it.name == "bundle$cap"
        }.configureEach {
            dependsOn(noInternet)
            dependsOn(noNetworkDependencies)
        }
    }
}
