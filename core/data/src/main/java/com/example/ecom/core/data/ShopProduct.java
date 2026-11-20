package com.example.ecom.core.data;

/** A single product model shared by catalogue, detail and cart. Negative IDs are local samples. */
public final class ShopProduct {
    public final int id, stock;
    public final String name, description, category, imageUrl;
    public final long price;
    public final java.util.List<String> sizes;
    public final String material, color, style, sizeGuide;
    public final java.util.List<String> tags;

    public ShopProduct(int id, String name, long price, int stock, String category, String description, String imageUrl) {
        this(id, name, price, stock, category, description, imageUrl,
                java.util.Arrays.asList("S", "M", "L", "XL"),
                "Cotton cao cấp thoáng mát, co giãn 4 chiều",
                "Đa dạng (Trắng, Đen, Xám, Be)",
                "Form dáng thời trang Hàn Quốc, trẻ trung lịch lãm",
                "S (45-55kg) | M (55-65kg) | L (65-75kg) | XL (75-85kg)",
                java.util.Arrays.asList("#Fashion", "#ShobiStyle", "#NewArrival", "#Trending"));
    }

    public ShopProduct(int id, String name, long price, int stock, String category,
                       String description, String imageUrl, java.util.List<String> sizes,
                       String material, String color, String style, String sizeGuide, java.util.List<String> tags) {
        this.sizes = java.util.Collections.unmodifiableList(new java.util.ArrayList<>(sizes));
        this.id = id;
        this.name = name;
        this.price = price;
        this.stock = stock;
        this.category = category;
        this.description = description;
        this.imageUrl = imageUrl;
        this.material = material != null && !material.isEmpty() ? material : "Cotton cao cấp thoáng mát, co giãn 4 chiều";
        this.color = color != null && !color.isEmpty() ? color : "Đa dạng (Trắng, Đen, Xám, Be)";
        this.style = style != null && !style.isEmpty() ? style : "Form dáng thời trang Hàn Quốc, trẻ trung lịch lãm";
        this.sizeGuide = sizeGuide != null && !sizeGuide.isEmpty() ? sizeGuide : "S (45-55kg) | M (55-65kg) | L (65-75kg) | XL (75-85kg)";
        this.tags = tags != null && !tags.isEmpty() ? java.util.Collections.unmodifiableList(new java.util.ArrayList<>(tags)) : java.util.Arrays.asList("#Fashion", "#ShobiStyle", "#NewArrival");
    }

    public boolean isSample() {
        return id < 0;
    }
}
