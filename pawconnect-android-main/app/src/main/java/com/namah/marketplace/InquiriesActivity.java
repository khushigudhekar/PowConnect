package com.namah.marketplace;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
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
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobile.client.Callback;
import com.bumptech.glide.Glide;
import com.google.firebase.database.*;
import com.namah.pawconnect.LanguageManager;
import com.namah.pawconnect.R;
import com.namah.pawconnect.UserProfileActivity;

import java.text.SimpleDateFormat;
import java.util.*;

import de.hdodenhof.circleimageview.CircleImageView;

public class InquiriesActivity extends AppCompatActivity {

    private static final String TAG = "CHAT_DEBUG";
    private RecyclerView recyclerView;
    private EditText etMessage;
    private ImageView btnSend, btnBack;
    private CircleImageView ivChatUser;
    private TextView tvChatUserName;

    private List<MessageModel> messageList = new ArrayList<>();
    private ChatAdapter adapter;

    private String currentUsername;
    private String otherUsername;
    private String chatId;

    private FirebaseDatabase database;
    private DatabaseReference chatRef;
    private ValueEventListener seenListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_inquiries);

        // Enable fullscreen / edge-to-edge
        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            
            // Apply padding for system bars (left, top, right)
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);
            
            // Adjust bottom padding for IME (keyboard)
            View bottomBar = findViewById(R.id.bottomBar);
            if (bottomBar != null) {
                // If keyboard is visible, ime.bottom will be > 0. 
                // We add the systemBars.bottom as well to ensure it's not cut off by navigation bar.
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
        ivChatUser = findViewById(R.id.ivChatUser);
        tvChatUserName = findViewById(R.id.tvChatUserName);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        otherUsername = getIntent().getStringExtra("otherUserId");
        String displayName = getIntent().getStringExtra("otherUserName");
        String displayImage = getIntent().getStringExtra("otherUserProfile");

        tvChatUserName.setText(displayName != null ? displayName : otherUsername);
        if (displayImage != null && !displayImage.isEmpty()) {
            Glide.with(this).load(displayImage).placeholder(R.drawable.placeholder_profile).into(ivChatUser);
        } else {
            ivChatUser.setImageResource(R.drawable.placeholder_profile);
        }

        btnBack.setOnClickListener(v -> onBackPressed());

        // 🔥 Open Profile on Click
        View.OnClickListener openProfile = v -> {
            if (otherUsername != null) {
                Intent intent = new Intent(InquiriesActivity.this, UserProfileActivity.class);
                intent.putExtra("userId", otherUsername);
                startActivity(intent);
            }
        };
        ivChatUser.setOnClickListener(openProfile);
        tvChatUserName.setOnClickListener(openProfile);

        fetchCurrentUser();
    }

    private void fetchCurrentUser() {
        AWSMobileClient.getInstance().getUserAttributes(
                new Callback<Map<String, String>>() {
                    @Override
                    public void onResult(Map<String, String> attributes) {
                        currentUsername = attributes.get("custom:username");
                        if (currentUsername == null) currentUsername = attributes.get("sub");

                        Log.d(TAG, "Current: " + currentUsername + " | Other: " + otherUsername);

                        runOnUiThread(() -> {
                            if (currentUsername != null && otherUsername != null) {
                                initChat();
                            } else {
                                Toast.makeText(InquiriesActivity.this, LanguageManager.getString(InquiriesActivity.this, R.string.en_error_user_data_missing, R.string.hi_error_user_data_missing, R.string.mr_error_user_data_missing), Toast.LENGTH_SHORT).show();
                                finish();
                            }
                        });
                    }
                    @Override
                    public void onError(Exception e) {
                        runOnUiThread(() -> Toast.makeText(InquiriesActivity.this, LanguageManager.getString(InquiriesActivity.this, R.string.en_auth_error, R.string.hi_auth_error, R.string.mr_auth_error), Toast.LENGTH_SHORT).show());
                    }
                });
    }

    private void initChat() {
        chatId = generateChatId(currentUsername, otherUsername);
        Log.d(TAG, "Final Chat ID: " + chatId);

        chatRef = database.getReference("Inquiries")
                .child(chatId)
                .child("messages");

        chatRef.keepSynced(true);

        adapter = new ChatAdapter(messageList, currentUsername);
        recyclerView.setAdapter(adapter);

        btnSend.setOnClickListener(v -> sendMessage(etMessage.getText().toString().trim()));
        loadMessages();
        markMessagesAsSeen();
        
        checkAutoMessage();
    }

    private void checkAutoMessage() {
        String autoMsg = getIntent().getStringExtra("autoMessage");
        if (autoMsg != null && !autoMsg.isEmpty()) {
            sendMessage(autoMsg);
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

    private void sendMessage(String msg) {
        if (TextUtils.isEmpty(msg)) return;

        String key = chatRef.push().getKey();
        if (key == null) return;

        MessageModel message = new MessageModel(
                key,
                currentUsername,
                otherUsername,
                msg,
                System.currentTimeMillis(),
                false,
                false
        );

        chatRef.child(key).setValue(message).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                Log.d(TAG, "Message sent to " + chatId);
            }
        });
        etMessage.setText("");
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
                        if (messageList.size() > 0) {
                            recyclerView.scrollToPosition(messageList.size() - 1);
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private String generateChatId(String u1, String u2) {
        String first = u1.trim();
        String second = u2.trim();

        if (first.compareTo(second) < 0) {
            return first + "_" + second;
        } else {
            return second + "_" + first;
        }
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
        finish();
    }

    private void showEditDialog(MessageModel model) {
        long diff = System.currentTimeMillis() - model.getTimestamp();
        if (diff > 5 * 60 * 1000) {
            Toast.makeText(this, "Message can only be edited within 5 minutes", Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Edit Message");

        final EditText input = new EditText(this);
        input.setText(model.getMessage());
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

    // --- Embedded Model ---
    public static class MessageModel {
        private String messageId, sender, receiver, message;
        private long timestamp;
        private boolean seen, edited;

        public MessageModel() {}
        public MessageModel(String id, String sender, String receiver, String message, long timestamp, boolean seen, boolean edited) {
            this.messageId = id;
            this.sender = sender;
            this.receiver = receiver;
            this.message = message;
            this.timestamp = timestamp;
            this.seen = seen;
            this.edited = edited;
        }
        public String getMessageId() { return messageId; }
        public String getSender() { return sender; }
        public String getReceiver() { return receiver; }
        public String getMessage() { return message; }
        public long getTimestamp() { return timestamp; }
        public boolean isSeen() { return seen; }
        public boolean isEdited() { return edited; }
    }

    // --- Embedded Adapter ---
    private class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.ViewHolder> {
        private List<MessageModel> messageList;
        private String currentUser;

        public ChatAdapter(List<MessageModel> messageList, String currentUser) {
            this.messageList = messageList;
            this.currentUser = currentUser;
        }

        @Override
        public int getItemViewType(int position) {
            return messageList.get(position).getSender().equals(currentUser) ? 1 : 2;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (viewType == 1) {
                return new ViewHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat_right, parent, false));
            } else {
                return new ViewHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat_left, parent, false));
            }
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            MessageModel message = messageList.get(position);
            holder.tvMessage.setText(message.getMessage());
            
            String timeText = new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(new Date(message.getTimestamp()));
            if (message.isEdited()) {
                timeText = "Edited " + timeText;
            }
            holder.tvTime.setText(timeText);

            if (getItemViewType(position) == 1 && holder.ivSeen != null) {
                if (message.isSeen()) {
                    holder.ivSeen.setImageResource(R.drawable.ic_double_tick);
                    holder.ivSeen.setColorFilter(holder.itemView.getContext().getResources().getColor(android.R.color.holo_blue_light));
                } else {
                    holder.ivSeen.setImageResource(R.drawable.ic_double_tick);
                    holder.ivSeen.setColorFilter(holder.itemView.getContext().getResources().getColor(android.R.color.darker_gray));
                }
            }

            if (getItemViewType(position) == 1) {
                holder.itemView.setOnLongClickListener(v -> {
                    showEditDialog(message);
                    return true;
                });
            }
        }

        @Override
        public int getItemCount() { return messageList.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvMessage, tvTime;
            ImageView ivSeen;
            ViewHolder(View itemView) {
                super(itemView);
                tvMessage = itemView.findViewById(R.id.tvMessage);
                tvTime = itemView.findViewById(R.id.tvTime);
                ivSeen = itemView.findViewById(R.id.ivSeen);
            }
        }
    }
}
