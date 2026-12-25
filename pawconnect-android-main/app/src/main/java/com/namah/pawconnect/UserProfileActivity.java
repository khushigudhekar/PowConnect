package com.namah.pawconnect;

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
import com.google.android.material.button.MaterialButton;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.namah.chat.ChatActivity;
import com.namah.feed.ManagePostsActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

import de.hdodenhof.circleimageview.CircleImageView;

// ✅ OKHTTP
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.MediaType;
import okhttp3.Response;

import org.json.JSONObject;
import org.json.JSONException;

import java.io.IOException;

public class UserProfileActivity extends AppCompatActivity {

    private TextView tvToolbarUsername, tvProfileName, tvProfileBio, tvPostCount, tvFollowers, tvFollowing;
    private CircleImageView ivUserAvatar;
    private RecyclerView rvUserPosts;
    private MaterialButton btnFollow;
    private UserGridAdapter adapter;
    private final List<UserGridModel> postList = new ArrayList<>();
    private String otherUserId, currentUsername, otherUserFullName, otherUserProfileImage;
    private boolean isFollowing = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_profile);

        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

//        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
//            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
//            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
//            return insets;
//        });

        otherUserId = getIntent().getStringExtra("userId");
        if (otherUserId == null) { finish(); return; }

        initializeViews();
        updateUIStrings();
        fetchCurrentUser();
    }

    private void initializeViews() {
        tvToolbarUsername = findViewById(R.id.tvToolbarUsername);
        tvProfileName = findViewById(R.id.tvProfileName);
        tvProfileBio = findViewById(R.id.tvProfileBio);
        tvPostCount = findViewById(R.id.tvPostCount);
        tvFollowers = findViewById(R.id.tvFollowersCount);
        tvFollowing = findViewById(R.id.tvFollowingCount);
        ivUserAvatar = findViewById(R.id.ivUserAvatar);
        rvUserPosts = findViewById(R.id.rvUserPosts);
        btnFollow = findViewById(R.id.btnFollow);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        btnFollow.setOnClickListener(v -> toggleFollow());

        findViewById(R.id.tvFollowersCount).setOnClickListener(v -> navigateToFollowList("followers"));
        findViewById(R.id.tvFollowingCount).setOnClickListener(v -> navigateToFollowList("following"));

        findViewById(R.id.btnMessage).setOnClickListener(v -> {
            Intent intent = new Intent(this, ChatActivity.class);
            intent.putExtra("otherUserId", otherUserId);
            intent.putExtra("otherUserName", otherUserFullName != null ? otherUserFullName : otherUserId);
            intent.putExtra("otherUserProfile", otherUserProfileImage);
            startActivity(intent);
        });

        rvUserPosts.setLayoutManager(new GridLayoutManager(this, 3));
        tvToolbarUsername.setText(otherUserId);
    }

    private void updateUIStrings() {
        findAndReplaceText(findViewById(R.id.main), "Posts",
                LanguageManager.getString(this, R.string.en_posts, R.string.hi_posts, R.string.mr_posts));

        findAndReplaceText(findViewById(R.id.main), "Followers",
                LanguageManager.getString(this, R.string.en_followers, R.string.hi_followers, R.string.mr_followers));

        findAndReplaceText(findViewById(R.id.main), "Following",
                LanguageManager.getString(this, R.string.en_following, R.string.hi_following, R.string.mr_following));

        MaterialButton btnMsg = findViewById(R.id.btnMessage);
        if (btnMsg != null)
            btnMsg.setText(LanguageManager.getString(this, R.string.en_message, R.string.hi_message, R.string.mr_message));
    }

    private void findAndReplaceText(View view, String target, String replacement) {
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                findAndReplaceText(vg.getChildAt(i), target, replacement);
            }
        } else if (view instanceof TextView) {
            TextView tv = (TextView) view;
            if (tv.getText().toString().equals(target)) {
                tv.setText(replacement);
            }
        }
    }

    private void fetchCurrentUser() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");

                runOnUiThread(() -> {
                    checkFollowStatus();
                    loadUserDetails();
                    loadUserPosts();
                    loadFollowCounts();
                });
            }
            @Override public void onError(Exception e) {}
        });
    }

    private void checkFollowStatus() {
        FirebaseDatabase.getInstance().getReference("Following")
                .child(currentUsername)
                .child(otherUserId)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        isFollowing = snapshot.exists();
                        if (isFollowing) {
                            btnFollow.setText(LanguageManager.getString(UserProfileActivity.this,
                                    R.string.en_following, R.string.hi_following, R.string.mr_following));
                        } else {
                            btnFollow.setText(LanguageManager.getString(UserProfileActivity.this,
                                    R.string.en_follow, R.string.hi_follow, R.string.mr_follow));
                        }
                    }
                    @Override public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    // ✅ UPDATED FOLLOW + LAMBDA CALL
    private void toggleFollow() {

        DatabaseReference followingRef = FirebaseDatabase.getInstance()
                .getReference("Following")
                .child(currentUsername)
                .child(otherUserId);

        DatabaseReference followersRef = FirebaseDatabase.getInstance()
                .getReference("Followers")
                .child(otherUserId)
                .child(currentUsername);

        if (isFollowing) {
            followingRef.removeValue();
            followersRef.removeValue();
        } else {

            Map<String, Object> data = new HashMap<>();
            data.put("followedAt", System.currentTimeMillis());
            data.put("type", "follow");

            followingRef.setValue(data);
            followersRef.setValue(data);

            triggerFollowNotification(otherUserId, currentUsername);
        }
    }

    // ✅ LAMBDA API CALL
    private void triggerFollowNotification(String followedUser, String followerUser) {

        OkHttpClient client = new OkHttpClient();

        try {
            JSONObject json = new JSONObject();
            json.put("followedUser", followedUser);
            json.put("followerUser", followerUser);

            RequestBody body = RequestBody.create(
                    MediaType.parse("application/json"),
                    json.toString()
            );

            Request request = new Request.Builder()
                    .url("https://0oj8owfv9l.execute-api.ap-south-1.amazonaws.com/default/pawconnect-newFollower-notification")
                    .post(body)
                    .build();

            client.newCall(request).enqueue(new okhttp3.Callback() {

                @Override
                public void onFailure(okhttp3.Call call, IOException e) {
                    // Optional: log error instead of showing toast
                    e.printStackTrace();
                }

                @Override
                public void onResponse(okhttp3.Call call, Response response) {
                    // Optional: log success
                    if (response != null) {
                        response.close(); // avoid memory leak
                    }
                }
            });

        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    private void loadFollowCounts() {
        DatabaseReference db = FirebaseDatabase.getInstance().getReference();
        db.child("Followers").child(otherUserId).addValueEventListener(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot s) { tvFollowers.setText(String.valueOf(s.getChildrenCount())); }
            @Override public void onCancelled(@NonNull DatabaseError e) {}
        });
        db.child("Following").child(otherUserId).addValueEventListener(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot s) { tvFollowing.setText(String.valueOf(s.getChildrenCount())); }
            @Override public void onCancelled(@NonNull DatabaseError e) {}
        });
    }

    private void navigateToFollowList(String type) {
        Intent intent = new Intent(this, FollowListActivity.class);
        intent.putExtra("userId", otherUserId);
        intent.putExtra("type", type);
        startActivity(intent);
    }

    private void loadUserDetails() {
        FirebaseDatabase.getInstance().getReference("Users")
                .child(otherUserId)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (snapshot.exists()) {
                            otherUserFullName = snapshot.child("fullName").getValue(String.class);
                            String bio = snapshot.child("bio").getValue(String.class);
                            otherUserProfileImage = snapshot.child("profileImage").getValue(String.class);
                            String role = snapshot.child("role").getValue(String.class);

                            String displayName = otherUserFullName != null ? otherUserFullName : otherUserId;
                            if ("Vet".equalsIgnoreCase(role)) {
                                displayName = "Dr. " + displayName;
                            }
                            
                            tvProfileName.setText(displayName);
                            tvProfileBio.setText(bio != null ? bio :
                                    LanguageManager.getString(UserProfileActivity.this,
                                            R.string.en_default_bio, R.string.hi_default_bio, R.string.mr_default_bio));

                            if (otherUserProfileImage != null && !otherUserProfileImage.isEmpty()) {
                                Glide.with(UserProfileActivity.this)
                                        .load(otherUserProfileImage)
                                        .placeholder(R.drawable.placeholder_profile)
                                        .into(ivUserAvatar);
                            } else {
                                ivUserAvatar.setImageResource(R.drawable.placeholder_profile);
                            }
                        }
                    }
                    @Override public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void loadUserPosts() {
        FirebaseDatabase.getInstance().getReference("Posts")
                .orderByChild("userName")
                .equalTo(otherUserId)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        postList.clear();
                        List<UserGridModel> tempList = new ArrayList<>();
                        for (DataSnapshot ds : snapshot.getChildren()) {
                            Boolean isArchived = ds.child("archived").getValue(Boolean.class);
                            if (isArchived != null && isArchived) continue;

                            List<String> images = (List<String>) ds.child("images").getValue();
                            if (images != null && !images.isEmpty())
                                tempList.add(new UserGridModel(ds.getKey(), images.get(0), images.size() > 1));
                        }

                        Collections.reverse(tempList);
                        postList.addAll(tempList);
                        tvPostCount.setText(String.valueOf(postList.size()));

                        if (adapter == null) {
                            adapter = new UserGridAdapter(UserProfileActivity.this, postList, otherUserId);
                            rvUserPosts.setAdapter(adapter);
                        } else adapter.notifyDataSetChanged();
                    }
                    @Override public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    public static class UserGridModel {
        String id, thumbUrl; boolean isMulti;
        public UserGridModel(String id, String url, boolean multi) {
            this.id = id; this.thumbUrl = url; this.isMulti = multi;
        }
    }

    private static class UserGridAdapter extends RecyclerView.Adapter<UserGridAdapter.ViewHolder> {

        Context context; List<UserGridModel> list; String userId;

        public UserGridAdapter(Context c, List<UserGridModel> l, String userId) {
            this.context = c; this.list = l; this.userId = userId;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int t) {
            return new ViewHolder(LayoutInflater.from(context)
                    .inflate(R.layout.item_post_grid, p, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder h, int p) {
            UserGridModel m = list.get(p);
            Glide.with(context).load(m.thumbUrl).into(h.ivThumb);
            h.ivMulti.setVisibility(m.isMulti ? View.VISIBLE : View.GONE);

            h.itemView.setOnClickListener(v -> {
                Intent i = new Intent(context, ManagePostsActivity.class);
                i.putExtra("postId", m.id);
                i.putExtra("userId", userId);
                i.putExtra("type", "other");
                context.startActivity(i);
            });
        }

        @Override
        public int getItemCount() { return list.size(); }

        static class ViewHolder extends RecyclerView.ViewHolder {
            ImageView ivThumb, ivMulti;
            public ViewHolder(View itemView) {
                super(itemView);
                ivThumb = itemView.findViewById(R.id.ivGridPost);
                ivMulti = itemView.findViewById(R.id.ivMultiIndicator);
            }
        }
    }
}
