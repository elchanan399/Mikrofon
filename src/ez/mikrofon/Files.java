package ez.mikrofon;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;
/** Hands out one recording at a time, read only, to the app the user chose to share with. */
public final class Files extends ContentProvider {
    static Uri uri(String f) { return Uri.parse("content://ez.mikrofon.files/" + f); } static String mime(String f) { return f.endsWith(".wav") ? "audio/x-wav" : "audio/mp4"; }
    File file(Uri u) throws FileNotFoundException { String n = u.getLastPathSegment(); if (n == null || !n.matches("rec_\\d+_\\d+(_h)?\\.(m4a|wav)")) throw new FileNotFoundException(); return new File(new File(getContext().getFilesDir(), "rec"), n); }
    @Override public boolean onCreate() { return true; } @Override public String getType(Uri u) { return mime("" + u.getLastPathSegment()); }
    @Override public ParcelFileDescriptor openFile(Uri u, String m) throws FileNotFoundException { return ParcelFileDescriptor.open(file(u), ParcelFileDescriptor.MODE_READ_ONLY); }
    @Override public Cursor query(Uri u, String[] pr, String s, String[] a, String o) { if (pr == null) pr = new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}; MatrixCursor c = new MatrixCursor(pr); try { File f = file(u); Object[] r = new Object[pr.length]; for (int i = 0; i < pr.length; i++) r[i] = OpenableColumns.DISPLAY_NAME.equals(pr[i]) ? "mikrofon" + f.getName().substring(f.getName().lastIndexOf('.')) : OpenableColumns.SIZE.equals(pr[i]) ? (Object) f.length() : null; c.addRow(r); } catch (FileNotFoundException x) { } return c; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; } @Override public int delete(Uri u, String s, String[] a) { return 0; } @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
