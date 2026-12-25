package com.namah.feed;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.PopupMenu;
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
import com.namah.pawconnect.LanguageManager;
import com.namah.pawconnect.R;

import org.imaginativeworld.whynotimagecarousel.ImageCarousel;
import org.imaginativeworld.whynotimagecarousel.model.CarouselItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import de.hdodenhof.circleimageview.CircleImageView;

public class ManagePostsActivity extends AppCompatActivity {

    private RecyclerView rvManagePosts;
    private ManageAdapter adapter;
    private final List<ManagePostModel> postList = new ArrayList<>();
    private View emptyState;
    private String currentUsername;
    private String viewType = "my_posts"; // "my_posts", "saved", "archived", or "other"
    private String targetUserId; 
    private int startIndex = 0;
    private String targetPostId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_posts);

        // Enable fullscreen / edge-to-edge
        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        rvManagePosts = findViewById(R.id.rvManagePosts);
        emptyState = findViewById(R.id.emptyState);
        rvManagePosts.setLayoutManager(new LinearLayoutManager(this));

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        if (getIntent().hasExtra("type")) viewType = getIntent().getStringExtra("type");
        targetUserId = getIntent().getStringExtra("userId");
        startIndex = getIntent().getIntExtra("startIndex", 0);
        targetPostId = getIntent().getStringExtra("postId");

        fetchCurrentUserAndLoad();
    }

    private void fetchCurrentUserAndLoad() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");
                
                if (targetUserId == null) targetUserId = currentUsername;

                runOnUiThread(() -> {
                    updateHeaderTitle();
                    loadPosts();
                });
            }
            @Override
            public void onError(Exception e) {}
        });
    }

    private void updateHeaderTitle() {
        TextView tvTitle = findViewById(R.id.tvTitle);
        if (viewType.equals("saved")) tvTitle.setText(LanguageManager.getString(this, R.string.en_saved_posts, R.string.hi_saved_posts, R.string.mr_saved_posts));
        else if (viewType.equals("archived")) tvTitle.setText(LanguageManager.getString(this, R.string.en_archived_posts, R.string.hi_archived_posts, R.string.mr_archived_posts));
        else if (viewType.equals("other")) tvTitle.setText(LanguageManager.getString(this, R.string.en_posts, R.string.hi_posts, R.string.mr_posts));
        else tvTitle.setText(LanguageManager.getString(this, R.string.en_my_posts, R.string.hi_my_posts, R.string.mr_my_posts));
    }

    private void loadPosts() {
        DatabaseReference ref = FirebaseDatabase.getInstance().getReference();
        if (viewType.equals("saved")) {
            loadSavedPosts(ref);
        } else {
            loadUserSpecificPosts(ref);
        }
    }

    private void loadUserSpecificPosts(DatabaseReference ref) {
        ref.child("Posts").orderByChild("userName").equalTo(targetUserId).addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                postList.clear();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    ManagePostModel model = ds.getValue(ManagePostModel.class);
                    if (model != null) {
                        if (viewType.equals("archived")) {
                            if (model.isArchived()) postList.add(model);
                        } else {
                            if (!model.isArchived()) postList.add(model);
                        }
                    }
                }
                Collections.reverse(postList);
                updateUI();
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void loadSavedPosts(DatabaseReference ref) {
        ref.child("Saves").child(currentUsername).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                postList.clear();
                if (!snapshot.exists()) { updateUI(); return; }
                
                final int totalSaves = (int) snapshot.getChildrenCount();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    String postId = ds.getKey();
                    ref.child("Posts").child(postId).addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(@NonNull DataSnapshot postSnap) {
                            ManagePostModel model = postSnap.getValue(ManagePostModel.class);
                            if (model != null) postList.add(model);
                            if (postList.size() == totalSaves) {
                                Collections.sort(postList, (o1, o2) -> Long.compare(o2.getTimestamp(), o1.getTimestamp()));
                                updateUI();
                            }
                        }
                        @Override public void onCancelled(@NonNull DatabaseError error) {}
                    });
                }
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void updateUI() {
        if (postList.isEmpty()) {
            emptyState.setVisibility(View.VISIBLE);
            rvManagePosts.setVisibility(View.GONE);
        } else {
            emptyState.setVisibility(View.GONE);
            rvManagePosts.setVisibility(View.VISIBLE);
            if (adapter == null) {
                adapter = new ManageAdapter(this, postList, currentUsername);
                rvManagePosts.setAdapter(adapter);
                
                if (targetPostId != null) {
                    for (int i = 0; i < postList.size(); i++) {
                        if (postList.get(i).getPostId().equals(targetPostId)) {
                            rvManagePosts.scrollToPosition(i);
                            break;
                        }
                    }
                } else {
                    rvManagePosts.scrollToPosition(startIndex);
                }
            } else {
                adapter.notifyDataSetChanged();
            }
        }
    }

    public static class ManagePostModel {
        private String postId, userName, location, caption;
        private List<String> images;
        private long timestamp;
        private int likesCount;
        private boolean archived;
        public ManagePostModel() {}
        public String getPostId() { return postId; }
        public String getUserName() { return userName; }
        public String getLocation() { return location; }
        public List<String> getImages() { return images; }
        public String getCaption() { return caption; }
        public long getTimestamp() { return timestamp; }
        public int getLikesCount() { return likesCount; }
        public boolean isArchived() { return archived; }
    }

    private static class ManageAdapter extends RecyclerView.Adapter<ManageAdapter.ViewHolder> {
        private final Context context;
        private final List<ManagePostModel> list;
        private final String currentUsername;

        public ManageAdapter(Context context, List<ManagePostModel> list, String currentUsername) {
            this.context = context; this.list = list; this.currentUsername = currentUsername;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(LayoutInflater.from(context).inflate(R.layout.item_post, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            ManagePostModel post = list.get(position);
            holder.tvUserName.setText(post.getUserName());
            holder.tvLocation.setText(post.getLocation());
            holder.tvCaption.setText(post.getCaption());
            holder.tvLikes.setText(String.format(LanguageManager.getString(context, R.string.en_likes, R.string.hi_likes, R.string.mr_likes), post.getLikesCount()));
            holder.tvTime.setText(calculateTimeAgo(post.getTimestamp()));

            FirebaseDatabase.getInstance().getReference("Users").child(post.getUserName())
                    .child("profileImage").addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    String url = snapshot.getValue(String.class);
                    if (url != null && !url.isEmpty()) Glide.with(context).load(url).placeholder(R.drawable.placeholder_profile).into(holder.ivUserAvatar);
                    else holder.ivUserAvatar.setImageResource(R.drawable.placeholder_profile);
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });

            List<CarouselItem> carouselItems = new ArrayList<>();
            if (post.getImages() != null) {
                for (String url : post.getImages()) carouselItems.add(new CarouselItem(url));
            }
            holder.carousel.setData(carouselItems);

            DatabaseReference likesRef = FirebaseDatabase.getInstance().getReference("Likes").child(post.getPostId());
            likesRef.child(currentUsername).addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (snapshot.exists()) holder.btnLike.setImageResource(R.drawable.ic_heart_fill_svg);
                    else holder.btnLike.setImageResource(R.drawable.ic_heart_svg);
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });

            holder.btnLike.setOnClickListener(v -> toggleLike(post));

            DatabaseReference savesRef = FirebaseDatabase.getInstance().getReference("Saves").child(currentUsername).child(post.getPostId());
            savesRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (snapshot.exists()) holder.btnSave.setImageResource(R.drawable.ic_bookmark_fill_svg);
                    else holder.btnSave.setImageResource(R.drawable.ic_bookmark_svg);
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });

            holder.btnSave.setOnClickListener(v -> toggleSave(post));

            holder.btnMenu.setOnClickListener(v -> showPostMenu(v, post));
        }

        private void showPostMenu(View v, ManagePostModel post) {
            PopupMenu popup = new PopupMenu(context, v);
            if (post.getUserName().equals(currentUsername)) {
                popup.getMenu().add(post.isArchived() ? LanguageManager.getString(context, R.string.en_unarchive, R.string.hi_unarchive, R.string.mr_unarchive) : LanguageManager.getString(context, R.string.en_archive, R.string.hi_archive, R.string.mr_archive));
                popup.getMenu().add(LanguageManager.getString(context, R.string.en_delete, R.string.hi_delete, R.string.mr_delete));
            } else {
                popup.getMenu().add(LanguageManager.getString(context, R.string.en_report, R.string.hi_report, R.string.mr_report));
            }
            
            popup.setOnMenuItemClickListener(item -> {
                DatabaseReference postRef = FirebaseDatabase.getInstance().getReference("Posts").child(post.getPostId());
                String title = item.getTitle().toString();
                if (title.equals(LanguageManager.getString(context, R.string.en_archive, R.string.hi_archive, R.string.mr_archive))) postRef.child("archived").setValue(true);
                else if (title.equals(LanguageManager.getString(context, R.string.en_unarchive, R.string.hi_unarchive, R.string.mr_unarchive))) postRef.child("archived").setValue(false);
                else if (title.equals(LanguageManager.getString(context, R.string.en_delete, R.string.hi_delete, R.string.mr_delete))) postRef.removeValue();
                return true;
            });
            popup.show();
        }

        private void toggleLike(ManagePostModel post) {
            DatabaseReference likesRef = FirebaseDatabase.getInstance().getReference("Likes").child(post.getPostId()).child(currentUsername);
            DatabaseReference postRef = FirebaseDatabase.getInstance().getReference("Posts").child(post.getPostId()).child("likesCount");
            likesRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (snapshot.exists()) {
                        likesRef.removeValue();
                        postRef.setValue(post.getLikesCount() - 1);
                    } else {
                        likesRef.setValue(true);
                        postRef.setValue(post.getLikesCount() + 1);
                    }
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });
        }

        private void toggleSave(ManagePostModel post) {
            DatabaseReference saveRef = FirebaseDatabase.getInstance().getReference("Saves").child(currentUsername).child(post.getPostId());
            saveRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (snapshot.exists()) saveRef.removeValue();
                    else saveRef.setValue(true);
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });
        }

        private String calculateTimeAgo(long timestamp) {
            long diff = System.currentTimeMillis() - timestamp;
            long seconds = diff / 1000;
            long minutes = seconds / 60;
            long hours = minutes / 60;
            long days = hours / 24;
            if (days > 0) return String.format(LanguageManager.getString(context, R.string.en_days_ago, R.string.hi_days_ago, R.string.mr_days_ago), (int)days);
            if (hours > 0) return String.format(LanguageManager.getString(context, R.string.en_hours_ago, R.string.hi_hours_ago, R.string.mr_hours_ago), (int)hours);
            if (minutes > 0) return String.format(LanguageManager.getString(context, R.string.en_minutes_ago, R.string.hi_minutes_ago, R.string.mr_minutes_ago), (int)minutes);
            return LanguageManager.getString(context, R.string.en_just_now, R.string.hi_just_now, R.string.mr_just_now);
        }

        @Override
        public int getItemCount() { return list.size(); }

        static class ViewHolder extends RecyclerView.ViewHolder {
            CircleImageView ivUserAvatar;
            TextView tvUserName, tvLocation, tvLikes, tvCaption, tvTime;
            ImageCarousel carousel;
            ImageView btnLike, btnComment, btnSave, btnMenu;
            ViewHolder(View itemView) {
                super(itemView);
                ivUserAvatar = itemView.findViewById(R.id.ivUserAvatar);
                tvUserName = itemView.findViewById(R.id.tvUserName);
                tvLocation = itemView.findViewById(R.id.tvLocation);
                tvLikes = itemView.findViewById(R.id.tvLikes);
                tvCaption = itemView.findViewById(R.id.tvCaption);
                tvTime = itemView.findViewById(R.id.tvTime);
                carousel = itemView.findViewById(R.id.carousel);
                btnLike = itemView.findViewById(R.id.btnLike);
                btnComment = itemView.findViewById(R.id.btnComment);
                btnSave = itemView.findViewById(R.id.btnSave);
                btnMenu = itemView.findViewById(R.id.btnPostMenu);
            }
        }
    }
}
