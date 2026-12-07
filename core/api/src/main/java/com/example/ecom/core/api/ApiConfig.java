package com.example.ecom.core.api;

import com.example.ecom.core.api.BuildConfig;

/**
 * Địa chỉ các service app gọi trực tiếp (khai báo cổng trong core/api/build.gradle.kts):
 *  - BASE_URL              :8080  backend Spring (đăng nhập, sản phẩm, đơn hàng…)
 *  - TRY_ON_BASE_URL       :8081  tạo ảnh thử đồ (AI_create_img)
 *  - IMAGE_SEARCH_BASE_URL :8082  tìm kiếm bằng ảnh (AI_search_img, POST /search-img)
 * Các service AI được gọi thẳng từ app, không đi qua backend.
 *  - TIMEOUT_MS: Thời gian timeout kết nối (15 giây).
 */
public final class ApiConfig {

    private ApiConfig() {}

    public static final String BASE_URL = BuildConfig.BASE_URL;
    public static final String TRY_ON_BASE_URL = BuildConfig.TRY_ON_BASE_URL;
    public static final String IMAGE_SEARCH_BASE_URL = BuildConfig.IMAGE_SEARCH_BASE_URL;

    public static final int TIMEOUT_MS = 15_000;
}
