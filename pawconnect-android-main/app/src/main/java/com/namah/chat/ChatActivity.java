package com.namah.chat;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobile.client.Callback;
import com.amazonaws.mobileconnectors.s3.transferutility.*;
import com.amazonaws.services.s3.AmazonS3Client;
import com.bumptech.glide.Glide;
import com.google.firebase.database.*;
import com.namah.feed.PostDetailsActivity;
import com.namah.pawconnect.FileUtils;
import com.namah.pawconnect.LanguageManager;
import com.namah.pawconnect.R;
import com.namah.pawconnect.UserProfileActivity;

import org.json.JSONObject;

import java.io.File;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.*;

import de.hdodenhof.circleimageview.CircleImageView;

public class ChatActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private EditText etMessage;
    private ImageView btnSend, btnBack, btnAttach;
    private CircleImageView ivChatUser;
    private TextView tvChatUserName, tvStatus, tvVetBadge;

    private List<MessageModel> messageList = new ArrayList<>();
    private ChatAdapter adapter;

    private String currentUsername;
    private String otherUsername;
    private String chatId;

    private FirebaseDatabase database;
    private DatabaseReference chatRef;
    private ValueEventListener seenListener;

    private static final int PICK_MEDIA = 301;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());

            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);

            View bottomBar = findViewById(R.id.bottomBar);
            if (bottomBar != null) {
                bottomBar.setPadding(bottomBar.getPaddingLeft(),
                        bottomBar.getPaddingTop(),
                        bottomBar.getPaddingRight(),
                        ime.bottom > 0 ? ime.bottom : systemBars.bottom);
            }

            return insets;
        });

        database = FirebaseDatabase.getInstance();

        recyclerView = findViewById(R.id.recyclerView);
        etMessage = findViewById(R.id.etMessage);
        btnSend = findViewById(R.id.btnSend);
        btnBack = findViewById(R.id.btnBack);
        btnAttach = findViewById(R.id.btnAttach);
        ivChatUser = findViewById(R.id.ivChatUser);
        tvChatUserName = findViewById(R.id.tvChatUserName);
        tvStatus = findViewById(R.id.tvUserStatus);
        tvVetBadge = findViewById(R.id.tvVetBadge);

        tvStatus.setText(LanguageManager.getString(this,
                R.string.en_online,
                R.string.hi_online,
                R.string.mr_online));

        etMessage.setHint(LanguageManager.getString(this,
                R.string.en_type_message,
                R.string.hi_type_message,
                R.string.mr_type_message));

        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        otherUsername = getIntent().getStringExtra("otherUserId");

        loadOtherUserDetails();

        btnBack.setOnClickListener(v -> finish());
        btnAttach.setOnClickListener(v -> openMediaPicker());

        View.OnClickListener openProfile = v -> {
            if (otherUsername != null) {
                Intent intent = new Intent(ChatActivity.this, UserProfileActivity.class);
                intent.putExtra("userId", otherUsername);
                startActivity(intent);
            }
        };
        ivChatUser.setOnClickListener(openProfile);
        tvChatUserName.setOnClickListener(openProfile);

        fetchCurrentUser();
    }

    private void openMediaPicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        String[] mimeTypes = {"image/*", "video/*"};
        intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
        startActivityForResult(intent, PICK_MEDIA);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_MEDIA && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri mediaUri = data.getData();
            String type = getContentResolver().getType(mediaUri);
            if (type != null) {
                if (type.startsWith("image")) {
                    uploadMediaToS3(mediaUri, "image");
                } else if (type.startsWith("video")) {
                    uploadMediaToS3(mediaUri, "video");
                }
            }
        }
    }

    private void uploadMediaToS3(Uri uri, String type) {
        try {
            File file = FileUtils.getFile(this, uri);
            AmazonS3Client s3Client = new AmazonS3Client(AWSMobileClient.getInstance());
            TransferUtility transferUtility = TransferUtility.builder()
                    .context(getApplicationContext())
                    .s3Client(s3Client)
                    .build();

            String extension = type.equals("image") ? ".jpg" : ".mp4";
            String key = "chats/" + chatId + "/" + System.currentTimeMillis() + extension;

            TransferObserver observer = transferUtility.upload("pawconnect-profile-images", key, file);
            Toast.makeText(this, "Uploading " + type + "...", Toast.LENGTH_SHORT).show();

            observer.setTransferListener(new TransferListener() {
                @Override
                public void onStateChanged(int id, TransferState state) {
                    if (state == TransferState.COMPLETED) {
                        String url = "https://pawconnect-profile-images.s3.ap-south-1.amazonaws.com/" + key;
                        sendMediaMessage(url, type);
                    }
                }

                @Override public void onProgressChanged(int id, long b, long t) {}
                @Override
                public void onError(int id, Exception ex) {
                    Toast.makeText(ChatActivity.this, "Upload failed", Toast.LENGTH_SHORT).show();
                }
            });
        } catch (Exception e) {
            Toast.makeText(this, "File error", Toast.LENGTH_SHORT).show();
        }
    }

    private void sendMediaMessage(String url, String type) {
        String key = chatRef.push().getKey();
        if (key == null) return;

        MessageModel message = new MessageModel(
                key,
                currentUsername,
                otherUsername,
                type.equals("image") ? "📷 Photo" : "🎥 Video",
                System.currentTimeMillis(),
                false,
                false,
                url,
                type
        );

        chatRef.child(key).setValue(message);
        sendPushToLambda(type.equals("image") ? "Sent a photo" : "Sent a video");
    }

    private void loadOtherUserDetails() {
        if (otherUsername == null) return;

        FirebaseDatabase.getInstance().getReference("Users").child(otherUsername)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (snapshot.exists()) {
                            String name = snapshot.child("fullName").getValue(String.class);
                            String img = snapshot.child("profileImage").getValue(String.class);
                            String role = snapshot.child("role").getValue(String.class);

                            String displayName = name != null && !name.isEmpty() ? name : otherUsername;
                            if ("Vet".equalsIgnoreCase(role)) {
                                displayName = "Dr. " + displayName;
                            }
                            
                            tvChatUserName.setText(displayName);
                            tvVetBadge.setVisibility("Vet".equalsIgnoreCase(role) ? View.VISIBLE : View.GONE);

                            if (img != null && !img.isEmpty()) {
                                Glide.with(ChatActivity.this)
                                        .load(img)
                                        .placeholder(R.drawable.placeholder_profile)
                                        .into(ivChatUser);
                            } else {
                                ivChatUser.setImageResource(R.drawable.placeholder_profile);
                            }
                        }
                    }
                    @Override public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void fetchCurrentUser() {
        AWSMobileClient.getInstance().getUserAttributes(
                new Callback<Map<String, String>>() {
                    @Override
                    public void onResult(Map<String, String> attributes) {
                        currentUsername = attributes.get("custom:username");
                        if (currentUsername == null) currentUsername = attributes.get("sub");

                        runOnUiThread(() -> {
                            if (currentUsername != null && otherUsername != null) {
                                initChat();
                            } else {
                                Toast.makeText(ChatActivity.this, "User data missing", Toast.LENGTH_SHORT).show();
                                finish();
                            }
                        });
                    }

                    @Override
                    public void onError(Exception e) {
                        runOnUiThread(() -> Toast.makeText(ChatActivity.this, "Auth error", Toast.LENGTH_SHORT).show());
                    }
                });
    }

    private void initChat() {
        chatId = (currentUsername.compareTo(otherUsername) < 0)
                ? currentUsername + "_" + otherUsername
                : otherUsername + "_" + currentUsername;

        chatRef = database.getReference("Chats").child(chatId).child("messages");

        adapter = new ChatAdapter(messageList, currentUsername);
        recyclerView.setAdapter(adapter);

        btnSend.setOnClickListener(v -> sendMessage());

        loadMessages();
        markMessagesAsSeen();
        
        // 🔥 Handle Shared Post / Shared Product
        checkAutoMessage();
    }

    private void checkAutoMessage() {
        String autoMessage = getIntent().getStringExtra("autoMessage");
        String refId = getIntent().getStringExtra("refId");
        String refType = getIntent().getStringExtra("refType");
        String refImage = getIntent().getStringExtra("refImage");
        String refTitle = getIntent().getStringExtra("refTitle");

        if (autoMessage != null && refId != null) {
//            Toast.makeText(this, "Step 4: Auto-sending shared post...", Toast.LENGTH_SHORT).show();
            String key = chatRef.push().getKey();
            if (key == null) return;

            MessageModel message = new MessageModel(
                    key,
                    currentUsername,
                    otherUsername,
                    autoMessage,
                    System.currentTimeMillis(),
                    false,
                    false,
                    refImage,
                    refType
            );
            message.setSharedId(refId); // Store the shared post ID
            
            chatRef.child(key).setValue(message);
            getIntent().removeExtra("autoMessage"); 
        }
    }

    private void markMessagesAsSeen() {
        seenListener = chatRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                for (DataSnapshot ds : snapshot.getChildren()) {
                    MessageModel msg = ds.getValue(MessageModel.class);
                    if (msg != null && msg.getReceiver().equals(currentUsername) && !msg.isSeen()) {
                        ds.getRef().child("seen").setValue(true);
                    }
                }
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (chatRef != null && seenListener != null) {
            chatRef.removeEventListener(seenListener);
        }
    }

    private void sendMessage() {
        String msgText = etMessage.getText().toString().trim();
        if (TextUtils.isEmpty(msgText)) return;

        String key = chatRef.push().getKey();
        if (key == null) return;

        MessageModel message = new MessageModel(
                key,
                currentUsername,
                otherUsername,
                msgText,
                System.currentTimeMillis(),
                false,
                false
        );

        chatRef.child(key).setValue(message);
        etMessage.setText("");
        sendPushToLambda(msgText);
    }

    private void loadMessages() {
        chatRef.orderByChild("timestamp")
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        messageList.clear();
                        for (DataSnapshot ds : snapshot.getChildren()) {
                            MessageModel msg = ds.getValue(MessageModel.class);
                            if (msg != null) messageList.add(msg);
                        }
                        adapter.notifyDataSetChanged();
                        recyclerView.scrollToPosition(messageList.size() - 1);
                    }
                    @Override public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    public static class MessageModel {
        private String messageId, sender, receiver, message, mediaUrl, mediaType, sharedId;
        private long timestamp;
        private boolean seen, edited;

        public MessageModel() {}

        public MessageModel(String id, String s, String r, String m, long t, boolean seen, boolean edited) {
            this.messageId = id;
            this.sender = s;
            this.receiver = r;
            this.message = m;
            this.timestamp = t;
            this.seen = seen;
            this.edited = edited;
        }

        public MessageModel(String id, String s, String r, String m, long t, boolean seen, boolean edited, String url, String type) {
            this(id, s, r, m, t, seen, edited);
            this.mediaUrl = url;
            this.mediaType = type;
        }

        public String getMessageId() { return messageId; }
        public String getSender() { return sender; }
        public String getReceiver() { return receiver; }
        public String getMessage() { return message; }
        public long getTimestamp() { return timestamp; }
        public boolean isSeen() { return seen; }
        public boolean isEdited() { return edited; }
        public String getMediaUrl() { return mediaUrl; }
        public String getMediaType() { return mediaType; }
        public String getSharedId() { return sharedId; }
        public void setSharedId(String sharedId) { this.sharedId = sharedId; }
    }
    
    private void sendPushToLambda(String msg) {
        new Thread(() -> {
            try {
                URL url = new URL("https://4c1erx9wbc.execute-api.ap-south-1.amazonaws.com/prod/sendNotification");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);

                JSONObject json = new JSONObject();
                json.put("sender", currentUsername);
                json.put("receiver", otherUsername);
                json.put("message", msg);

                OutputStream os = conn.getOutputStream();
                os.write(json.toString().getBytes());
                os.close();

                int response = conn.getResponseCode();
                Log.d("API_RESPONSE", String.valueOf(response));

            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    private void showOptionsDialog(MessageModel model) {
        List<String> options = new ArrayList<>();
        if (model.getMediaUrl() == null) {
            options.add("Edit");
        }
        options.add("Delete");

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setItems(options.toArray(new String[0]), (dialog, which) -> {
            String selected = options.get(which);
            if ("Edit".equals(selected)) {
                showEditDialog(model);
            } else if ("Delete".equals(selected)) {
                showDeleteConfirmDialog(model);
            }
        });
        builder.show();
    }

    private void showEditDialog(MessageModel model) {
        if (model.getMediaUrl() != null) return; // Can't edit media

        long diff = System.currentTimeMillis() - model.getTimestamp();
        if (diff > 5 * 60 * 1000) {
            Toast.makeText(this, "Message can only be edited within 5 minutes", Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Edit Message");

        final EditText input = new EditText(this);
        input.setText(model.getMessage());
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        input.setPadding(padding, padding, padding, padding);
        builder.setView(input);

        builder.setPositiveButton("Update", (dialog, which) -> {
            String newText = input.getText().toString().trim();
            if (!newText.isEmpty() && !newText.equals(model.getMessage())) {
                updateMessage(model.getMessageId(), newText);
            }
        });
        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());

        builder.show();
    }

    private void updateMessage(String messageId, String newText) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("message", newText);
        updates.put("edited", true);
        chatRef.child(messageId).updateChildren(updates);
    }

    private void showDeleteConfirmDialog(MessageModel model) {
        if (model.getMediaUrl() != null) {
            long diff = System.currentTimeMillis() - model.getTimestamp();
            if (diff > 2 * 60 * 1000) { // 2 minutes limit for media
                Toast.makeText(this, "Photos/Videos can only be deleted within 2 minutes", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        new AlertDialog.Builder(this)
                .setTitle("Delete Message")
                .setMessage("Are you sure you want to delete this message?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    chatRef.child(model.getMessageId()).removeValue();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.ViewHolder> {

        private List<MessageModel> list;
        private String currentUser;

        ChatAdapter(List<MessageModel> list, String currentUser) {
            this.list = list;
            this.currentUser = currentUser;
        }

        @Override
        public int getItemViewType(int position) {
            return list.get(position).getSender().equals(currentUser) ? 1 : 2;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            int layout = viewType == 1 ? R.layout.item_chat_right : R.layout.item_chat_left;
            return new ViewHolder(LayoutInflater.from(parent.getContext()).inflate(layout, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            MessageModel msg = list.get(position);
            holder.tvMessage.setText(msg.getMessage());
            
            String timeText = new SimpleDateFormat("hh:mm a", Locale.getDefault())
                    .format(new Date(msg.getTimestamp()));
            
            if (msg.isEdited()) {
                timeText = "Edited " + timeText;
            }
            
            holder.tvTime.setText(timeText);

            // Handle Media & Shared Posts
            if (msg.getMediaUrl() != null && !msg.getMediaUrl().isEmpty()) {
                holder.layoutMedia.setVisibility(View.VISIBLE);
                
                if ("post".equalsIgnoreCase(msg.getMediaType()) || "image".equalsIgnoreCase(msg.getMediaType())) {
                    Glide.with(ChatActivity.this).load(msg.getMediaUrl()).placeholder(R.drawable.placeholder_profile).into(holder.ivMedia);
                    holder.ivPlay.setVisibility(View.GONE);
                } else if ("video".equalsIgnoreCase(msg.getMediaType())) {
                    Glide.with(ChatActivity.this).load(msg.getMediaUrl()).frame(1000000).into(holder.ivMedia);
                    holder.ivPlay.setVisibility(View.VISIBLE);
                }

                holder.layoutMedia.setOnClickListener(v -> {
                    if ("post".equalsIgnoreCase(msg.getMediaType())) {
                        // 🔥 Open shared post details
                        Intent intent = new Intent(ChatActivity.this, PostDetailsActivity.class);
                        intent.putExtra("postId", msg.getSharedId());
                        startActivity(intent);
                    } else {
                        Intent intent = new Intent(ChatActivity.this, MediaViewerActivity.class);
                        intent.putExtra("mediaUrl", msg.getMediaUrl());
                        intent.putExtra("mediaType", msg.getMediaType());
                        startActivity(intent);
                    }
                });
            } else {
                holder.layoutMedia.setVisibility(View.GONE);
            }

            if (getItemViewType(position) == 1 && holder.ivSeen != null) {
                holder.ivSeen.setImageResource(R.drawable.ic_double_tick);
                int colorRes = msg.isSeen() ? android.R.color.holo_blue_light : android.R.color.darker_gray;
                holder.ivSeen.setColorFilter(holder.itemView.getContext().getResources().getColor(colorRes));
            }

            if (getItemViewType(position) == 1) {
                View.OnLongClickListener longClickListener = v -> {
                    showOptionsDialog(msg);
                    return true;
                };
                holder.itemView.setOnLongClickListener(longClickListener);
                holder.cardMessage.setOnLongClickListener(longClickListener);
                holder.layoutMedia.setOnLongClickListener(longClickListener);
            }
        }

        @Override
        public int getItemCount() { return list.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvMessage, tvTime;
            ImageView ivSeen, ivMedia, ivPlay;
            View layoutMedia, cardMessage;
            ViewHolder(View itemView) {
                super(itemView);
                tvMessage = itemView.findViewById(R.id.tvMessage);
                tvTime = itemView.findViewById(R.id.tvTime);
                ivSeen = itemView.findViewById(R.id.ivSeen);
                ivMedia = itemView.findViewById(R.id.ivMedia);
                ivPlay = itemView.findViewById(R.id.ivPlay);
                layoutMedia = itemView.findViewById(R.id.layoutMedia);
                cardMessage = itemView.findViewById(R.id.cardMessage);
            }
        }
    }
}
