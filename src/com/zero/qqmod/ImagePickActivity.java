package com.zero.qqmod;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** 独立系统选图页：直接接收系统相册结果，不依赖 QQ Activity 回调。 */
public class ImagePickActivity extends Activity {
    private static final int REQUEST_PICK = 0x6B22;
    private String token = "";
    private String key = "";
    private boolean launched;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Intent source = getIntent();
        token = source == null ? "" : source.getStringExtra("token");
        key = source == null ? "" : source.getStringExtra("key");
        if (token == null || token.length() == 0) {
            finish();
            return;
        }
        if (state == null && !launched) {
            launched = true;
            launchPicker();
        }
    }

    private void launchPicker() {
        Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        pick.setType("image/*");
        pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(pick, REQUEST_PICK);
        } catch (Throwable first) {
            try {
                Intent legacy = new Intent(Intent.ACTION_PICK,
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                legacy.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivityForResult(legacy, REQUEST_PICK);
            } catch (Throwable second) {
                publish(false, null);
            }
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != REQUEST_PICK) return;
        Uri uri = result == RESULT_OK && data != null ? data.getData() : null;
        if (uri == null && data != null && data.getClipData() != null
                && data.getClipData().getItemCount() > 0)
            uri = data.getClipData().getItemAt(0).getUri();
        if (uri == null) {
            publish(false, null);
            return;
        }
        final Uri selected = uri;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    byte[] jpeg = compress(selected);
                    File dir = new File(getCacheDir(), "pick");
                    if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("mkdir");
                    String safe = key == null ? "" : key.replaceAll("[^A-Za-z0-9._-]", "_");
                    if (safe.length() == 0) safe = "pick_" + System.currentTimeMillis();
                    File target = new File(dir, safe + ".jpg");
                    File temp = new File(dir, safe + ".tmp");
                    FileOutputStream out = new FileOutputStream(temp);
                    try { out.write(jpeg); } finally { out.close(); }
                    if (target.exists()) target.delete();
                    if (!temp.renameTo(target)) throw new IllegalStateException("rename");
                    Uri shared = new Uri.Builder().scheme("content")
                            .authority("com.zero.qqmod.pickfiles")
                            .appendPath(target.getName()).build();
                    grantUriPermission("com.tencent.mobileqq", shared,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    publish(true, shared.toString());
                } catch (Throwable error) {
                    publish(false, null);
                }
            }
        }, "Proxy-ImagePick").start();
    }

    private byte[] compress(Uri uri) throws Exception {
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) throw new IllegalArgumentException("input null");
        ByteArrayOutputStream rawOut = new ByteArrayOutputStream();
        try {
            byte[] buffer = new byte[16384];
            int n;
            while ((n = in.read(buffer)) > 0) rawOut.write(buffer, 0, n);
        } finally { in.close(); }
        byte[] raw = rawOut.toByteArray();
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(raw, 0, raw.length, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0)
            throw new IllegalArgumentException("decode bounds");
        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        Bitmap bitmap = BitmapFactory.decodeByteArray(raw, 0, raw.length, options);
        if (bitmap == null) throw new IllegalArgumentException("decode");
        float scale = Math.min(1f, 1200f / Math.max(bitmap.getWidth(), bitmap.getHeight()));
        Bitmap out = scale < 1f ? Bitmap.createScaledBitmap(bitmap,
                Math.max(1, Math.round(bitmap.getWidth() * scale)),
                Math.max(1, Math.round(bitmap.getHeight() * scale)), true) : bitmap;
        if (out != bitmap) bitmap.recycle();
        try {
            ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
            if (!out.compress(Bitmap.CompressFormat.JPEG, 90, jpeg))
                throw new IllegalStateException("compress");
            return jpeg.toByteArray();
        } finally { out.recycle(); }
    }

    private void publish(boolean ok, String uri) {
        Intent result = new Intent(ImagePickBridge.ACTION_RESULT)
                .setPackage("com.tencent.mobileqq")
                .putExtra("token", token)
                .putExtra("ok", ok);
        if (uri != null) result.putExtra("uri", uri);
        sendBroadcast(result);
        runOnUiThread(new Runnable() { @Override public void run() { finish(); } });
    }
}
