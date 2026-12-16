package com.suishouhk.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;

/** 只给系统安装器临时读取更新包的 ContentProvider */
public class UpdateApkProvider extends ContentProvider {

    public static final String AUTHORITY = "com.suishouhk.app.update";
    public static final Uri APK_URI = Uri.parse("content://" + AUTHORITY + "/apk");

    public static File apkFile(Context c) {
        File dir = new File(c.getFilesDir(), "update");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "suishouhk-update.apk");
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public String getType(Uri uri) {
        return "application/vnd.android.package-archive";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws java.io.FileNotFoundException {
        File f = apkFile(getContext());
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }
}
