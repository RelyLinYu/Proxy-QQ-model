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

/** 只负责承接系统图片选择器；选完即保存并关闭。 */
public final class RepeatIconActivity extends Activity {
    private static final int PICK_IMAGE = 12031;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Cfg.init(this);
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
        if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                String encoded = readSquareIcon(data.getData());
                Cfg.setValue("repeat_icon_b64", encoded);
                Toast.makeText(this, "复读图标已更新", Toast.LENGTH_SHORT).show();
            } catch (Throwable t) {
                Toast.makeText(this, "图片读取失败", Toast.LENGTH_SHORT).show();
            }
        }
        finish();
    }

    private String readSquareIcon(Uri uri) throws Exception {
        InputStream stream = getContentResolver().openInputStream(uri);
        Bitmap source;
        try {
            source = BitmapFactory.decodeStream(stream);
        } finally {
            if (stream != null) stream.close();
        }
        if (source == null) throw new IllegalArgumentException("not an image");
        int edge = Math.min(source.getWidth(), source.getHeight());
        int left = (source.getWidth() - edge) / 2;
        int top = (source.getHeight() - edge) / 2;
        Bitmap square = Bitmap.createBitmap(source, left, top, edge, edge);
        Bitmap scaled = Bitmap.createScaledBitmap(square, 128, 128, true);
        Bitmap circle = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(circle);
        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new android.graphics.BitmapShader(scaled,
                android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP));
        canvas.drawCircle(64f, 64f, 64f, paint);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        circle.compress(Bitmap.CompressFormat.PNG, 100, out);
        if (square != source) square.recycle();
        if (scaled != square) scaled.recycle();
        circle.recycle();
        source.recycle();
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
    }
}
