package com.zero.qqmod;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** 系统图片选择器的透明代理；把压缩后的示例图同步回 QQ 进程配置。 */
public final class ArkTemplateImageActivity extends Activity {
    private static final int PICK_IMAGE = 12032;
    private String key;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Cfg.init(this);
        key = getIntent().getStringExtra("key");
        if (state == null) {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.setType("image/*");
            startActivityForResult(pick, PICK_IMAGE);
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_IMAGE) return;
        if (resultCode == RESULT_OK && data != null && data.getData() != null
                && key != null && key.length() > 0) {
            try {
                Cfg.setValue(key, readImage(data.getData()));
                Toast.makeText(this, "示例图已选择", Toast.LENGTH_SHORT).show();
            } catch (Throwable error) {
                Toast.makeText(this, "图片读取失败", Toast.LENGTH_SHORT).show();
            }
        }
        finish();
    }

    private String readImage(Uri uri) throws Exception {
        InputStream stream = getContentResolver().openInputStream(uri);
        Bitmap source;
        try { source = BitmapFactory.decodeStream(stream); }
        finally { if (stream != null) stream.close(); }
        if (source == null) throw new IllegalArgumentException("not an image");
        int max = 1000;
        float scale = Math.min(1f, max / (float) Math.max(source.getWidth(), source.getHeight()));
        Bitmap output = scale < 1f ? Bitmap.createScaledBitmap(source,
                Math.max(1, Math.round(source.getWidth() * scale)),
                Math.max(1, Math.round(source.getHeight() * scale)), true) : source;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        output.compress(Bitmap.CompressFormat.JPEG, 88, bytes);
        if (output != source) output.recycle();
        source.recycle();
        return Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP);
    }
}
