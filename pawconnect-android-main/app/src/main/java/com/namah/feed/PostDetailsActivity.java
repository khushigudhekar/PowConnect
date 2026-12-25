package com.namah.feed;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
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
import com.namah.chat.NewChatActivity;
import com.namah.pawconnect.LanguageManager;
import com.namah.pawconnect.R;
import com.namah.pawconnect.UserProfileActivity;

import org.imaginativeworld.whynotimagecarousel.ImageCarousel;
import org.imaginativeworld.whynotimagecarousel.model.CarouselItem;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import de.hdodenhof.circleimageview.CircleImageView;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class PostDetailsActivity extends AppCompatActivity {

    private String postId;
    private String currentUsername;
    private View postView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_post_details);

        postId = getIntent().getStringExtra("postId");
        postView = findViewById(R.id.postItem);

        findViewById(R.id.toolbar).setOnClickListener(v -> finish());

        fetchCurrentUser();
    }

    private void fetchCurrentUser() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");
                runOnUiThread(() -> loadPostDetails());
            }
            @Override
            public void onError(Exception e) {
                runOnUiThread(() -> loadPostDetails());
            }
        });
    }

    private void loadPostDetails() {
        if (postId == null) return;

        DatabaseReference postRef = FirebaseDatabase.getInstance().getReference("Posts").child(postId);
        postRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot ds) {
                if (!ds.exists()) {
                    Toast.makeText(PostDetailsActivity.this, "Post not found", Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }

                String uName = ds.child("userName").getValue(String.class);
                String caption = ds.child("caption").getValue(String.class);
                String location = ds.child("location").getValue(String.class);
                Long ts = ds.child("timestamp").getValue(Long.class);
                Integer likes = ds.child("likesCount").getValue(Integer.class);
                List<String> images = (List<String>) ds.child("images").getValue();

                bindPostData(uName, location, caption, images, ts != null ? ts : 0, likes != null ? likes : 0);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void bindPostData(String uName, String location, String caption, List<String> images, long ts, int likesCount) {
        TextView tvUserName = postView.findViewById(R.id.tvUserName);
        TextView tvLocation = postView.findViewById(R.id.tvLocation);
        TextView tvCaption = postView.findViewById(R.id.tvCaption);
        TextView tvLikes = postView.findViewById(R.id.tvLikes);
        TextView tvTime = postView.findViewById(R.id.tvTime);
        CircleImageView ivUserAvatar = postView.findViewById(R.id.ivUserAvatar);
        ImageCarousel carousel = postView.findViewById(R.id.carousel);
        ImageView btnLike = postView.findViewById(R.id.btnLike);
        ImageView btnComment = postView.findViewById(R.id.btnComment);
        ImageView btnSave = postView.findViewById(R.id.btnSave);
        ImageView btnPostMenu = postView.findViewById(R.id.btnPostMenu);

        tvUserName.setText(uName);
        tvLocation.setText(location);
        tvCaption.setText(caption);
        tvLikes.setText(String.format(LanguageManager.getString(this, R.string.en_likes, R.string.hi_likes, R.string.mr_likes), likesCount));
        tvTime.setText(calculateTimeAgo(ts));

        // Images
        List<CarouselItem> carouselItems = new ArrayList<>();
        if (images != null) {
            for (String url : images) carouselItems.add(new CarouselItem(url));
        }
        carousel.setData(carouselItems);

        // User Profile Image
        FirebaseDatabase.getInstance().getReference("Users").child(uName)
                .child("profileImage").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                String imgUrl = snapshot.getValue(String.class);
                if (imgUrl != null && !imgUrl.isEmpty()) {
                    Glide.with(PostDetailsActivity.this).load(imgUrl).placeholder(R.drawable.placeholder_profile).into(ivUserAvatar);
                }
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });

        // Like Status
        DatabaseReference likesRef = FirebaseDatabase.getInstance().getReference("Likes").child(postId);
        if (currentUsername != null) {
            likesRef.child(currentUsername).addValueEventListener(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (snapshot.exists()) btnLike.setImageResource(R.drawable.ic_heart_fill_svg);
                    else btnLike.setImageResource(R.drawable.ic_heart_svg);
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });
        }

        btnLike.setOnClickListener(v -> toggleLike(postId, uName, likesRef));

        // Save Status
        if (currentUsername != null) {
            DatabaseReference saveRef = FirebaseDatabase.getInstance().getReference("Saves").child(currentUsername).child(postId);
            saveRef.addValueEventListener(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (snapshot.exists()) btnSave.setImageResource(R.drawable.ic_bookmark_fill_svg);
                    else btnSave.setImageResource(R.drawable.ic_bookmark_svg);
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });
            btnSave.setOnClickListener(v -> {
                saveRef.addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (snapshot.exists()) saveRef.removeValue();
                        else saveRef.setValue(true);
                    }
                    @Override public void onCancelled(@NonNull DatabaseError error) {}
                });
            });
        }

        // Share (btnComment used as share)
        btnComment.setOnClickListener(v -> {
            Intent intent = new Intent(this, NewChatActivity.class);
            intent.putExtra("refId", postId);
            intent.putExtra("refType", "post");
            intent.putExtra("refImage", (images != null && !images.isEmpty()) ? images.get(0) : "");
            intent.putExtra("autoMessage", "Shared a post by @" + uName);
            startActivity(intent);
        });

        // Profile Navigation
        View.OnClickListener toProfile = v -> {
            Intent intent = new Intent(this, UserProfileActivity.class);
            intent.putExtra("userId", uName);
            startActivity(intent);
        };
        tvUserName.setOnClickListener(toProfile);
        ivUserAvatar.setOnClickListener(toProfile);

        if (uName.equals(currentUsername)) {
            btnPostMenu.setVisibility(View.VISIBLE);
            btnPostMenu.setOnClickListener(v -> showPostMenu(v));
        } else {
            btnPostMenu.setVisibility(View.GONE);
        }
    }

    private void toggleLike(String pId, String owner, DatabaseReference likesRef) {
        if (currentUsername == null) return;
        DatabaseReference postLikesRef = FirebaseDatabase.getInstance().getReference("Posts").child(pId).child("likesCount");

        likesRef.child(currentUsername).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    likesRef.child(currentUsername).removeValue();
                    postLikesRef.runTransaction(new com.google.firebase.database.Transaction.Handler() {
                        @NonNull @Override public com.google.firebase.database.Transaction.Result doTransaction(@NonNull com.google.firebase.database.MutableData currentData) {
                            Integer val = currentData.getValue(Integer.class);
                            currentData.setValue(val == null || val == 0 ? 0 : val - 1);
                            return com.google.firebase.database.Transaction.success(currentData);
                        }
                        @Override public void onComplete(DatabaseError error, boolean committed, DataSnapshot snapshot) {}
                    });
                } else {
                    likesRef.child(currentUsername).setValue(true);
                    postLikesRef.runTransaction(new com.google.firebase.database.Transaction.Handler() {
                        @NonNull @Override public com.google.firebase.database.Transaction.Result doTransaction(@NonNull com.google.firebase.database.MutableData currentData) {
                            Integer val = currentData.getValue(Integer.class);
                            currentData.setValue(val == null ? 1 : val + 1);
                            return com.google.firebase.database.Transaction.success(currentData);
                        }
                        @Override public void onComplete(DatabaseError error, boolean committed, DataSnapshot snapshot) {}
                    });
                }
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void showPostMenu(View v) {
        PopupMenu popup = new PopupMenu(this, v);
        popup.getMenu().add("Delete");
        popup.setOnMenuItemClickListener(item -> {
            if (item.getTitle().equals("Delete")) {
                FirebaseDatabase.getInstance().getReference("Posts").child(postId).removeValue()
                        .addOnCompleteListener(task -> finish());
            }
            return true;
        });
        popup.show();
    }

    private String calculateTimeAgo(long timestamp) {
        long diff = System.currentTimeMillis() - timestamp;
        long seconds = diff / 1000;
        long minutes = seconds / 60;
        long hours = minutes / 60;
        long days = hours / 24;
        if (days > 0) return days + " days ago";
        if (hours > 0) return hours + " hours ago";
        if (minutes > 0) return minutes + " minutes ago";
        return "Just now";
    }
}
