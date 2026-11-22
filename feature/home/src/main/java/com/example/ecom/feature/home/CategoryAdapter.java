package com.example.ecom.feature.home;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.ecom.core.data.Category;
import com.example.ecom.core.ui.image.InlineImageLoader;
import com.example.ecom.core.ui.shop.ShopViews;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.VH> {
    private final List<Category> items = new ArrayList<>();
    private final Consumer<Category> onClick;

    public CategoryAdapter(Consumer<Category> onClick) {
        this.onClick = onClick;
    }

    public void submit(List<Category> data) {
        items.clear();
        if (data != null) items.addAll(data);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_category, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Category cat = items.get(position);
        h.name.setText(cat.name);
        int defaultIcon = ShopViews.icon(cat.name);
        h.image.setImageResource(defaultIcon);
        h.image.setScaleType(ImageView.ScaleType.CENTER_CROP);

        if (cat.getImage() != null && !cat.getImage().isEmpty()) {
            InlineImageLoader.load(h.image, cat.getImage(), defaultIcon);
        }

        h.itemView.setOnClickListener(v -> onClick.accept(cat));
        h.itemView.setContentDescription("Xem danh mục " + cat.name);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView image;
        final TextView name;

        VH(View v) {
            super(v);
            image = v.findViewById(R.id.imageCategory);
            name = v.findViewById(R.id.textCategoryName);
        }
    }
}
