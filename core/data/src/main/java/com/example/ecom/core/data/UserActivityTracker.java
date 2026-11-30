package com.example.ecom.core.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class UserActivityTracker {

    private static final String TAG = "UserActivityTracker";
    private static final String PREF_NAME = "shobi_user_activity_prefs";
    private static final String KEY_BUFFER = "activity_buffer_json";
    private static final int BATCH_SIZE = 10;

    public static final String ACTION_VIEW = "VIEW";
    public static final String ACTION_CART = "CART";
    public static final String ACTION_PURCHASE = "PURCHASE";

    private static boolean isSyncing = false;
    private static OnBatchReadyListener globalListener;

    public interface OnBatchReadyListener {
        void onBatchReady(String jsonPayload, Runnable clearBufferCallback);
    }

    // Gọi hàm này 1 lần ở MainActivity/Application khi đã có endpoint API từ Backend
    public static void setGlobalSyncListener(OnBatchReadyListener listener) {
        globalListener = listener;
    }

    public static void recordActivity(Context context, long productId, String action) {
        recordActivity(context, productId, 0, action, globalListener);
    }

    public static void recordActivity(Context context, long productId, String action, OnBatchReadyListener listener) {
        recordActivity(context, productId, 0, action, listener);
    }

    public static synchronized void recordActivity(Context context,
                                                   long productId,
                                                   long categoryId,
                                                   String action,
                                                   OnBatchReadyListener listener) {
        if (context == null) return;
        Context appContext = context.getApplicationContext();
        SharedPreferences prefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String existingJson = prefs.getString(KEY_BUFFER, "[]");

        try {
            JSONArray activityArray = new JSONArray(existingJson);

            JSONObject newActivity = new JSONObject();
            newActivity.put("product_id", productId);
            newActivity.put("category_id", categoryId);
            newActivity.put("action", action);
            newActivity.put("timestamp", System.currentTimeMillis());

            activityArray.put(newActivity);
            prefs.edit().putString(KEY_BUFFER, activityArray.toString()).apply();
            Log.d(TAG, "Đã lưu tạm hoạt động (" + activityArray.length() + "/" + BATCH_SIZE + "): " + newActivity);

            OnBatchReadyListener activeListener = (listener != null) ? listener : globalListener;

            // Đủ 10 hoạt động và không có tiến trình gửi nào đang chạy
            if (activityArray.length() >= BATCH_SIZE && activeListener != null && !isSyncing) {
                isSyncing = true;
                int sentCount = activityArray.length();
                String payloadToSend = activityArray.toString();

                activeListener.onBatchReady(payloadToSend, () -> {
                    removeFirstNItems(appContext, sentCount);
                    isSyncing = false;
                });
            }

        } catch (JSONException e) {
            isSyncing = false;
            Log.e(TAG, "Lỗi xử lý JSON trong UserActivityTracker: " + e.getMessage());
        }
    }

    public static JSONArray getLocalActivities(Context context) {
        if (context == null) return new JSONArray();
        SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        try {
            return new JSONArray(prefs.getString(KEY_BUFFER, "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    // Chỉ xóa đúng số lượng phần tử đã gửi thành công, giữ lại phần tử phát sinh trong lúc đang gọi API
    private static synchronized void removeFirstNItems(Context appContext, int count) {
        SharedPreferences prefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        try {
            JSONArray current = new JSONArray(prefs.getString(KEY_BUFFER, "[]"));
            JSONArray remaining = new JSONArray();
            for (int i = count; i < current.length(); i++) {
                remaining.put(current.get(i));
            }
            prefs.edit().putString(KEY_BUFFER, remaining.toString()).apply();
            Log.d(TAG, "Đã đồng bộ " + count + " hoạt động. Còn lại trong bộ đệm: " + remaining.length());
        } catch (JSONException e) {
            clearBuffer(appContext);
        }
    }

    public static synchronized void clearBuffer(Context context) {
        if (context == null) return;
        isSyncing = false;
        SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().remove(KEY_BUFFER).apply();
        Log.d(TAG, "Đã xóa sạch bộ đệm hoạt động.");
    }
}