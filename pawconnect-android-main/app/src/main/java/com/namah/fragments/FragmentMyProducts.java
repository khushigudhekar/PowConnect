package com.namah.fragments;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobile.client.Callback;
import com.bumptech.glide.Glide;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.namah.marketplace.EditProductActivity;
import com.namah.pawconnect.LanguageManager;
import com.namah.pawconnect.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class FragmentMyProducts extends Fragment {

    private RecyclerView rvMyProducts;
    private MyProductAdapter adapter;
    private final List<MyProductModel> productList = new ArrayList<>();
    private View emptyState;
    private String currentUsername;

    public interface OnProductClickListener {
        void onProductClick(MyProductModel product);
    }

    public FragmentMyProducts() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        LanguageManager.updateResource(requireContext(), LanguageManager.getLang(requireContext()));
        View view = inflater.inflate(R.layout.fragment_my_products, container, false);

        rvMyProducts = view.findViewById(R.id.rvMyProducts);
        emptyState = view.findViewById(R.id.emptyState);
        
        rvMyProducts.setLayoutManager(new LinearLayoutManager(getContext()));

        updateUIStrings(view);
        fetchUserAndLoadProducts();

        return view;
    }

    private void updateUIStrings(View v) {
        if (emptyState != null) {
//            TextView tvEmpty = emptyState.findViewById(R.id.tvEmpty);
//            if (tvEmpty == null) {
//                if (emptyState instanceof ViewGroup) {
//                    ViewGroup vg = (ViewGroup) emptyState;
//                    for (int i = 0; i < vg.getChildCount(); i++) {
//                        if (vg.getChildAt(i) instanceof TextView) {
//                            ((TextView) vg.getChildAt(i)).setText(LanguageManager.getString(requireContext(), R.string.en_no_products, R.string.hi_no_products, R.string.mr_no_products));
//                            break;
//                        }
//                    }
//                }
//            } else {
//                tvEmpty.setText(LanguageManager.getString(requireContext(), R.string.en_no_products, R.string.hi_no_products, R.string.mr_no_products));
//            }
        }
    }

    private void fetchUserAndLoadProducts() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");
                
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> setupMyProducts());
                }
            }

            @Override
            public void onError(Exception e) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> 
                        Toast.makeText(getContext(), LanguageManager.getString(requireContext(), R.string.en_auth_error, R.string.hi_auth_error, R.string.mr_auth_error), Toast.LENGTH_SHORT).show());
                }
            }
        });
    }

    private void setupMyProducts() {
        DatabaseReference ref = FirebaseDatabase.getInstance().getReference("Products");
        ref.orderByChild("sellerName").equalTo(currentUsername).addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                productList.clear();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    MyProductModel product = ds.getValue(MyProductModel.class);
                    if (product != null) {
                        productList.add(product);
                    }
                }

                if (productList.isEmpty()) {
                    if (emptyState != null) emptyState.setVisibility(View.VISIBLE);
                    rvMyProducts.setVisibility(View.GONE);
                } else {
                    if (emptyState != null) emptyState.setVisibility(View.GONE);
                    rvMyProducts.setVisibility(View.VISIBLE);
                    if (adapter == null) {
                        adapter = new MyProductAdapter(getContext(), productList, FragmentMyProducts.this::showProductDetailsDialog);
                        rvMyProducts.setAdapter(adapter);
                    } else {
                        adapter.notifyDataSetChanged();
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (getContext() != null) 
                    Toast.makeText(getContext(), LanguageManager.getString(getContext(), R.string.en_failed_load_products, R.string.hi_failed_load_products, R.string.mr_failed_load_products), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showProductDetailsDialog(MyProductModel product) {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_my_product_details, null);
        
        AlertDialog dialog = new AlertDialog.Builder(requireContext(), R.style.CustomDialogTheme)
                .setView(dialogView)
                .create();

        ImageView ivProduct = dialogView.findViewById(R.id.ivDialogProduct);
        TextView tvName = dialogView.findViewById(R.id.tvDialogName);
        TextView tvPrice = dialogView.findViewById(R.id.tvDialogPrice);
        TextView tvStatus = dialogView.findViewById(R.id.tvDialogStatus);
        ImageView btnClose = dialogView.findViewById(R.id.btnCloseDialog);

        tvName.setText(product.getTitle());
        tvPrice.setText(product.getPrice());
        tvStatus.setText(product.getTag());

        if (product.getImages() != null && !product.getImages().isEmpty()) {
            Glide.with(this).load(product.getImages().get(0)).into(ivProduct);
        } else {
            ivProduct.setImageResource(android.R.drawable.ic_menu_gallery);
        }

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }
        
        View btnEdit = dialogView.findViewById(R.id.btnDialogEdit);
        if (btnEdit instanceof TextView) {
            ((TextView) btnEdit).setText(LanguageManager.getString(requireContext(), R.string.en_update, R.string.hi_update, R.string.mr_update));
        }
        if (btnEdit != null) {
            btnEdit.setOnClickListener(v -> {
                navigateToEdit(product);
                dialog.dismiss();
            });
        }
        
        View btnDialogSold = dialogView.findViewById(R.id.btnDialogSold);
        if (btnDialogSold instanceof TextView) {
            ((TextView) btnDialogSold).setText(LanguageManager.getString(requireContext(), R.string.en_mark_donation, R.string.hi_mark_donation, R.string.mr_mark_donation)); // Using mark donation key temporarily or add new
        }
        if (btnDialogSold != null) {
            btnDialogSold.setOnClickListener(v -> {
                markAsSold(product.getProductId());
                dialog.dismiss();
            });
        }

        View btnDeactivate = dialogView.findViewById(R.id.btnDialogDeactivate);
        if (btnDeactivate instanceof TextView) {
            ((TextView) btnDeactivate).setText(LanguageManager.getString(requireContext(), R.string.en_delete, R.string.hi_delete, R.string.mr_delete));
        }
        if (btnDeactivate != null) {
            btnDeactivate.setOnClickListener(v -> {
                deleteProduct(product.getProductId());
                dialog.dismiss();
            });
        }

        dialog.show();
        
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

    private void markAsSold(String productId) {
        DatabaseReference ref = FirebaseDatabase.getInstance()
                .getReference("Products")
                .child(productId);

        ref.child("status").setValue("sold")
                .addOnSuccessListener(aVoid -> {
                    if (getContext() != null)
                        Toast.makeText(getContext(), LanguageManager.getString(getContext(), R.string.en_marked_sold, R.string.hi_marked_sold, R.string.mr_marked_sold), Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    if (getContext() != null)
                        Toast.makeText(getContext(), String.format(LanguageManager.getString(getContext(), R.string.en_failed, R.string.hi_failed, R.string.mr_failed), e.getMessage()), Toast.LENGTH_SHORT).show();
                });
        ref.child("tag").setValue("sold");
    }


    private void navigateToEdit(MyProductModel product) {
        Intent intent = new Intent(requireContext(), EditProductActivity.class);
        intent.putExtra("productId", product.getProductId());
        intent.putExtra("productName", product.getTitle());
        intent.putExtra("productPrice", product.getPrice());
        startActivity(intent);
    }

    private void deleteProduct(String productId) {
        new AlertDialog.Builder(requireContext())
                .setTitle(LanguageManager.getString(requireContext(), R.string.en_delete_ad, R.string.hi_delete_ad, R.string.mr_delete_ad))
                .setMessage(LanguageManager.getString(requireContext(), R.string.en_delete_ad_msg, R.string.hi_delete_ad_msg, R.string.mr_delete_ad_msg))
                .setPositiveButton(LanguageManager.getString(requireContext(), R.string.en_delete, R.string.hi_delete, R.string.mr_delete), (dialog, which) -> 
                    FirebaseDatabase.getInstance().getReference("Products").child(productId).removeValue()
                            .addOnSuccessListener(aVoid -> {
                                if (getContext() != null)
                                    Toast.makeText(getContext(), LanguageManager.getString(getContext(), R.string.en_product_removed, R.string.hi_product_removed, R.string.mr_product_removed), Toast.LENGTH_SHORT).show();
                            })
                            .addOnFailureListener(e -> {
                                if (getContext() != null)
                                    Toast.makeText(getContext(), String.format(LanguageManager.getString(getContext(), R.string.en_failed, R.string.hi_failed, R.string.mr_failed), e.getMessage()), Toast.LENGTH_SHORT).show();
                            }))
                .setNegativeButton(LanguageManager.getString(requireContext(), R.string.en_cancel, R.string.hi_cancel, R.string.mr_cancel), null)
                .show();
    }

    public static class MyProductModel {
        public String productId, title, price, tag, location, sellerName;
        public List<String> images;

        public MyProductModel() {}

        public String getProductId() { return productId; }
        public String getTitle() { return title; }
        public String getPrice() { return price; }
        public String getTag() { return tag; }
        public List<String> getImages() { return images; }
    }

    private class MyProductAdapter extends RecyclerView.Adapter<MyProductAdapter.ViewHolder> {
        private final Context context;
        private final List<MyProductModel> productList;
        private final OnProductClickListener listener;

        public MyProductAdapter(Context context, List<MyProductModel> productList, OnProductClickListener listener) {
            this.context = context;
            this.productList = productList;
            this.listener = listener;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(LayoutInflater.from(context).inflate(R.layout.item_my_product, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            MyProductModel product = productList.get(position);

            holder.tvMyProductName.setText(product.getTitle());
            holder.tvMyProductPrice.setText(product.getPrice());
            holder.tvMyProductStatus.setText(product.getTag());

            if (product.getImages() != null && !product.getImages().isEmpty()) {
                Glide.with(context).load(product.getImages().get(0)).into(holder.ivMyProduct);
            } else {
                holder.ivMyProduct.setImageResource(android.R.drawable.ic_menu_gallery);
            }

            holder.itemView.setOnClickListener(v -> {
                if (listener != null) listener.onProductClick(product);
            });

            holder.btnDelete.setOnClickListener(v -> deleteProduct(product.getProductId()));
        }

        @Override
        public int getItemCount() { return productList.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            final ImageView ivMyProduct, btnDelete;
            final TextView tvMyProductName, tvMyProductPrice, tvMyProductStatus;

            ViewHolder(View itemView) {
                super(itemView);
                ivMyProduct = itemView.findViewById(R.id.ivMyProduct);
                tvMyProductName = itemView.findViewById(R.id.tvMyProductName);
                tvMyProductPrice = itemView.findViewById(R.id.tvMyProductPrice);
                tvMyProductStatus = itemView.findViewById(R.id.tvMyProductStatus);
                btnDelete = itemView.findViewById(R.id.btnDeleteProduct);
            }
        }
    }
}
