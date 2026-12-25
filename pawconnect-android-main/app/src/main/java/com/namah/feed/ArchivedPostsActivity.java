package com.namah.feed;

import android.content.Context;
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

public class ArchivedPostsActivity extends AppCompatActivity {

    private RecyclerView rvArchivedPosts;
    private ArchivedAdapter adapter;
    private final List<ArchivedPostModel> postList = new ArrayList<>();
    private View emptyState;
    private String currentUsername;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_archived_posts);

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

        rvArchivedPosts = findViewById(R.id.rvArchivedPosts);
        emptyState = findViewById(R.id.emptyState);
        rvArchivedPosts.setLayoutManager(new LinearLayoutManager(this));

        updateUIStrings();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        fetchUserAndLoadPosts();
    }

    private void updateUIStrings() {
        TextView tvTitle = findViewById(R.id.tvTitle);
        if (tvTitle != null) {
            tvTitle.setText(LanguageManager.getString(this, R.string.en_archived_posts, R.string.hi_archived_posts, R.string.mr_archived_posts));
        }

        if (emptyState != null) {
            // Find first textview in linearlayout
            if (emptyState instanceof ViewGroup) {
                ViewGroup vg = (ViewGroup) emptyState;
                for (int i = 0; i < vg.getChildCount(); i++) {
                    if (vg.getChildAt(i) instanceof TextView) {
                        ((TextView) vg.getChildAt(i)).setText(LanguageManager.getString(this, R.string.en_no_archived_posts, R.string.hi_no_archived_posts, R.string.mr_no_archived_posts));
                        break;
                    }
                }
            }
        }
    }

    private void fetchUserAndLoadPosts() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");
                runOnUiThread(() -> loadArchivedPosts());
            }
            @Override
            public void onError(Exception e) {}
        });
    }

    private void loadArchivedPosts() {
        DatabaseReference ref = FirebaseDatabase.getInstance().getReference("Posts");
        ref.orderByChild("userName").equalTo(currentUsername).addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                postList.clear();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    ArchivedPostModel model = ds.getValue(ArchivedPostModel.class);
                    if (model != null && model.isArchived()) {
                        postList.add(model);
                    }
                }
                Collections.reverse(postList);
                updateUI();
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void updateUI() {
        if (postList.isEmpty()) {
            emptyState.setVisibility(View.VISIBLE);
            rvArchivedPosts.setVisibility(View.GONE);
        } else {
            emptyState.setVisibility(View.GONE);
            rvArchivedPosts.setVisibility(View.VISIBLE);
            if (adapter == null) {
                adapter = new ArchivedAdapter(this, postList, currentUsername);
                rvArchivedPosts.setAdapter(adapter);
            } else {
                adapter.notifyDataSetChanged();
            }
        }
    }

    public static class ArchivedPostModel {
        private String postId, userName, location, caption;
        private List<String> images;
        private long timestamp;
        private int likesCount;
        private boolean archived;
        public ArchivedPostModel() {}
        public String getPostId() { return postId; }
        public String getUserName() { return userName; }
        public String getLocation() { return location; }
        public List<String> getImages() { return images; }
        public String getCaption() { return caption; }
        public long getTimestamp() { return timestamp; }
        public int getLikesCount() { return likesCount; }
        public boolean isArchived() { return archived; }
    }

    private static class ArchivedAdapter extends RecyclerView.Adapter<ArchivedAdapter.ViewHolder> {
        private Context context;
        private List<ArchivedPostModel> list;
        private String currentUsername;

        public ArchivedAdapter(Context context, List<ArchivedPostModel> list, String currentUsername) {
            this.context = context; this.list = list; this.currentUsername = currentUsername;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(LayoutInflater.from(context).inflate(R.layout.item_post, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            ArchivedPostModel post = list.get(position);
            holder.tvUserName.setText(post.getUserName());
            holder.tvLocation.setText(post.getLocation());
            holder.tvCaption.setText(post.getCaption());
            holder.tvLikes.setText(String.format(LanguageManager.getString(context, R.string.en_likes, R.string.hi_likes, R.string.mr_likes), post.getLikesCount()));

            FirebaseDatabase.getInstance().getReference("Users").child(post.getUserName())
                    .child("profileImage").addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    String url = snapshot.getValue(String.class);
                    if (url != null && !url.isEmpty()) Glide.with(context).load(url).into(holder.ivUserAvatar);
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });

            List<CarouselItem> carouselItems = new ArrayList<>();
            if (post.getImages() != null) {
                for (String url : post.getImages()) carouselItems.add(new CarouselItem(url));
            }
            holder.carousel.setData(carouselItems);

            holder.btnMenu.setOnClickListener(v -> {
                PopupMenu popup = new PopupMenu(context, v);
                popup.getMenu().add(LanguageManager.getString(context, R.string.en_unarchive, R.string.hi_unarchive, R.string.mr_unarchive));
                popup.getMenu().add(LanguageManager.getString(context, R.string.en_delete, R.string.hi_delete, R.string.mr_delete));
                popup.setOnMenuItemClickListener(item -> {
                    DatabaseReference postRef = FirebaseDatabase.getInstance().getReference("Posts").child(post.getPostId());
                    String title = item.getTitle().toString();
                    if (title.equals(LanguageManager.getString(context, R.string.en_unarchive, R.string.hi_unarchive, R.string.mr_unarchive))) postRef.child("archived").setValue(false);
                    else if (title.equals(LanguageManager.getString(context, R.string.en_delete, R.string.hi_delete, R.string.mr_delete))) postRef.removeValue();
                    return true;
                });
                popup.show();
            });
        }

        @Override
        public int getItemCount() { return list.size(); }

        static class ViewHolder extends RecyclerView.ViewHolder {
            CircleImageView ivUserAvatar;
            TextView tvUserName, tvLocation, tvLikes, tvCaption;
            ImageCarousel carousel;
            ImageView btnMenu;
            ViewHolder(View itemView) {
                super(itemView);
                ivUserAvatar = itemView.findViewById(R.id.ivUserAvatar);
                tvUserName = itemView.findViewById(R.id.tvUserName);
                tvLocation = itemView.findViewById(R.id.tvLocation);
                tvLikes = itemView.findViewById(R.id.tvLikes);
                tvCaption = itemView.findViewById(R.id.tvCaption);
                carousel = itemView.findViewById(R.id.carousel);
                btnMenu = itemView.findViewById(R.id.btnPostMenu);
            }
        }
    }
}
