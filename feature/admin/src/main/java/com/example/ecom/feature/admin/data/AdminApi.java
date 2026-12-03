package com.example.ecom.feature.admin.data;

import android.content.Context;
import com.example.ecom.core.api.*;
import org.json.*;
import java.util.*;

/** Shared bearer/refresh OkHttp stack, with mock fallback explicitly disabled. */
public final class AdminApi {
    private final ApiClient api;
    public AdminApi(Context context) { api = ApiClient.getInstance(context); }
    private interface ItemParser<T> { T parse(JSONObject j) throws JSONException; }
    private static <T> List<T> list(Object data, ItemParser<T> parser) throws JSONException {
        if (!(data instanceof JSONArray)) throw new JSONException("Expected array");
        JSONArray array = (JSONArray) data;
        List<T> result = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) result.add(parser.parse(array.getJSONObject(i)));
        return result;
    }
    private static JSONObject object(Object data) throws JSONException {
        if (!(data instanceof JSONObject)) throw new JSONException("Expected object");
        return (JSONObject) data;
    }
    public void products(ApiCallback<List<AdminProduct>> cb) {
        api.getAllPages("/products/search", null,
                d -> list(d, j -> j.getLong("id")), new ApiCallback<List<Long>>() {
                    @Override public void onSuccess(List<Long> ids) { loadProductDetails(ids, cb); }
                    @Override public void onError(String message, int code) { cb.onError(message, code); }
                });
    }
    /** Search returns summaries; inventory, category and sizes come from detail. */
    private void loadProductDetails(List<Long> ids, ApiCallback<List<AdminProduct>> cb) {
        if (ids.isEmpty()) { cb.onSuccess(Collections.emptyList()); return; }
        class Loader {
            final List<AdminProduct> products = new ArrayList<>(Collections.nCopies(ids.size(), null));
            int next, remaining = ids.size();
            boolean failed;
            void complete(int index, AdminProduct product) {
                if (failed) return;
                products.set(index, product);
                if (--remaining == 0) {
                    List<AdminProduct> result = new ArrayList<>();
                    for (AdminProduct item : products) if (item != null) result.add(item);
                    cb.onSuccess(result);
                } else loadNext();
            }
            void loadNext() {
                if (failed || next == ids.size()) return;
                int index = next++;
                product(ids.get(index), new ApiCallback<AdminProduct>() {
                    @Override public void onSuccess(AdminProduct value) { complete(index, value); }
                    @Override public void onError(String message, int code) {
                        // A product can be deleted between search and detail requests.
                        if (code == 404) complete(index, null);
                        else if (!failed) { failed = true; cb.onError(message, code); }
                    }
                });
            }
        }
        Loader loader = new Loader();
        for (int i = 0; i < Math.min(4, ids.size()); i++) loader.loadNext();
    }
    public void product(long id, ApiCallback<AdminProduct> cb) {
        api.requestStrict("GET", "/products/details/" + id, null, null, d -> AdminProduct.fromJson(object(d)), cb);
    }
    public void categories(ApiCallback<List<AdminCategory>> cb) {
        api.requestStrict("GET", "/categories", null, null, d -> list(d, AdminCategory::fromJson), cb);
    }
    public void saveProduct(AdminProduct p, ApiCallback<AdminProduct> cb) {
        try {
            String path = p.id == 0 ? "/products" : "/products/" + p.id + "/update";
            JSONObject body = p.body();
            if (p.includeImage && p.image.startsWith("data:image/")) {
                int separator = p.image.indexOf(',');
                if (separator < 0) throw new IllegalArgumentException("Invalid selected image");
                String mime = p.image.substring(5, p.image.indexOf(';'));
                byte[] bytes = android.util.Base64.decode(p.image.substring(separator + 1), android.util.Base64.DEFAULT);
                String extension = mime.equals("image/png") ? ".png" : ".jpg";
                body.remove("image");
                api.uploadJsonStrict(path, body,
                        Collections.singletonList(new FilePart("image", "product" + extension, mime, bytes)),
                        d -> AdminProduct.fromJson(object(d)), cb);
            } else {
                api.requestStrict("POST", path, null, body, d -> AdminProduct.fromJson(object(d)), cb);
            }
        } catch (JSONException | IllegalArgumentException e) { cb.onError("Dữ liệu sản phẩm hoặc ảnh không hợp lệ", -1); }
    }
    public void deleteProduct(long id, ApiCallback<Void> cb) {
        // A successful delete intentionally has data:null.
        api.requestStrict("POST", "/products/" + id + "/delete", null, null, null, cb);
    }
    public void orders(String status, Long userId, ApiCallback<List<AdminOrder>> cb) {
        Map<String, String> query = new HashMap<>();
        query.put("status", status); query.put("userId", userId == null ? null : userId.toString());
        api.getAllPages("/admin/orders", query, d -> list(d, AdminOrder::fromJson), cb);
    }
    public void order(long id, ApiCallback<AdminOrder> cb) {
        api.requestStrict("GET", "/admin/orders/" + id, null, null, d -> AdminOrder.fromJson(object(d)), cb);
    }
    public void orderStatus(long id, String status, ApiCallback<AdminOrder> cb) {
        api.requestStrict("POST", "/admin/orders/" + id + "/status", null, ApiClient.json("status", status),
                d -> AdminOrder.fromJson(object(d)), cb);
    }
    public void users(String keyword, String status, ApiCallback<List<AdminCustomer>> cb) {
        Map<String, String> query = new HashMap<>(); query.put("keyword", keyword); query.put("status", status);
        api.getAllPages("/admin/users", query, d -> list(d, AdminCustomer::fromJson), cb);
    }
    public void user(long id, ApiCallback<JSONObject> cb) { getObject("/admin/users/" + id, cb); }
    public void userStatus(long id, String status, ApiCallback<AdminCustomer> cb) {
        api.requestStrict("POST", "/admin/users/" + id + "/status", null, ApiClient.json("status", status),
                d -> AdminCustomer.fromJson(object(d)), cb);
    }
    public void dashboard(ApiCallback<JSONObject> cb) { getObject("/admin/stats/dashboard", cb); }
    public void topProducts(ApiCallback<JSONArray> cb) { getArray("/admin/stats/top-products", cb); }
    public void categoryStats(ApiCallback<JSONArray> cb) { getArray("/admin/stats/categories", cb); }
    private void getObject(String path, ApiCallback<JSONObject> cb) {
        api.requestStrict("GET", path, null, null, AdminApi::object, cb);
    }
    private void getArray(String path, ApiCallback<JSONArray> cb) {
        api.requestStrict("GET", path, null, null, d -> {
            if (!(d instanceof JSONArray)) throw new JSONException("Expected array");
            return (JSONArray) d;
        }, cb);
    }
}
