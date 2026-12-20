package com.zero.qqmod;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/** 只读暴露极短的选图中转文件，访问权限由一次性 URI 授权限制。 */
public class PickImageProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode)
            throws FileNotFoundException {
        if (getContext() == null || uri == null || uri.getLastPathSegment() == null)
            throw new FileNotFoundException("uri");
        try {
            File dir = new File(getContext().getCacheDir(), "pick").getCanonicalFile();
            File target = new File(dir, uri.getLastPathSegment()).getCanonicalFile();
            String prefix = dir.getPath() + File.separator;
            if (!target.getPath().startsWith(prefix) || !target.isFile())
                throw new FileNotFoundException("file");
            return ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY);
        } catch (FileNotFoundException e) {
            throw e;
        } catch (Throwable e) {
            throw new FileNotFoundException(String.valueOf(e.getMessage()));
        }
    }

    @Override public String getType(Uri uri) { return "image/jpeg"; }
    @Override public Cursor query(Uri uri, String[] projection, String selection,
                                 String[] selectionArgs, String sortOrder) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection,
                               String[] selectionArgs) { return 0; }
}
