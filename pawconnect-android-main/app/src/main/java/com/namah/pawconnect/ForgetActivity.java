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
import androidx.constraintlayout.widget.ConstraintLayout;

import com.amazonaws.mobileconnectors.cognitoidentityprovider.CognitoUser;
import com.amazonaws.mobileconnectors.cognitoidentityprovider.CognitoUserPool;
import com.amazonaws.mobileconnectors.cognitoidentityprovider.continuations.ForgotPasswordContinuation;
import com.amazonaws.mobileconnectors.cognitoidentityprovider.handlers.ForgotPasswordHandler;

public class ForgetActivity extends AppCompatActivity {

    private ConstraintLayout layoutEmailEntry, layoutVerifyCode;
    private EditText etForgotEmail, etVerificationCode, etNewPassword;
    private Button btnSendCode, btnResetPassword;
    private TextView[] tvCodes;
    private TextView tvResendCode;

    private String userEmail;
    private CognitoUserPool userPool;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT));

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forget);

        userPool = CognitoManager.getUserPool(this);
        if (userPool == null) {
            Toast.makeText(this, "Auth service unavailable. Restart app.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        layoutEmailEntry = findViewById(R.id.layoutEmailEntry);
        layoutVerifyCode = findViewById(R.id.layoutVerifyCode);
        etForgotEmail = findViewById(R.id.etForgotEmail);
        etVerificationCode = findViewById(R.id.etVerificationCode);
        etNewPassword = findViewById(R.id.etNewPassword);
        btnSendCode = findViewById(R.id.btnSendCode);
        btnResetPassword = findViewById(R.id.btnResetPassword);
        tvResendCode = findViewById(R.id.tvResendCode);

        tvCodes = new TextView[]{
                findViewById(R.id.tvCode1),
                findViewById(R.id.tvCode2),
                findViewById(R.id.tvCode3),
                findViewById(R.id.tvCode4),
                findViewById(R.id.tvCode5),
                findViewById(R.id.tvCode6)
        };

        updateUI();

        findViewById(R.id.btnBack).setOnClickListener(v -> {
            hideKeyboard();
            if (layoutVerifyCode.getVisibility() == View.VISIBLE) {
                showEmailLayout();
            } else {
                finish();
            }
        });

        setupOtpInput();

        btnSendCode.setOnClickListener(v -> sendCode());
        btnResetPassword.setOnClickListener(v -> resetPassword());
        tvResendCode.setOnClickListener(v -> sendCode());
    }

    private void updateUI() {
        ((TextView)findViewById(R.id.tvTitle)).setText(LanguageManager.getString(this, R.string.hi_forgot_password, R.string.hi_forgot_password, R.string.mr_forgot_password));
        ((TextView)findViewById(R.id.tvSubtitleEmail)).setText(LanguageManager.getString(this, R.string.en_login_msg, R.string.hi_login_msg, R.string.mr_login_msg));
        ((TextView)findViewById(R.id.tvEmailLabel)).setText(LanguageManager.getString(this, R.string.en_email, R.string.hi_email, R.string.mr_email));
        etForgotEmail.setHint(LanguageManager.getString(this, R.string.en_hint_email, R.string.hi_hint_email, R.string.mr_hint_email));
        btnSendCode.setText(LanguageManager.getString(this, R.string.en_verify_btn, R.string.hi_verify_btn, R.string.mr_verify_btn));

        ((TextView)findViewById(R.id.tvSubtitleVerify)).setText(LanguageManager.getString(this, R.string.en_verify_subtitle, R.string.hi_verify_subtitle, R.string.mr_verify_subtitle));
        ((TextView)findViewById(R.id.tvNewPasswordLabel)).setText(LanguageManager.getString(this, R.string.en_password, R.string.hi_password, R.string.mr_password));
        etNewPassword.setHint(LanguageManager.getString(this, R.string.en_hint_password, R.string.hi_hint_password, R.string.mr_hint_password));
        btnResetPassword.setText(LanguageManager.getString(this, R.string.en_confirm, R.string.hi_confirm, R.string.mr_confirm));
        tvResendCode.setText(LanguageManager.getString(this, R.string.en_resend, R.string.hi_resend, R.string.mr_resend));
    }

    private void sendCode() {
        userEmail = etForgotEmail.getText().toString().trim();

        if (userEmail.isEmpty()) {
            Toast.makeText(this, LanguageManager.getString(this, R.string.en_hint_email, R.string.hi_hint_email, R.string.mr_hint_email), Toast.LENGTH_SHORT).show();
            return;
        }

        btnSendCode.setEnabled(false);
        CognitoUser user = userPool.getUser(userEmail);
        user.forgotPasswordInBackground(forgotPasswordHandler);

        hideKeyboard();
    }

    private void resetPassword() {
        String code = etVerificationCode.getText().toString().trim();
        String newPassword = etNewPassword.getText().toString().trim();

        if (code.isEmpty() || newPassword.isEmpty()) {
            Toast.makeText(this, LanguageManager.getString(this, R.string.en_fill_required, R.string.hi_fill_required, R.string.mr_fill_required), Toast.LENGTH_SHORT).show();
            return;
        }

        btnResetPassword.setEnabled(false);
        CognitoUser user = userPool.getUser(userEmail);
        user.confirmPasswordInBackground(code, newPassword, forgotPasswordHandler);
    }

    ForgotPasswordHandler forgotPasswordHandler = new ForgotPasswordHandler() {
        @Override
        public void onSuccess() {
            runOnUiThread(() -> {
                Toast.makeText(ForgetActivity.this,
                        LanguageManager.getString(ForgetActivity.this, R.string.en_post_success, R.string.hi_post_success, R.string.mr_post_success),
                        Toast.LENGTH_LONG).show();
                startActivity(new Intent(ForgetActivity.this, LoginActivity.class));
                finish();
            });
        }

        @Override
        public void getResetCode(ForgotPasswordContinuation continuation) {
            runOnUiThread(() -> {
                btnSendCode.setEnabled(true);
                showVerifyLayout();
                Toast.makeText(ForgetActivity.this,
                        LanguageManager.getString(ForgetActivity.this, R.string.en_login_msg, R.string.hi_login_msg, R.string.mr_login_msg),
                        Toast.LENGTH_LONG).show();
            });
        }

        @Override
        public void onFailure(Exception exception) {
            runOnUiThread(() -> {
                btnSendCode.setEnabled(true);
                btnResetPassword.setEnabled(true);
                Toast.makeText(ForgetActivity.this,
                        "Error: " + exception.getMessage(),
                        Toast.LENGTH_LONG).show();
            });
        }
    };

    private void showEmailLayout() {
        layoutEmailEntry.setVisibility(View.VISIBLE);
        layoutVerifyCode.setVisibility(View.GONE);
    }

    private void showVerifyLayout() {
        layoutEmailEntry.setVisibility(View.GONE);
        layoutVerifyCode.setVisibility(View.VISIBLE);
        updateBoxHighlight(0);
    }

    private void setupOtpInput() {
        etVerificationCode.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                int length = s.length();
                for (int i = 0; i < tvCodes.length; i++) {
                    tvCodes[i].setText(i < length ? String.valueOf(s.charAt(i)) : "");
                }
                updateBoxHighlight(length);
                if (length == 6) hideKeyboard();
            }

            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void updateBoxHighlight(int currentLength) {
        for (int i = 0; i < tvCodes.length; i++) {
            tvCodes[i].setAlpha(i == currentLength ? 1f : 0.7f);
            tvCodes[i].setBackgroundResource(
                    i == currentLength
                            ? R.drawable.bg_design3_field_focused
                            : R.drawable.bg_design3_field
            );
        }
    }

    private void hideKeyboard() {
        View view = getCurrentFocus();
        if (view != null) {
            InputMethodManager imm =
                    (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }
}
