package com.example.ecom.feature.product.tryon;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import com.example.ecom.core.api.ApiCallback;
import com.example.ecom.core.api.ApiConfig;
import com.example.ecom.core.api.auth.AuthNetwork;
import com.example.ecom.core.data.TokenManager;
import com.example.ecom.feature.product.R;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import okhttp3.*;
import org.json.JSONObject;

/** Uses the existing bearer/refresh stack; sends only a person photo and productId. */
public final class TryOnApi {
    private static final ExecutorService IO = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final int MAX_RESULT_BYTES = 2 * 1024 * 1024;
    private final OkHttpClient client;
    private final Context app;
    private final TokenManager tokens;
    private final String baseUrl;
    private volatile Call call;
    private volatile boolean cancelled;

    public TryOnApi(Context context) {
        this(context, AuthNetwork.get(context).client, ApiConfig.BASE_URL);
    }

    TryOnApi(Context context, OkHttpClient transport, String baseUrl) {
        app = context.getApplicationContext();
        tokens = AuthNetwork.get(app).tokens;
        this.baseUrl = baseUrl;
        client = transport.newBuilder()
                .retryOnConnectionFailure(false)
                .writeTimeout(30, TimeUnit.SECONDS)
                .readTimeout(210, TimeUnit.SECONDS).callTimeout(240, TimeUnit.SECONDS).build();
    }

    public void generate(int productId, Bitmap person, ApiCallback<Bitmap> callback) {
        IO.execute(() -> {
            try {
                if (cancelled) return;
                if (!tokens.isLoggedIn()) {
                    fail(callback, app.getString(R.string.try_on_login_required), 401);
                    return;
                }
                if (productId <= 0) {
                    fail(callback, app.getString(R.string.try_on_product_invalid), 400);
                    return;
                }
                if (person == null || person.isRecycled()) {
                    fail(callback, app.getString(R.string.try_on_photo_required), 400);
                    return;
                }
                ByteArrayOutputStream encoded = new ByteArrayOutputStream();
                if (!person.compress(Bitmap.CompressFormat.JPEG, 92, encoded)) throw new IOException();
                if (encoded.size() > TryOnImages.MAX_PERSON_BYTES) {
                    fail(callback, app.getString(R.string.try_on_photo_too_large), 413);
                    return;
                }
                MultipartBody body = new MultipartBody.Builder().setType(MultipartBody.FORM)
                        .addFormDataPart("productId", String.valueOf(productId))
                        .addFormDataPart("person", "person.jpg",
                                RequestBody.create(MediaType.parse("image/jpeg"), encoded.toByteArray())).build();
                Request request = new Request.Builder()
                        .url(baseUrl.replaceAll("/+$", "") + "/try-on")
                        .header("Accept", "image/png, application/json").post(body).build();
                Call pending = client.newCall(request);
                call = pending;
                if (cancelled) { pending.cancel(); return; }
                try (Response response = pending.execute()) {
                    if (!response.isSuccessful()) {
                        String message = errorMessage(response.code());
                        try {
                            byte[] bytes = read(response.body(), 16 * 1024);
                            String detail = new JSONObject(new String(bytes, java.nio.charset.StandardCharsets.UTF_8))
                                    .optString("message", "");
                            if (response.code() != 401 && !detail.trim().isEmpty()) message = detail;
                        } catch (Exception ignored) { }
                        fail(callback, message, response.code());
                        return;
                    }
                    ResponseBody result = response.body();
                    if (result == null || result.contentType() == null
                            || !"image".equals(result.contentType().type()) || !"png".equals(result.contentType().subtype()))
                        throw new IOException("invalid_result");
                    byte[] bytes = read(result, MAX_RESULT_BYTES);
                    BitmapFactory.Options options = new BitmapFactory.Options();
                    options.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
                    if (!"image/png".equals(options.outMimeType) || options.outWidth < 1 || options.outHeight < 1
                            || options.outWidth > 4096 || options.outHeight > 4096
                            || (long) options.outWidth * options.outHeight > 16_000_000) throw new IOException("invalid_result");
                    options.inJustDecodeBounds = false;
                    Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
                    if (bitmap == null) throw new IOException("invalid_result");
                    MAIN.post(() -> { if (!cancelled) callback.onSuccess(bitmap); });
                }
            } catch (InterruptedIOException e) {
                fail(callback, app.getString(R.string.try_on_timeout), -1);
            } catch (IOException e) {
                fail(callback, app.getString("invalid_result".equals(e.getMessage())
                        ? R.string.try_on_invalid_result : R.string.try_on_connection_failed), -1);
            } catch (Exception | OutOfMemoryError e) {
                fail(callback, app.getString(R.string.try_on_invalid_result), -1);
            } finally { call = null; }
        });
    }

    private String errorMessage(int code) {
        int resource;
        switch (code) {
            case 401: resource = R.string.try_on_login_required; break;
            case 413: resource = R.string.try_on_photo_too_large; break;
            case 504: resource = R.string.try_on_timeout; break;
            case 502: case 503: resource = R.string.try_on_ai_unavailable; break;
            default: resource = R.string.try_on_failed;
        }
        return app.getString(resource);
    }

    private static byte[] read(ResponseBody body, int limit) throws IOException {
        if (body == null) throw new IOException("invalid_result");
        try (InputStream input = body.byteStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (output.size() + count > limit) throw new IOException("invalid_result");
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        }
    }

    private void fail(ApiCallback<Bitmap> callback, String message, int code) {
        MAIN.post(() -> { if (!cancelled) callback.onError(message, code); });
    }

    public void cancel() {
        cancelled = true;
        Call pending = call;
        if (pending != null) pending.cancel();
    }
}
