package com.namah.feed;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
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
import androidx.viewbinding.ViewBinding;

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
import org.imaginativeworld.whynotimagecarousel.listener.CarouselListener;
import org.imaginativeworld.whynotimagecarousel.model.CarouselItem;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AddPostActivity extends AppCompatActivity {

    private static final int PICK_IMAGES_CODE = 1001;
    private static final String BUCKET_NAME = "pawconnect-profile-images";
    private static final Regions REGION = Regions.AP_SOUTH_1;

    private ImageCarousel carousel;
    private TextInputEditText etCaption, etLocation;
    private MaterialButton btnPost;
    private final List<Uri> selectedUris = new ArrayList<>();
    private final List<CarouselItem> carouselList = new ArrayList<>();
    private String currentUsername;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_post);

        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        carousel = findViewById(R.id.carousel);
        etCaption = findViewById(R.id.etCaption);
        etLocation = findViewById(R.id.etLocation);
        MaterialButton btnSelect = findViewById(R.id.btnSelectImages);
        btnPost = findViewById(R.id.btnPost);

        updateUI();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        btnSelect.setOnClickListener(v -> pickImages());

        carousel.setCarouselListener(new CarouselListener() {
            @Override
            public void onBindViewHolder(@NonNull ViewBinding viewBinding, @NonNull CarouselItem carouselItem, int i) {}

            @Nullable
            @Override
            public ViewBinding onCreateViewHolder(@NonNull LayoutInflater layoutInflater, @NonNull ViewGroup viewGroup) {
                return null;
            }

            @Override
            public void onClick(int position, @NonNull CarouselItem carouselItem) {
                Toast.makeText(AddPostActivity.this,
                        LanguageManager.getString(AddPostActivity.this,
                                R.string.en_long_press_delete,
                                R.string.hi_long_press_delete,
                                R.string.mr_long_press_delete),
                        Toast.LENGTH_SHORT).show();

            }

            @Override
            public void onLongClick(int position, @NonNull CarouselItem carouselItem) {
                deleteImage(position);
            }
        });

        btnPost.setOnClickListener(v -> {
            if (selectedUris.isEmpty()) {
                Toast.makeText(this,
                        LanguageManager.getString(this,
                                R.string.en_select_one_image,
                                R.string.hi_select_one_image,
                                R.string.mr_select_one_image),
                        Toast.LENGTH_SHORT).show();

            } else {
                btnPost.setEnabled(false);
                btnPost.setText(LanguageManager.getString(AddPostActivity.this,
                        R.string.en_uploading,
                        R.string.hi_uploading,
                        R.string.mr_uploading));
                fetchUserAndStartUpload();
            }
        });
    }

    private void updateUI() {
        View header = findViewById(R.id.headerAddPost);
        if (header != null) {
            TextView tvTitle = header.findViewById(android.R.id.title);
            if (tvTitle != null) {
                tvTitle.setText(LanguageManager.getString(this, R.string.en_create_post, R.string.hi_create_post, R.string.mr_create_post));
            }
        }

        if (etCaption != null) {
            View parent = (View) etCaption.getParent().getParent();
            if (parent instanceof com.google.android.material.textfield.TextInputLayout) {
                ((com.google.android.material.textfield.TextInputLayout) parent).setHint(LanguageManager.getString(this, R.string.en_write_caption, R.string.hi_write_caption, R.string.mr_write_caption));
            }
        }

        if (etLocation != null) {
            View parent = (View) etLocation.getParent().getParent();
            if (parent instanceof com.google.android.material.textfield.TextInputLayout) {
                ((com.google.android.material.textfield.TextInputLayout) parent).setHint(LanguageManager.getString(this, R.string.en_add_location, R.string.hi_add_location, R.string.mr_add_location));
            }
        }

        MaterialButton btnSelect = findViewById(R.id.btnSelectImages);
        if (btnSelect != null) {
            btnSelect.setText(LanguageManager.getString(this, R.string.en_select_photos, R.string.hi_select_photos, R.string.mr_select_photos));
        }

        if (btnPost != null) {
            btnPost.setText(LanguageManager.getString(this, R.string.en_post, R.string.hi_post, R.string.mr_post));
        }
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

    private void deleteImage(int position) {
        if (position >= 0 && position < selectedUris.size()) {
            selectedUris.remove(position);
            carouselList.remove(position);
            updateCarousel();
            Toast.makeText(this, "Image removed", Toast.LENGTH_SHORT).show();
        }
    }

    private void fetchUserAndStartUpload() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");
                runOnUiThread(() -> {
                    uploadImagesSequentially(new ArrayList<>(), 0);
                });
            }

            @Override
            public void onError(Exception e) {
                runOnUiThread(() -> {
                    btnPost.setEnabled(true);
                    btnPost.setText(LanguageManager.getString(AddPostActivity.this, R.string.en_post, R.string.hi_post, R.string.mr_post));
                    Toast.makeText(AddPostActivity.this, LanguageManager.getString(AddPostActivity.this, R.string.en_auth_error, R.string.hi_auth_error, R.string.mr_auth_error), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void uploadImagesSequentially(List<String> uploadedUrls, int index) {
        if (index >= selectedUris.size()) {
            savePostToFirebase(uploadedUrls);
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

        String key = "posts/" + currentUsername + "/post_" + System.currentTimeMillis() + "_" + index + ".jpg";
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

            @Override public void onProgressChanged(int id, long bytesCurrent, long bytesTotal) {}

            @Override
            public void onError(int id, Exception ex) {
                Log.e("S3_UPLOAD", "Error at index " + index + ": " + ex.getMessage());
                uploadImagesSequentially(uploadedUrls, index + 1);
            }
        });
    }

    private void savePostToFirebase(List<String> imageUrls) {
        if (imageUrls.isEmpty()) {
            runOnUiThread(() -> {
                Toast.makeText(this, LanguageManager.getString(this, R.string.en_upload_failed, R.string.hi_upload_failed, R.string.mr_upload_failed), Toast.LENGTH_SHORT).show();
                btnPost.setEnabled(true);
                btnPost.setText(LanguageManager.getString(this, R.string.en_post, R.string.hi_post, R.string.mr_post));
            });
            return;
        }

        String caption = etCaption.getText().toString().trim();
        String location = etLocation.getText().toString().trim();

        DatabaseReference ref = FirebaseDatabase.getInstance().getReference("Posts").push();
        String postId = ref.getKey();

        Map<String, Object> postMap = new HashMap<>();
        postMap.put("postId", postId);
        postMap.put("userName", currentUsername);
        postMap.put("caption", caption);
        postMap.put("location", location);
        postMap.put("images", imageUrls);
        postMap.put("timestamp", System.currentTimeMillis());
        postMap.put("likesCount", 0);

        ref.setValue(postMap).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                Toast.makeText(this, LanguageManager.getString(this, R.string.en_post_success, R.string.hi_post_success, R.string.mr_post_success), Toast.LENGTH_SHORT).show();
                finish();
            } else {
                Toast.makeText(this, LanguageManager.getString(this, R.string.en_firebase_error, R.string.hi_firebase_error, R.string.mr_firebase_error), Toast.LENGTH_SHORT).show();
                btnPost.setEnabled(true);
                btnPost.setText(LanguageManager.getString(this, R.string.en_post, R.string.hi_post, R.string.mr_post));
            }
        });
    }

    private File createTempFileFromUri(Uri uri, int index) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            File file = new File(getCacheDir(), "post_temp_" + index + ".jpg");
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
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }
}
