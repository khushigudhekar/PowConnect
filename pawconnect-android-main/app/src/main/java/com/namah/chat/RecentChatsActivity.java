package com.namah.chat;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobile.client.Callback;
import com.bumptech.glide.Glide;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.namah.pawconnect.LanguageManager;
import com.namah.pawconnect.R;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import de.hdodenhof.circleimageview.CircleImageView;

public class RecentChatsActivity extends AppCompatActivity {

    private static final String TAG = "RECENT_CHATS_DEBUG";
    private RecyclerView recyclerView;
    private RecentChatsAdapter adapter;
    private List<RecentChatModel> chatList = new ArrayList<>();
    private List<RecentChatModel> fullList = new ArrayList<>();
    
    private String currentUsername;
    private DatabaseReference chatsRef, usersRef;
    private EditText etSearch;
    private FloatingActionButton fabNewChat;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recent_chats);

        // Enable fullscreen / edge-to-edge
        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

        recyclerView = findViewById(R.id.recyclerRecentChats);
        etSearch = findViewById(R.id.etSearch);
        fabNewChat = findViewById(R.id.fabNewChat);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RecentChatsAdapter(this, chatList);
        recyclerView.setAdapter(adapter);

        chatsRef = FirebaseDatabase.getInstance().getReference("Chats");
        usersRef = FirebaseDatabase.getInstance().getReference("Users");

        fabNewChat.setOnClickListener(v -> {
            startActivity(new Intent(RecentChatsActivity.this, NewChatActivity.class));
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filter(s.toString());
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });
        
        updateUIStrings();

        fetchCurrentUser();
    }

    private void updateUIStrings() {
        TextView tvTitle = findViewById(R.id.tvTitle);
        if (tvTitle != null) {
            tvTitle.setText(LanguageManager.getString(this,
                    R.string.en_chats,
                    R.string.hi_chats,
                    R.string.mr_chats));
        }

        if (etSearch != null) {
            etSearch.setHint(LanguageManager.getString(this,
                    R.string.en_search_chats,
                    R.string.hi_search_chats,
                    R.string.mr_search_chats));
        }
    }

    private void fetchCurrentUser() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");
                runOnUiThread(() -> loadRecentChats());
            }
            @Override
            public void onError(Exception e) {
                runOnUiThread(() -> Toast.makeText(RecentChatsActivity.this,
                        LanguageManager.getString(RecentChatsActivity.this,
                                R.string.en_auth_error,
                                R.string.hi_auth_error,
                                R.string.mr_auth_error),
                        Toast.LENGTH_SHORT).show());

            }
        });
    }

    private void loadRecentChats() {
        if (currentUsername == null) return;

        chatsRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                fullList.clear();
                for (DataSnapshot chatSnapshot : snapshot.getChildren()) {
                    String chatId = chatSnapshot.getKey();
                    if (chatId != null && (chatId.startsWith(currentUsername + "_") || chatId.endsWith("_" + currentUsername))) {
                        String otherUserId = chatId.startsWith(currentUsername + "_") ? 
                                chatId.substring(currentUsername.length() + 1) : 
                                chatId.substring(0, chatId.length() - currentUsername.length() - 1);

                        DataSnapshot messagesSnapshot = chatSnapshot.child("messages");
                        long lastTimestamp = 0;
                        String lastMsg = "";

                        for (DataSnapshot msgSnap : messagesSnapshot.getChildren()) {
                            // Minimal manual parsing to avoid MessageModel circular dependency during consolidation
                            String msg = msgSnap.child("message").getValue(String.class);
                            Long ts = msgSnap.child("timestamp").getValue(Long.class);
                            if (ts != null && ts > lastTimestamp) {
                                lastTimestamp = ts;
                                lastMsg = msg;
                            }
                        }

                        if (lastTimestamp > 0) {
                            final String finalLastMsg = lastMsg;
                            final long finalTimestamp = lastTimestamp;
                            final String finalOtherUserId = otherUserId;

                            usersRef.child(otherUserId).addListenerForSingleValueEvent(new ValueEventListener() {
                                @Override
                                public void onDataChange(@NonNull DataSnapshot userSnapshot) {
                                    String name = userSnapshot.child("fullName").getValue(String.class);
                                    if (name == null) name = userSnapshot.child("username").getValue(String.class);
                                    String img = userSnapshot.child("profileImage").getValue(String.class);
                                    
                                    RecentChatModel chatModel = new RecentChatModel(
                                            finalOtherUserId,
                                            name != null ? name : finalOtherUserId,
                                            img != null ? img : "",
                                            finalLastMsg,
                                            finalTimestamp
                                    );
                                    
                                    addToUniqueList(chatModel);
                                    updateAdapterUI();
                                }
                                @Override
                                public void onCancelled(@NonNull DatabaseError error) {}
                            });
                        }
                    }
                }
                if (!snapshot.exists()) updateAdapterUI();
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void addToUniqueList(RecentChatModel newChat) {
        for (int i = 0; i < fullList.size(); i++) {
            if (fullList.get(i).getOtherUserId().equals(newChat.getOtherUserId())) {
                fullList.set(i, newChat);
                return;
            }
        }
        fullList.add(newChat);
    }

    private void updateAdapterUI() {
        Collections.sort(fullList, (o1, o2) -> Long.compare(o2.getTimestamp(), o1.getTimestamp()));
        chatList.clear();
        chatList.addAll(fullList);
        adapter.notifyDataSetChanged();
    }

    private void filter(String text) {
        List<RecentChatModel> filteredList = new ArrayList<>();
        for (RecentChatModel item : fullList) {
            if (item.getOtherUserName().toLowerCase().contains(text.toLowerCase())) {
                filteredList.add(item);
            }
        }
        chatList.clear();
        chatList.addAll(filteredList);
        adapter.notifyDataSetChanged();
    }

    // --- Embedded Model ---
    public static class RecentChatModel {
        private String otherUserId, otherUserName, otherUserProfile, lastMessage;
        private long timestamp;
        public RecentChatModel(String id, String name, String profile, String msg, long ts) {
            this.otherUserId = id; this.otherUserName = name; this.otherUserProfile = profile;
            this.lastMessage = msg; this.timestamp = ts;
        }
        public String getOtherUserId() { return otherUserId; }
        public String getOtherUserName() { return otherUserName; }
        public String getOtherUserProfile() { return otherUserProfile; }
        public String getLastMessage() { return lastMessage; }
        public long getTimestamp() { return timestamp; }
    }

    // --- Embedded Adapter ---
    public static class RecentChatsAdapter extends RecyclerView.Adapter<RecentChatsAdapter.ViewHolder> {
        private Context context;
        private List<RecentChatModel> chatList;
        public RecentChatsAdapter(Context context, List<RecentChatModel> chatList) {
            this.context = context; this.chatList = chatList;
        }
        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_recent_chat, parent, false));
        }
        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            RecentChatModel chat = chatList.get(position);
            holder.tvUserName.setText(chat.getOtherUserName());
            holder.tvLastMessage.setText(chat.getLastMessage());
            holder.tvTime.setText(new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(new Date(chat.getTimestamp())));
            if (chat.getOtherUserProfile() != null && !chat.getOtherUserProfile().isEmpty()) {
                Glide.with(context).load(chat.getOtherUserProfile()).placeholder(R.drawable.placeholder_profile).into(holder.ivProfile);
            } else {
                holder.ivProfile.setImageResource(R.drawable.placeholder_profile);
            }
            holder.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(context, ChatActivity.class);
                intent.putExtra("otherUserId", chat.getOtherUserId());
                intent.putExtra("otherUserName", chat.getOtherUserName());
                intent.putExtra("otherUserProfile", chat.getOtherUserProfile());
                context.startActivity(intent);
            });
        }
        @Override
        public int getItemCount() {
            return chatList.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            CircleImageView ivProfile;
            TextView tvUserName, tvLastMessage, tvTime;
            ViewHolder(View itemView) {
                super(itemView);
                ivProfile = itemView.findViewById(R.id.ivProfile);
                tvUserName = itemView.findViewById(R.id.tvUserName);
                tvLastMessage = itemView.findViewById(R.id.tvLastMessage);
                tvTime = itemView.findViewById(R.id.tvTime);
            }
        }
    }
}
