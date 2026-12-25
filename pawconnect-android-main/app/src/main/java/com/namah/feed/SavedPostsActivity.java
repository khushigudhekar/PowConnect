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
import com.namah.chat.NewChatActivity;
import com.namah.pawconnect.LanguageManager;
import com.namah.pawconnect.R;

import org.imaginativeworld.whynotimagecarousel.ImageCarousel;
import org.imaginativeworld.whynotimagecarousel.model.CarouselItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import de.hdodenhof.circleimageview.CircleImageView;

public class SavedPostsActivity extends AppCompatActivity {

    private RecyclerView rvSavedPosts;
    private SavedAdapter adapter;
    private final List<SavedPostModel> postList = new ArrayList<>();
    private View emptyState;
    private String currentUsername;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_saved_posts);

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

        rvSavedPosts = findViewById(R.id.rvSavedPosts);
        emptyState = findViewById(R.id.emptyState);
        rvSavedPosts.setLayoutManager(new LinearLayoutManager(this));

        updateUIStrings();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        fetchUserAndLoadSaves();
    }

    private void updateUIStrings() {
        TextView tvTitle = findViewById(R.id.tvTitle);
        if (tvTitle != null) {
            tvTitle.setText(LanguageManager.getString(this, R.string.en_saved_posts, R.string.hi_saved_posts, R.string.mr_saved_posts));
        }

        if (emptyState != null) {
//            TextView tvEmpty = emptyState.findViewById(R.id.tvEmpty);
//            if (tvEmpty == null) {
//                // Find first textview in linearlayout
//                if (emptyState instanceof ViewGroup) {
//                    ViewGroup vg = (ViewGroup) emptyState;
//                    for (int i = 0; i < vg.getChildCount(); i++) {
//                        if (vg.getChildAt(i) instanceof TextView) {
//                            ((TextView) vg.getChildAt(i)).setText(LanguageManager.getString(this, R.string.en_no_saved_posts, R.string.hi_no_saved_posts, R.string.mr_no_saved_posts));
//                            break;
//                        }
//                    }
//                }
//            } else {
//                tvEmpty.setText(LanguageManager.getString(this, R.string.en_no_saved_posts, R.string.hi_no_saved_posts, R.string.mr_no_saved_posts));
//            }
        }
    }

    private void fetchUserAndLoadSaves() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");
                runOnUiThread(() -> loadSavedPosts());
            }
            @Override
            public void onError(Exception e) {}
        });
    }

    private void loadSavedPosts() {
        DatabaseReference dbRef = FirebaseDatabase.getInstance().getReference();
        dbRef.child("Saves").child(currentUsername).addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                postList.clear();
                if (!snapshot.exists()) {
                    updateUI();
                    return;
                }

                final int totalSaves = (int) snapshot.getChildrenCount();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    String postId = ds.getKey();
                    dbRef.child("Posts").child(postId).addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(@NonNull DataSnapshot postSnap) {
                            SavedPostModel model = postSnap.getValue(SavedPostModel.class);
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
            rvSavedPosts.setVisibility(View.GONE);
        } else {
            emptyState.setVisibility(View.GONE);
            rvSavedPosts.setVisibility(View.VISIBLE);
            if (adapter == null) {
                adapter = new SavedAdapter(this, postList, currentUsername);
                rvSavedPosts.setAdapter(adapter);
            } else {
                adapter.notifyDataSetChanged();
            }
        }
    }

    public static class SavedPostModel {
        private String postId, userName, location, caption;
        private List<String> images;
        private long timestamp;
        private int likesCount;
        public SavedPostModel() {}
        public String getPostId() { return postId; }
        public String getUserName() { return userName; }
        public String getLocation() { return location; }
        public List<String> getImages() { return images; }
        public String getCaption() { return caption; }
        public long getTimestamp() { return timestamp; }
        public int getLikesCount() { return likesCount; }
    }

    private static class SavedAdapter extends RecyclerView.Adapter<SavedAdapter.ViewHolder> {
        private Context context;
        private List<SavedPostModel> list;
        private String currentUsername;

        public SavedAdapter(Context context, List<SavedPostModel> list, String currentUsername) {
            this.context = context; this.list = list; this.currentUsername = currentUsername;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(LayoutInflater.from(context).inflate(R.layout.item_post, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            SavedPostModel post = list.get(position);
            holder.tvUserName.setText(post.getUserName());
            holder.tvLocation.setText(post.getLocation());
            holder.tvCaption.setText(post.getCaption());
            holder.tvLikes.setText(String.format(LanguageManager.getString(context, R.string.en_likes, R.string.hi_likes, R.string.mr_likes), post.getLikesCount()));

            // Profile Pic of original author
            FirebaseDatabase.getInstance().getReference("Users").child(post.getUserName())
                    .child("profileImage").addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    String url = snapshot.getValue(String.class);
                    if (url != null && !url.isEmpty()) {
                        Glide.with(context).load(url).placeholder(R.drawable.placeholder_profile).into(holder.ivUserAvatar);
                    } else {
                        holder.ivUserAvatar.setImageResource(R.drawable.placeholder_profile);
                    }
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });

            List<CarouselItem> carouselItems = new ArrayList<>();
            if (post.getImages() != null) {
                for (String url : post.getImages()) carouselItems.add(new CarouselItem(url));
            }
            holder.carousel.setData(carouselItems);

            // Like status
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

            // Share functionality (btnComment is used for sharing in this app)
            holder.btnComment.setOnClickListener(v -> {
                Intent intent = new Intent(context, NewChatActivity.class);
                intent.putExtra("refId", post.getPostId());
                intent.putExtra("refType", "post");
                intent.putExtra("refUserId", post.getUserName());
                String preview = post.getCaption().length() > 30 ? post.getCaption().substring(0, 30) + "..." : post.getCaption();
                intent.putExtra("autoMessage", "Check out this post: " + (preview.isEmpty() ? "Shared Post" : preview));
                context.startActivity(intent);
            });

            // Save status (Always filled in this activity, clicking removes it)
            holder.btnSave.setImageResource(R.drawable.ic_bookmark_fill_svg);
            holder.btnSave.setOnClickListener(v -> unsavePost(post));

            holder.btnMenu.setOnClickListener(v -> {
                PopupMenu popup = new PopupMenu(context, v);
                popup.getMenu().add(LanguageManager.getString(context, R.string.en_unsave_post, R.string.hi_unsave_post, R.string.mr_unsave_post));
                popup.setOnMenuItemClickListener(item -> {
                    if (item.getTitle().equals(LanguageManager.getString(context, R.string.en_unsave_post, R.string.hi_unsave_post, R.string.mr_unsave_post))) {
                        unsavePost(post);
                    }
                    return true;
                });
                popup.show();
            });
        }

        private void toggleLike(SavedPostModel post) {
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

        private void unsavePost(SavedPostModel post) {
            FirebaseDatabase.getInstance().getReference("Saves")
                    .child(currentUsername).child(post.getPostId()).removeValue();
            Toast.makeText(context, LanguageManager.getString(context, R.string.en_removed_saved, R.string.hi_removed_saved, R.string.mr_removed_saved), Toast.LENGTH_SHORT).show();
        }

        @Override
        public int getItemCount() { return list.size(); }

        static class ViewHolder extends RecyclerView.ViewHolder {
            CircleImageView ivUserAvatar;
            TextView tvUserName, tvLocation, tvLikes, tvCaption;
            ImageCarousel carousel;
            ImageView btnMenu, btnLike, btnComment, btnSave;
            ViewHolder(View itemView) {
                super(itemView);
                ivUserAvatar = itemView.findViewById(R.id.ivUserAvatar);
                tvUserName = itemView.findViewById(R.id.tvUserName);
                tvLocation = itemView.findViewById(R.id.tvLocation);
                tvLikes = itemView.findViewById(R.id.tvLikes);
                tvCaption = itemView.findViewById(R.id.tvCaption);
                carousel = itemView.findViewById(R.id.carousel);
                btnMenu = itemView.findViewById(R.id.btnPostMenu);
                btnLike = itemView.findViewById(R.id.btnLike);
                btnComment = itemView.findViewById(R.id.btnComment);
                btnSave = itemView.findViewById(R.id.btnSave);
            }
        }
    }
}
