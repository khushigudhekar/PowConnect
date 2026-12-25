package com.namah.marketplace;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobile.client.Callback;
import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.namah.chat.ChatActivity;
import com.namah.chat.NewChatActivity;
import com.namah.pawconnect.LanguageManager;
import com.namah.pawconnect.R;
import com.ncorti.slidetoact.SlideToActView;

import org.imaginativeworld.whynotimagecarousel.ImageCarousel;
import org.imaginativeworld.whynotimagecarousel.model.CarouselItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ProductDetailsActivity extends AppCompatActivity {

    private ImageCarousel carousel;
    private TextView tvPrice, tvTitle, tvLocation, tvDate, tvDescription, tvSellerName;
    private ImageView ivSellerAvatar, btnFavorite, btnShare;
    private MaterialButton btnChat, btnAction;

    private LinearLayout layoutDefaultActions, layoutDonationAction;
    private SlideToActView sliderClaim;
    
    private String productId, currentUsername, sellerName, sellerFullName, sellerProfileImg, productTitle, productPrice, productTag;
    private boolean isFavorited = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_product_details);

        EdgeToEdge.enable(this);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            v.setPadding(insets.getInsets(WindowInsetsCompat.Type.systemBars()).left,
                    insets.getInsets(WindowInsetsCompat.Type.systemBars()).top,
                    insets.getInsets(WindowInsetsCompat.Type.systemBars()).right,
                    insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom);
            return insets;
        });

        productId = getIntent().getStringExtra("productId");
        if (productId == null) { finish(); return; }

        initializeViews();
        fetchCurrentUser();
        loadProductDetails();
    }

    private void initializeViews() {
        carousel = findViewById(R.id.carouselProductDetails);
        tvPrice = findViewById(R.id.tvProductPrice);
        tvTitle = findViewById(R.id.tvProductTitle);
        tvLocation = findViewById(R.id.tvProductLocation);
        tvDate = findViewById(R.id.tvPostDate);
        tvDescription = findViewById(R.id.tvProductDescription);
        tvSellerName = findViewById(R.id.tvSellerName);
        ivSellerAvatar = findViewById(R.id.ivSellerAvatar);
        btnFavorite = findViewById(R.id.btnFavorite);
        btnShare = findViewById(R.id.btnShare);
        btnChat = findViewById(R.id.btnChat);
        btnAction = findViewById(R.id.btnAction);

        layoutDefaultActions = findViewById(R.id.layoutDefaultActions);
        layoutDonationAction = findViewById(R.id.layoutDonationAction);
        sliderClaim = findViewById(R.id.sliderClaim);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        
        btnFavorite.setOnClickListener(v -> toggleWishlist());
        
        btnShare.setOnClickListener(v -> {
            Intent intent = new Intent(this, NewChatActivity.class);
            intent.putExtra("refId", productId);
            intent.putExtra("refType", "product");
            intent.putExtra("autoMessage", String.format(LanguageManager.getString(this, R.string.en_interested_general, R.string.hi_interested_general, R.string.mr_interested_general), productTitle));
            startActivity(intent);
        });

        btnChat.setOnClickListener(v -> startChatWithSeller(null));
        btnAction.setOnClickListener(v -> showPurchaseConfirmDialog());

        sliderClaim.setOnSlideCompleteListener(view -> {
            if (sellerName != null && sellerName.equals(currentUsername)) {
                Toast.makeText(this, LanguageManager.getString(this, R.string.en_cannot_buy_own, R.string.hi_cannot_buy_own, R.string.mr_cannot_buy_own), Toast.LENGTH_SHORT).show();
                sliderClaim.resetSlider();
                return;
            }

            String autoMsg = String.format(LanguageManager.getString(this, R.string.en_interested_donation, R.string.hi_interested_donation, R.string.mr_interested_donation), productTitle);
            startChatWithSeller(autoMsg);
            triggerInterestNotification(currentUsername, sellerName, productTitle);
            
//            Toast.makeText(this, "Interest Sent! 🎉", Toast.LENGTH_SHORT).show();
        });
    }

    private void showPurchaseConfirmDialog() {
        if (sellerName != null && sellerName.equals(currentUsername)) {
            Toast.makeText(this, LanguageManager.getString(this, R.string.en_cannot_buy_own, R.string.hi_cannot_buy_own, R.string.mr_cannot_buy_own), Toast.LENGTH_SHORT).show();
            return;
        }

        String actionText = LanguageManager.getString(this, R.string.en_buy_item, R.string.hi_buy_item, R.string.mr_buy_item);
        
        new AlertDialog.Builder(this, R.style.CustomDialogTheme)
                .setTitle(LanguageManager.getString(this, R.string.en_confirm_interest, R.string.hi_confirm_interest, R.string.mr_confirm_interest))
                .setMessage(String.format(LanguageManager.getString(this, R.string.en_confirm_action_msg, R.string.hi_confirm_action_msg, R.string.mr_confirm_action_msg), actionText))
                .setPositiveButton(LanguageManager.getString(this, R.string.en_confirm, R.string.hi_confirm, R.string.mr_confirm), (dialog, which) -> {
                    String autoMsg = String.format(LanguageManager.getString(this, R.string.en_interested_buy, R.string.hi_interested_buy, R.string.mr_interested_buy), productTitle, productPrice);
                    startChatWithSeller(autoMsg);
                    triggerInterestNotification(currentUsername, sellerName, productTitle);
                })
                .setNegativeButton(LanguageManager.getString(this, R.string.en_cancel, R.string.hi_cancel, R.string.mr_cancel), null)
                .show();
    }

    private void fetchCurrentUser() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");
                runOnUiThread(() -> checkWishlistStatus());
            }
            @Override public void onError(Exception e) {}
        });
    }

    private void loadProductDetails() {
        DatabaseReference ref = FirebaseDatabase.getInstance().getReference("Products").child(productId);
        ref.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) return;

                productTitle = snapshot.child("title").getValue(String.class);
                productPrice = snapshot.child("price").getValue(String.class);
                String loc = snapshot.child("location").getValue(String.class);
                String desc = snapshot.child("description").getValue(String.class);
                productTag = snapshot.child("tag").getValue(String.class);
                sellerName = snapshot.child("sellerName").getValue(String.class);
                List<String> images = (List<String>) snapshot.child("images").getValue();

                tvTitle.setText(productTitle);
                tvPrice.setText(productPrice);
                tvLocation.setText(loc);
                tvDescription.setText(desc);

                if ("DONATE".equalsIgnoreCase(productTag)) {
                    layoutDefaultActions.setVisibility(View.GONE);
                    layoutDonationAction.setVisibility(View.VISIBLE);
                } else {
                    layoutDefaultActions.setVisibility(View.VISIBLE);
                    layoutDonationAction.setVisibility(View.GONE);
                    
                    btnAction.setText(LanguageManager.getString(ProductDetailsActivity.this, R.string.en_buy_now, R.string.hi_buy_now, R.string.mr_buy_now));
                    btnAction.setBackgroundTintList(getResources().getColorStateList(R.color.paw_secondary));
                }

                if (images != null) {
                    List<CarouselItem> carouselItems = new ArrayList<>();
                    for (String url : images) carouselItems.add(new CarouselItem(url));
                    carousel.setData(carouselItems);
                }

                loadSellerDetails(sellerName);
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void loadSellerDetails(String name) {
        FirebaseDatabase.getInstance().getReference("Users").child(name)
                .addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                sellerFullName = snapshot.child("fullName").getValue(String.class);
                sellerProfileImg = snapshot.child("profileImage").getValue(String.class);
                String role = snapshot.child("role").getValue(String.class);

                String displayName = sellerFullName != null ? sellerFullName : sellerName;
                if ("Vet".equalsIgnoreCase(role)) {
                    displayName = "Dr. " + displayName;
                }
                tvSellerName.setText(displayName);
                
                if (sellerProfileImg != null && !sellerProfileImg.isEmpty()) {
                    Glide.with(ProductDetailsActivity.this).load(sellerProfileImg).placeholder(R.drawable.placeholder_profile).into(ivSellerAvatar);
                }
                else ivSellerAvatar.setImageResource(R.drawable.placeholder_profile);
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void checkWishlistStatus() {
        FirebaseDatabase.getInstance().getReference("Wishlist").child(currentUsername).child(productId)
                .addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                isFavorited = snapshot.exists();
                if (isFavorited) {
                    btnFavorite.setImageResource(R.drawable.ic_heart_fill_svg);
                    btnFavorite.setColorFilter(getResources().getColor(R.color.paw_accent_love));
                } else {
                    btnFavorite.setImageResource(R.drawable.ic_heart_svg);
                    btnFavorite.setColorFilter(null);
                }
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void toggleWishlist() {
        DatabaseReference wishRef = FirebaseDatabase.getInstance().getReference("Wishlist").child(currentUsername).child(productId);
        if (isFavorited) wishRef.removeValue();
        else wishRef.setValue(true);
    }

    private void triggerInterestNotification(String buyer, String seller, String productTitle) {

        okhttp3.OkHttpClient client = new okhttp3.OkHttpClient();

        try {
            org.json.JSONObject json = new org.json.JSONObject();
            json.put("senderId", buyer);
            json.put("receiverId", seller);
            json.put("productTitle", productTitle);

            okhttp3.RequestBody body = okhttp3.RequestBody.create(
                    okhttp3.MediaType.parse("application/json"),
                    json.toString()
            );

            okhttp3.Request request = new okhttp3.Request.Builder()
                    .url("https://bm2l3f1d9b.execute-api.ap-south-1.amazonaws.com/default/sendInterestNotification")
                    .post(body)
                    .build();

            client.newCall(request).enqueue(new okhttp3.Callback() {
                @Override
                public void onFailure(@NonNull okhttp3.Call call, @NonNull java.io.IOException e) {
                    Log.e("LAMBDA", "Notification failed", e);
                }

                @Override
                public void onResponse(@NonNull okhttp3.Call call, @NonNull okhttp3.Response response) {
                    Log.d("LAMBDA", "Notification triggered");
                }
            });

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    private void startChatWithSeller(String message) {
        if (sellerName.equals(currentUsername)) {
            Toast.makeText(this, LanguageManager.getString(this, R.string.en_cannot_chat_self, R.string.hi_cannot_chat_self, R.string.mr_cannot_chat_self), Toast.LENGTH_SHORT).show();
            return;
        }
        
        Intent intent = new Intent(this, InquiriesActivity.class);

        intent.putExtra("otherUserId", sellerName);
        intent.putExtra("otherUserName", tvSellerName.getText().toString());
        intent.putExtra("otherUserProfile", sellerProfileImg);

        intent.putExtra("refId", productId);
        intent.putExtra("refType", "product");
        if (message != null) {
            intent.putExtra("autoMessage", message);
        } else {
            intent.putExtra("autoMessage", String.format(LanguageManager.getString(this, R.string.en_interested_general, R.string.hi_interested_general, R.string.mr_interested_general), productTitle));
        }
        startActivity(intent);
    }
}
