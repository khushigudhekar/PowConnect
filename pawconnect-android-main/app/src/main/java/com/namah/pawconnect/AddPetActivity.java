package com.namah.pawconnect;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobile.client.Callback;
import com.amazonaws.mobileconnectors.s3.transferutility.*;
import com.amazonaws.services.s3.AmazonS3Client;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

public class AddPetActivity extends AppCompatActivity {

    private TextInputEditText etPetName, etPetType, etPetAge, etPetBreed;
    private androidx.appcompat.widget.SwitchCompat switchVaccinated;
    private DatePicker datePicker;
    private MaterialButton btnSavePet;
    private ImageView ivPetPhoto;

    private Uri imageUri;
    private String uploadedImageUrl = "";
    private static final int PICK_IMAGE = 201;
    private String username;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_pet);

        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initializeViews();
        updateUI();
        loadUsernameFromAWS();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        btnSavePet.setOnClickListener(v -> savePetProfile());

        ivPetPhoto.setOnClickListener(v -> openGallery());

        // 🔥 Dynamic Switch Colors
        updateSwitchColors(switchVaccinated.isChecked());
        switchVaccinated.setOnCheckedChangeListener((buttonView, isChecked) -> updateSwitchColors(isChecked));
    }

    private void updateSwitchColors(boolean isChecked) {
        if (isChecked) {
            // Green when ON
            switchVaccinated.setThumbTintList(ColorStateList.valueOf(Color.parseColor("#4CAF50")));
            switchVaccinated.setTrackTintList(ColorStateList.valueOf(Color.parseColor("#A5D6A7")));
        } else {
            // Red when OFF
            switchVaccinated.setThumbTintList(ColorStateList.valueOf(Color.parseColor("#F44336")));
            switchVaccinated.setTrackTintList(ColorStateList.valueOf(Color.parseColor("#EF9A9A")));
        }
    }

    private void initializeViews() {
        etPetName = findViewById(R.id.etPetName);
        etPetType = findViewById(R.id.etPetType);
        etPetAge = findViewById(R.id.etPetAge);
        etPetBreed = findViewById(R.id.etPetBreed);
        switchVaccinated = findViewById(R.id.switchVaccinated);
        datePicker = findViewById(R.id.etLastVaccination);
        btnSavePet = findViewById(R.id.btnSavePet);
        ivPetPhoto = findViewById(R.id.ivPetPhoto);
    }

    private void loadUsernameFromAWS() {
        AWSMobileClient.getInstance().getUserAttributes(
                new com.amazonaws.mobile.client.Callback<java.util.Map<String, String>>() {
                    @Override
                    public void onResult(java.util.Map<String, String> attributes) {
                        username = attributes.get("custom:username");
                        if (username == null) username = attributes.get("sub");
                    }

                    @Override
                    public void onError(Exception e) { }
                }
        );
    }

    private void openGallery(){
        Intent i = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        startActivityForResult(i,PICK_IMAGE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data){
        super.onActivityResult(requestCode,resultCode,data);

        if(requestCode==PICK_IMAGE && resultCode==RESULT_OK && data!=null){
            imageUri=data.getData();
            ivPetPhoto.setImageURI(imageUri);
            uploadImageToAWS();
        }
    }

    private void uploadImageToAWS(){
        if (imageUri == null) return;
        try{
            File file = FileUtils.getFile(this,imageUri);

            AmazonS3Client s3Client =
                    new AmazonS3Client(AWSMobileClient.getInstance());

            TransferUtility transferUtility =
                    TransferUtility.builder()
                            .context(getApplicationContext())
                            .s3Client(s3Client)
                            .build();

            String key = "pets/" + (username != null ? username : "temp") + "_" + System.currentTimeMillis()+".jpg";

            TransferObserver uploadObserver =
                    transferUtility.upload("pawconnect-profile-images", key, file);

            uploadObserver.setTransferListener(new TransferListener() {
                @Override
                public void onStateChanged(int id, TransferState state) {
                    if(state==TransferState.COMPLETED){
                        uploadedImageUrl =
                                "https://pawconnect-profile-images.s3.ap-south-1.amazonaws.com/"+key;
                    }
                }

                @Override
                public void onProgressChanged(int id, long bytesCurrent, long bytesTotal) { }

                @Override
                public void onError(int id, Exception ex) {
                    Toast.makeText(AddPetActivity.this,"AWS upload failed",Toast.LENGTH_LONG).show();
                }
            });

        }catch (Exception e){
            Toast.makeText(this,"Image error "+e.getMessage(),Toast.LENGTH_LONG).show();
        }
    }

    private void updateUI() {
        // Toolbar Title
        View toolbar = findViewById(R.id.toolbarCard);
        if (toolbar instanceof androidx.cardview.widget.CardView) {
            android.view.ViewGroup vg = (android.view.ViewGroup) ((androidx.cardview.widget.CardView) toolbar).getChildAt(0);
            for (int i = 0; i < vg.getChildCount(); i++) {
                if (vg.getChildAt(i) instanceof TextView) {
                    ((TextView) vg.getChildAt(i)).setText(LanguageManager.getString(this, R.string.en_new_pet_profile, R.string.hi_new_pet_profile, R.string.mr_new_pet_profile));
                }
            }
        }

        // Section Labels
        findAndReplaceText(findViewById(R.id.main), "Basic Information", LanguageManager.getString(this, R.string.en_basic_information, R.string.hi_basic_information, R.string.mr_basic_information));
        findAndReplaceText(findViewById(R.id.main), "Health & Vaccination", LanguageManager.getString(this, R.string.en_health_vaccination, R.string.hi_health_vaccination, R.string.mr_health_vaccination));
        findAndReplaceText(findViewById(R.id.main), "Vaccinated", LanguageManager.getString(this, R.string.en_vaccinated, R.string.hi_vaccinated, R.string.mr_vaccinated));

        // Hints
        setHint(etPetName, R.string.en_pet_name, R.string.hi_pet_name, R.string.mr_pet_name);
        setHint(etPetType, R.string.en_pet_type_hint, R.string.hi_pet_type_hint, R.string.mr_pet_type_hint);
        setHint(etPetAge, R.string.en_age_years_hint, R.string.hi_age_years_hint, R.string.mr_age_years_hint);
        setHint(etPetBreed, R.string.en_breed, R.string.hi_breed, R.string.mr_breed);

        // Save Button
        if (btnSavePet != null) {
            btnSavePet.setText(LanguageManager.getString(this, R.string.en_create_pet_profile, R.string.hi_create_pet_profile, R.string.mr_create_pet_profile));
        }
    }

    private void setHint(EditText et, int en, int hi, int mr) {
        if (et != null) {
            View parent = (View) et.getParent().getParent();
            if (parent instanceof com.google.android.material.textfield.TextInputLayout) {
                ((com.google.android.material.textfield.TextInputLayout) parent).setHint(LanguageManager.getString(this, en, hi, mr));
            } else {
                et.setHint(LanguageManager.getString(this, en, hi, mr));
            }
        }
    }

    private void findAndReplaceText(View view, String target, String replacement) {
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup vg = (android.view.ViewGroup) view;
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

    private void savePetProfile() {
        String name = etPetName.getText().toString().trim();
        String type = etPetType.getText().toString().trim();
        String age = etPetAge.getText().toString().trim();
        String breed = etPetBreed.getText().toString().trim();

        if (name.isEmpty() || type.isEmpty() || age.isEmpty()) {
            Toast.makeText(this, LanguageManager.getString(this, R.string.en_fill_required, R.string.hi_fill_required, R.string.mr_fill_required), Toast.LENGTH_SHORT).show();
            return;
        }

        btnSavePet.setEnabled(false);

        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                String fetchedUsername = attributes.get("custom:username");
                if (fetchedUsername == null) fetchedUsername = attributes.get("sub");

                final String finalUsername = fetchedUsername;
                runOnUiThread(() -> proceedWithSaving(finalUsername, name, type, age, breed));
            }

            @Override
            public void onError(Exception e) {
                runOnUiThread(() -> {
                    btnSavePet.setEnabled(true);
                    Toast.makeText(AddPetActivity.this, LanguageManager.getString(AddPetActivity.this, R.string.en_auth_error, R.string.hi_auth_error, R.string.mr_auth_error), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void proceedWithSaving(String username, String name, String type, String age, String breed) {
        DatabaseReference petRef = FirebaseDatabase.getInstance().getReference("Pets").child(username).push();

        Map<String, Object> petData = new HashMap<>();
        petData.put("petName", name);
        petData.put("type", type);
        petData.put("age", age);
        petData.put("breed", breed);
        petData.put("vaccinated", switchVaccinated.isChecked());
        petData.put("imageUrl", uploadedImageUrl);

        int day = datePicker.getDayOfMonth();
        int month = datePicker.getMonth();
        int year = datePicker.getYear();
        petData.put("lastVaccination", day + "/" + (month + 1) + "/" + year);

        petRef.setValue(petData).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                Toast.makeText(this, LanguageManager.getString(this, R.string.en_post_success, R.string.hi_post_success, R.string.mr_post_success), Toast.LENGTH_SHORT).show();
                finish();
            } else {
                btnSavePet.setEnabled(true);
                Toast.makeText(this, LanguageManager.getString(this, R.string.en_firebase_error, R.string.hi_firebase_error, R.string.mr_firebase_error), Toast.LENGTH_SHORT).show();
            }
        });
    }
}
