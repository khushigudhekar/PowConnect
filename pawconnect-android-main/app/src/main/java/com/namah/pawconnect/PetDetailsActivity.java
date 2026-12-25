package com.namah.pawconnect;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobileconnectors.s3.transferutility.*;
import com.amazonaws.services.s3.AmazonS3Client;
import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.FirebaseDatabase;

import java.io.File;
import java.util.HashMap;

public class PetDetailsActivity extends AppCompatActivity {

    private Uri imageUri;
    private String uploadedImageUrl = "";
    private static final int PICK_IMAGE = 201;

    private ImageView ivPetHero;
    private TextView tvPetName, tvPetBreed;
    private TextInputEditText etPetName, etBreed, etAge, etWeight;
    private MaterialButton btnUpdatePet, btnRemovePet;
    private ImageButton btnBack;

    private String petId, username;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pet_details);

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
        getIntentData();
        loadUsernameFromAWS();

        btnBack.setOnClickListener(v -> finish());
        btnUpdatePet.setOnClickListener(v -> updatePet());
        btnRemovePet.setOnClickListener(v -> removePet());

        findViewById(R.id.fabEditPhoto).setOnClickListener(v -> openGallery());
    }

    // ================= INITIALIZE =================

    private void initializeViews() {
        ivPetHero = findViewById(R.id.ivPetHero);
        tvPetName = findViewById(R.id.tvPetName);
        tvPetBreed = findViewById(R.id.tvPetBreed);
        etPetName = findViewById(R.id.etPetName);
        etBreed = findViewById(R.id.etBreed);
        etAge = findViewById(R.id.etAge);
        etWeight = findViewById(R.id.etWeight);
        btnUpdatePet = findViewById(R.id.btnUpdatePet);
        btnRemovePet = findViewById(R.id.btnRemovePet);
        btnBack = findViewById(R.id.btnBack);
    }

    // ================= INTENT DATA =================

    private void getIntentData() {
        petId = getIntent().getStringExtra("petId");
        String name = getIntent().getStringExtra("petName");
        String breed = getIntent().getStringExtra("petBreed");
        String age = getIntent().getStringExtra("petAge");
        String imageUrl = getIntent().getStringExtra("petImageUrl");

        tvPetName.setText(name);
        tvPetBreed.setText(breed);
        etPetName.setText(name);
        etBreed.setText(breed);
        etAge.setText(age);

        if (imageUrl != null && !imageUrl.isEmpty()) {
            Glide.with(this)
                    .load(imageUrl)
                    .placeholder(R.drawable.ic_launcher_background)
                    .into(ivPetHero);
        }

        btnRemovePet.setText("Remove " + name);
    }

    // ================= AWS USERNAME =================

    private void loadUsernameFromAWS() {
        AWSMobileClient.getInstance().getUserAttributes(
                new com.amazonaws.mobile.client.Callback<java.util.Map<String, String>>() {
                    @Override
                    public void onResult(java.util.Map<String, String> attributes) {
                        username = attributes.get("custom:username");
                    }

                    @Override
                    public void onError(Exception e) { }
                }
        );
    }

    // ================= OPEN GALLERY =================

    private void openGallery(){
        Intent i = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        startActivityForResult(i,PICK_IMAGE);
    }

    // ================= IMAGE RESULT =================

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data){
        super.onActivityResult(requestCode,resultCode,data);

        if(requestCode==PICK_IMAGE && resultCode==RESULT_OK && data!=null){
            imageUri=data.getData();
            ivPetHero.setImageURI(imageUri);
            uploadImageToAWS();
        }
    }

    // ================= AWS UPLOAD =================

    private void uploadImageToAWS(){
        try{
            File file = FileUtils.getFile(this,imageUri);

            AmazonS3Client s3Client =
                    new AmazonS3Client(AWSMobileClient.getInstance());

            TransferUtility transferUtility =
                    TransferUtility.builder()
                            .context(getApplicationContext())
                            .s3Client(s3Client)
                            .build();

            String key = "pets/" + petId + "_" + System.currentTimeMillis()+".jpg";

            TransferObserver uploadObserver =
                    transferUtility.upload("pawconnect-profile-images", key, file);

            uploadObserver.setTransferListener(new TransferListener() {
                @Override
                public void onStateChanged(int id, TransferState state) {
                    if(state==TransferState.COMPLETED){

                        uploadedImageUrl =
                                "https://pawconnect-profile-images.s3.ap-south-1.amazonaws.com/"+key;

                        updateImageUrlInFirebase();
                    }
                }

                @Override
                public void onProgressChanged(int id, long bytesCurrent, long bytesTotal) { }

                @Override
                public void onError(int id, Exception ex) {
                    Toast.makeText(PetDetailsActivity.this,"AWS upload failed",Toast.LENGTH_LONG).show();
                }
            });

        }catch (Exception e){
            Toast.makeText(this,"Image error "+e.getMessage(),Toast.LENGTH_LONG).show();
        }
    }

    // ================= UPDATE IMAGE URL =================

    private void updateImageUrlInFirebase(){

        FirebaseDatabase.getInstance()
                .getReference("Pets")
                .child(username)
                .child(petId)
                .child("imageUrl")
                .setValue(uploadedImageUrl)
                .addOnSuccessListener(unused -> {

                    Glide.with(this).load(uploadedImageUrl).into(ivPetHero);

                    Toast.makeText(this,"Pet photo updated 🐶",Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this,"Image update failed",Toast.LENGTH_SHORT).show());
    }

    // ================= UPDATE PET INFO =================

    private void updatePet() {

        String name = etPetName.getText().toString().trim();
        String breed = etBreed.getText().toString().trim();
        String age = etAge.getText().toString().trim();
        String weight = etWeight.getText().toString().trim();

        if (name.isEmpty()) {
            Toast.makeText(this, "Name cannot be empty", Toast.LENGTH_SHORT).show();
            return;
        }

        HashMap<String, Object> map = new HashMap<>();
        map.put("petName", name);
        map.put("breed", breed);
        map.put("age", age);
        map.put("weight", weight);

        FirebaseDatabase.getInstance()
                .getReference("Pets")
                .child(username)
                .child(petId)
                .updateChildren(map)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Pet Updated Successfully", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Update Failed", Toast.LENGTH_SHORT).show());
    }

    // ================= DELETE PET =================

    private void removePet() {

        FirebaseDatabase.getInstance()
                .getReference("Pets")
                .child(username)
                .child(petId)
                .removeValue()
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Pet Removed Successfully", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Delete Failed", Toast.LENGTH_SHORT).show());
    }
}
