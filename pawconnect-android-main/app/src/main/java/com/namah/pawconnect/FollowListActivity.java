package com.namah.pawconnect;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;

import de.hdodenhof.circleimageview.CircleImageView;

public class FollowListActivity extends AppCompatActivity {

    private RecyclerView rvUsers;
    private UserListAdapter adapter;
    private final List<UserListModel> userList = new ArrayList<>();
    private View emptyState;
    private String targetUserId, type;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_follow_list);

        targetUserId = getIntent().getStringExtra("userId");
        type = getIntent().getStringExtra("type"); // "followers" or "following"

        if (targetUserId == null || type == null) { finish(); return; }

        rvUsers = findViewById(R.id.rvUsers);
        emptyState = findViewById(R.id.emptyState);
        TextView tvTitle = findViewById(R.id.tvTitle);

        tvTitle.setText(type.substring(0, 1).toUpperCase() + type.substring(1));
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        rvUsers.setLayoutManager(new LinearLayoutManager(this));
        loadUsers();
    }

    private void loadUsers() {
        DatabaseReference ref = FirebaseDatabase.getInstance().getReference(type.equals("followers") ? "Followers" : "Following").child(targetUserId);
        ref.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                userList.clear();
                if (!snapshot.exists()) { updateUI(); return; }

                final int total = (int) snapshot.getChildrenCount();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    String uid = ds.getKey();
                    FirebaseDatabase.getInstance().getReference("Users").child(uid).addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(@NonNull DataSnapshot userSnap) {
                            String name = userSnap.child("fullName").getValue(String.class);
                            String img = userSnap.child("profileImage").getValue(String.class);
                            userList.add(new UserListModel(uid, name != null ? name : uid, img != null ? img : ""));
                            if (userList.size() == total) updateUI();
                        }
                        @Override public void onCancelled(@NonNull DatabaseError error) {}
                    });
                }
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void updateUI() {
        if (userList.isEmpty()) {
            emptyState.setVisibility(View.VISIBLE);
            rvUsers.setVisibility(View.GONE);
        } else {
            emptyState.setVisibility(View.GONE);
            rvUsers.setVisibility(View.VISIBLE);
            if (adapter == null) {
                adapter = new UserListAdapter(this, userList);
                rvUsers.setAdapter(adapter);
            } else {
                adapter.notifyDataSetChanged();
            }
        }
    }

    public static class UserListModel {
        String id, name, img;
        public UserListModel(String id, String name, String img) { this.id = id; this.name = name; this.img = img; }
    }

    private static class UserListAdapter extends RecyclerView.Adapter<UserListAdapter.ViewHolder> {
        Context context; List<UserListModel> list;
        public UserListAdapter(Context c, List<UserListModel> l) { context = c; list = l; }
        @NonNull @Override public ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int t) {
            return new ViewHolder(LayoutInflater.from(context).inflate(R.layout.item_user, p, false));
        }
        @Override public void onBindViewHolder(@NonNull ViewHolder h, int p) {
            UserListModel m = list.get(p);
            h.name.setText(m.name);
            h.handle.setText("@" + m.id);
            if (m.img != null && !m.img.isEmpty()) {
                Glide.with(context).load(m.img).placeholder(R.drawable.placeholder_profile).into(h.img);
            } else {
                h.img.setImageResource(R.drawable.placeholder_profile);
            }
            h.itemView.setOnClickListener(v -> {
                Intent i = new Intent(context, UserProfileActivity.class);
                i.putExtra("userId", m.id);
                context.startActivity(i);
            });
        }
        @Override public int getItemCount() { return list.size(); }
        static class ViewHolder extends RecyclerView.ViewHolder {
            CircleImageView img; TextView name, handle;
            public ViewHolder(View itemView) {
                super(itemView);
                img = itemView.findViewById(R.id.ivProfile);
                name = itemView.findViewById(R.id.tvFullName);
                handle = itemView.findViewById(R.id.tvUsername);
            }
        }
    }
}
