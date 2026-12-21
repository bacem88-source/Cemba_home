package com.bacem.launcher;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;

/** Non-exported provider that serves only the downloaded update APK to the
 *  system package installer via temporary FLAG_GRANT_READ_URI_PERMISSION.
 *  Keeps ArtProvider isolated to public TV Home channel artwork. */
public class UpdateProvider extends ContentProvider {
    public static final String AUTHORITY = "com.bacem.launcher.update";

    @Override public boolean onCreate() { return true; }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (uri == null || !"update.apk".equals(uri.getLastPathSegment())) {
            throw new FileNotFoundException("unknown update uri: " + uri);
        }
        File f = new File(getContext().getFilesDir(), "update.apk");
        if (!f.exists()) throw new FileNotFoundException("update.apk missing");
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public String getType(Uri uri) {
        if (uri != null && "update.apk".equals(uri.getLastPathSegment())) {
            return "application/vnd.android.package-archive";
        }
        return null;
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
