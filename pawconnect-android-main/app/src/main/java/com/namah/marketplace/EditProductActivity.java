package com.namah.marketplace;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.CheckBox;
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

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobile.client.Callback;
import com.amazonaws.mobileconnectors.s3.transferutility.TransferListener;
import com.amazonaws.mobileconnectors.s3.transferutility.TransferObserver;
import com.amazonaws.mobileconnectors.s3.transferutility.TransferState;
import com.amazonaws.mobileconnectors.s3.transferutility.TransferUtility;
import com.amazonaws.regions.Regions;
import com.amazonaws.services.s3.AmazonS3Client;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.namah.pawconnect.LanguageManager;
import com.namah.pawconnect.R;

import org.imaginativeworld.whynotimagecarousel.ImageCarousel;
import org.imaginativeworld.whynotimagecarousel.model.CarouselItem;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EditProductActivity extends AppCompatActivity {

    private static final int PICK_IMAGES_CODE = 1003;
    private static final String BUCKET_NAME = "pawconnect-profile-images";
    private static final Regions REGION = Regions.AP_SOUTH_1;

    private ImageCarousel carousel;
    private TextInputEditText etPrice, etTitle, etDesc, etLocation;
    private AutoCompleteTextView spinnerCategory;
    private CheckBox cbIsFree;
    private MaterialButton btnUpdate, btnDeletePermanent, btnReplaceImages;
    
    private String productId, currentUsername;
    private final List<Uri> selectedUris = new ArrayList<>();
    private final List<CarouselItem> carouselList = new ArrayList<>();
    private List<String> currentImageUrls = new ArrayList<>();
    private boolean imagesChanged = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_product);

        productId = getIntent().getStringExtra("productId");
        if (productId == null) { finish(); return; }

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
        setupCategorySpinner();
        loadProductData();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        btnReplaceImages.setOnClickListener(v -> pickNewImages());

        btnUpdate.setOnClickListener(v -> {
            if (validateInputs()) {
                startUpdateProcess();
            }
        });

        btnDeletePermanent.setOnClickListener(v -> confirmDeletion());
    }

    private void initializeViews() {
        carousel = findViewById(R.id.carouselEditProduct);
        etPrice = findViewById(R.id.etEditPrice);
        etTitle = findViewById(R.id.etEditTitle);
        etDesc = findViewById(R.id.etEditDesc);
        etLocation = findViewById(R.id.etEditLocation);
        spinnerCategory = findViewById(R.id.spinnerEditCategory);
        cbIsFree = findViewById(R.id.cbEditIsFree);
        btnUpdate = findViewById(R.id.btnUpdateAd);
        btnDeletePermanent = findViewById(R.id.btnDeleteAdPermanent);
        btnReplaceImages = findViewById(R.id.btnReplaceImages);

        cbIsFree.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                etPrice.setText("0");
                etPrice.setEnabled(false);
            } else {
                etPrice.setEnabled(true);
            }
        });
    }

    private void updateUI() {
        View header = findViewById(R.id.headerEditProduct);
        if (header instanceof com.google.android.material.card.MaterialCardView) {
            android.view.ViewGroup vg = (android.view.ViewGroup) ((com.google.android.material.card.MaterialCardView) header).getChildAt(0);
            for (int i = 0; i < vg.getChildCount(); i++) {
                if (vg.getChildAt(i) instanceof TextView) {
                    ((TextView) vg.getChildAt(i)).setText(LanguageManager.getString(this, R.string.en_edit_listing, R.string.hi_edit_listing, R.string.mr_edit_listing));
                }
            }
        }

        if (btnUpdate != null) btnUpdate.setText(LanguageManager.getString(this, R.string.en_update, R.string.hi_update, R.string.mr_update));
        if (btnReplaceImages != null) btnReplaceImages.setText(LanguageManager.getString(this, R.string.en_change_photos, R.string.hi_change_photos, R.string.mr_change_photos));
        if (btnDeletePermanent != null) btnDeletePermanent.setText(LanguageManager.getString(this, R.string.en_delete_listing_perm, R.string.hi_delete_listing_perm, R.string.mr_delete_listing_perm));

        setHint(etPrice, R.string.en_price_hint, R.string.hi_price_hint, R.string.mr_price_hint);
        setHint(etTitle, R.string.en_ad_title, R.string.hi_ad_title, R.string.mr_ad_title);
        setHint(etDesc, R.string.en_product_description, R.string.hi_product_description, R.string.mr_product_description);
        setHint(etLocation, R.string.en_location, R.string.hi_location, R.string.mr_location);
        
        if (spinnerCategory != null) {
            View parent = (View) spinnerCategory.getParent().getParent();
            if (parent instanceof com.google.android.material.textfield.TextInputLayout) {
                ((com.google.android.material.textfield.TextInputLayout) parent).setHint(LanguageManager.getString(this, R.string.en_category, R.string.hi_category, R.string.mr_category));
            }
        }

        if (cbIsFree != null) {
            cbIsFree.setText(LanguageManager.getString(this, R.string.en_mark_donation, R.string.hi_mark_donation, R.string.mr_mark_donation));
        }
    }

    private void setHint(android.widget.EditText et, int en, int hi, int mr) {
        if (et != null) {
            View parent = (View) et.getParent().getParent();
            if (parent instanceof com.google.android.material.textfield.TextInputLayout) {
                ((com.google.android.material.textfield.TextInputLayout) parent).setHint(LanguageManager.getString(this, en, hi, mr));
            } else {
                et.setHint(LanguageManager.getString(this, en, hi, mr));
            }
        }
    }

    private void setupCategorySpinner() {
        String[] categories = {"Food", "Accessories", "Toys", "Health", "Adoption", "Other"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, categories);
        spinnerCategory.setAdapter(adapter);
    }

    private void loadProductData() {
        DatabaseReference ref = FirebaseDatabase.getInstance().getReference("Products").child(productId);
        ref.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) return;

                String title = snapshot.child("title").getValue(String.class);
                String priceStr = snapshot.child("price").getValue(String.class);
                String desc = snapshot.child("description").getValue(String.class);
                String loc = snapshot.child("location").getValue(String.class);
                String cat = snapshot.child("category").getValue(String.class);
                currentImageUrls = (List<String>) snapshot.child("images").getValue();

                etTitle.setText(title);
                etDesc.setText(desc);
                etLocation.setText(loc);
                spinnerCategory.setText(cat, false);

                if (priceStr != null) {
                    if (priceStr.equalsIgnoreCase("FREE")) {
                        cbIsFree.setChecked(true);
                    } else {
                        etPrice.setText(priceStr.replace("₹ ", ""));
                    }
                }

                if (currentImageUrls != null) {
                    for (String url : currentImageUrls) {
                        carouselList.add(new CarouselItem(url));
                    }
                    carousel.setData(carouselList);
                }
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void pickNewImages() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(Intent.createChooser(intent, LanguageManager.getString(this, R.string.en_select_pet_photos, R.string.hi_select_pet_photos, R.string.mr_select_pet_photos)), PICK_IMAGES_CODE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGES_CODE && resultCode == RESULT_OK && data != null) {
            selectedUris.clear();
            carouselList.clear();
            imagesChanged = true;

            if (data.getClipData() != null) {
                int count = data.getClipData().getItemCount();
                for (int i = 0; i < count; i++) {
                    Uri uri = data.getClipData().getItemAt(i).getUri();
                    selectedUris.add(uri);
                    carouselList.add(new CarouselItem(uri.toString()));
                }
            } else if (data.getData() != null) {
                Uri uri = data.getData();
                selectedUris.add(uri);
                carouselList.add(new CarouselItem(uri.toString()));
            }
            carousel.setData(carouselList);
        }
    }

    private boolean validateInputs() {
        if (etTitle.getText().toString().trim().isEmpty()) {
            etTitle.setError(LanguageManager.getString(this, R.string.en_title_required, R.string.hi_title_required, R.string.mr_title_required));
            return false;
        }
        return true;
    }

    private void startUpdateProcess() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");
                runOnUiThread(() -> {
                    btnUpdate.setEnabled(false);
                    btnUpdate.setText(LanguageManager.getString(EditProductActivity.this, R.string.en_uploading, R.string.hi_uploading, R.string.mr_uploading));
                    if (imagesChanged) {
                        uploadNewImagesSequentially(new ArrayList<>(), 0);
                    } else {
                        saveUpdatesToFirebase(currentImageUrls);
                    }
                });
            }
            @Override public void onError(Exception e) {}
        });
    }

    private void uploadNewImagesSequentially(List<String> uploadedUrls, int index) {
        if (index >= selectedUris.size()) {
            saveUpdatesToFirebase(uploadedUrls);
            return;
        }

        Uri uri = selectedUris.get(index);
        File file = createTempFileFromUri(uri, index);
        if (file == null) {
            uploadNewImagesSequentially(uploadedUrls, index + 1);
            return;
        }

        AmazonS3Client s3Client = new AmazonS3Client(AWSMobileClient.getInstance());
        TransferUtility transferUtility = TransferUtility.builder()
                .context(getApplicationContext())
                .s3Client(s3Client)
                .build();

        String key = "products/" + currentUsername + "/prod_edit_" + System.currentTimeMillis() + "_" + index + ".jpg";
        TransferObserver observer = transferUtility.upload(BUCKET_NAME, key, file);

        observer.setTransferListener(new TransferListener() {
            @Override
            public void onStateChanged(int id, TransferState state) {
                if (state == TransferState.COMPLETED) {
                    String url = "https://" + BUCKET_NAME + ".s3." + REGION.getName() + ".amazonaws.com/" + key;
                    uploadedUrls.add(url);
                    file.delete();
                    uploadNewImagesSequentially(uploadedUrls, index + 1);
                }
            }
            @Override public void onProgressChanged(int id, long b, long t) {}
            @Override
            public void onError(int id, Exception ex) {
                uploadNewImagesSequentially(uploadedUrls, index + 1);
            }
        });
    }

    private void saveUpdatesToFirebase(List<String> imageUrls) {
        String price = etPrice.getText().toString().trim();
        String title = etTitle.getText().toString().trim();
        String desc = etDesc.getText().toString().trim();
        String loc = etLocation.getText().toString().trim();
        String category = spinnerCategory.getText().toString();
        boolean isDonate = cbIsFree.isChecked();

        Map<String, Object> updates = new HashMap<>();
        updates.put("title", title);
        updates.put("description", desc);
        updates.put("price", isDonate ? "FREE" : "₹ " + price);
        updates.put("location", loc);
        updates.put("category", category);
        updates.put("images", imageUrls);
        updates.put("tag", isDonate ? "DONATE" : "SALE");

        FirebaseDatabase.getInstance().getReference("Products").child(productId)
                .updateChildren(updates).addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Toast.makeText(this, LanguageManager.getString(this, R.string.en_listing_updated, R.string.hi_listing_updated, R.string.mr_listing_updated), Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        btnUpdate.setEnabled(true);
                        btnUpdate.setText(LanguageManager.getString(this, R.string.en_update, R.string.hi_update, R.string.mr_update));
                    }
                });
    }

    private void confirmDeletion() {
        new AlertDialog.Builder(this)
                .setTitle(LanguageManager.getString(this, R.string.en_delete_listing, R.string.hi_delete_listing, R.string.mr_delete_listing))
                .setMessage(LanguageManager.getString(this, R.string.en_delete_confirm_msg, R.string.hi_delete_confirm_msg, R.string.mr_delete_confirm_msg))
                .setPositiveButton(LanguageManager.getString(this, R.string.en_delete, R.string.hi_delete, R.string.mr_delete), (dialog, which) -> {
                    FirebaseDatabase.getInstance().getReference("Products").child(productId).removeValue()
                            .addOnSuccessListener(aVoid -> {
                                Toast.makeText(this, LanguageManager.getString(this, R.string.en_listing_deleted, R.string.hi_listing_deleted, R.string.mr_listing_deleted), Toast.LENGTH_SHORT).show();
                                finish();
                            });
                })
                .setNegativeButton(LanguageManager.getString(this, R.string.en_cancel, R.string.hi_cancel, R.string.mr_cancel), null)
                .show();
    }

    private File createTempFileFromUri(Uri uri, int index) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            File file = new File(getCacheDir(), "edit_temp_" + index + ".jpg");
            FileOutputStream out = new FileOutputStream(file);
            byte[] buffer = new byte[4096];
            int len;
            while ((len = in.read(buffer)) != -1) out.write(buffer, 0, len);
            in.close(); out.close();
            return file;
        } catch (Exception e) { return null; }
    }
}
