package com.yourname.statuskeeper;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.ump.ConsentInformation;
import com.google.android.ump.UserMessagingPlatform;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int PICK_FOLDER = 1;
    private static final String START_PATH =
            "primary:Android/media/com.whatsapp";
    /** Statuses last 24 hours; anything much older is a leftover copy. */
    private static final long MAX_AGE_MS = 48L * 60 * 60 * 1000;

    private final ExecutorService worker = Executors.newFixedThreadPool(3);
    private final LruCache<String, Bitmap> thumbs = new LruCache<String, Bitmap>(16 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };
    private final List<Status> all = new ArrayList<>();
    private final List<Status> shown = new ArrayList<>();

    private boolean videos;
    private GridView grid;
    private LinearLayout empty;
    private TextView photosTab, videosTab, emptyText;
    private GridAdapter adapter;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        videos = state != null && state.getBoolean("videos");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        Ui.fitSystemBars(root);
        int pad = Ui.dp(this, 16);

        TextView title = Ui.text(this, getString(R.string.app_name), 26, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(pad, pad, pad, 0);
        root.addView(title);
        TextView note = Ui.text(this, "Not affiliated with WhatsApp or Meta", 12, Ui.MUTED);
        note.setPadding(pad, 0, pad, pad);
        root.addView(note);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setPadding(pad, 0, pad, pad / 2);
        photosTab = Ui.button(this, "Photos", true);
        videosTab = Ui.button(this, "Videos", false);
        photosTab.setOnClickListener(v -> { videos = false; filter(); });
        videosTab.setOnClickListener(v -> { videos = true; filter(); });
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, -2, 1);
        half.setMargins(0, 0, pad / 2, 0);
        tabs.addView(photosTab, half);
        tabs.addView(videosTab, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(tabs);

        FrameLayout body = new FrameLayout(this);
        grid = new GridView(this);
        grid.setNumColumns(3);
        grid.setHorizontalSpacing(pad / 4);
        grid.setVerticalSpacing(pad / 4);
        grid.setPadding(pad / 2, pad / 2, pad / 2, pad / 2);
        adapter = new GridAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, position, id) -> open(shown.get(position)));
        body.addView(grid, new FrameLayout.LayoutParams(-1, -1));

        empty = new LinearLayout(this);
        empty.setOrientation(LinearLayout.VERTICAL);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(pad * 2, pad, pad * 2, pad);
        emptyText = Ui.text(this, "", 15, Ui.MUTED);
        emptyText.setGravity(Gravity.CENTER);
        emptyText.setPadding(0, 0, 0, pad);
        empty.addView(emptyText);
        TextView choose = Ui.button(this, "Select WhatsApp folder", true);
        choose.setOnClickListener(v -> pickFolder());
        empty.addView(choose);
        body.addView(empty, new FrameLayout.LayoutParams(-1, -1));
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(Gravity.CENTER);
        footer.addView(link("Change folder", v -> pickFolder()));
        footer.addView(link("Privacy", v -> showPrivacy()));
        root.addView(footer);

        setContentView(root);
        Ads.init(this);
    }

    @Override protected void onResume() {
        super.onResume();
        load();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("videos", videos);
    }

    @Override protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    private TextView link(String label, View.OnClickListener click) {
        TextView t = Ui.text(this, label, 13, Ui.GOLD);
        int pad = Ui.dp(this, 14);
        t.setPadding(pad, pad, pad, pad);
        t.setOnClickListener(click);
        return t;
    }

    private void showPrivacy() {
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle("Privacy")
                .setMessage("Your statuses are read and saved only on this phone. They are never "
                        + "uploaded. Ads are provided by Google AdMob, which may collect device "
                        + "identifiers. Only share other people's content with their permission.")
                .setPositiveButton("OK", null);
        ConsentInformation consent = UserMessagingPlatform.getConsentInformation(this);
        if (consent.getPrivacyOptionsRequirementStatus()
                == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED) {
            dialog.setNeutralButton("Ad choices", (d, w) ->
                    UserMessagingPlatform.showPrivacyOptionsForm(this, error -> { }));
        }
        dialog.show();
    }

    private void pickFolder() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        if (Build.VERSION.SDK_INT >= 26) {
            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, DocumentsContract.buildDocumentUri(
                    "com.android.externalstorage.documents", START_PATH));
        }
        try {
            startActivityForResult(intent, PICK_FOLDER);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No folder picker on this phone", Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request != PICK_FOLDER || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri tree = data.getData();
        String picked = DocumentsContract.getTreeDocumentId(tree);
        if (!(picked.endsWith(".Statuses") || picked.contains("Android/media/com.whatsapp"))) {
            Toast.makeText(this, "Please select the com.whatsapp folder inside Android/media", Toast.LENGTH_LONG).show();
            return;
        }
        getContentResolver().takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        getSharedPreferences("app", MODE_PRIVATE).edit().putString("tree", tree.toString()).apply();
        load();
    }

    private void load() {
        SharedPreferences prefs = getSharedPreferences("app", MODE_PRIVATE);
        String saved = prefs.getString("tree", null);
        if (saved == null) {
            all.clear();
            filter();
            return;
        }
        worker.execute(() -> {
            List<Status> found = new ArrayList<>();
            try {
                Uri tree = Uri.parse(saved);
                String top = DocumentsContract.getTreeDocumentId(tree);
                scan(tree, top, top.endsWith(".Statuses"), 0, found);
            } catch (RuntimeException e) {
                // Folder removed or permission withdrawn: show the empty screen.
            }
            found.sort((a, b) -> Long.compare(b.modified, a.modified));
            runOnUiThread(() -> {
                all.clear();
                all.addAll(found);
                filter();
            });
        });
    }

    /** Looks for every .Statuses folder, including the ones used by a second WhatsApp account. */
    private void scan(Uri tree, String folderId, boolean isStatusFolder, int depth, List<Status> found) {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folderId);
        String[] columns = {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED};
        long oldest = System.currentTimeMillis() - MAX_AGE_MS;
        try (Cursor c = getContentResolver().query(children, columns, null, null, null)) {
            while (c != null && c.moveToNext()) {
                String id = c.getString(0);
                String name = c.getString(1);
                String mime = c.getString(2);
                if (name == null || mime == null) continue;
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    boolean wanted = name.equals(".Statuses") || name.equals("Media")
                            || name.equals("accounts") || name.startsWith("WhatsApp")
                            || name.matches("\\d+");
                    if (!isStatusFolder && wanted && depth < 5) {
                        scan(tree, id, name.equals(".Statuses"), depth + 1, found);
                    }
                } else if (isStatusFolder && c.getLong(3) >= oldest
                        && (mime.startsWith("image/") || mime.startsWith("video/"))) {
                    found.add(new Status(DocumentsContract.buildDocumentUriUsingTree(tree, id),
                            name, mime, c.getLong(3)));
                }
            }
        }
    }

    private void filter() {
        shown.clear();
        for (Status s : all) if (s.isVideo() == videos) shown.add(s);
        photosTab.setBackground(Ui.round(this, videos ? Ui.CARD : Ui.GOLD));
        photosTab.setTextColor(videos ? Color.WHITE : Color.BLACK);
        videosTab.setBackground(Ui.round(this, videos ? Ui.GOLD : Ui.CARD));
        videosTab.setTextColor(videos ? Color.BLACK : Color.WHITE);
        adapter.notifyDataSetChanged();
        empty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        emptyText.setText("No new statuses found.\n\n1. Open WhatsApp and view some statuses.\n"
                + "2. Tap the button below and select the folder Android > media > com.whatsapp.\n"
                + "3. Come back here to save them.");
    }

    private void open(Status s) {
        Intent intent = new Intent(this, PreviewActivity.class);
        intent.setData(s.uri);
        intent.putExtra("name", s.name);
        intent.putExtra("mime", s.mime);
        startActivity(intent);
    }

    private Bitmap thumbnail(Status s) {
        try {
            if (s.isVideo()) {
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                try {
                    retriever.setDataSource(this, s.uri);
                    Bitmap frame = retriever.getFrameAtTime();
                    if (frame == null) return null;
                    return Bitmap.createScaledBitmap(frame, 320,
                            Math.max(1, 320 * frame.getHeight() / frame.getWidth()), true);
                } finally {
                    retriever.release();
                }
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = 4;
            try (InputStream in = getContentResolver().openInputStream(s.uri)) {
                return BitmapFactory.decodeStream(in, null, options);
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private class GridAdapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int position) { return shown.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override public View getView(int position, View reuse, ViewGroup parent) {
            ImageView image = reuse != null ? (ImageView) reuse : new ImageView(MainActivity.this) {
                @Override protected void onMeasure(int width, int height) {
                    super.onMeasure(width, width);
                }
            };
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackgroundColor(Ui.CARD);
            Status s = shown.get(position);
            String key = s.uri.toString();
            image.setTag(key);
            image.setContentDescription(s.isVideo() ? "Video status" : "Photo status");
            Bitmap cached = thumbs.get(key);
            image.setImageBitmap(cached);
            if (cached == null) {
                worker.execute(() -> {
                    Bitmap bitmap = thumbnail(s);
                    if (bitmap == null) return;
                    thumbs.put(key, bitmap);
                    runOnUiThread(() -> { if (key.equals(image.getTag())) image.setImageBitmap(bitmap); });
                });
            }
            return image;
        }
    }
}
