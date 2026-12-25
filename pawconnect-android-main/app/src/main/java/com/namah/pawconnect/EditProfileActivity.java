package com.namah.pawconnect;

import android.content.Context;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobileconnectors.cognitoidentityprovider.CognitoUser;
import com.amazonaws.mobileconnectors.cognitoidentityprovider.CognitoUserAttributes;
import com.amazonaws.mobileconnectors.cognitoidentityprovider.CognitoUserDetails;
import com.amazonaws.mobileconnectors.cognitoidentityprovider.CognitoUserPool;
import com.amazonaws.mobileconnectors.cognitoidentityprovider.handlers.GetDetailsHandler;
import com.amazonaws.mobileconnectors.cognitoidentityprovider.handlers.UpdateAttributesHandler;
import com.amazonaws.mobileconnectors.s3.transferutility.TransferListener;
import com.amazonaws.mobileconnectors.s3.transferutility.TransferObserver;
import com.amazonaws.mobileconnectors.s3.transferutility.TransferState;
import com.amazonaws.mobileconnectors.s3.transferutility.TransferUtility;
import com.amazonaws.regions.Regions;
import com.amazonaws.services.s3.AmazonS3Client;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.namah.pawconnect.R;
import com.squareup.picasso.Picasso;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EditProfileActivity extends AppCompatActivity {

    private EditText etName, etBio, etLocation;
    private ImageView ivEditAvatar;
    private TextView tvTitle;

    private static final String BUCKET_NAME = "pawconnect-profile-images";
    private static final Regions REGION = Regions.AP_SOUTH_1;

    private String profileImageUrl;
    private String currentUsername;
    private Uri selectedImageUri;

    private ActivityResultLauncher<String> imagePickerLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);

        EdgeToEdge.enable(
                this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvTitle = findViewById(R.id.tvTitle);
        etName = findViewById(R.id.etName);
        etBio = findViewById(R.id.etBio);
        etLocation = findViewById(R.id.etLocation);
        ivEditAvatar = findViewById(R.id.ivEditAvatar);

        updateUI();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        findViewById(R.id.btnSave).setOnClickListener(v -> {
            if (selectedImageUri != null) {
                uploadImageToS3(selectedImageUri);
            } else {
                saveProfileTextOnly();
            }
        });

        findViewById(R.id.clAvatarContainer)
                .setOnClickListener(v -> imagePickerLauncher.launch("image/*"));

        imagePickerLauncher =
                registerForActivityResult(
                        new ActivityResultContracts.GetContent(),
                        uri -> {
                            if (uri != null) {
                                selectedImageUri = uri;
                                Picasso.get()
                                        .load(uri)
                                        .placeholder(R.drawable.placeholder_profile)
                                        .error(R.drawable.placeholder_profile)
                                        .fit()
                                        .centerCrop()
                                        .into(ivEditAvatar);
                            }
                        }
                );

        loadCurrentDetails();
    }

    private void updateUI() {
        if (tvTitle != null) tvTitle.setText(LanguageManager.getString(this, R.string.en_edit_profile, R.string.hi_edit_profile, R.string.mr_edit_profile));
        
        TextView tvNameLabel = findViewById(R.id.tvNameLabel);
        if (tvNameLabel != null) tvNameLabel.setText(LanguageManager.getString(this, R.string.en_full_name, R.string.hi_full_name, R.string.mr_full_name));
        if (etName != null) etName.setHint(LanguageManager.getString(this, R.string.en_hint_full_name, R.string.hi_hint_full_name, R.string.mr_hint_full_name));

        TextView tvBioLabel = findViewById(R.id.tvBioLabel);
        if (tvBioLabel != null) tvBioLabel.setText(LanguageManager.getString(this, R.string.en_bio, R.string.hi_bio, R.string.mr_bio));
        if (etBio != null) etBio.setHint(LanguageManager.getString(this, R.string.en_bio, R.string.hi_bio, R.string.mr_bio));

        TextView tvLocationLabel = findViewById(R.id.tvLocationLabel);
        if (tvLocationLabel != null) tvLocationLabel.setText(LanguageManager.getString(this, R.string.en_location, R.string.hi_location, R.string.mr_location));
        if (etLocation != null) etLocation.setHint(LanguageManager.getString(this, R.string.en_location, R.string.hi_location, R.string.mr_location));

        View btnSave = findViewById(R.id.btnSave);
        if (btnSave instanceof TextView) {
            ((TextView)btnSave).setText(LanguageManager.getString(this, R.string.en_save, R.string.hi_save, R.string.mr_save));
        } else if (btnSave instanceof androidx.appcompat.widget.AppCompatButton || btnSave instanceof android.widget.Button) {
            ((android.widget.TextView)btnSave).setText(LanguageManager.getString(this, R.string.en_save, R.string.hi_save, R.string.mr_save));
        }
    }

    private void loadCurrentDetails() {
        CognitoUserPool pool = CognitoManager.getUserPool(this);
        CognitoUser user = pool.getCurrentUser();
        if (user == null) return;

        user.getDetailsInBackground(new GetDetailsHandler() {
            @Override
            public void onSuccess(CognitoUserDetails details) {
                Map<String, String> attrs =
                        details.getAttributes().getAttributes();

                runOnUiThread(() -> {
                    currentUsername = attrs.get("custom:username");
                    if (currentUsername == null) currentUsername = attrs.get("sub");
                    
                    etName.setText(attrs.get("name"));
                    etBio.setText(attrs.get("custom:bio"));
                    etLocation.setText(attrs.get("address"));
                    profileImageUrl = attrs.get("picture");
                    loadProfileImage(profileImageUrl);
                });
            }

            @Override
            public void onFailure(Exception exception) {
                runOnUiThread(() ->
                        Toast.makeText(EditProfileActivity.this,
                                LanguageManager.getString(EditProfileActivity.this, R.string.en_auth_error, R.string.hi_auth_error, R.string.mr_auth_error),
                                Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void loadProfileImage(String url) {
        if (url == null || url.isEmpty()) {
            ivEditAvatar.setImageResource(R.drawable.placeholder_profile);
            return;
        }

        Picasso.get()
                .load(url)
                .placeholder(R.drawable.placeholder_profile)
                .error(R.drawable.placeholder_profile)
                .fit()
                .centerCrop()
                .into(ivEditAvatar);
    }

    private void uploadImageToS3(Uri uri) {

        if (!AWSMobileClient.getInstance().isSignedIn()) {
            Toast.makeText(this,
                    LanguageManager.getString(this, R.string.en_auth_error, R.string.hi_auth_error, R.string.mr_auth_error),
                    Toast.LENGTH_SHORT).show();
            return;
        }

        File file = createTempFileFromUri(uri);
        if (file == null) return;

        AmazonS3Client s3Client =
                new AmazonS3Client(AWSMobileClient.getInstance());

        TransferUtility transferUtility =
                TransferUtility.builder()
                        .context(getApplicationContext())
                        .s3Client(s3Client)
                        .build();

        String key = "profiles/profile_" + System.currentTimeMillis() + ".jpg";

        TransferObserver observer =
                transferUtility.upload(BUCKET_NAME, key, file);

        observer.setTransferListener(new TransferListener() {
            @Override
            public void onStateChanged(int id, TransferState state) {
                if (state == TransferState.COMPLETED) {

                    profileImageUrl =
                            "https://" + BUCKET_NAME +
                                    ".s3." + REGION.getName() +
                                    ".amazonaws.com/" + key;

                    updateProfilePictureAttribute(profileImageUrl);
                    file.delete();
                }
            }

            @Override public void onProgressChanged(int id, long c, long t) {}

            @Override
            public void onError(int id, Exception ex) {
                runOnUiThread(() ->
                        Toast.makeText(EditProfileActivity.this,
                                LanguageManager.getString(EditProfileActivity.this, R.string.en_upload_failed_msg, R.string.hi_upload_failed_msg, R.string.mr_upload_failed_msg),
                                Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void updateProfilePictureAttribute(String url) {
        CognitoUser user =
                CognitoManager.getUserPool(this).getCurrentUser();
        if (user == null) return;

        CognitoUserAttributes attrs = new CognitoUserAttributes();
        attrs.addAttribute("picture", url);

        user.updateAttributesInBackground(attrs,
                new UpdateAttributesHandler() {
                    @Override
                    public void onSuccess(List list) {
                        runOnUiThread(() -> {
                            selectedImageUri = null;
                            saveProfileTextOnly();
                        });
                    }

                    @Override
                    public void onFailure(Exception exception) {
                        runOnUiThread(() ->
                                Toast.makeText(EditProfileActivity.this,
                                        LanguageManager.getString(EditProfileActivity.this, R.string.en_upload_failed_msg, R.string.hi_upload_failed_msg, R.string.mr_upload_failed_msg),
                                        Toast.LENGTH_SHORT).show());
                    }
                });
    }

    private void saveProfileTextOnly() {
        hideKeyboard();

        CognitoUser user =
                CognitoManager.getUserPool(this).getCurrentUser();
        if (user == null) return;

        String name = etName.getText().toString();
        String bio = etBio.getText().toString();
        String location = etLocation.getText().toString();

        CognitoUserAttributes attrs = new CognitoUserAttributes();
        attrs.addAttribute("name", name);
        attrs.addAttribute("custom:bio", bio);
        attrs.addAttribute("address", location);

        user.updateAttributesInBackground(attrs,
                new UpdateAttributesHandler() {
                    @Override
                    public void onSuccess(List list) {
                        // Update Firebase RTDB as well
                        updateUserInFirebase(name, bio, location, profileImageUrl);
                        
                        runOnUiThread(() -> {
                            Toast.makeText(EditProfileActivity.this,
                                    LanguageManager.getString(EditProfileActivity.this, R.string.en_profile_updated, R.string.hi_profile_updated, R.string.mr_profile_updated),
                                    Toast.LENGTH_SHORT).show();
                            finish();
                        });
                    }

                    @Override
                    public void onFailure(Exception exception) {
                        runOnUiThread(() ->
                                Toast.makeText(EditProfileActivity.this,
                                        LanguageManager.getString(EditProfileActivity.this, R.string.en_upload_failed_msg, R.string.hi_upload_failed_msg, R.string.mr_upload_failed_msg),
                                        Toast.LENGTH_SHORT).show());
                    }
                });
    }

    private void updateUserInFirebase(String name, String bio, String location, String imageUrl) {
        if (currentUsername == null) return;

        DatabaseReference userRef = FirebaseDatabase.getInstance().getReference("Users").child(currentUsername);
        
        Map<String, Object> updates = new HashMap<>();
        updates.put("fullName", name);
        updates.put("bio", bio);
        updates.put("location", location);
        if (imageUrl != null) {
            updates.put("profileImage", imageUrl);
        }

        userRef.updateChildren(updates);
    }

    private File createTempFileFromUri(Uri uri) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            File file = new File(getCacheDir(), "profile_temp.jpg");
            FileOutputStream out = new FileOutputStream(file);

            byte[] buffer = new byte[4096];
            int len;
            while ((len = in.read(buffer)) != -1) {
                out.write(buffer, 0, len);
            }

            in.close();
            out.close();
            return file;

        } catch (Exception e) {
            return null;
        }
    }

    private void hideKeyboard() {
        View view = getCurrentFocus();
        if (view != null) {
            InputMethodManager imm =
                    (InputMethodManager)
                            getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }
}
