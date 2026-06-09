plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "ai.recallai.core.rag"
    compileSdk = 36
    defaultConfig { minSdk = 31 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(project(":core-stt"))
    implementation(project(":core-audio"))
    implementation(project(":core-embed"))
    implementation(project(":core-store"))
    implementation(project(":core-llm"))
    implementation(project(":benchmark"))
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
}
