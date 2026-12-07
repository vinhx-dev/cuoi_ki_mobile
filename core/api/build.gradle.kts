import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
}

val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use { load(it) }
    }
}
// ===== Các service app gọi TRỰC TIẾP (không đi qua backend) =====
// Host: emulator dùng 10.0.2.2 (= máy tính). Máy thật cắm USB: chạy
//   adb reverse tcp:<port> tcp:<port>   rồi đặt host=localhost trong local.properties.
// Ghi đè từng giá trị trong local.properties nếu cần:
//   service.host=10.0.2.2
//   backend.port=8080        imageSearch.port=8082        tryOn.port=8081
//   (hoặc ghi đè cả URL: api.baseUrl=..., imageSearch.baseUrl=..., tryOn.baseUrl=...)
val serviceHost: String = localProperties.getProperty("service.host") ?: "10.0.2.2"
val backendPort: String = localProperties.getProperty("backend.port") ?: "8080"      // Spring backend
val tryOnPort: String = localProperties.getProperty("tryOn.port") ?: "8081"          // Tạo ảnh (thử đồ) – AI_create_img
val imageSearchPort: String = localProperties.getProperty("imageSearch.port") ?: "8082" // Tìm kiếm bằng ảnh – AI_search_img

val baseUrl: String = localProperties.getProperty("api.baseUrl")
    ?: localProperties.getProperty("baseUrl")
    ?: "http://$serviceHost:$backendPort/api/"
val tryOnBaseUrl: String = localProperties.getProperty("tryOn.baseUrl")
    ?: "http://$serviceHost:$tryOnPort/api/"
val imageSearchBaseUrl: String = localProperties.getProperty("imageSearch.baseUrl")
    ?: "http://$serviceHost:$imageSearchPort/"

android {
    namespace = "com.example.ecom.core.api"
    compileSdk = 37

    defaultConfig {
        minSdk = 24
        buildConfigField("String", "BASE_URL", "\"$baseUrl\"")
        buildConfigField("String", "TRY_ON_BASE_URL", "\"$tryOnBaseUrl\"")
        buildConfigField("String", "IMAGE_SEARCH_BASE_URL", "\"$imageSearchBaseUrl\"")
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    api("com.squareup.retrofit2:retrofit:2.11.0")
    api("com.squareup.retrofit2:converter-gson:2.11.0")
    api("com.squareup.okhttp3:logging-interceptor:4.12.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    // api: lấy token đăng nhập từ bộ nhớ cục bộ (SessionManager)
    api(project(":core:data"))
}
