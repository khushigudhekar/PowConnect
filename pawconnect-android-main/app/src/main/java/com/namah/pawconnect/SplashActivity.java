package com.namah.pawconnect;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.ImageView;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;

import com.amazonaws.mobile.client.AWSMobileClient;
import com.amazonaws.mobile.client.UserState;
import com.amazonaws.mobile.client.UserStateDetails;
import com.ncorti.slidetoact.SlideToActView;

public class SplashActivity extends AppCompatActivity {

    private SlideToActView slider;
    private ImageView btnLang;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);

        // Check if user is already signed in
        try {
            @SuppressLint("WrongThread")
            UserStateDetails userStateDetails = AWSMobileClient.getInstance().currentUserState();
            if (userStateDetails != null && userStateDetails.getUserState().equals(UserState.SIGNED_IN) && isUserLoggedIn()) {
                startActivity(new Intent(SplashActivity.this, DashboardActivity.class));
                finish();
                return;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        EdgeToEdge.enable(
                this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT)
        );

        setContentView(R.layout.activity_splash);

        slider = findViewById(R.id.welcomeSlider);
        btnLang = findViewById(R.id.btnLang);

        // set slider text based on language
        slider.setText(LanguageManager.getString(this,
                R.string.en_swipe_continue,
                R.string.hi_swipe_continue,
                R.string.mr_swipe_continue));

        // language switch button
        btnLang.setOnClickListener(v -> showLangDialog());

        slider.setOnSlideCompleteListener(view -> {
            startActivity(new Intent(
                    SplashActivity.this,
                    LoginActivity.class
            ));
            finish();
        });
    }

    private boolean isUserLoggedIn() {
        return getSharedPreferences("auth", MODE_PRIVATE).getBoolean("isLoggedIn", false);
    }

    private void showLangDialog() {

        String[] codes = {"en", "hi", "mr"};

        String[] list = {
                LanguageManager.getString(this,
                        R.string.en_lang_english,
                        R.string.hi_lang_english,
                        R.string.mr_lang_english),

                LanguageManager.getString(this,
                        R.string.en_lang_hindi,
                        R.string.hi_lang_hindi,
                        R.string.mr_lang_hindi),

                LanguageManager.getString(this,
                        R.string.en_lang_marathi,
                        R.string.hi_lang_marathi,
                        R.string.mr_lang_marathi)
        };

        String current = LanguageManager.getLang(this);
        int selectedIndex = 0;

        for (int i = 0; i < codes.length; i++) {
            if (codes[i].equals(current)) {
                selectedIndex = i;
                break;
            }
        }

        androidx.appcompat.app.AlertDialog dialog =
                new androidx.appcompat.app.AlertDialog.Builder(this, R.style.LanguageDialogTheme)
                        .setTitle(LanguageManager.getString(this,
                                R.string.en_select_language,
                                R.string.hi_select_language,
                                R.string.mr_select_language))
                        .setSingleChoiceItems(list, selectedIndex, null)
                        .setPositiveButton(
                                LanguageManager.getString(this,
                                        R.string.en_apply,
                                        R.string.hi_apply,
                                        R.string.mr_apply),
                                (d, which) -> {

                                    int pos = ((androidx.appcompat.app.AlertDialog)d)
                                            .getListView().getCheckedItemPosition();

                                    LanguageManager.setLang(this, codes[pos]);

                                    d.dismiss();
                                    recreate();
                                })
                        .setNegativeButton(
                                LanguageManager.getString(this,
                                        R.string.en_cancel,
                                        R.string.hi_cancel,
                                        R.string.mr_cancel),
                                (d, w) -> d.dismiss())
                        .create();

        dialog.show();
    }

}
