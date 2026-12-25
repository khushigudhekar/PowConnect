package com.namah.fragments;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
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
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobile.client.Callback;
import com.bumptech.glide.Glide;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.namah.feed.ArchivedPostsActivity;
import com.namah.feed.ManagePostsActivity;
import com.namah.feed.SavedPostsActivity;
import com.namah.pawconnect.EditProfileActivity;
import com.namah.pawconnect.FollowListActivity;
import com.namah.pawconnect.LanguageManager;
import com.namah.pawconnect.LoginActivity;
import com.namah.pawconnect.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import de.hdodenhof.circleimageview.CircleImageView;

public class FragmentProfile extends Fragment {

    private TextView tvProfileName, tvProfileBio, tvPostCount, tvToolbarUsername, tvFollowers, tvFollowing;
    private CircleImageView ivProfileAvatar;
    private RecyclerView rvUserPosts;
    private PostGridAdapter adapter;
    private final List<GridModel> postList = new ArrayList<>();
    private String currentUsername;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        LanguageManager.updateResource(requireContext(), LanguageManager.getLang(requireContext()));
        View view = inflater.inflate(R.layout.fragment_profile, container, false);

        tvProfileName = view.findViewById(R.id.tvProfileName);
        tvProfileBio = view.findViewById(R.id.tvProfileBio);
        tvPostCount = view.findViewById(R.id.tvPostCount);
        tvToolbarUsername = view.findViewById(R.id.tvProfileToolbarUsername);
        ivProfileAvatar = view.findViewById(R.id.ivUserAvatar);
        rvUserPosts = view.findViewById(R.id.rvUserPosts);

        // Map stats containers for better touch target and safety
        View llFollowers = view.findViewById(R.id.llFollowers);
        View llFollowing = view.findViewById(R.id.llFollowing);
        
        // Fixed: Mapping to correct numeric labels
        tvFollowers = view.findViewById(R.id.tvFollowersCount);
        tvFollowing = view.findViewById(R.id.tvFollowingCount);

        rvUserPosts.setLayoutManager(new GridLayoutManager(getContext(), 3));

        updateUIStrings(view);

        view.findViewById(R.id.btnProfileMenu).setOnClickListener(this::showProfileMenu);
        view.findViewById(R.id.editProfileInfo).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), EditProfileActivity.class)));

        // Fixed: Use null-safe listeners on containers for better UX
        if (llFollowers != null) llFollowers.setOnClickListener(v -> navigateToFollowList("followers"));
        if (llFollowing != null) llFollowing.setOnClickListener(v -> navigateToFollowList("following"));
        
        // Also allow clicking the text directly if containers are missing
        if (tvFollowers != null) tvFollowers.setOnClickListener(v -> navigateToFollowList("followers"));
        if (tvFollowing != null) tvFollowing.setOnClickListener(v -> navigateToFollowList("following"));

        fetchCurrentUser();
        return view;
    }

    private void updateUIStrings(View v) {
//        if (v.findViewById(R.id.llPosts) != null) {
//            TextView tv = v.findViewById(R.id.llPosts).findViewById(android.R.id.text1); // Try to find label
//            // The labels "Posts", "Followers", "Following" are usually in separate TextViews.
//            // In layout fragment_profile.xml, let's find them by text.
//            findAndReplaceText(v.findViewById(R.id.llPosts), "Posts", LanguageManager.getString(requireContext(), R.string.en_posts, R.string.hi_posts, R.string.mr_posts));
//        }
        if (v.findViewById(R.id.llFollowers) != null) {
            findAndReplaceText(v.findViewById(R.id.llFollowers), "Followers", LanguageManager.getString(requireContext(), R.string.en_followers, R.string.hi_followers, R.string.mr_followers));
        }
        if (v.findViewById(R.id.llFollowing) != null) {
            findAndReplaceText(v.findViewById(R.id.llFollowing), "Following", LanguageManager.getString(requireContext(), R.string.en_following, R.string.hi_following, R.string.mr_following));
        }
        
        com.google.android.material.button.MaterialButton btnEdit = v.findViewById(R.id.editProfileInfo);
        if (btnEdit != null) btnEdit.setText(LanguageManager.getString(requireContext(), R.string.en_edit_profile, R.string.hi_edit_profile, R.string.mr_edit_profile));
    }

    private void findAndReplaceText(View view, String target, String replacement) {
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                findAndReplaceText(vg.getChildAt(i), target, replacement);
            }
        } else if (view instanceof TextView) {
            TextView tv = (TextView) view;
            if (tv.getText().toString().equals(target)) {
                tv.setText(replacement);
            }
        }
    }

    private void fetchCurrentUser() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");
                String picture = attributes.get("picture");

                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        if (tvToolbarUsername != null) tvToolbarUsername.setText(currentUsername);
                        
                        // 🔥 Fix: Load profile picture with robust check
                        if (!TextUtils.isEmpty(picture)) {
                            Glide.with(FragmentProfile.this)
                                    .load(picture)
                                    .placeholder(R.drawable.placeholder_profile)
                                    .error(R.drawable.placeholder_profile)
                                    .into(ivProfileAvatar);
                        } else {
                            ivProfileAvatar.setImageResource(R.drawable.placeholder_profile);
                        }
                        
                        loadUserDetails();
                        loadUserPosts();
                        loadFollowCounts();
                    });
                }
            }
            @Override
            public void onError(Exception e) {}
        });
    }

    private void loadFollowCounts() {
        DatabaseReference db = FirebaseDatabase.getInstance().getReference();
        db.child("Followers").child(currentUsername).addValueEventListener(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot s) { 
                if (isAdded() && tvFollowers != null) tvFollowers.setText(String.valueOf(s.getChildrenCount())); 
            }
            @Override public void onCancelled(@NonNull DatabaseError e) {}
        });
        db.child("Following").child(currentUsername).addValueEventListener(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot s) { 
                if (isAdded() && tvFollowing != null) tvFollowing.setText(String.valueOf(s.getChildrenCount())); 
            }
            @Override public void onCancelled(@NonNull DatabaseError e) {}
        });
    }

    private void navigateToFollowList(String type) {
        Intent intent = new Intent(getContext(), FollowListActivity.class);
        intent.putExtra("userId", currentUsername);
        intent.putExtra("type", type);
        startActivity(intent);
    }

    private void loadUserDetails() {
        FirebaseDatabase.getInstance().getReference("Users").child(currentUsername)
                .addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists() && isAdded()) {
                    String name = snapshot.child("fullName").getValue(String.class);
                    String bio = snapshot.child("bio").getValue(String.class);
                    String img = snapshot.child("profileImage").getValue(String.class);

                    if (tvProfileName != null) tvProfileName.setText(name != null ? name : currentUsername);
                    if (tvProfileBio != null) tvProfileBio.setText(bio != null ? bio : LanguageManager.getString(requireContext(), R.string.en_default_bio, R.string.hi_default_bio, R.string.mr_default_bio));
                    
                    // Fallback to Firebase image if Cognito was empty
                    if (!TextUtils.isEmpty(img) && (ivProfileAvatar.getDrawable() == null || 
                        ivProfileAvatar.getDrawable().getConstantState().equals(getResources().getDrawable(R.drawable.placeholder_profile).getConstantState()))) {
                        Glide.with(FragmentProfile.this)
                                .load(img)
                                .placeholder(R.drawable.placeholder_profile)
                                .into(ivProfileAvatar);
                    }
                }
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void loadUserPosts() {
        FirebaseDatabase.getInstance().getReference("Posts")
                .orderByChild("userName").equalTo(currentUsername)
                .addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                postList.clear();
                List<GridModel> tempList = new ArrayList<>();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    Boolean isArchived = ds.child("archived").getValue(Boolean.class);
                    if (isArchived != null && isArchived) continue;

                    List<String> images = (List<String>) ds.child("images").getValue();
                    if (images != null && !images.isEmpty()) {
                        tempList.add(new GridModel(ds.getKey(), images.get(0), images.size() > 1));
                    }
                }
                Collections.reverse(tempList);
                postList.addAll(tempList);
                
                if (isAdded() && tvPostCount != null) tvPostCount.setText(String.valueOf(postList.size()));
                if (adapter == null && getContext() != null) {
                    adapter = new PostGridAdapter(getContext(), postList);
                    rvUserPosts.setAdapter(adapter);
                } else if (adapter != null) {
                    adapter.notifyDataSetChanged();
                }
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void showProfileMenu(View v) {
        PopupMenu popup = new PopupMenu(getContext(), v);
        popup.getMenu().add(LanguageManager.getString(requireContext(), R.string.en_saved_posts, R.string.hi_saved_posts, R.string.mr_saved_posts));
        popup.getMenu().add(LanguageManager.getString(requireContext(), R.string.en_archived_posts, R.string.hi_archived_posts, R.string.mr_archived_posts));
        popup.getMenu().add(LanguageManager.getString(requireContext(), R.string.en_select_language, R.string.hi_select_language, R.string.mr_select_language));
        popup.getMenu().add(LanguageManager.getString(requireContext(), R.string.en_logout, R.string.hi_logout, R.string.mr_logout));
        
        popup.setOnMenuItemClickListener(item -> {
            String title = item.getTitle().toString();
            if (title.equals(LanguageManager.getString(requireContext(), R.string.en_logout, R.string.hi_logout, R.string.mr_logout))) performLogout();
            else if (title.equals(LanguageManager.getString(requireContext(), R.string.en_saved_posts, R.string.hi_saved_posts, R.string.mr_saved_posts))) {
                Intent i = new Intent(getContext(), SavedPostsActivity.class);
                startActivity(i);
            } else if (title.equals(LanguageManager.getString(requireContext(), R.string.en_archived_posts, R.string.hi_archived_posts, R.string.mr_archived_posts))) {
                Intent i = new Intent(getContext(), ArchivedPostsActivity.class);
                startActivity(i);
            } else if (title.equals(LanguageManager.getString(requireContext(), R.string.en_select_language, R.string.hi_select_language, R.string.mr_select_language))) {
                showLangDialog();
            }
            return true;
        });
        popup.show();
    }

    private void showLangDialog() {
        String[] codes = {"en", "hi", "mr"};
        String[] list = {
                LanguageManager.getString(requireContext(), R.string.en_lang_english, R.string.hi_lang_english, R.string.mr_lang_english),
                LanguageManager.getString(requireContext(), R.string.en_lang_hindi, R.string.hi_lang_hindi, R.string.mr_lang_hindi),
                LanguageManager.getString(requireContext(), R.string.en_lang_marathi, R.string.hi_lang_marathi, R.string.mr_lang_marathi)
        };

        String current = LanguageManager.getLang(requireContext());
        int selectedIndex = 0;
        for (int i = 0; i < codes.length; i++) {
            if (codes[i].equals(current)) {
                selectedIndex = i;
                break;
            }
        }

        new androidx.appcompat.app.AlertDialog.Builder(requireContext(), R.style.LanguageDialogTheme)
                .setTitle(LanguageManager.getString(requireContext(), R.string.en_select_language, R.string.hi_select_language, R.string.mr_select_language))
                .setSingleChoiceItems(list, selectedIndex, null)
                .setPositiveButton(LanguageManager.getString(requireContext(), R.string.en_apply, R.string.hi_apply, R.string.mr_apply), (d, which) -> {
                    int pos = ((androidx.appcompat.app.AlertDialog)d).getListView().getCheckedItemPosition();
                    LanguageManager.setLang(requireContext(), codes[pos]);
                    d.dismiss();
                    if (getActivity() != null) getActivity().recreate();
                })
                .setNegativeButton(LanguageManager.getString(requireContext(), R.string.en_cancel, R.string.hi_cancel, R.string.mr_cancel), (d, w) -> d.dismiss())
                .create().show();
    }

    private void performLogout() {
        AWSMobileClient.getInstance().signOut();
        requireActivity().getSharedPreferences("auth", Context.MODE_PRIVATE).edit().putBoolean("isLoggedIn", false).apply();
        startActivity(new Intent(getActivity(), LoginActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        requireActivity().finish();
    }

    public static class GridModel {
        String id, thumbUrl;
        boolean isMulti;
        public GridModel(String id, String url, boolean multi) { this.id = id; this.thumbUrl = url; this.isMulti = multi; }
    }

    private static class PostGridAdapter extends RecyclerView.Adapter<PostGridAdapter.ViewHolder> {
        Context context; List<GridModel> list;
        public PostGridAdapter(Context c, List<GridModel> l) { context = c; list = l; }
        @NonNull @Override public ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int t) {
            return new ViewHolder(LayoutInflater.from(context).inflate(R.layout.item_post_grid, p, false));
        }
        @Override public void onBindViewHolder(@NonNull ViewHolder h, int p) {
            GridModel m = list.get(p);
            Glide.with(context).load(m.thumbUrl).into(h.ivThumb);
            h.ivMulti.setVisibility(m.isMulti ? View.VISIBLE : View.GONE);
            h.itemView.setOnClickListener(v -> {
                Intent i = new Intent(context, ManagePostsActivity.class);
                i.putExtra("postId", m.id);
                i.putExtra("startIndex", p);
                context.startActivity(i);
            });
        }
        @Override public int getItemCount() { return list.size(); }
        static class ViewHolder extends RecyclerView.ViewHolder {
            ImageView ivThumb, ivMulti;
            public ViewHolder(View itemView) { super(itemView); ivThumb = itemView.findViewById(R.id.ivGridPost); ivMulti = itemView.findViewById(R.id.ivMultiIndicator); }
        }
    }
}
