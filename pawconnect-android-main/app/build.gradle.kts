plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.gms.google.services)
    alias(libs.plugins.google.android.libraries.mapsplatform.secrets.gradle.plugin)
}

android {
    namespace = "com.namah.pawconnect"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.namah.pawconnect"
        minSdk = 24
        targetSdk = 35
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
    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    implementation(libs.firebase.database)
    implementation(libs.firebase.auth)
    implementation("com.github.bumptech.glide:glide:4.16.0")
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.inappmessaging.display)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.work:work-runtime:2.9.1")
    implementation("com.google.guava:guava:33.0.0-android")
    implementation(libs.play.services.maps)
    annotationProcessor("com.github.bumptech.glide:compiler:4.16.0")
    implementation("com.amazonaws:aws-android-sdk-core:2.81.1")
    implementation("com.amazonaws:aws-android-sdk-cognitoidentityprovider:2.81.1")
    implementation("com.amazonaws:aws-android-sdk-mobile-client:2.74.0")
    implementation("com.amazonaws:aws-android-sdk-s3:2.81.1")
    implementation("androidx.viewpager2:viewpager2:1.1.0")
    implementation("com.ncorti:slidetoact:0.11.0")
    implementation("com.github.ibrahimsn98:SmoothBottomBar:1.7.9")
    implementation("androidx.biometric:biometric:1.2.0-alpha05")
    implementation("com.squareup.picasso:picasso:2.8")
    implementation("com.firebaseui:firebase-ui-database:8.0.2")
    implementation("de.hdodenhof:circleimageview:3.1.0")
    implementation("com.github.vipulasri:timelineview:1.1.5")
    implementation("me.relex:circleindicator:2.1.6")
    implementation("org.imaginativeworld.whynotimagecarousel:whynotimagecarousel:2.1.1")
    implementation("com.google.android.libraries.places:places:3.3.0")
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}