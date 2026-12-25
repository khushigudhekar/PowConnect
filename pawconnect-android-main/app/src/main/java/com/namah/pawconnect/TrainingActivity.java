package com.namah.pawconnect;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class TrainingActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LanguageManager.updateResource(this, LanguageManager.getLang(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_training);

        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        // Share Feature
        findViewById(R.id.btnShare).setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_SUBJECT, "Dog Training Tips");
            intent.putExtra(Intent.EXTRA_TEXT, "Check out these dog training steps and tutorial video!");
            startActivity(Intent.createChooser(intent, "Share via"));
        });

        // Expandable Steps
        setupExpandableStep(R.id.cardStep1, R.id.descStep1, R.id.check1, R.id.num1);
        setupExpandableStep(R.id.cardStep2, R.id.descStep2, R.id.check2, R.id.num2);
        setupExpandableStep(R.id.cardStep3, R.id.descStep3, R.id.check3, R.id.num3);
        setupExpandableStep(R.id.cardStep4, R.id.descStep4, R.id.check4, R.id.num4);
        setupExpandableStep(R.id.cardStep5, R.id.descStep5, R.id.check5, R.id.num5);
        setupExpandableStep(R.id.cardStep6, R.id.descStep6, R.id.check6, R.id.num6);
        setupExpandableStep(R.id.cardStep7, R.id.descStep7, R.id.check7, R.id.num7);
        setupExpandableStep(R.id.cardStep8, R.id.descStep8, R.id.check8, R.id.num8);
        setupExpandableStep(R.id.cardStep9, R.id.descStep9, R.id.check9, R.id.num9);
        setupExpandableStep(R.id.cardStep10, R.id.descStep10, R.id.check10, R.id.num10);
        setupExpandableStep(R.id.cardStep11, R.id.descStep11, R.id.check11, R.id.num11);
        setupExpandableStep(R.id.cardStep12, R.id.descStep12, R.id.check12, R.id.num12);
        setupExpandableStep(R.id.cardStep13, R.id.descStep13, R.id.check13, R.id.num13);

        // DYNAMICALLY ADD VIDEOVIEW FROM JAVA
        FrameLayout videoFrame = findViewById(R.id.videoFrame);
        
        // 1. Create VideoView
        VideoView videoView = new VideoView(this);
        FrameLayout.LayoutParams videoParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
        );
        videoView.setLayoutParams(videoParams);

        // 2. Set Video URI (from drawable)
        String videoPath = "android.resource://" + getPackageName() + "/" + R.raw.videotrain;
        videoView.setVideoURI(Uri.parse(videoPath));

        // 3. Create Play Overlay Programmatically
        LinearLayout playOverlay = new LinearLayout(this);
        playOverlay.setOrientation(LinearLayout.VERTICAL);
        playOverlay.setGravity(Gravity.CENTER);
        playOverlay.setBackgroundColor(Color.parseColor("#80000000")); // Semi-transparent black

        ImageView playIcon = new ImageView(this);
        playIcon.setImageResource(android.R.drawable.ic_media_play);
        playIcon.setColorFilter(getResources().getColor(R.color.paw_primary));
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(150, 150);
        playIcon.setLayoutParams(iconParams);

        TextView playText = new TextView(this);
        playText.setText("Click to Play Tutorial");
        playText.setTextColor(getResources().getColor(R.color.paw_primary));
        playText.setTextSize(16);
        playText.setPadding(0, 20, 0, 0);

        playOverlay.addView(playIcon);
        playOverlay.addView(playText);

        // 4. Add to FrameLayout
        videoFrame.addView(videoView);
        videoFrame.addView(playOverlay);

        // 5. Media Controller
        MediaController mediaController = new MediaController(this);
        mediaController.setAnchorView(videoView);
        videoView.setMediaController(mediaController);

        // 6. Interaction
        playOverlay.setOnClickListener(v -> {
            playOverlay.setVisibility(View.GONE);
            videoView.start();
        });

        videoView.setOnCompletionListener(mp -> playOverlay.setVisibility(View.VISIBLE));
    }

    private void setupExpandableStep(int cardId, int descId, int checkId, int numId) {
        View card = findViewById(cardId);
        View desc = findViewById(descId);
        if (card == null || desc == null) return;
        
        ImageView check = findViewById(checkId);
        TextView num = findViewById(numId);

        card.setOnClickListener(v -> {
            desc.setVisibility(desc.getVisibility() == View.GONE ? View.VISIBLE : View.GONE);
        });

        if (check != null && num != null) {
            card.setOnLongClickListener(v -> {
                if (check.getVisibility() == View.GONE) {
                    check.setVisibility(View.VISIBLE);
                    num.setVisibility(View.GONE);
                    Toast.makeText(this, "Step Completed!", Toast.LENGTH_SHORT).show();
                } else {
                    check.setVisibility(View.GONE);
                    num.setVisibility(View.VISIBLE);
                }
                return true;
            });
        }
    }
}
