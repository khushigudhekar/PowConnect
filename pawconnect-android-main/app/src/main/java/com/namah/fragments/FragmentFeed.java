package com.namah.fragments;

import android.content.Context;
import android.content.Intent;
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
import com.namah.chat.NewChatActivity;
import com.namah.feed.AddPostActivity;
import com.namah.feed.ManagePostsActivity;
import com.namah.pawconnect.LanguageManager;
import com.namah.pawconnect.R;
import com.namah.pawconnect.UserProfileActivity;

import org.imaginativeworld.whynotimagecarousel.ImageCarousel;
import org.imaginativeworld.whynotimagecarousel.model.CarouselItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import de.hdodenhof.circleimageview.CircleImageView;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.json.JSONObject;
import java.io.IOException;

public class FragmentFeed extends Fragment {

    private RecyclerView rvFeed;
    private PostAdapter adapter;
    private final List<PostModel> postList = new ArrayList<>();
    private String currentUsername;

    public FragmentFeed() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        LanguageManager.updateResource(requireContext(), LanguageManager.getLang(requireContext()));
        View view = inflater.inflate(R.layout.fragment_feed, container, false);

        rvFeed = view.findViewById(R.id.rvFeed);
        rvFeed.setLayoutManager(new LinearLayoutManager(getContext()));

        view.findViewById(R.id.btnNewPost).setOnClickListener(v -> 
                startActivity(new Intent(getContext(), AddPostActivity.class)));

        updateUIStrings(view);
        fetchCurrentUser();
        return view;
    }

    private void updateUIStrings(View v) {
        TextView tvTitle = v.findViewById(R.id.headerFeed).findViewById(android.R.id.title);
        if (tvTitle != null) {
            tvTitle.setText(LanguageManager.getString(requireContext(), R.string.en_feed, R.string.hi_feed, R.string.mr_feed));
        }
    }

    private void fetchCurrentUser() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> setupFeed());
                }
            }
            @Override
            public void onError(Exception e) {}
        });
    }

    private void setupFeed() {
        DatabaseReference postsRef = FirebaseDatabase.getInstance().getReference("Posts");
        postsRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                postList.clear();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    String postId = ds.child("postId").getValue(String.class);
                    String uName = ds.child("userName").getValue(String.class);
                    String caption = ds.child("caption").getValue(String.class);
                    String location = ds.child("location").getValue(String.class);
                    Long ts = ds.child("timestamp").getValue(Long.class);
                    Integer likes = ds.child("likesCount").getValue(Integer.class);
                    Boolean archived = ds.child("archived").getValue(Boolean.class);
                    List<String> images = (List<String>) ds.child("images").getValue();

                    if (postId != null && (archived == null || !archived)) {
                        PostModel post = new PostModel(
                                postId, uName, location, 
                                caption != null ? caption : "", 
                                images, 
                                ts != null ? ts : 0, 
                                likes != null ? likes : 0, 
                                false
                        );
                        postList.add(post);
                    }
                }
                Collections.reverse(postList);
                
                if (adapter == null && getContext() != null) {
                    adapter = new PostAdapter(getContext(), postList, currentUsername);
                    rvFeed.setAdapter(adapter);
                } else if (adapter != null) {
                    adapter.notifyDataSetChanged();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (getContext() != null) Toast.makeText(getContext(), LanguageManager.getString(getContext(), R.string.en_firebase_error, R.string.hi_firebase_error, R.string.mr_firebase_error), Toast.LENGTH_SHORT).show();
            }
        });
    }

    public static class PostModel {
        private String postId, userName, location, caption;
        private List<String> images;
        private long timestamp;
        private int likesCount;
        private boolean archived;

        public PostModel() {}
        public PostModel(String id, String user, String loc, String cap, List<String> imgs, long ts, int likes, boolean arch) {
            this.postId = id; this.userName = user; this.location = loc; this.caption = cap;
            this.images = imgs; this.timestamp = ts; this.likesCount = likes; this.archived = arch;
        }

        public String getPostId() { return postId; }
        public String getUserName() { return userName; }
        public String getLocation() { return location; }
        public List<String> getImages() { return images; }
        public String getCaption() { return caption; }
        public long getTimestamp() { return timestamp; }
        public int getLikesCount() { return likesCount; }
        public boolean isArchived() { return archived; }
    }

    private static class PostAdapter extends RecyclerView.Adapter<PostAdapter.ViewHolder> {
        private final Context context;
        private final List<PostModel> postList;
        private final String currentUsername;

        public PostAdapter(Context context, List<PostModel> postList, String currentUsername) {
            this.context = context; this.postList = postList; this.currentUsername = currentUsername;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(LayoutInflater.from(context).inflate(R.layout.item_post, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            PostModel post = postList.get(position);
            holder.tvUserName.setText(post.getUserName());
            holder.tvLocation.setText(post.getLocation());
            holder.tvCaption.setText(post.getCaption());
            holder.tvLikes.setText(String.format(LanguageManager.getString(context, R.string.en_likes, R.string.hi_likes, R.string.mr_likes), post.getLikesCount()));
            holder.tvTime.setText(calculateTimeAgo(post.getTimestamp()));

            // Profile Navigation
            View.OnClickListener toProfile = v -> {
                if (post.getUserName().equals(currentUsername)) {
                    context.startActivity(new Intent(context, ManagePostsActivity.class));
                } else {
                    Intent intent = new Intent(context, UserProfileActivity.class);
                    intent.putExtra("userId", post.getUserName());
                    context.startActivity(intent);
                }
            };
            holder.tvUserName.setOnClickListener(toProfile);
            holder.ivUserAvatar.setOnClickListener(toProfile);

            // Menu Dots
            if (post.getUserName().equals(currentUsername)) {
                holder.btnPostMenu.setVisibility(View.VISIBLE);
                holder.btnPostMenu.setOnClickListener(v -> showPostMenu(v, post));
            } else {
                holder.btnPostMenu.setVisibility(View.GONE);
            }

            // 🔥 Share Post logic
            holder.btnComment.setOnClickListener(v -> {
//                Toast.makeText(context, "Step 1: Share Clicked - Preparing post data", Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(context, NewChatActivity.class);
                intent.putExtra("refId", post.getPostId());
                intent.putExtra("refType", "post");
                intent.putExtra("refUserId", post.getUserName()); 
                
                String firstImage = (post.getImages() != null && !post.getImages().isEmpty()) ? post.getImages().get(0) : "";
                intent.putExtra("refImage", firstImage);
                intent.putExtra("refTitle", post.getUserName());
                
                String preview = post.getCaption().length() > 30 ? post.getCaption().substring(0, 30) + "..." : post.getCaption();
                intent.putExtra("autoMessage", "Shared a post by @" + post.getUserName() + ": " + (preview.isEmpty() ? "View Post" : preview));
                
//                Toast.makeText(context, "Step 2: Opening contact list", Toast.LENGTH_SHORT).show();
                context.startActivity(intent);
            });

            FirebaseDatabase.getInstance().getReference("Users").child(post.getUserName())
                    .child("profileImage").addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    String imgUrl = snapshot.getValue(String.class);
                    if (imgUrl != null && !imgUrl.isEmpty()) {
                        Glide.with(context).load(imgUrl).placeholder(R.drawable.placeholder_profile).into(holder.ivUserAvatar);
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

            DatabaseReference likesRef = FirebaseDatabase.getInstance().getReference("Likes").child(post.getPostId());
            likesRef.child(currentUsername).addValueEventListener(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (snapshot.exists()) holder.btnLike.setImageResource(R.drawable.ic_heart_fill_svg);
                    else holder.btnLike.setImageResource(R.drawable.ic_heart_svg);
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });

            holder.btnLike.setOnClickListener(v -> toggleLike(post));

            DatabaseReference savesRef = FirebaseDatabase.getInstance().getReference("Saves").child(currentUsername).child(post.getPostId());
            savesRef.addValueEventListener(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (snapshot.exists()) holder.btnSave.setImageResource(R.drawable.ic_bookmark_fill_svg);
                    else holder.btnSave.setImageResource(R.drawable.ic_bookmark_svg);
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });

            holder.btnSave.setOnClickListener(v -> toggleSave(post));
        }

        private void showPostMenu(View v, PostModel post) {
            PopupMenu popup = new PopupMenu(context, v);
            popup.getMenu().add(LanguageManager.getString(context, R.string.en_archive, R.string.hi_archive, R.string.mr_archive));
            popup.getMenu().add(LanguageManager.getString(context, R.string.en_delete, R.string.hi_delete, R.string.mr_delete));
            
            popup.setOnMenuItemClickListener(item -> {
                String title = item.getTitle().toString();
                if (title.equals(LanguageManager.getString(context, R.string.en_archive, R.string.hi_archive, R.string.mr_archive))) {
                    archivePost(post);
                } else if (title.equals(LanguageManager.getString(context, R.string.en_delete, R.string.hi_delete, R.string.mr_delete))) {
                    deletePost(post);
                }
                return true;
            });
            popup.show();
        }

        private void archivePost(PostModel post) {
            FirebaseDatabase.getInstance().getReference("Posts").child(post.getPostId()).child("archived").setValue(true)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toast.makeText(context, LanguageManager.getString(context, R.string.en_archive, R.string.hi_archive, R.string.mr_archive), Toast.LENGTH_SHORT).show();
                        }
                    });
        }

        private void deletePost(PostModel post) {
            FirebaseDatabase.getInstance().getReference("Posts").child(post.getPostId()).removeValue()
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toast.makeText(context, LanguageManager.getString(context, R.string.en_deleted, R.string.hi_deleted, R.string.mr_deleted), Toast.LENGTH_SHORT).show();
                        }
                    });
        }

        private void toggleLike(PostModel post) {

            DatabaseReference likesRef = FirebaseDatabase.getInstance()
                    .getReference("Likes")
                    .child(post.getPostId())
                    .child(currentUsername);

            DatabaseReference postLikesRef = FirebaseDatabase.getInstance()
                    .getReference("Posts")
                    .child(post.getPostId())
                    .child("likesCount");

            likesRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {

                    if (snapshot.exists()) {
                        // 🔹 UNLIKE
                        likesRef.removeValue();

                        // SAFE decrement
                        postLikesRef.runTransaction(new com.google.firebase.database.Transaction.Handler() {
                            @NonNull
                            @Override
                            public com.google.firebase.database.Transaction.Result doTransaction(@NonNull com.google.firebase.database.MutableData currentData) {
                                Integer value = currentData.getValue(Integer.class);
                                if (value == null || value == 0) {
                                    currentData.setValue(0);
                                } else {
                                    currentData.setValue(value - 1);
                                }
                                return com.google.firebase.database.Transaction.success(currentData);
                            }

                            @Override
                            public void onComplete(DatabaseError error, boolean committed, DataSnapshot snapshot) {}
                        });

                    } else {
                        // 🔹 LIKE
                        likesRef.setValue(true);

                        // SAFE increment
                        postLikesRef.runTransaction(new com.google.firebase.database.Transaction.Handler() {
                            @NonNull
                            @Override
                            public com.google.firebase.database.Transaction.Result doTransaction(@NonNull com.google.firebase.database.MutableData currentData) {
                                Integer value = currentData.getValue(Integer.class);
                                if (value == null) currentData.setValue(1);
                                else currentData.setValue(value + 1);
                                return com.google.firebase.database.Transaction.success(currentData);
                            }

                            @Override
                            public void onComplete(DatabaseError error, boolean committed, DataSnapshot snapshot) {}
                        });

                        // 🔥 SEND PUSH NOTIFICATION
                        sendLikeNotification(post.getPostId());
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {}
            });
        }
        private void sendLikeNotification(String postId) {

            try {

                JSONObject json = new JSONObject();
                json.put("postId", postId);
                json.put("actionUser", currentUsername);
                json.put("type", "like");

                OkHttpClient client = new OkHttpClient();

                MediaType mediaType = MediaType.parse("application/json; charset=utf-8");
                RequestBody body = RequestBody.create(mediaType, json.toString());

                Request request = new Request.Builder()
                        .url("https://ekako89x66.execute-api.ap-south-1.amazonaws.com/default/pawconnect-like-comment-notification")
                        .post(body)
                        .build();

                client.newCall(request).enqueue(new okhttp3.Callback() {
                    @Override
                    public void onFailure(okhttp3.Call call, IOException e) {
                        android.util.Log.e("NOTIFY", "Lambda call failed: " + e.getMessage());
                    }

                    @Override
                    public void onResponse(okhttp3.Call call, Response response) {
                        android.util.Log.d("NOTIFY", "Like notification sent");
                    }
                });

            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        private void toggleSave(PostModel post) {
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
        public int getItemCount() { return postList.size(); }

        static class ViewHolder extends RecyclerView.ViewHolder {
            CircleImageView ivUserAvatar;
            TextView tvUserName, tvLocation, tvLikes, tvCaption, tvTime;
            ImageCarousel carousel;
            ImageView btnLike, btnComment, btnSave, btnPostMenu;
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
                btnPostMenu = itemView.findViewById(R.id.btnPostMenu);
            }
        }
    }
}
