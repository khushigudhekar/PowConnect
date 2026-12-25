package com.namah.fragments;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobile.client.Callback;
import com.bumptech.glide.Glide;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.namah.marketplace.AddProductActivity;
import com.namah.marketplace.MarketManageActivity;
import com.namah.marketplace.ProductDetailsActivity;
import com.namah.marketplace.WishlistActivity;
import com.namah.pawconnect.LanguageManager;
import com.namah.pawconnect.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class FragmentMarket extends Fragment {

    private RecyclerView rvMarketListings;
    private MarketAdapter adapter;
    private List<ProductModel> productList = new ArrayList<>();
    private List<ProductModel> filteredList = new ArrayList<>();
    private ChipGroup chipGroup;
    private String currentUsername;
    private EditText etSearch;
    private String selectedCategory = "All";

    public FragmentMarket() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        LanguageManager.updateResource(requireContext(), LanguageManager.getLang(requireContext()));
        View view = inflater.inflate(R.layout.fragment_market, container, false);

        rvMarketListings = view.findViewById(R.id.rvMarketListings);
        chipGroup = view.findViewById(R.id.chipGroupCategories);
        etSearch = view.findViewById(R.id.etSearchMarket);
        
        rvMarketListings.setLayoutManager(new GridLayoutManager(getContext(), 2));

        view.findViewById(R.id.fabSell).setOnClickListener(v -> 
                startActivity(new Intent(getContext(), AddProductActivity.class)));

        view.findViewById(R.id.btnMarketChats).setOnClickListener(v -> 
                startActivity(new Intent(getContext(), MarketManageActivity.class)));

        // 🔥 Fix: Wishlist Navigation
        view.findViewById(R.id.btnWishlist).setOnClickListener(v -> 
                startActivity(new Intent(getContext(), WishlistActivity.class)));

        setupSearch();
        updateUIStrings(view);
        fetchCurrentUser();
        setupChipFilter();
        loadMarketData();

        return view;
    }

    private void setupSearch() {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilters(s.toString(), selectedCategory);
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void updateUIStrings(View v) {
        // Localize Chips
        ((Chip) v.findViewById(R.id.chipAll)).setText(LanguageManager.getString(requireContext(), R.string.en_all, R.string.hi_all, R.string.mr_all));
        ((Chip) v.findViewById(R.id.chipFood)).setText(LanguageManager.getString(requireContext(), R.string.en_hungry_meter, R.string.hi_hungry_meter, R.string.mr_hungry_meter)); // Reusing food/hungry
        ((Chip) v.findViewById(R.id.chipAccessories)).setText(LanguageManager.getString(requireContext(), R.string.en_accessories, R.string.hi_accessories, R.string.mr_accessories));
        ((Chip) v.findViewById(R.id.chipDonate)).setText(LanguageManager.getString(requireContext(), R.string.en_donate, R.string.hi_donate, R.string.mr_donate));
        ((Chip) v.findViewById(R.id.chipAdoption)).setText(LanguageManager.getString(requireContext(), R.string.en_adoption, R.string.hi_adoption, R.string.mr_adoption));
    }

    private void fetchCurrentUser() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");
                
                // Refresh adapter once username is fetched so wishlist listeners can be attached
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        if (adapter != null) adapter.notifyDataSetChanged();
                    });
                }
            }
            @Override public void onError(Exception e) {}
        });
    }

    private void setupChipFilter() {
        chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int checkedId = checkedIds.get(0);
            if (checkedId == R.id.chipAll) selectedCategory = "All";
            else if (checkedId == R.id.chipFood) selectedCategory = "Food";
            else if (checkedId == R.id.chipAccessories) selectedCategory = "Accessories";
            else if (checkedId == R.id.chipDonate) selectedCategory = "Donate";
            else if (checkedId == R.id.chipAdoption) selectedCategory = "Adoption";
            
            applyFilters(etSearch.getText().toString(), selectedCategory);
        });
    }

    private void loadMarketData() {
        DatabaseReference ref = FirebaseDatabase.getInstance().getReference("Products");
        ref.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                productList.clear();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    ProductModel product = ds.getValue(ProductModel.class);

                    if (product != null) {
                        // 🔥 Skip sold products
                        if (product.getTag() != null && product.getTag().equalsIgnoreCase("sold")) {
                            continue;
                        }
                        productList.add(product);
                    }
                }
                applyFilters(etSearch.getText().toString(), selectedCategory);
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void applyFilters(String query, String category) {
        filteredList.clear();
        String lowerQuery = query.toLowerCase().trim();

        for (ProductModel p : productList) {
            boolean matchesCategory = false;
            
            if (category.equals("All")) {
                matchesCategory = true;
            } else if (category.equals("Donate")) {
                matchesCategory = p.getTag() != null && p.getTag().equalsIgnoreCase("DONATE");
            } else if (category.equals("Food")) {
                // Hungry Meter logic: Some apps use "Food", some use "Hungry Meter"
                matchesCategory = p.getCategory() != null && (p.getCategory().equalsIgnoreCase("Food") || p.getCategory().equalsIgnoreCase("Hungry Meter"));
            } else {
                matchesCategory = p.getCategory() != null && p.getCategory().equalsIgnoreCase(category);
            }

            boolean matchesQuery = lowerQuery.isEmpty() || 
                    (p.getTitle() != null && p.getTitle().toLowerCase().contains(lowerQuery)) ||
                    (p.getCategory() != null && p.getCategory().toLowerCase().contains(lowerQuery));

            if (matchesCategory && matchesQuery) {
                filteredList.add(p);
            }
        }

        if (adapter == null && getContext() != null) {
            adapter = new MarketAdapter(getContext(), filteredList);
            rvMarketListings.setAdapter(adapter);
        } else if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
    }

    public static class ProductModel {
        private String status, productId, title, price, location, category, tag;
        private List<String> images;
        public ProductModel() {}

        public String getStatus() { return status; }
        public String getProductId() { return productId; }
        public String getTitle() { return title; }
        public String getPrice() { return price; }
        public String getLocation() { return location; }
        public String getCategory() { return category; }
        public String getTag() { return tag; }
        public List<String> getImages() { return images; }
    }

    private class MarketAdapter extends RecyclerView.Adapter<MarketAdapter.ViewHolder> {
        private Context context;
        private List<ProductModel> list;

        public MarketAdapter(Context context, List<ProductModel> list) {
            this.context = context; this.list = list;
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

            holder.btnFav.setImageResource(R.drawable.ic_heart_svg);
            holder.btnFav.setColorFilter(null);

            if (currentUsername != null) {
                DatabaseReference wishRef = FirebaseDatabase.getInstance().getReference("Wishlist")
                        .child(currentUsername).child(product.getProductId());
                
                wishRef.addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (snapshot.exists()) {
                            holder.btnFav.setImageResource(R.drawable.ic_heart_fill_svg);
                            holder.btnFav.setColorFilter(context.getResources().getColor(R.color.paw_accent_love));
                        } else {
                            holder.btnFav.setImageResource(R.drawable.ic_heart_svg);
                            holder.btnFav.setColorFilter(null);
                        }
                    }
                    @Override public void onCancelled(@NonNull DatabaseError error) {}
                });

                holder.btnFav.setOnClickListener(v -> {
                    wishRef.addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(@NonNull DataSnapshot snapshot) {
                            if (snapshot.exists()) wishRef.removeValue();
                            else wishRef.setValue(true);
                        }
                        @Override public void onCancelled(@NonNull DatabaseError error) {}
                    });
                });
            } else {
                holder.btnFav.setOnClickListener(v -> 
                    Toast.makeText(context, LanguageManager.getString(context, R.string.en_loading_user, R.string.hi_loading_user, R.string.mr_loading_user), Toast.LENGTH_SHORT).show());
            }

            holder.itemView.setOnClickListener(v -> {
                Intent i = new Intent(context, ProductDetailsActivity.class);
                i.putExtra("productId", product.getProductId());
                context.startActivity(i);
            });
        }

        @Override
        public int getItemCount() { return list.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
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
