package com.bacem.launcher;

import android.app.Activity;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Size;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** v4.55: Cemba's own photo picker. The box has no system photo picker
 *  (ACTION_OPEN_DOCUMENT finds nothing to open, so long-pressing the
 *  profile picture just said "No photo picker on this box"), so the
 *  picker lives here: the box's own photos from MediaStore, newest
 *  first, remote-navigable. OK picks one and it becomes the current
 *  profile's picture. v4.56: the photo permission is READ_MEDIA_IMAGES
 *  on Android 13+ but READ_EXTERNAL_STORAGE on older boxes (N5 Max /
 *  X96mini) -- READ_MEDIA_IMAGES does not exist there, so no popup
 *  ever appears and Settings shows no "Photos and videos" entry.
 *  photoPerm() picks the right one for the box. Thumbnails load lazily
 *  in the background so the grid never blocks the remote. Back cancels. */
public class AvatarPickerActivity extends Activity {
    static final int REQ_PHOTOS = 2001;
    static final int MAX_PHOTOS = 60;

    static String photoPerm() {
        return android.os.Build.VERSION.SDK_INT >= 33
            ? android.Manifest.permission.READ_MEDIA_IMAGES
            : android.Manifest.permission.READ_EXTERNAL_STORAGE;
    }
    List<Uri> photos = new ArrayList<Uri>();
    Map<Integer, Bitmap> thumbs = new ConcurrentHashMap<Integer, Bitmap>();
    Set<Integer> loading = ConcurrentHashMap.newKeySet();
    ExecutorService thumbPool = Executors.newFixedThreadPool(3);
    GridView grid;
    TextView emptyTv;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF141414);
        root.setPadding(48, 32, 48, 32);
        TextView title = new TextView(this);
        title.setText("Choose a photo");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(26);
        root.addView(title);
        TextView hint = new TextView(this);
        hint.setText("Pick a photo from this box for the profile picture. Back cancels.");
        hint.setTextColor(0xFFBBBBBB);
        hint.setTextSize(16);
        root.addView(hint);
        emptyTv = new TextView(this);
        emptyTv.setText("No photos found on this box.");
        emptyTv.setTextColor(0xFFFFFFFF);
        emptyTv.setTextSize(18);
        emptyTv.setGravity(Gravity.CENTER);
        emptyTv.setVisibility(View.GONE);
        grid = new GridView(this);
        grid.setNumColumns(4);
        grid.setHorizontalSpacing(16);
        grid.setVerticalSpacing(16);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, -1);
        gp.topMargin = 24;
        root.addView(grid, gp);
        root.addView(emptyTv, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= photos.size()) return;
                Intent r = new Intent();
                r.setData(photos.get(position));
                setResult(RESULT_OK, r);
                finish();
            }
        });
        if (checkSelfPermission(photoPerm()) == PackageManager.PERMISSION_GRANTED) {
            loadPhotos();
        } else {
            requestPermissions(new String[]{ photoPerm() }, REQ_PHOTOS);
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_PHOTOS && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            loadPhotos();
        } else {
            Toast.makeText(this, "Allow photo access to pick a picture", Toast.LENGTH_LONG).show();
            finish();
        }
    }

    void loadPhotos() {
        photos.clear();
        try {
            String[] proj = { MediaStore.Images.Media._ID };
            Cursor c = getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, proj, null, null, MediaStore.Images.Media.DATE_ADDED + " DESC");
            if (c != null) {
                try {
                    int idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID);
                    while (c.moveToNext() && photos.size() < MAX_PHOTOS) {
                        long id = c.getLong(idCol);
                        photos.add(ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id));
                    }
                } finally { c.close(); }
            }
        } catch (Exception e) { /* leave empty */ }
        if (photos.isEmpty()) {
            emptyTv.setVisibility(View.VISIBLE);
            grid.setVisibility(View.GONE);
        } else {
            grid.setAdapter(new ThumbAdapter());
        }
    }

    class ThumbAdapter extends BaseAdapter {
        @Override public int getCount() { return photos.size(); }
        @Override public Object getItem(int p) { return photos.get(p); }
        @Override public long getItemId(int p) { return p; }
        @Override public View getView(final int position, View convertView, ViewGroup parent) {
            ImageView iv;
            if (convertView instanceof ImageView) iv = (ImageView) convertView;
            else {
                iv = new ImageView(AvatarPickerActivity.this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setLayoutParams(new GridView.LayoutParams(320, 200));
                iv.setFocusable(true);
            }
            iv.setTag(position);
            // v1.1: the photo is focused (orange border) but OK does nothing
            // on the Xiaomi -- the GridView's OnItemClickListener never
            // fires when the item views themselves are focusable (the
            // focused ImageView eats the DPAD_CENTER key). Fix: give each
            // photo its own OnClickListener -- a focusable view with a
            // click listener fires on OK on Android TV. The GridView's
            // OnItemClickListener stays as a fallback.
            iv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (position < 0 || position >= photos.size()) return;
                    Intent r = new Intent();
                    r.setData(photos.get(position));
                    setResult(RESULT_OK, r);
                    finish();
                }
            });
            Bitmap bm = thumbs.get(position);
            if (bm != null) {
                iv.setImageBitmap(bm);
            } else {
                iv.setImageResource(R.drawable.tile_default);
                if (loading.add(position) && !thumbPool.isShutdown()) {
                    final Uri uri = photos.get(position);
                    thumbPool.execute(new Runnable() {
                        @Override public void run() {
                            try {
                                if (isFinishing() || isDestroyed()) return;
                                Bitmap t;
                                if (android.os.Build.VERSION.SDK_INT >= 29) {
                                    t = getContentResolver().loadThumbnail(uri, new Size(320, 200), null);
                                } else {
                                    // loadThumbnail does not exist below Android 10 -- it
                                    // throws NoSuchMethodError (an Error, not an Exception,
                                    // so the old catch never caught it) and that killed
                                    // the whole app after Allow on the N5 Max / X96mini.
                                    long id = ContentUris.parseId(uri);
                                    t = android.provider.MediaStore.Images.Thumbnails.getThumbnail(getContentResolver(), id, android.provider.MediaStore.Images.Thumbnails.MINI_KIND, null);
                                }
                                if (t == null) return;
                                if (isFinishing() || isDestroyed()) { t.recycle(); return; }
                                Bitmap prev = thumbs.put(position, t);
                                if (prev != null && prev != t) prev.recycle();
                                runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        if (isFinishing() || isDestroyed()) return;
                                        View v = grid.findViewWithTag(position);
                                        Bitmap cur = thumbs.get(position);
                                        if (v instanceof ImageView && cur != null && !cur.isRecycled()) {
                                            ((ImageView) v).setImageBitmap(cur);
                                        }
                                    }
                                });
                            } catch (Throwable e) { /* leave placeholder -- never kill the app */ }
                        }
                    });
                }
            }
            iv.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean has) {
                    v.setBackgroundColor(has ? 0xFFFF9800 : 0x00000000);
                    v.setPadding(has ? 6 : 0, has ? 6 : 0, has ? 6 : 0, has ? 6 : 0);
                }
            });
            return iv;
        }
    }

    @Override protected void onDestroy() {
        thumbPool.shutdownNow();
        for (Bitmap bm : thumbs.values()) {
            if (bm != null && !bm.isRecycled()) bm.recycle();
        }
        thumbs.clear();
        loading.clear();
        super.onDestroy();
    }
}
