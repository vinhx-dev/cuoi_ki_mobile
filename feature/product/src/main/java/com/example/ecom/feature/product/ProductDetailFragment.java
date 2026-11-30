package com.example.ecom.feature.product;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.annotation.*;
import com.example.ecom.core.data.*;
import com.example.ecom.core.navigation.*;
import com.example.ecom.core.ui.base.BaseFragment;
import com.example.ecom.core.ui.shop.*;
import com.example.ecom.core.ui.format.Formatter;
import com.google.android.material.button.MaterialButton;
import com.example.ecom.feature.product.data.ProductApi;
import com.example.ecom.feature.product.tryon.TryOnImages;
public class ProductDetailFragment extends BaseFragment {
    private boolean preparingTryOn;
    private int tryOnRequest;
    public ProductDetailFragment() {
        super(R.layout.fragment_product_detail);
    }
    @Override public void onViewCreated(@NonNull View view,@Nullable Bundle state) {
        super.onViewCreated(view,state);
        android.content.Context c=requireContext();
        ProductDetailViewModel vm=viewModel(ProductDetailViewModel.class);
        LinearLayout host=view.findViewById(R.id.shopContent);
        ScrollView scroll=new ScrollView(c);
        scroll.setFillViewport(true);
        LinearLayout content=ShopViews.column(c);
        int pad=ShopViews.dp(c,16);
        content.setPadding(pad,pad,pad,pad);
        scroll.addView(content);
        host.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout actions=ShopViews.row(c);
        actions.setPadding(pad,ShopViews.dp(c,6),pad,ShopViews.dp(c,6));
        actions.setBackgroundColor(0xFFFFFFFF);
        MaterialButton cart=ShopViews.button(c,"");
        cart.setContentDescription("Thêm vào giỏ hàng");
        cart.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        cart.setIconResource(com.example.ecom.core.ui.R.drawable.shop_cart);
        cart.setTextColor(ShopViews.ORANGE);
        cart.setIconTint(android.content.res.ColorStateList.valueOf(ShopViews.ORANGE));
        cart.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFFFF1E6));
        actions.addView(cart,new LinearLayout.LayoutParams(ShopViews.dp(c,80),-2));
        MaterialButton buy=ShopViews.button(c,"Mua ngay");
        LinearLayout.LayoutParams buyLp=new LinearLayout.LayoutParams(0,-2,1);
        buyLp.setMarginStart(ShopViews.dp(c,10));
        actions.addView(buy,buyLp);
        ((LinearLayout)view.findViewById(R.id.productPurchaseActions)).addView(actions);
        MaterialButton tryOn=view.findViewById(R.id.btnVirtualTryOn);
        tryOn.setEnabled(false);
        tryOn.setOnClickListener(v->openTryOn());
        getChildFragmentManager().setFragmentResultListener("open_try_on",getViewLifecycleOwner(),(key,result)->openTryOn());
        cart.setEnabled(false);
        buy.setEnabled(false);
        cart.setOnClickListener(v->openOptions(false));
        buy.setOnClickListener(v->openOptions(true));
        getChildFragmentManager().setFragmentResultListener("purchase",getViewLifecycleOwner(),(key,result)->vm.placeOrder(result.getInt("quantity"),result.getString("size"),apiCallback(id-> {
            UserActivityTracker.recordActivity(c, requireArguments().getInt(AppPages.ARG_PRODUCT_ID), UserActivityTracker.ACTION_PURCHASE);
            toast("Đã tạo đơn #"+id);
            AppRouter.toOrderDetail(this,id);
        }
        )));
        vm.product.observe(getViewLifecycleOwner(),p-> {
            content.removeAllViews();
            tryOn.setEnabled(!preparingTryOn);
            content.addView(ShopViews.image(c,p,400));
            TextView price=ShopViews.heading(c,Formatter.money(p.price));
            price.setTextColor(ShopViews.ORANGE);
            content.addView(price);
            content.addView(ShopViews.text(c,p.name,24,true));
            TextView stock=ShopViews.text(c,p.stock>0?"Còn "+p.stock+" sản phẩm":"Tạm hết hàng",13,false);
            stock.setPadding(0,ShopViews.dp(c,8),0,0);
            stock.setTextColor(ShopViews.MUTED);
            content.addView(stock);
            TextView description=ShopViews.text(c,p.description,15,false);
            description.setLineSpacing(ShopViews.dp(c,4),1);
            description.setPadding(0,ShopViews.dp(c,12),0,0);
            content.addView(description);

            // Thông số chi tiết sản phẩm
            com.google.android.material.card.MaterialCardView specsCard=new com.google.android.material.card.MaterialCardView(c);
            specsCard.setRadius(ShopViews.dp(c,12));
            specsCard.setCardElevation(0);
            specsCard.setStrokeWidth(ShopViews.dp(c,1));
            specsCard.setStrokeColor(0xFFE5E7EB);
            specsCard.setCardBackgroundColor(0xFFFFF9F5);
            LinearLayout specsLayout=ShopViews.column(c);
            int specPad=ShopViews.dp(c,14);
            specsLayout.setPadding(specPad,specPad,specPad,specPad);
            
            specsLayout.addView(ShopViews.text(c,"📌 Thông tin chi tiết sản phẩm",15,true));
            specsLayout.addView(ShopViews.text(c,"• Chất liệu: " + p.material,14,false));
            specsLayout.addView(ShopViews.text(c,"• Màu sắc: " + p.color,14,false));
            specsLayout.addView(ShopViews.text(c,"• Kiểu dáng: " + p.style,14,false));
            specsLayout.addView(ShopViews.text(c,"• Hướng dẫn chọn size: " + p.sizeGuide,14,false));
            if(p.tags!=null && !p.tags.isEmpty()) {
                specsLayout.addView(ShopViews.text(c,"• Thẻ: " + String.join(" ", p.tags),13,false));
            }
            specsCard.addView(specsLayout);
            LinearLayout.LayoutParams specsLp=new LinearLayout.LayoutParams(-1,-2);
            specsLp.setMargins(0,ShopViews.dp(c,14),0,ShopViews.dp(c,14));
            content.addView(specsCard,specsLp);

            content.addView(ShopViews.heading(c,"Sản phẩm tương tự"));
            LinearLayout related=ShopViews.row(c);
            int count=0;
            java.util.List<ShopProduct> candidates=new java.util.ArrayList<>();
            if(p.isSample()) {
                candidates.add(ShopCatalog.get(-5));
                candidates.add(ShopCatalog.get(-8));
            }
            else {
                /* Only real, previously loaded products may accompany real detail. */
                candidates.addAll(ShopCatalog.filter(ShopCatalog.real(),p.category,""));
            }
            for(ShopProduct other:candidates) {
                if(other==null||other.id==p.id||count==2)continue;
                View card=ShopViews.card(c,other,item->AppRouter.toProductDetail(this,item.id));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
                lp.setMargins(ShopViews.dp(c,4),0,ShopViews.dp(c,4),0);
                related.addView(card,lp);
                count++;
            }
            content.addView(related);
            if(count==0)content.addView(ShopViews.text(c,"Chưa có sản phẩm tương tự",14,false));
            boolean enabled=p.stock>0&&!Boolean.TRUE.equals(vm.ordering.getValue());
            cart.setEnabled(enabled);
            buy.setEnabled(enabled);
        }
        );
        vm.ordering.observe(getViewLifecycleOwner(),busy-> {
            ShopProduct p=vm.product.getValue();
            cart.setEnabled(!busy&&p!=null&&p.stock>0);
            buy.setEnabled(!busy&&p!=null&&p.stock>0);
            buy.setText(busy?"Đang xử lý…":"Mua ngay");
        }
        );
        vm.error.observe(getViewLifecycleOwner(),error-> {
            if(error!=null&&!error.isEmpty()) {
                content.removeAllViews();
                content.addView(ShopViews.heading(c,"Không thể tải sản phẩm"));
                content.addView(ShopViews.text(c,error,14,false));
                MaterialButton retry=ShopViews.button(c,"Thử lại");
                retry.setOnClickListener(v->vm.load(requireArguments().getInt(AppPages.ARG_PRODUCT_ID)));
                content.addView(retry);
            }
        }
        );
        int targetId = requireArguments().getInt(AppPages.ARG_PRODUCT_ID);
        vm.load(targetId);
        if (targetId > 0) {
            UserActivityTracker.recordActivity(c, targetId, UserActivityTracker.ACTION_VIEW);
        }
        new ProductApi(requireContext()).trackView(targetId);
    }
    private void openOptions(boolean buy) {
        if(getChildFragmentManager().findFragmentByTag("product_options")!=null)return;
        ShopProduct p=viewModel(ProductDetailViewModel.class).product.getValue();
        if(p!=null)ProductOptionBottomSheet.create(p.id,buy).show(getChildFragmentManager(),"product_options");
    }
    private void openTryOn() {
        ShopProduct p=viewModel(ProductDetailViewModel.class).product.getValue();
        if(p==null || preparingTryOn) return;
        View original=getView();
        int request=++tryOnRequest;
        preparingTryOn=true;
        original.findViewById(R.id.btnVirtualTryOn).setEnabled(false);
        TryOnImages.prepareNavigation(requireContext(),p.imageUrl,source->{
            if(request!=tryOnRequest) return;
            preparingTryOn=false;
            if(getView()!=original) return;
            original.findViewById(R.id.btnVirtualTryOn).setEnabled(true);
            if(!isResumed()) return;
            AppRouter.toVirtualTryOn(this,p.id,p.name,source);
        });
    }
    @Override public void onDestroyView() {
        tryOnRequest++;
        preparingTryOn=false;
        super.onDestroyView();
    }
}
