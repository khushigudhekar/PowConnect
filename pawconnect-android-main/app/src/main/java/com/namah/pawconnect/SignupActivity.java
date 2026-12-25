package com.namah.pawconnect;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobile.client.Callback;
import com.amazonaws.mobileconnectors.cognitoidentityprovider.CognitoUser;
import com.amazonaws.mobileconnectors.cognitoidentityprovider.CognitoUserAttributes;
import com.amazonaws.mobileconnectors.cognitoidentityprovider.CognitoUserPool;
import com.amazonaws.mobileconnectors.cognitoidentityprovider.handlers.SignUpHandler;
import com.amazonaws.services.cognitoidentityprovider.model.SignUpResult;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class SignupActivity extends AppCompatActivity {
    EditText etName, etUsername, etEmail, etSpecialization;
    TextInputEditText etPassword;
    Button btnSignup;
    RadioGroup rgRole;
    LinearLayout llVetFields;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);

        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT));

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        etName = findViewById(R.id.etName);
        etUsername = findViewById(R.id.etUsername);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnSignup = findViewById(R.id.btnSignup);
        rgRole = findViewById(R.id.rgRole);
        llVetFields = findViewById(R.id.llVetFields);
        etSpecialization = findViewById(R.id.etSpecialization);

        updateUI();

        rgRole.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rbVet) {
                llVetFields.setVisibility(View.VISIBLE);
            } else {
                llVetFields.setVisibility(View.GONE);
            }
        });

        etUsername.setFilters(new InputFilter[]{
                (source, start, end, dest, dstart, dend) -> {
                    for (int i = start; i < end; i++) {
                        char character = source.charAt(i);
                        if (!Character.isLowerCase(character) && !Character.isDigit(character) && character != '_') {
                            return "";
                        }
                    }
                    return null;
                }
        });

        etUsername.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                String result = s.toString();
                if (!result.isEmpty() && !result.matches("^[a-z0-9_]*$")) {
                    etUsername.setError("Only lowercase letters, numbers, and underscores allowed");
                }
            }
        });

        findViewById(R.id.btnBack).setOnClickListener(v -> {
            hideKeyboard();
            finish();
        });

        btnSignup.setOnClickListener(v -> signup());
    }

    private void updateUI() {
        TextView tvTitle = findViewById(R.id.tvTitle);
        if (tvTitle != null) tvTitle.setText(LanguageManager.getString(this, R.string.en_signup_title, R.string.hi_signup_title, R.string.mr_signup_title));

        TextView tvNameLabel = findViewById(R.id.tvNameLabel);
        if (tvNameLabel != null) tvNameLabel.setText(LanguageManager.getString(this, R.string.en_full_name, R.string.hi_full_name, R.string.mr_full_name));

        if (etName != null) etName.setHint(LanguageManager.getString(this, R.string.en_hint_full_name, R.string.hi_hint_full_name, R.string.mr_hint_full_name));

        TextView tvUsernameLabel = findViewById(R.id.tvUsernameLabel);
        if (tvUsernameLabel != null) tvUsernameLabel.setText(LanguageManager.getString(this, R.string.en_username, R.string.hi_username, R.string.mr_username));

        if (etUsername != null) etUsername.setHint(LanguageManager.getString(this, R.string.en_hint_username, R.string.hi_hint_username, R.string.mr_hint_username));

        TextView tvEmailLabel = findViewById(R.id.tvEmailLabel);
        if (tvEmailLabel != null) tvEmailLabel.setText(LanguageManager.getString(this, R.string.en_email, R.string.hi_email, R.string.mr_email));

        if (etEmail != null) etEmail.setHint(LanguageManager.getString(this, R.string.en_hint_email, R.string.hi_hint_email, R.string.mr_hint_email));

        TextView tvPasswordLabel = findViewById(R.id.tvPasswordLabel);
        if (tvPasswordLabel != null) tvPasswordLabel.setText(LanguageManager.getString(this, R.string.en_password, R.string.hi_password, R.string.mr_password));

        if (etPassword != null) etPassword.setHint(LanguageManager.getString(this, R.string.en_hint_password, R.string.hi_hint_password, R.string.mr_hint_password));

        if (btnSignup != null) btnSignup.setText(LanguageManager.getString(this, R.string.en_signup_btn, R.string.hi_signup_btn, R.string.mr_signup_btn));

        TextView tvTerms = findViewById(R.id.tvTerms);
        if (tvTerms != null) tvTerms.setText(LanguageManager.getString(this, R.string.en_login_terms, R.string.hi_login_terms, R.string.mr_login_terms));

        TextView tvPolicy = findViewById(R.id.tvPolicy);
        if (tvPolicy != null) tvPolicy.setText(LanguageManager.getString(this, R.string.en_privacy_policy, R.string.hi_privacy_policy, R.string.mr_privacy_policy));
    }

    private void hideKeyboard() {
        View view = this.getCurrentFocus();
        if (view != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
            }
        }
    }

    private void signup() {
        String name = etName.getText().toString().trim();
        String username = etUsername.getText().toString().trim();
        String email = etEmail.getText().toString().trim().toLowerCase();
        String password = Objects.requireNonNull(etPassword.getText()).toString().trim();
        String role = rgRole.getCheckedRadioButtonId() == R.id.rbVet ? "Vet" : "User";
        String specialization = etSpecialization.getText().toString().trim();

        if (name.isEmpty() || username.isEmpty() || email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        if (role.equals("Vet") && specialization.isEmpty()) {
            Toast.makeText(this, "Please enter your specialization", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!username.matches("^[a-z0-9_]+$")) {
            etUsername.setError("Invalid username format");
            Toast.makeText(this, "Username must only contain lowercase, numbers, and underscores", Toast.LENGTH_LONG).show();
            return;
        }

        hideKeyboard();
        btnSignup.setEnabled(false);

        CognitoUserPool pool = CognitoManager.getUserPool(this);
        if (pool == null) {
            Toast.makeText(this, "Auth service unavailable", Toast.LENGTH_SHORT).show();
            btnSignup.setEnabled(true);
            return;
        }

        CognitoUserAttributes attrs = new CognitoUserAttributes();
        attrs.addAttribute("name", name);
        attrs.addAttribute("email", email);
        attrs.addAttribute("custom:username", username);
        attrs.addAttribute("custom:role", role);

        pool.signUpInBackground(username, password, attrs, null, new SignUpHandler() {
            @Override
            public void onSuccess(CognitoUser user, SignUpResult result) {
                // Use data directly to sync, as user is not confirmed yet and can't fetch attributes
                syncUserAndNavigate(result.getUserSub(), name, email, username, role, specialization);
            }

            @Override
            public void onFailure(Exception e) {
                runOnUiThread(() -> {
                    btnSignup.setEnabled(true);
                    Toast.makeText(SignupActivity.this, "Signup failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void syncUserAndNavigate(String sub, String name, String email, String username, String role, String specialization) {
        final String databaseKey = (username != null && !username.isEmpty()) ? username : sub;

        // Save to Firebase using the data provided during signup
        saveUserToFirebase(sub, databaseKey, email, name, "", role, specialization);

        runOnUiThread(() -> {
            Toast.makeText(SignupActivity.this, "Code sent to " + email, Toast.LENGTH_LONG).show();
            Intent i = new Intent(SignupActivity.this, VerifyActivity.class);
            i.putExtra("email", username);
            startActivity(i);
            btnSignup.setEnabled(true);
        });
    }

    private void saveUserToFirebase(String userId, String databaseKey, String email, String fullName, String picture, String role, String specialization) {
        Log.d("FIREBASE_SYNC", "Syncing User: " + databaseKey);

        Map<String, Object> userMap = new HashMap<>();
        userMap.put("userId", userId);
        userMap.put("username", databaseKey);
        userMap.put("email", email != null ? email : "");
        userMap.put("fullName", fullName != null ? fullName : databaseKey);
        userMap.put("profileImage", picture != null ? picture : "");
        userMap.put("role", role);
        if (role.equals("Vet")) {
            userMap.put("specialization", specialization);
        }

        FirebaseDatabase.getInstance().getReference("Users").child(databaseKey)
                .updateChildren(userMap)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Log.d("FIREBASE_SYNC", "Successfully synced to Firebase");
                    } else {
                        Log.e("FIREBASE_SYNC", "Firebase Sync Failed: " + task.getException().getMessage());
                    }
                });
    }
}
