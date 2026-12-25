package com.namah.fragments;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.namah.chat.ChatActivity;
import com.namah.chat.NewChatActivity;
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

public class FragmentChats extends Fragment {

    private RecyclerView recyclerView;
    private RecentChatsAdapter adapter;
    private final List<RecentChatModel> chatList = new ArrayList<>();
    private final List<RecentChatModel> fullList = new ArrayList<>();

    private String currentUsername;
    private DatabaseReference chatsRef, usersRef;
    private EditText etSearch;
    private TabLayout tabLayout;
    private FloatingActionButton fabNewChat;
    private int selectedTab = 0; // 0: All, 1: Vets, 2: Pet Owners

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        LanguageManager.updateResource(requireContext(), LanguageManager.getLang(requireContext()));
        View view = inflater.inflate(R.layout.fragment_chats, container, false);

        recyclerView = view.findViewById(R.id.recyclerRecentChats);
        etSearch = view.findViewById(R.id.etSearch);
        tabLayout = view.findViewById(R.id.tabLayout);
        fabNewChat = view.findViewById(R.id.fabNewChat);

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new RecentChatsAdapter(getContext(), chatList);
        recyclerView.setAdapter(adapter);

        chatsRef = FirebaseDatabase.getInstance().getReference("Chats");
        usersRef = FirebaseDatabase.getInstance().getReference("Users");

        fabNewChat.setOnClickListener(v -> {
            startActivity(new Intent(getContext(), NewChatActivity.class));
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilters();
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                selectedTab = tab.getPosition();
                applyFilters();
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });

        updateUIStrings(view);
        fetchCurrentUser();
        return view;
    }

    private void updateUIStrings(View v) {
        if (etSearch != null) {
            etSearch.setHint(LanguageManager.getString(requireContext(), R.string.en_search_chats, R.string.hi_search_chats, R.string.mr_search_chats));
        }
    }

    private void fetchCurrentUser() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");

                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> loadRecentChats());
                }
            }
            @Override
            public void onError(Exception e) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> Toast.makeText(getContext(), LanguageManager.getString(requireContext(), R.string.en_auth_error, R.string.hi_auth_error, R.string.mr_auth_error), Toast.LENGTH_SHORT).show());
                }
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

                            usersRef.child(otherUserId).addValueEventListener(new ValueEventListener() {
                                @Override
                                public void onDataChange(@NonNull DataSnapshot userSnapshot) {
                                    if (userSnapshot.exists()) {
                                        String name = userSnapshot.child("fullName").getValue(String.class);
                                        String img = userSnapshot.child("profileImage").getValue(String.class);
                                        String role = userSnapshot.child("role").getValue(String.class);
                                        
                                        String displayName = name != null ? name : finalOtherUserId;
                                        if ("Vet".equalsIgnoreCase(role)) {
                                            displayName = "Dr. " + displayName;
                                        }

                                        RecentChatModel chatModel = new RecentChatModel(
                                                finalOtherUserId,
                                                displayName,
                                                img != null ? img : "",
                                                finalLastMsg,
                                                finalTimestamp,
                                                "Vet".equalsIgnoreCase(role)
                                        );
                                        addToUniqueList(chatModel);
                                        applyFilters();
                                    }
                                }
                                @Override
                                public void onCancelled(@NonNull DatabaseError error) {}
                            });
                        }
                    }
                }
                if (!snapshot.exists()) applyFilters();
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

    private void applyFilters() {
        String searchText = etSearch.getText().toString().toLowerCase();
        List<RecentChatModel> filteredList = new ArrayList<>();

        for (RecentChatModel item : fullList) {
            boolean matchesSearch = item.getOtherUserName().toLowerCase().contains(searchText);
            boolean matchesTab = false;

            if (selectedTab == 0) { // All
                matchesTab = true;
            } else if (selectedTab == 1 && item.isVet()) { // Vets
                matchesTab = true;
            } else if (selectedTab == 2 && !item.isVet()) { // Pet Owners
                matchesTab = true;
            }

            if (matchesSearch && matchesTab) {
                filteredList.add(item);
            }
        }

        Collections.sort(filteredList, (o1, o2) -> Long.compare(o2.getTimestamp(), o1.getTimestamp()));
        chatList.clear();
        chatList.addAll(filteredList);
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    public static class RecentChatModel {
        private final String otherUserId, otherUserName, otherUserProfile, lastMessage;
        private final long timestamp;
        private final boolean isVet;

        public RecentChatModel(String id, String name, String profile, String msg, long ts, boolean isVet) {
            this.otherUserId = id; this.otherUserName = name; this.otherUserProfile = profile;
            this.lastMessage = msg; this.timestamp = ts; this.isVet = isVet;
        }
        public String getOtherUserId() { return otherUserId; }
        public String getOtherUserName() { return otherUserName; }
        public String getOtherUserProfile() { return otherUserProfile; }
        public String getLastMessage() { return lastMessage; }
        public long getTimestamp() { return timestamp; }
        public boolean isVet() { return isVet; }
    }

    private static class RecentChatsAdapter extends RecyclerView.Adapter<RecentChatsAdapter.ViewHolder> {
        private final Context context;
        private final List<RecentChatModel> list;
        public RecentChatsAdapter(Context context, List<RecentChatModel> list) {
            this.context = context; this.list = list;
        }
        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_recent_chat, parent, false));
        }
        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            RecentChatModel chat = list.get(position);
            holder.tvUserName.setText(chat.getOtherUserName());
            holder.tvLastMessage.setText(chat.getLastMessage());
            holder.tvTime.setText(new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(new Date(chat.getTimestamp())));
            
            holder.tvVetBadge.setVisibility(chat.isVet() ? View.VISIBLE : View.GONE);

            if (chat.getOtherUserProfile() != null && !chat.getOtherUserProfile().isEmpty()) {
                Glide.with(context)
                        .load(chat.getOtherUserProfile())
                        .placeholder(R.drawable.placeholder_profile)
                        .into(holder.ivProfile);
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
        public int getItemCount() { return list.size(); }
        static class ViewHolder extends RecyclerView.ViewHolder {
            CircleImageView ivProfile;
            TextView tvUserName, tvLastMessage, tvTime, tvVetBadge;
            ViewHolder(View itemView) {
                super(itemView);
                ivProfile = itemView.findViewById(R.id.ivProfile);
                tvUserName = itemView.findViewById(R.id.tvUserName);
                tvLastMessage = itemView.findViewById(R.id.tvLastMessage);
                tvTime = itemView.findViewById(R.id.tvTime);
                tvVetBadge = itemView.findViewById(R.id.tvVetBadge);
            }
        }
    }
}
