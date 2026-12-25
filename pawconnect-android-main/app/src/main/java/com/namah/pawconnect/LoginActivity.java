package com.namah.pawconnect;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobile.client.Callback;
import com.amazonaws.mobile.client.UserStateDetails;
import com.amazonaws.mobile.client.results.SignInResult;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.Map;
import java.util.concurrent.Executor;

public class LoginActivity extends AppCompatActivity {

    Button btnLogin;
    TextView tvToSignup, tvForgotPassword;
    EditText etEmail;
    TextInputEditText etPassword;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        // Check user state on create
        /*
        UserStateDetails userStateDetails = AWSMobileClient.getInstance().currentUserState();
        if (userStateDetails != null &&
                userStateDetails.getUserState().equals(com.amazonaws.mobile.client.UserState.SIGNED_IN)
                && isUserLoggedIn()) {
            authenticateWithBiometric();
        }
        */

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

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        tvToSignup = findViewById(R.id.tvToSignup);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);

        updateUI();

        btnLogin.setOnClickListener(v -> loginUser());

        tvToSignup.setOnClickListener(v -> {
            hideKeyboard();
            startActivity(new Intent(this, SignupActivity.class));
        });

        tvForgotPassword.setOnClickListener(v -> {
            hideKeyboard();
            startActivity(new Intent(this, ForgetActivity.class));
        });
    }

    private void updateUI() {
        ((TextView)findViewById(R.id.tvTitle)).setText(LanguageManager.getString(this, R.string.en_login_title, R.string.hi_login_title, R.string.mr_login_title));
        ((TextView)findViewById(R.id.tvTerms)).setText(LanguageManager.getString(this, R.string.en_login_terms, R.string.hi_login_terms, R.string.mr_login_terms));
        ((TextView)findViewById(R.id.tvEmailLabel)).setText(LanguageManager.getString(this, R.string.en_email, R.string.hi_email, R.string.mr_email));
        etEmail.setHint(LanguageManager.getString(this, R.string.en_hint_email, R.string.hi_hint_email, R.string.mr_hint_email));
        ((TextView)findViewById(R.id.tvPasswordLabel)).setText(LanguageManager.getString(this, R.string.en_password, R.string.hi_password, R.string.mr_password));
        etPassword.setHint(LanguageManager.getString(this, R.string.en_hint_password, R.string.hi_hint_password, R.string.mr_hint_password));
        tvForgotPassword.setText(LanguageManager.getString(this, R.string.en_forgot_password, R.string.hi_forgot_password, R.string.mr_forgot_password));
        ((TextView)findViewById(R.id.tvMessage)).setText(LanguageManager.getString(this, R.string.en_login_msg, R.string.hi_login_msg, R.string.mr_login_msg));
        btnLogin.setText(LanguageManager.getString(this, R.string.en_login_btn, R.string.hi_login_btn, R.string.mr_login_btn));
        tvToSignup.setText(LanguageManager.getString(this, R.string.en_no_account, R.string.hi_no_account, R.string.mr_no_account));
        ((TextView)findViewById(R.id.tvPolicy)).setText(LanguageManager.getString(this, R.string.en_privacy_policy, R.string.hi_privacy_policy, R.string.mr_privacy_policy));
    }

    private void loginUser() {

        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please enter email and password", Toast.LENGTH_SHORT).show();
            return;
        }

        hideKeyboard();
        btnLogin.setEnabled(false);

        AWSMobileClient.getInstance().signIn(
                email,
                password,
                null,
                new Callback<SignInResult>() {
                    @Override
                    public void onResult(SignInResult signInResult) {

                        runOnUiThread(() -> {

                            saveLoginState(true);

                            // 🔹 STEP 1 — GET USERNAME FROM AWS
                            AWSMobileClient.getInstance().getUserAttributes(new Callback<Map<String, String>>() {
                                @Override
                                public void onResult(Map<String, String> attributes) {

                                    String tempUsername = attributes.get("custom:username");
                                    if (tempUsername == null) tempUsername = attributes.get("sub");

                                    final String username = tempUsername;

                                    // SAVE USERNAME LOCALLY
                                    SharedPreferences pref = getSharedPreferences("auth", MODE_PRIVATE);
                                    pref.edit().putString("username", username).apply();

                                    // GENERATE FCM TOKEN
                                    FirebaseMessaging.getInstance().getToken()
                                            .addOnCompleteListener(task -> {

                                                if (!task.isSuccessful()) return;

                                                String token = task.getResult();
                                                Log.d("FCM_TOKEN", token);

                                                // SAVE TOKEN IN FIREBASE
                                                FirebaseDatabase.getInstance()
                                                        .getReference("Users")
                                                        .child(username)
                                                        .child("fcmToken")
                                                        .setValue(token);
                                            });
                                }

                                @Override
                                public void onError(Exception e) {
                                    Log.e("AWS", "User attribute error", e);
                                }
                            });

                            // 🔹 STEP 5 — MOVE TO DASHBOARD
                            Intent intent = new Intent(LoginActivity.this, DashboardActivity.class);
                            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            finish();
                        });
                    }

                    @Override
                    public void onError(Exception e) {
                        runOnUiThread(() -> {
                            btnLogin.setEnabled(true);
                            Toast.makeText(LoginActivity.this,
                                    "Login Failed: " + e.getLocalizedMessage(),
                                    Toast.LENGTH_LONG).show();
                        });
                    }
                });
    }

    private void authenticateWithBiometric() {
        BiometricManager biometricManager = BiometricManager.from(this);
        if (biometricManager.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG |
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                != BiometricManager.BIOMETRIC_SUCCESS) {
            return;
        }

        Executor executor = ContextCompat.getMainExecutor(this);
        BiometricPrompt biometricPrompt = new BiometricPrompt(this, executor,
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                        runOnUiThread(() -> {
                            saveLoginState(true);
                            startActivity(new Intent(LoginActivity.this, DashboardActivity.class));
                            finish();
                        });
                    }
                });

        BiometricPrompt.PromptInfo promptInfo = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("PawConnect Security")
                .setSubtitle("Log in using your biometric credential")
                .setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG |
                                BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build();

        biometricPrompt.authenticate(promptInfo);
    }

    private void hideKeyboard() {
        View view = getCurrentFocus();
        if (view != null) {
            InputMethodManager imm =
                    (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null)
                imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    private void saveLoginState(boolean loggedIn) {
        getSharedPreferences("auth", MODE_PRIVATE)
                .edit()
                .putBoolean("isLoggedIn", loggedIn)
                .apply();
    }

    private boolean isUserLoggedIn() {
        return getSharedPreferences("auth", MODE_PRIVATE)
                .getBoolean("isLoggedIn", false);
    }
}
