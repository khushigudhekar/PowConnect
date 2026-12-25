package com.namah.chat;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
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
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.database.*;

import com.namah.pawconnect.LanguageManager;
import com.namah.pawconnect.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import de.hdodenhof.circleimageview.CircleImageView;

public class NewChatActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private EditText etSearch;
    private TabLayout tabLayout;

    private List<UserModel> userList = new ArrayList<>();
    private UserAdapter adapter;

    private String currentUsername;
    private FirebaseDatabase database;

    private String autoMessage, refId, refType, refImage, refTitle;
    private int selectedTab = 0; // 0: All, 1: Vets, 2: Pet Owners

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_new_chat);

        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

        database = FirebaseDatabase.getInstance();

        autoMessage = getIntent().getStringExtra("autoMessage");
        refId = getIntent().getStringExtra("refId");
        refType = getIntent().getStringExtra("refType");
        refImage = getIntent().getStringExtra("refImage");
        refTitle = getIntent().getStringExtra("refTitle");

        if (refId != null) {
//            Toast.makeText(this, "Step 2: Post data received for selection", Toast.LENGTH_SHORT).show();
        }

        recyclerView = findViewById(R.id.recyclerUsers);
        etSearch = findViewById(R.id.etSearch);
        tabLayout = findViewById(R.id.tabLayout);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new UserAdapter(this, userList);
        recyclerView.setAdapter(adapter);

        AWSMobileClient.getInstance().getUserAttributes(
                new Callback<Map<String, String>>() {
                    @Override
                    public void onResult(Map<String, String> attributes) {
                        currentUsername = attributes.get("custom:username");
                        if (currentUsername == null) currentUsername = attributes.get("sub");
                        runOnUiThread(() -> loadUsers(etSearch.getText().toString()));
                    }
                    @Override
                    public void onError(Exception e) {}
                });

        etSearch.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) {
                loadUsers(s.toString());
            }
            public void afterTextChanged(Editable s) {}
        });

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                selectedTab = tab.getPosition();
                loadUsers(etSearch.getText().toString());
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
        
        updateUI();
    }

    private void updateUI() {
        TextView tvTitle = findViewById(R.id.tvTitle);
        if (tvTitle != null) {
            tvTitle.setText(LanguageManager.getString(this,
                    R.string.en_new_chat,
                    R.string.hi_new_chat,
                    R.string.mr_new_chat));
        }

        if (etSearch != null) {
            etSearch.setHint(LanguageManager.getString(this,
                    R.string.en_search_pet_owners,
                    R.string.hi_search_pet_owners,
                    R.string.mr_search_pet_owners));
        }
    }

    private void loadUsers(String queryText) {
        DatabaseReference ref = database.getReference("Users");
        ref.keepSynced(true);

        ref.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                userList.clear();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    UserModel user = ds.getValue(UserModel.class);
                    if (user == null || user.getUsername().equals(currentUsername)) continue;

                    boolean matchesSearch = user.getUsername().toLowerCase().contains(queryText.toLowerCase())
                            || (user.getFullName() != null && user.getFullName().toLowerCase().contains(queryText.toLowerCase()));

                    if (!matchesSearch) continue;

                    boolean isVet = "Vet".equalsIgnoreCase(user.getRole());

                    if (selectedTab == 0) { // All
                        userList.add(user);
                    } else if (selectedTab == 1 && isVet) { // Vets
                        userList.add(user);
                    } else if (selectedTab == 2 && !isVet) { // Pet Owners
                        userList.add(user);
                    }
                }
                adapter.notifyDataSetChanged();
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    public static class UserModel {
        private String username, fullName, profileImage, role, specialization;
        public UserModel() {}
        public String getUsername() { return username; }
        public String getFullName() { return fullName; }
        public String getProfileImage() { return profileImage; }
        public String getRole() { return role; }
        public String getSpecialization() { return specialization; }
    }

    private class UserAdapter extends RecyclerView.Adapter<UserAdapter.ViewHolder> {
        private Context context;
        private List<UserModel> userList;

        public UserAdapter(Context context, List<UserModel> userList) {
            this.context = context;
            this.userList = userList;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(LayoutInflater.from(context).inflate(R.layout.item_user, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            UserModel user = userList.get(position);
            String displayName = (user.getFullName() != null && !user.getFullName().isEmpty()) ? user.getFullName() : user.getUsername();
            
            if ("Vet".equalsIgnoreCase(user.getRole())) {
                displayName = "Dr. " + displayName;
            }
            
            holder.tvFullName.setText(displayName);
            
            String subText = "@" + user.getUsername();
            if ("Vet".equalsIgnoreCase(user.getRole())) {
                String spec = user.getSpecialization();
                subText = "Veterinary" + (spec != null && !spec.isEmpty() ? " • " + spec : "") + " | " + subText;
            } else {
                subText = "Pet Owner | " + subText;
            }
            holder.tvUsername.setText(subText);

            if (user.getProfileImage() != null && !user.getProfileImage().isEmpty()) {
                Glide.with(context).load(user.getProfileImage()).placeholder(R.drawable.placeholder_profile).into(holder.ivProfile);
            } else {
                holder.ivProfile.setImageResource(R.drawable.placeholder_profile);
            }

            final String finalDisplayName = displayName;
            holder.itemView.setOnClickListener(v -> {
                if (autoMessage != null) {
//                    Toast.makeText(context, "Step 3: User selected - Passing post to Chat", Toast.LENGTH_SHORT).show();
                }

                Intent intent = new Intent(context, ChatActivity.class);
                intent.putExtra("otherUserId", user.getUsername());
                intent.putExtra("otherUserName", finalDisplayName);
                intent.putExtra("otherUserProfile", user.getProfileImage());
                
                if (autoMessage != null) {
                    intent.putExtra("autoMessage", autoMessage);
                    intent.putExtra("refId", refId);
                    intent.putExtra("refType", refType);
                    intent.putExtra("refImage", refImage);
                    intent.putExtra("refTitle", refTitle);
                }
                
                context.startActivity(intent);
                if (context instanceof Activity) ((Activity) context).finish();
            });
        }

        @Override
        public int getItemCount() { return userList.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            CircleImageView ivProfile;
            TextView tvFullName, tvUsername;
            ViewHolder(View itemView) {
                super(itemView);
                ivProfile = itemView.findViewById(R.id.ivProfile);
                tvFullName = itemView.findViewById(R.id.tvFullName);
                tvUsername = itemView.findViewById(R.id.tvUsername);
            }
        }
    }
}
