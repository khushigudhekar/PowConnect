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
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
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
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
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

public class AddProductActivity extends AppCompatActivity {

    private static final int PICK_IMAGES_CODE = 1002;
    private static final String BUCKET_NAME = "pawconnect-profile-images";
    private static final Regions REGION = Regions.AP_SOUTH_1;

    private ImageCarousel carousel;
    private TextInputEditText etPrice, etTitle, etDesc, etLocation;
    private AutoCompleteTextView spinnerCategory;
    private CheckBox cbIsFree;
    private MaterialButton btnPost;
    
    private final List<Uri> selectedUris = new ArrayList<>();
    private final List<CarouselItem> carouselList = new ArrayList<>();
    private String currentUsername;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_product);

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

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnPickImages).setOnClickListener(v -> pickImages());

        btnPost.setOnClickListener(v -> {
            if (validateInputs()) {
                fetchUserAndStartUpload();
            }
        });
    }

    private void initializeViews() {
        carousel = findViewById(R.id.carouselProduct);
        etPrice = findViewById(R.id.etProductPrice);
        etTitle = findViewById(R.id.etProductTitle);
        etDesc = findViewById(R.id.etProductDesc);
        etLocation = findViewById(R.id.etProductLocation);
        spinnerCategory = findViewById(R.id.spinnerCategory);
        cbIsFree = findViewById(R.id.cbIsFree);
        btnPost = findViewById(R.id.btnPostAd);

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
        View header = findViewById(R.id.headerAddProduct);
        if (header != null) {
            // Find TextView inside header by text or type if no ID
            android.view.ViewGroup headerVg = (android.view.ViewGroup) header;
            for (int i = 0; i < headerVg.getChildCount(); i++) {
                View child = headerVg.getChildAt(i);
                if (child instanceof android.widget.RelativeLayout) {
                    android.widget.RelativeLayout rl = (android.widget.RelativeLayout) child;
                    for (int j = 0; j < rl.getChildCount(); j++) {
                        if (rl.getChildAt(j) instanceof TextView) {
                            ((TextView) rl.getChildAt(j)).setText(LanguageManager.getString(this, R.string.en_sell_donate_item, R.string.hi_sell_donate_item, R.string.mr_sell_donate_item));
                        }
                    }
                }
            }
        }

        MaterialButton btnPick = findViewById(R.id.btnPickImages);
        if (btnPick != null) btnPick.setText(LanguageManager.getString(this, R.string.en_add_photos, R.string.hi_add_photos, R.string.mr_add_photos));

        setHint(etPrice, R.string.en_price_hint, R.string.hi_price_hint, R.string.mr_price_hint);
        setHint(etTitle, R.string.en_ad_title, R.string.hi_ad_title, R.string.mr_ad_title);
        setHint(etDesc, R.string.en_describe_selling, R.string.hi_describe_selling, R.string.mr_describe_selling);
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

        if (btnPost != null) {
            btnPost.setText(LanguageManager.getString(this, R.string.en_post_ad_now, R.string.hi_post_ad_now, R.string.mr_post_ad_now));
        }
    }

    private void setHint(TextInputEditText et, int en, int hi, int mr) {
        if (et != null) {
            View parent = (View) et.getParent().getParent();
            if (parent instanceof com.google.android.material.textfield.TextInputLayout) {
                ((com.google.android.material.textfield.TextInputLayout) parent).setHint(LanguageManager.getString(this, en, hi, mr));
            }
        }
    }

    private void setupCategorySpinner() {
        String[] categories = {
            LanguageManager.getString(this, R.string.en_hungry_meter, R.string.hi_hungry_meter, R.string.mr_hungry_meter), // Food
            LanguageManager.getString(this, R.string.en_accessories, R.string.hi_accessories, R.string.mr_accessories),
            LanguageManager.getString(this, R.string.en_toys, R.string.hi_toys, R.string.mr_toys),
            LanguageManager.getString(this, R.string.en_health, R.string.hi_health, R.string.mr_health),
            LanguageManager.getString(this, R.string.en_adoption, R.string.hi_adoption, R.string.mr_adoption),
            LanguageManager.getString(this, R.string.en_all, R.string.hi_all, R.string.mr_all) // Other
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, categories);
        spinnerCategory.setAdapter(adapter);
    }

    private boolean validateInputs() {
        if (selectedUris.isEmpty()) {
            Toast.makeText(this, LanguageManager.getString(this, R.string.en_select_one_photo, R.string.hi_select_one_photo, R.string.mr_select_one_photo), Toast.LENGTH_SHORT).show();
            return false;
        }
        if (etTitle.getText().toString().trim().isEmpty()) {
            etTitle.setError(LanguageManager.getString(this, R.string.en_title_required, R.string.hi_title_required, R.string.mr_title_required));
            return false;
        }
        return true;
    }

    private void pickImages() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(Intent.createChooser(intent, LanguageManager.getString(this, R.string.en_select_pet_photos, R.string.hi_select_pet_photos, R.string.mr_select_pet_photos)), PICK_IMAGES_CODE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGES_CODE && resultCode == RESULT_OK && data != null) {
            if (data.getClipData() != null) {
                int count = data.getClipData().getItemCount();
                for (int i = 0; i < count; i++) {
                    Uri imageUri = data.getClipData().getItemAt(i).getUri();
                    addImageToList(imageUri);
                }
            } else if (data.getData() != null) {
                addImageToList(data.getData());
            }
            updateCarousel();
        }
    }

    private void addImageToList(Uri imageUri) {
        selectedUris.add(imageUri);
        carouselList.add(new CarouselItem(imageUri.toString()));
    }

    private void updateCarousel() {
        if (carouselList.isEmpty()) {
            carousel.setVisibility(View.GONE);
        } else {
            carousel.setVisibility(View.VISIBLE);
            carousel.setData(carouselList);
        }
    }

    private void fetchUserAndStartUpload() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");
                runOnUiThread(() -> {
                    btnPost.setEnabled(false);
                    btnPost.setText(LanguageManager.getString(AddProductActivity.this, R.string.en_uploading, R.string.hi_uploading, R.string.mr_uploading));
                    uploadImagesSequentially(new ArrayList<>(), 0);
                });
            }
            @Override public void onError(Exception e) {}
        });
    }

    private void uploadImagesSequentially(List<String> uploadedUrls, int index) {
        if (index >= selectedUris.size()) {
            saveProductToFirebase(uploadedUrls);
            return;
        }

        Uri uri = selectedUris.get(index);
        File file = createTempFileFromUri(uri, index);
        if (file == null) {
            uploadImagesSequentially(uploadedUrls, index + 1);
            return;
        }

        AmazonS3Client s3Client = new AmazonS3Client(AWSMobileClient.getInstance());
        TransferUtility transferUtility = TransferUtility.builder()
                .context(getApplicationContext())
                .s3Client(s3Client)
                .build();

        String key = "products/" + currentUsername + "/prod_" + System.currentTimeMillis() + "_" + index + ".jpg";
        TransferObserver observer = transferUtility.upload(BUCKET_NAME, key, file);

        observer.setTransferListener(new TransferListener() {
            @Override
            public void onStateChanged(int id, TransferState state) {
                if (state == TransferState.COMPLETED) {
                    String url = "https://" + BUCKET_NAME + ".s3." + REGION.getName() + ".amazonaws.com/" + key;
                    uploadedUrls.add(url);
                    file.delete();
                    uploadImagesSequentially(uploadedUrls, index + 1);
                }
            }
            @Override public void onProgressChanged(int id, long b, long t) {}
            @Override
            public void onError(int id, Exception ex) {
                Log.e("S3_UPLOAD", "Error: " + ex.getMessage());
                uploadImagesSequentially(uploadedUrls, index + 1);
            }
        });
    }

    private void saveProductToFirebase(List<String> imageUrls) {
        if (imageUrls.isEmpty()) {
            runOnUiThread(() -> {
                Toast.makeText(this, LanguageManager.getString(this, R.string.en_upload_failed, R.string.hi_upload_failed, R.string.mr_upload_failed), Toast.LENGTH_SHORT).show();
                btnPost.setEnabled(true);
                btnPost.setText(LanguageManager.getString(this, R.string.en_post_ad_now, R.string.hi_post_ad_now, R.string.mr_post_ad_now));
            });
            return;
        }

        String price = etPrice.getText().toString().trim();
        String title = etTitle.getText().toString().trim();
        String desc = etDesc.getText().toString().trim();
        String loc = etLocation.getText().toString().trim();
        String category = spinnerCategory.getText().toString();
        boolean isDonate = cbIsFree.isChecked();

        DatabaseReference ref = FirebaseDatabase.getInstance().getReference("Products").push();
        String productId = ref.getKey();

        Map<String, Object> productMap = new HashMap<>();
        productMap.put("productId", productId);
        productMap.put("sellerName", currentUsername);
        productMap.put("title", title);
        productMap.put("description", desc);
        productMap.put("price", isDonate ? "FREE" : "₹ " + price);
        productMap.put("location", loc);
        productMap.put("category", category);
        productMap.put("images", imageUrls);
        productMap.put("timestamp", System.currentTimeMillis());
        productMap.put("tag", isDonate ? "DONATE" : "SALE");

        ref.setValue(productMap).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                Toast.makeText(this, LanguageManager.getString(this, R.string.en_product_listed, R.string.hi_product_listed, R.string.mr_product_listed), Toast.LENGTH_SHORT).show();
                finish();
            } else {
                btnPost.setEnabled(true);
                btnPost.setText(LanguageManager.getString(this, R.string.en_post_ad_now, R.string.hi_post_ad_now, R.string.mr_post_ad_now));
            }
        });
    }

    private File createTempFileFromUri(Uri uri, int index) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            File file = new File(getCacheDir(), "prod_temp_" + index + ".jpg");
            FileOutputStream out = new FileOutputStream(file);
            byte[] buffer = new byte[4096];
            int len;
            while ((len = in.read(buffer)) != -1) out.write(buffer, 0, len);
            in.close();
            out.close();
            return file;
        } catch (Exception e) { return null; }
    }
}
