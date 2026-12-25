package com.namah.marketplace;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobile.client.Callback;
import com.bumptech.glide.Glide;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.namah.pawconnect.LanguageManager;
import com.namah.pawconnect.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class WishlistActivity extends AppCompatActivity {

    private RecyclerView rvWishlist;
    private WishlistAdapter adapter;
    private final List<ProductModel> wishlistItems = new ArrayList<>();
    private String currentUsername;
    private View emptyState;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_wishlist);

        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        rvWishlist = findViewById(R.id.rvWishlist);
        emptyState = findViewById(R.id.emptyState);
        
        updateUIStrings();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        rvWishlist.setLayoutManager(new GridLayoutManager(this, 2));
        fetchUserAndLoadWishlist();
    }

    private void updateUIStrings() {
        TextView tvTitle = findViewById(R.id.tvTitle);
        if (tvTitle != null) tvTitle.setText(LanguageManager.getString(this, R.string.en_my_wishlist, R.string.hi_my_wishlist, R.string.mr_my_wishlist));

        if (emptyState != null && emptyState instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) emptyState;
            for (int i = 0; i < vg.getChildCount(); i++) {
                if (vg.getChildAt(i) instanceof TextView) {
                    ((TextView) vg.getChildAt(i)).setText(LanguageManager.getString(this, R.string.en_wishlist_empty, R.string.hi_wishlist_empty, R.string.mr_wishlist_empty));
                }
            }
        }
    }

    private void fetchUserAndLoadWishlist() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");
                runOnUiThread(() -> loadWishlist());
            }
            @Override public void onError(Exception e) {}
        });
    }

    private void loadWishlist() {
        DatabaseReference dbRef = FirebaseDatabase.getInstance().getReference();
        dbRef.child("Wishlist").child(currentUsername).addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists() || snapshot.getChildrenCount() == 0) {
                    wishlistItems.clear();
                    updateUI();
                    return;
                }

                final int totalItems = (int) snapshot.getChildrenCount();
                final AtomicInteger processedCount = new AtomicInteger(0);
                final List<ProductModel> tempProducts = new ArrayList<>();

                for (DataSnapshot ds : snapshot.getChildren()) {
                    String productId = ds.getKey();
                    dbRef.child("Products").child(productId).addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(@NonNull DataSnapshot productSnap) {
                            ProductModel product = productSnap.getValue(ProductModel.class);
                            if (product != null) {
                                tempProducts.add(product);
                            }
                            
                            if (processedCount.incrementAndGet() == totalItems) {
                                wishlistItems.clear();
                                wishlistItems.addAll(tempProducts);
                                updateUI();
                            }
                        }

                        @Override
                        public void onCancelled(@NonNull DatabaseError error) {
                            if (processedCount.incrementAndGet() == totalItems) {
                                wishlistItems.clear();
                                wishlistItems.addAll(tempProducts);
                                updateUI();
                            }
                        }
                    });
                }
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void updateUI() {
        if (wishlistItems.isEmpty()) {
            emptyState.setVisibility(View.VISIBLE);
            rvWishlist.setVisibility(View.GONE);
        } else {
            emptyState.setVisibility(View.GONE);
            rvWishlist.setVisibility(View.VISIBLE);
            if (adapter == null) {
                adapter = new WishlistAdapter(WishlistActivity.this, wishlistItems, currentUsername);
                rvWishlist.setAdapter(adapter);
            } else {
                adapter.notifyDataSetChanged();
            }
        }
    }

    public static class ProductModel {
        private String productId, title, price, location, tag, category;
        private List<String> images;
        public ProductModel() {}
        public String getProductId() { return productId; }
        public String getTitle() { return title; }
        public String getPrice() { return price; }
        public String getLocation() { return location; }
        public String getTag() { return tag; }
        public String getCategory() { return category; }
        public List<String> getImages() { return images; }
    }

    private static class WishlistAdapter extends RecyclerView.Adapter<WishlistAdapter.ViewHolder> {
        private Context context;
        private List<ProductModel> list;
        private String currentUsername;

        public WishlistAdapter(Context context, List<ProductModel> list, String currentUsername) {
            this.context = context;
            this.list = list;
            this.currentUsername = currentUsername;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(LayoutInflater.from(context).inflate(R.layout.item_marketplace_grid, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            ProductModel product = list.get(position);
            holder.tvName.setText(product.getTitle());
            holder.tvPrice.setText(product.getPrice());
            holder.tvLoc.setText(product.getLocation());
            holder.tvTag.setText(product.getTag());

            if (product.getImages() != null && !product.getImages().isEmpty()) {
                Glide.with(context).load(product.getImages().get(0)).into(holder.ivProd);
            }

            // Always filled heart in Wishlist activity
            holder.btnFav.setImageResource(R.drawable.ic_heart_fill_svg);
            holder.btnFav.setColorFilter(context.getResources().getColor(R.color.paw_accent_love));

            holder.btnFav.setOnClickListener(v -> {
                FirebaseDatabase.getInstance().getReference("Wishlist")
                        .child(currentUsername).child(product.getProductId()).removeValue();
                Toast.makeText(context, LanguageManager.getString(context, R.string.en_removed_wishlist, R.string.hi_removed_wishlist, R.string.mr_removed_wishlist), Toast.LENGTH_SHORT).show();
            });

            holder.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(context, ProductDetailsActivity.class);
                intent.putExtra("productId", product.getProductId());
                context.startActivity(intent);
            });
        }

        @Override
        public int getItemCount() { return list.size(); }

        static class ViewHolder extends RecyclerView.ViewHolder {
            ImageView ivProd, btnFav;
            TextView tvName, tvPrice, tvLoc, tvTag;
            ViewHolder(View itemView) {
                super(itemView);
                ivProd = itemView.findViewById(R.id.ivProduct);
                btnFav = itemView.findViewById(R.id.btnFavorite);
                tvName = itemView.findViewById(R.id.tvProductName);
                tvPrice = itemView.findViewById(R.id.tvPrice);
                tvLoc = itemView.findViewById(R.id.tvLocation);
                tvTag = itemView.findViewById(R.id.tvTag);
            }
        }
    }
}
