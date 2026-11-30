package com.example.ecom.core.api.auth;

import okhttp3.*;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.Test;
import static org.junit.Assert.*;

public class AuthInterceptorTest {
    @Test public void binaryMultipartPreservesAcceptBoundaryAndBearer() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setHeader("Content-Type", "image/png").setBody("png-fixture"));
            server.start();
            OkHttpClient client = new OkHttpClient.Builder()
                    .addInterceptor(new AuthInterceptor(new TokenAuthenticatorTest.Memory())).build();
            MultipartBody body = new MultipartBody.Builder().setType(MultipartBody.FORM)
                    .addFormDataPart("productId", "7")
                    .addFormDataPart("person", "person.jpg",
                            RequestBody.create(MediaType.parse("image/jpeg"), new byte[]{1, 2, 3})).build();
            try (Response response = client.newCall(new Request.Builder().url(server.url("/api/try-on"))
                    .header("Accept", "image/png, application/json").post(body).build()).execute()) {
                assertEquals("png-fixture", response.body().string());
            }
            RecordedRequest request = server.takeRequest();
            assertEquals("/api/try-on", request.getPath());
            assertEquals("Bearer old-access", request.getHeader("Authorization"));
            assertEquals("image/png, application/json", request.getHeader("Accept"));
            assertTrue(request.getHeader("Content-Type").startsWith("multipart/form-data; boundary="));
            String multipart = request.getBody().readUtf8();
            assertTrue(multipart.contains("name=\"person\"; filename=\"person.jpg\""));
            assertTrue(multipart.contains("name=\"productId\"\r\n"));
            assertFalse(multipart.contains("name=\"garment\""));
            assertNull(request.getHeader("X-API-Key"));
        }
    }

    @Test public void existingJsonRequestsStillDefaultToJson() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setBody("{}")); server.start();
            OkHttpClient client = new OkHttpClient.Builder()
                    .addInterceptor(new AuthInterceptor(new TokenAuthenticatorTest.Memory())).build();
            try (Response ignored = client.newCall(new Request.Builder().url(server.url("/api/products")).build()).execute()) {
                assertEquals("application/json", server.takeRequest().getHeader("Accept"));
            }
        }
    }
}
