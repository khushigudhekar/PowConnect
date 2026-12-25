package com.namah.chat;

import android.app.DownloadManager;
import android.content.Context;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.MediaController;
import android.widget.ProgressBar;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.namah.pawconnect.R;

public class MediaViewerActivity extends AppCompatActivity {

    private ImageView ivFullMedia;
    private VideoView vvFullMedia;
    private ProgressBar progressBar;
    private String mediaUrl, mediaType;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_media_viewer);

        EdgeToEdge.enable(this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );

        ivFullMedia = findViewById(R.id.ivFullMedia);
        vvFullMedia = findViewById(R.id.vvFullMedia);
        progressBar = findViewById(R.id.progressBar);
        ImageButton btnBack = findViewById(R.id.btnBack);
        ImageButton btnDownload = findViewById(R.id.btnDownload);

        mediaUrl = getIntent().getStringExtra("mediaUrl");
        mediaType = getIntent().getStringExtra("mediaType");

        if (mediaUrl == null) {
            finish();
            return;
        }

        if ("image".equals(mediaType)) {
            ivFullMedia.setVisibility(View.VISIBLE);
            Glide.with(this).load(mediaUrl).into(ivFullMedia);
        } else if ("video".equals(mediaType)) {
            vvFullMedia.setVisibility(View.VISIBLE);
            progressBar.setVisibility(View.VISIBLE);
            
            vvFullMedia.setVideoPath(mediaUrl);
            MediaController mediaController = new MediaController(this);
            mediaController.setAnchorView(vvFullMedia);
            vvFullMedia.setMediaController(mediaController);
            
            vvFullMedia.setOnPreparedListener(mp -> {
                progressBar.setVisibility(View.GONE);
                vvFullMedia.start();
            });
            
            vvFullMedia.setOnErrorListener((mp, what, extra) -> {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(this, "Error playing video", Toast.LENGTH_SHORT).show();
                return false;
            });
        }

        btnBack.setOnClickListener(v -> finish());
        
        btnDownload.setOnClickListener(v -> downloadMedia());
    }

    private void downloadMedia() {
        DownloadManager.Request request = new DownloadManager.Request(Uri.parse(mediaUrl));
        request.setTitle("PawConnect Media");
        request.setDescription("Downloading file...");
        request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        
        String fileName = System.currentTimeMillis() + ("image".equals(mediaType) ? ".jpg" : ".mp4");
        request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);

        DownloadManager manager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        if (manager != null) {
            manager.enqueue(request);
            Toast.makeText(this, "Download started...", Toast.LENGTH_SHORT).show();
        }
    }
}
