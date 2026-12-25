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

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class AiBotActivity extends AppCompatActivity {

    private static final String TAG = "AI_BOT";
    private TextInputEditText etPetSpecies, etSymptoms;
    private MaterialButton btnAnalyze;
    private ProgressBar progressBar;
    private CardView cardResult;
    private TextView tvResult;

    private final OkHttpClient client = new OkHttpClient();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_bot);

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

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        btnAnalyze.setOnClickListener(v -> analyzeSymptoms());
    }

    private void initializeViews() {
        etPetSpecies = findViewById(R.id.etPetSpecies);
        etSymptoms = findViewById(R.id.etSymptoms);
        btnAnalyze = findViewById(R.id.btnAnalyze);
        progressBar = findViewById(R.id.progressBar);
        cardResult = findViewById(R.id.cardResult);
        tvResult = findViewById(R.id.tvResult);
    }

    private void analyzeSymptoms() {
        String species = etPetSpecies.getText().toString().trim();
        String symptoms = etSymptoms.getText().toString().trim();

        if (species.isEmpty() || symptoms.isEmpty()) {
            Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        btnAnalyze.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        cardResult.setVisibility(View.GONE);

        String prompt = "You are a specialized veterinary AI assistant. A user's " + species + 
                " is showing the following symptoms: " + symptoms + ". " +
                "Provide a concise analysis of possible conditions or issues. " +
                "List 2-3 most likely possibilities with brief explanations. " +
                "Keep the tone helpful but professional. " +
                "IMPORTANT: End with a clear recommendation to see a veterinarian for a definitive diagnosis. " +
                "Return only the analysis text without any generic introductory phrases.";

        JSONObject jsonBody = new JSONObject();
        try {
            jsonBody.put("model", "llama-3.3-70b-versatile");
            JSONArray messages = new JSONArray();
            JSONObject message = new JSONObject();
            message.put("role", "user");
            message.put("content", prompt);
            messages.put(message);
            jsonBody.put("messages", messages);
            jsonBody.put("temperature", 0.6);
        } catch (Exception e) {
            Log.e(TAG, "Error building JSON body", e);
        }

        RequestBody body = RequestBody.create(
                MediaType.parse("application/json; charset=utf-8"),
                jsonBody.toString()
        );

        Request request = new Request.Builder()
                .url("https://api.groq.com/openai/v1/chat/completions")
                .addHeader("Authorization", "Bearer")
                .post(body)
                .build();

        client.newCall(request).enqueue(new okhttp3.Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                Log.e(TAG, "API Call Failed", e);
                runOnUiThread(() -> {
                    btnAnalyze.setEnabled(true);
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(AiBotActivity.this, "Network Error", Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                String responseData = response.body() != null ? response.body().string() : "";
                
                if (response.isSuccessful()) {
                    try {
                        JSONObject jsonResponse = new JSONObject(responseData);
                        String content = jsonResponse.getJSONArray("choices")
                                .getJSONObject(0)
                                .getJSONObject("message")
                                .getString("content");

                        runOnUiThread(() -> {
                            btnAnalyze.setEnabled(true);
                            progressBar.setVisibility(View.GONE);
                            cardResult.setVisibility(View.VISIBLE);
                            tvResult.setText(content.trim());
                        });
                    } catch (Exception e) {
                        Log.e(TAG, "JSON Parsing error", e);
                        runOnUiThread(() -> {
                            btnAnalyze.setEnabled(true);
                            progressBar.setVisibility(View.GONE);
                            Toast.makeText(AiBotActivity.this, "Error parsing AI response", Toast.LENGTH_SHORT).show();
                        });
                    }
                } else {
                    runOnUiThread(() -> {
                        btnAnalyze.setEnabled(true);
                        progressBar.setVisibility(View.GONE);
                        Toast.makeText(AiBotActivity.this, "AI Service Error: " + response.code(), Toast.LENGTH_SHORT).show();
                    });
                }
            }
        });
    }
}
