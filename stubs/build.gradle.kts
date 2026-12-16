import java.util.Properties

// Signatures of the Xposed API, to compile against. Nothing here ships in the APK.
plugins {
    `java-library`
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    val sdk = Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.exists()) file.inputStream().use { load(it) }
    }.getProperty("sdk.dir") ?: System.getenv("ANDROID_HOME")
    compileOnly(files("$sdk/platforms/android-37.0/android.jar"))
}
