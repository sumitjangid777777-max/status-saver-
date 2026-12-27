package com.yourname.statuskeeper;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.io.IOException;
import java.io.InputStream;

public class PreviewActivity extends Activity {
    private Status status;
    private TextView saveButton;
    private VideoView video;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Uri uri = getIntent().getData();
        String name = getIntent().getStringExtra("name");
        String mime = getIntent().getStringExtra("mime");
        if (uri == null || name == null || mime == null) {
            finish();
            return;
        }
        status = new Status(uri, name, mime, 0);
        int pad = Ui.dp(this, 16);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        Ui.fitSystemBars(root);

        FrameLayout media = new FrameLayout(this);
        if (status.isVideo()) {
            video = new VideoView(this);
            video.setVideoURI(uri);
            MediaController controls = new MediaController(this);
            controls.setAnchorView(video);
            video.setMediaController(controls);
            video.setOnPreparedListener(player -> video.start());
            media.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        } else {
            ImageView image = new ImageView(this);
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                image.setImageBitmap(BitmapFactory.decodeStream(in));
            } catch (IOException | RuntimeException e) {
                Toast.makeText(this, "This status has expired", Toast.LENGTH_SHORT).show();
                finish();
                return;
            }
            media.addView(image, new FrameLayout.LayoutParams(-1, -1));
        }
        root.addView(media, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout actions = new LinearLayout(this);
        actions.setPadding(pad, pad, pad, pad);
        saveButton = Ui.button(this, "Save", true);
        saveButton.setOnClickListener(v -> save());
        TextView share = Ui.button(this, "Share", false);
        share.setOnClickListener(v -> share());
        LinearLayout.LayoutParams first = new LinearLayout.LayoutParams(0, -2, 1);
        first.setMargins(0, 0, pad / 2, 0);
        actions.addView(saveButton, first);
        actions.addView(share, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(actions);

        setContentView(root);
    }

    @Override protected void onPause() {
        if (video != null) video.pause();
        super.onPause();
    }

    private void save() {
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1);
            return;
        }
        saveButton.setEnabled(false);
        saveButton.setText("Saving...");
        new Thread(() -> {
            boolean saved = false;
            boolean failed = false;
            try {
                saved = Saver.save(getApplicationContext(), status);
            } catch (IOException | RuntimeException e) {
                failed = true;
            }
            boolean isNew = saved, error = failed;
            runOnUiThread(() -> {
                saveButton.setEnabled(true);
                saveButton.setText(error ? "Save" : "Saved");
                Toast.makeText(this, error ? "Could not save" : isNew ? "Saved to your gallery"
                        : "Already saved", Toast.LENGTH_SHORT).show();
                if (isNew) Ads.onSaved(this);
            });
        }).start();
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) save();
    }

    private void share() {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType(status.mime);
        send.putExtra(Intent.EXTRA_STREAM, status.uri);
        send.setClipData(ClipData.newRawUri(status.name, status.uri));
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(send, "Share status"));
    }
}
