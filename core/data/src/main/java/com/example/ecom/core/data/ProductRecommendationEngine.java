package com.example.ecom.core.data;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Tính toán điểm số gợi ý cá nhân hóa dựa trên hành vi người dùng,
 * thuộc tính sản phẩm và Vector Embedding (Cosine Similarity) từ forAI.
 */
public final class ProductRecommendationEngine {

    private static final Pattern NON_ASCII = Pattern.compile("[^a-z0-9]+");
    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");

    private ProductRecommendationEngine() {}

    public static List<ShopProduct> getRecommendations(Context context, List<ShopProduct> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }

        JSONArray activities = UserActivityTracker.getLocalActivities(context);
        if (activities.length() == 0) {
            return new ArrayList<>(candidates);
        }

        // Map nhanh candidates theo ID để tra cứu thông tin sản phẩm user đã tương tác
        Map<Integer, ShopProduct> productMap = new HashMap<>();
        for (ShopProduct p : candidates) {
            productMap.put(p.id, p);
        }

        // Gom lịch sử tương tác theo productId (cộng dồn trọng số + suy giảm theo vị trí mới/cũ)
        Map<Integer, Double> interactionWeights = new HashMap<>();
        Set<Integer> purchasedIds = new HashSet<>();

        int totalActs = activities.length();
        for (int i = 0; i < totalActs; i++) {
            JSONObject act = activities.optJSONObject(i);
            if (act == null) continue;

            int pid = (int) act.optLong("product_id", 0);
            String action = act.optString("action", "");

            double baseWeight = 1.0;
            if (UserActivityTracker.ACTION_CART.equalsIgnoreCase(action)) {
                baseWeight = 3.0;
            } else if (UserActivityTracker.ACTION_PURCHASE.equalsIgnoreCase(action)) {
                baseWeight = 5.0;
                purchasedIds.add(pid);
            }

            // Hành vi càng về cuối mảng (mới nhất) thì hệ số thời gian càng cao (từ 0.5 -> 1.0)
            double recencyFactor = 0.5 + 0.5 * ((double) (i + 1) / totalActs);
            double finalWeight = baseWeight * recencyFactor;

            Double current = interactionWeights.get(pid);
            interactionWeights.put(pid, (current != null ? current : 0.0) + finalWeight);
        }

        // Trích xuất đặc trưng (thuộc tính + vector) của tất cả sản phẩm 1 lần duy nhất
        Map<Integer, FeatureData> featureCache = new HashMap<>();
        for (ShopProduct p : candidates) {
            featureCache.put(p.id, extractFeatureData(p));
        }

        // Tính điểm từng sản phẩm ứng viên bằng cách so sánh với các sản phẩm user đã tương tác
        Map<Integer, Double> finalScores = new HashMap<>();
        for (ShopProduct candidate : candidates) {
            FeatureData candFeat = featureCache.get(candidate.id);
            double totalScore = 0.0;

            for (Map.Entry<Integer, Double> entry : interactionWeights.entrySet()) {
                int seedId = entry.getKey();
                double weight = entry.getValue();

                // Nếu trùng chính sản phẩm đã mua rồi thì bỏ qua để ưu tiên gợi ý món mới tương tự
                if (candidate.id == seedId && purchasedIds.contains(seedId)) {
                    continue;
                }

                ShopProduct seedProduct = productMap.get(seedId);
                if (seedProduct == null) {
                    seedProduct = ShopCatalog.get(seedId);
                }
                if (seedProduct == null) continue;

                FeatureData seedFeat = featureCache.containsKey(seedId)
                        ? featureCache.get(seedId)
                        : extractFeatureData(seedProduct);

                double similarity = computePairSimilarity(candFeat, seedFeat);
                totalScore += weight * similarity;
            }

            // Giảm nhẹ điểm nếu sản phẩm đã từng mua để đa dạng gợi ý
            if (purchasedIds.contains(candidate.id)) {
                totalScore *= 0.3;
            }

            finalScores.put(candidate.id, totalScore);
        }

        List<ShopProduct> result = new ArrayList<>(candidates);
        result.sort((p1, p2) -> {
            double s1 = finalScores.getOrDefault(p1.id, 0.0);
            double s2 = finalScores.getOrDefault(p2.id, 0.0);
            return Double.compare(s2, s1);
        });

        return result;
    }

    private static double computePairSimilarity(FeatureData cand, FeatureData seed) {
        if (cand == null || seed == null) return 0.0;
        double score = 0.0;

        // 1. Khớp thuộc tính sản phẩm (tương đồng với trọng số bên Backend)
        score += 10.0 * textSimilarity(cand.category, seed.category);
        score += 5.0 * textSimilarity(cand.style, seed.style);
        score += 4.0 * textSimilarity(cand.tags, seed.tags);
        score += 3.0 * textSimilarity(cand.color, seed.color);
        score += 3.0 * textSimilarity(cand.material, seed.material);

        // 2. Cosine Similarity cho vector ảnh & vector văn bản từ forAI
        double vecSim = 0.0;
        int vecCount = 0;

        Double imgSim = cosineSimilarity(cand.imageVector, seed.imageVector);
        if (imgSim != null) {
            vecSim += Math.max(0.0, imgSim);
            vecCount++;
        }

        Double txtSim = cosineSimilarity(cand.textVector, seed.textVector);
        if (txtSim != null) {
            vecSim += Math.max(0.0, txtSim);
            vecCount++;
        }

        if (vecCount > 0) {
            score += 6.0 * (vecSim / vecCount);
        }

        return score;
    }

    private static FeatureData extractFeatureData(ShopProduct p) {
        String category = p.category != null ? p.category : "";
        String style = p.style != null ? p.style : "";
        String color = p.color != null ? p.color : "";
        String material = p.material != null ? p.material : "";
        String tags = p.tags != null ? String.join(" ", p.tags) : "";
        double[] imageVector = null;
        double[] textVector = null;

        String forAiStr = ShopCatalog.getForAi(p.id);
        if (forAiStr != null && !forAiStr.trim().isEmpty()) {
            try {
                JSONObject root = new JSONObject(forAiStr);
                String aiCat = root.optString("category", "");
                if (!aiCat.isEmpty()) category = category + " " + aiCat;

                String aiStyle = root.optString("style", "");
                if (!aiStyle.isEmpty()) style = aiStyle;

                String aiColor = root.optString("color", root.optString("primary_color", ""));
                if (!aiColor.isEmpty()) color = aiColor;

                String aiMat = root.optString("material", "");
                if (!aiMat.isEmpty()) material = aiMat;

                JSONArray aiTags = root.optJSONArray("tags");
                if (aiTags != null) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < aiTags.length(); i++) {
                        sb.append(aiTags.optString(i)).append(" ");
                    }
                    tags = sb.toString().trim();
                }

                // Hỗ trợ cả các tên key vector phổ biến
                JSONArray imgArr = root.optJSONArray("image_vector");
                if (imgArr == null) imgArr = root.optJSONArray("imageVector");
                if (imgArr == null) imgArr = root.optJSONArray("embedding");
                imageVector = toDoubleArray(imgArr);

                JSONArray txtArr = root.optJSONArray("text_vector");
                if (txtArr == null) txtArr = root.optJSONArray("textVector");
                textVector = toDoubleArray(txtArr);

            } catch (Exception ignored) {
            }
        }

        return new FeatureData(category, style, color, material, tags, imageVector, textVector);
    }

    private static double[] toDoubleArray(JSONArray arr) {
        if (arr == null || arr.length() == 0) return null;
        double[] res = new double[arr.length()];
        for (int i = 0; i < arr.length(); i++) {
            res[i] = arr.optDouble(i, 0.0);
        }
        return res;
    }

    private static Double cosineSimilarity(double[] v1, double[] v2) {
        if (v1 == null || v2 == null || v1.length == 0 || v1.length != v2.length) {
            return null;
        }
        double dot = 0.0, norm1 = 0.0, norm2 = 0.0;
        for (int i = 0; i < v1.length; i++) {
            dot += v1[i] * v2[i];
            norm1 += v1[i] * v1[i];
            norm2 += v2[i] * v2[i];
        }
        if (norm1 == 0.0 || norm2 == 0.0) return null;
        return dot / (Math.sqrt(norm1) * Math.sqrt(norm2));
    }

    private static double textSimilarity(String left, String right) {
        String normL = normalize(left);
        String normR = normalize(right);
        if (normL.isEmpty() || normR.isEmpty()) return 0.0;
        if (normL.equals(normR)) return 1.0;

        Set<String> setL = new HashSet<>(Arrays.asList(normL.split(" ")));
        Set<String> setR = new HashSet<>(Arrays.asList(normR.split(" ")));
        Set<String> intersection = new HashSet<>(setL);
        intersection.retainAll(setR);
        if (intersection.isEmpty()) return 0.0;

        Set<String> union = new HashSet<>(setL);
        union.addAll(setR);
        return (double) intersection.size() / union.size();
    }

    private static String normalize(String input) {
        if (input == null || input.trim().isEmpty()) return "";
        String noAccent = Normalizer.normalize(input.replace('đ', 'd').replace('Đ', 'D'), Normalizer.Form.NFD);
        return NON_ASCII.matcher(DIACRITICS.matcher(noAccent).replaceAll("").toLowerCase(Locale.ROOT))
                .replaceAll(" ")
                .trim();
    }

    private static final class FeatureData {
        final String category, style, color, material, tags;
        final double[] imageVector, textVector;

        FeatureData(String category, String style, String color, String material, String tags,
                    double[] imageVector, double[] textVector) {
            this.category = category;
            this.style = style;
            this.color = color;
            this.material = material;
            this.tags = tags;
            this.imageVector = imageVector;
            this.textVector = textVector;
        }
    }
}