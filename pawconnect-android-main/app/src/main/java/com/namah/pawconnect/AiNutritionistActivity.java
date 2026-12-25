package com.namah.pawconnect;

import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobile.client.Callback;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Map;

import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class AiNutritionistActivity extends AppCompatActivity {

    private static final String TAG = "AI_NUTRITIONIST";
    private TextInputEditText etPetType, etBreed;
    private MaterialButton btnGenerate;
    private ProgressBar progressBar;
    private CardView cardResult;
    private TextView tvResult;

    private String currentUsername, petId, aiResponse;
    private final OkHttpClient client = new OkHttpClient();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_nutritionist);

        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        petId = getIntent().getStringExtra("petId");
        if (petId == null) {
            finish();
            return;
        }

        initializeViews();
        fetchCurrentUser();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        btnGenerate.setOnClickListener(v -> generateRecommendations());
    }

    private void initializeViews() {
        etPetType = findViewById(R.id.etPetType);
        etBreed = findViewById(R.id.etBreed);
        btnGenerate = findViewById(R.id.btnGenerate);
        progressBar = findViewById(R.id.progressBar);
        cardResult = findViewById(R.id.cardResult);
        tvResult = findViewById(R.id.tvResult);
        
        // Hide save button as per new requirements
        View btnSave = findViewById(R.id.btnSaveRecommendation);
        if (btnSave != null) btnSave.setVisibility(View.GONE);
    }

    private void fetchCurrentUser() {
        AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
            @Override
            public void onResult(Map<String, String> attributes) {
                currentUsername = attributes.get("custom:username");
                if (currentUsername == null) currentUsername = attributes.get("sub");
            }
            @Override
            public void onError(Exception e) {
                Log.e(TAG, "Error fetching user attributes", e);
            }
        });
    }

    private void generateRecommendations() {
        String type = etPetType.getText().toString().trim();
        String breed = etBreed.getText().toString().trim();

        if (type.isEmpty() || breed.isEmpty()) {
            Toast.makeText(this, "Please enter both pet type and breed", Toast.LENGTH_SHORT).show();
            return;
        }

        btnGenerate.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        cardResult.setVisibility(View.GONE);

        String prompt = "You are an expert pet nutritionist. The user has a " + type + " of breed " + breed + 
                ". Provide a very concise, brief bulleted list of 5 ideal food ingredients and dietary recommendations for this specific breed. " +
                "Keep it very short and easy to read. Return only the text without any introduction or additional details.";

        JSONObject jsonBody = new JSONObject();
        try {
            jsonBody.put("model", "llama-3.3-70b-versatile");
            JSONArray messages = new JSONArray();
            JSONObject message = new JSONObject();
            message.put("role", "user");
            message.put("content", prompt);
            messages.put(message);
            jsonBody.put("messages", messages);
            jsonBody.put("temperature", 0.5);
        } catch (Exception e) {
            Log.e(TAG, "Error building JSON body", e);
        }

        RequestBody body = RequestBody.create(
                MediaType.parse("application/json; charset=utf-8"),
                jsonBody.toString()
        );

        Request request = new Request.Builder()
                .url("https://api.groq.com/openai/v1/chat/completions")
                .addHeader("Authorization", "Bearer ")
                .post(body)
                .build();

        client.newCall(request).enqueue(new okhttp3.Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                Log.e(TAG, "API Call Failed", e);
                runOnUiThread(() -> {
                    btnGenerate.setEnabled(true);
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(AiNutritionistActivity.this, "Network Error", Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                String responseData = "";
                if (response.body() != null) {
                    responseData = response.body().string();
                }
                
                final String finalResponseData = responseData;
                
                if (response.isSuccessful()) {
                    try {
                        JSONObject jsonResponse = new JSONObject(finalResponseData);
                        String content = jsonResponse.getJSONArray("choices")
                                .getJSONObject(0)
                                .getJSONObject("message")
                                .getString("content");
                        
                        aiResponse = content.trim();

                        runOnUiThread(() -> {
                            btnGenerate.setEnabled(true);
                            progressBar.setVisibility(View.GONE);
                            cardResult.setVisibility(View.VISIBLE);
                            tvResult.setText(aiResponse);
                        });
                    } catch (Exception e) {
                        Log.e(TAG, "JSON Parsing error", e);
                        runOnUiThread(() -> {
                            btnGenerate.setEnabled(true);
                            progressBar.setVisibility(View.GONE);
                            Toast.makeText(AiNutritionistActivity.this, "Error parsing AI response", Toast.LENGTH_SHORT).show();
                        });
                    }
                } else {
                    runOnUiThread(() -> {
                        btnGenerate.setEnabled(true);
                        progressBar.setVisibility(View.GONE);
                        Toast.makeText(AiNutritionistActivity.this, "AI Service Error: " + response.code(), Toast.LENGTH_SHORT).show();
                    });
                }
            }
        });
    }
}
