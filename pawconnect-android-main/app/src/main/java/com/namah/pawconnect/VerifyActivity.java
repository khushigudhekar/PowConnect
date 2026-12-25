package com.namah.pawconnect;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;

import com.amazonaws.mobileconnectors.cognitoidentityprovider.CognitoUser;
import com.amazonaws.mobileconnectors.cognitoidentityprovider.handlers.GenericHandler;

public class VerifyActivity extends AppCompatActivity {

    private EditText etCode;
    private TextView[] tvCodes;
    private Button btnVerify;
    private String email;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        // Enable Edge-to-Edge with a light status bar to match design3Background (#F2F2F2)
        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT));

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_verify);

        // Standardize email to match Signup identification
        email = getIntent().getStringExtra("email");
        if (email != null) email = email.trim().toLowerCase();

        btnVerify = findViewById(R.id.btnVerify);
        findViewById(R.id.btnBack).setOnClickListener(v -> {
            hideKeyboard();
            finish();
        });
        etCode = findViewById(R.id.etCode);
        tvCodes = new TextView[]{
                findViewById(R.id.tvCode1),
                findViewById(R.id.tvCode2),
                findViewById(R.id.tvCode3),
                findViewById(R.id.tvCode4),
                findViewById(R.id.tvCode5),
                findViewById(R.id.tvCode6)
        };

        updateUI();
        updateBoxHighlight(0);

        etCode.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                int length = s.length();
                for (int i = 0; i < tvCodes.length; i++) {
                    if (i < length) {
                        tvCodes[i].setText(String.valueOf(s.charAt(i)));
                    } else {
                        tvCodes[i].setText("");
                    }
                }
                updateBoxHighlight(length);
                if (length == 6) {
                    hideKeyboard();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        btnVerify.setOnClickListener(v -> verifyCode());
    }

    private void updateUI() {
        TextView tvTitle = findViewById(R.id.tvTitle);
        if (tvTitle != null) tvTitle.setText(LanguageManager.getString(this, R.string.en_verify_title, R.string.hi_verify_title, R.string.mr_verify_title));

        TextView tvSubtitle = findViewById(R.id.tvSubtitle);
        if (tvSubtitle != null) tvSubtitle.setText(LanguageManager.getString(this, R.string.en_verify_subtitle, R.string.hi_verify_subtitle, R.string.mr_verify_subtitle));

        if (btnVerify != null) btnVerify.setText(LanguageManager.getString(this, R.string.en_verify_btn, R.string.hi_verify_btn, R.string.mr_verify_btn));

        TextView tvResendPrefix = null;
        // In activity_verify.xml, the "Didn't receive the code?" text is in a TextView without ID inside layoutResend.
        // We can find it by looking for the first child of layoutResend.
        View layoutResend = findViewById(R.id.layoutResend);
        if (layoutResend instanceof android.widget.LinearLayout) {
            android.widget.LinearLayout resendContainer = (android.widget.LinearLayout) layoutResend;
            if (resendContainer.getChildCount() > 0 && resendContainer.getChildAt(0) instanceof TextView) {
                tvResendPrefix = (TextView) resendContainer.getChildAt(0);
            }
        }
        if (tvResendPrefix != null) tvResendPrefix.setText(LanguageManager.getString(this, R.string.en_didnt_receive, R.string.hi_didnt_receive, R.string.mr_didnt_receive));

        TextView tvResend = findViewById(R.id.tvResend);
        if (tvResend != null) tvResend.setText(LanguageManager.getString(this, R.string.en_resend, R.string.hi_resend, R.string.mr_resend));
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

    private void updateBoxHighlight(int currentLength) {
        for (int i = 0; i < tvCodes.length; i++) {
            if (i == currentLength) {
                tvCodes[i].setAlpha(1.0f);
                tvCodes[i].setBackgroundResource(R.drawable.bg_design3_field_focused);
            } else {
                tvCodes[i].setAlpha(0.7f);
                tvCodes[i].setBackgroundResource(R.drawable.bg_design3_field);
            }
        }
    }

    private void verifyCode() {
        String otp = etCode.getText().toString().trim();

        if (otp.length() < 6) {
            Toast.makeText(this, "Please enter 6 digit code", Toast.LENGTH_SHORT).show();
            return;
        }

        hideKeyboard();

        if (email == null || email.isEmpty()) {
            Toast.makeText(this, "Invalid email", Toast.LENGTH_SHORT).show();
            return;
        }

        if (CognitoManager.getUserPool(this) == null) {
            Toast.makeText(this, "Auth service unavailable", Toast.LENGTH_SHORT).show();
            return;
        }

        CognitoUser user = CognitoManager.getUserPool(this).getUser(email);

        user.confirmSignUpInBackground(otp, false, new GenericHandler() {
            @Override
            public void onSuccess() {
                // UI updates MUST happen on the main thread
                runOnUiThread(() -> {
                    Toast.makeText(VerifyActivity.this, "Email verified", Toast.LENGTH_LONG).show();
                    Intent i = new Intent(VerifyActivity.this, LoginActivity.class);
                    i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(i);
                    finish();
                });
            }

            @Override
            public void onFailure(Exception e) {
                // UI updates MUST happen on the main thread
                runOnUiThread(() -> {
                    Toast.makeText(VerifyActivity.this, e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }
}
