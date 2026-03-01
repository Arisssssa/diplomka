plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    id("kotlin-kapt")
}

android {
    namespace = "com.example.neshinapolinadiplom"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.neshinapolinadiplom"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        viewBinding = true
        dataBinding = true
    }
}

dependencies {
    // Стандартные зависимости из libs.versions.toml
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.material3.android)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.filament.android)
    implementation(libs.androidx.ui.test.android)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    // Кастомные зависимости (добавляем напрямую)
    implementation("androidx.viewpager2:viewpager2:1.0.0")
    implementation("androidx.fragment:fragment-ktx:1.6.2")
    implementation("androidx.navigation:navigation-fragment-ktx:2.7.7")
    implementation("androidx.navigation:navigation-ui-ktx:2.7.7")
    implementation("de.hdodenhof:circleimageview:3.1.0")

    // MySQL connector - исключаем конфликтную зависимость
    implementation("mysql:mysql-connector-java:5.1.49") {
        exclude(group = "com.google.guava", module = "guava")
    }

    // Явно добавляем совместимую версию Guava
    implementation("com.google.guava:guava:31.0.1-android")

    // Для загрузки изображений (Glide) - только один раз
    implementation("com.github.bumptech.glide:glide:4.16.0")
    annotationProcessor("com.github.bumptech.glide:compiler:4.16.0")

    // Для работы с медиафайлами
    implementation("androidx.activity:activity-ktx:1.8.0")

    // Для видео
    implementation("com.google.android.exoplayer:exoplayer:2.19.1")
    implementation("com.google.android.exoplayer:exoplayer-ui:2.19.1")

    // Для работы с камерой и галереей - используем упрощенный подход без проблемных зависимостей
    // Вместо com.github.dhaval2404:imagepicker используем нативные средства Android

    // Для разрешений
    implementation("com.guolindev.permissionx:permissionx:1.7.1")

    // Корутины
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // Glide для загрузки изображений
    implementation("com.github.bumptech.glide:glide:4.16.0")
// Для круглых изображений (опционально)
    implementation("jp.wasabeef:glide-transformations:4.3.0")

    implementation("de.hdodenhof:circleimageview:3.1.0")

    implementation("com.github.PhilJay:MPAndroidChart:v3.1.0")



        implementation ("com.itextpdf:itext7-core:7.2.5")

}