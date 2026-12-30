package uz.antela.app;

import android.content.ContentProvider;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Tanlangan fayl nusxasi: asl fayl keyin o‘zgarsa yoki ruxsati tugasa ham yuborish uzilmaydi. */
public class Picks extends ContentProvider {
    static final String AUTH = "uz.antela.app.picks";
    private static final long MAX = 80L * 1000 * 1000;
    private static final Map<String, String> TYPES = new ConcurrentHashMap<>();
    private static int n = 0;

    private static File dir(Context c) { return new File(c.getCacheDir(), "picks"); }

    static void clean(Context c) {
        File[] a = dir(c).listFiles();
        if (a != null) for (File d : a) {
            File[] b = d.listFiles();
            if (b != null) for (File f : b) f.delete();
            d.delete();
        }
    }

    static Uri copy(Context c, Uri u) {
        ContentResolver r = c.getContentResolver();
        File f = null;
        try {
            String name = "fayl", type = r.getType(u);
            try (Cursor q = r.query(u, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}, null, null, null)) {
                if (q != null && q.moveToFirst()) {
                    if (!q.isNull(0)) name = q.getString(0);
                    if (!q.isNull(1) && q.getLong(1) > MAX) return u;
                }
            }
            name = name.replaceAll("[/\\\\\\x00-\\x1f]", "_");
            if (name.length() > 100) name = name.substring(name.length() - 100);
            if (name.isEmpty() || name.equals(".") || name.equals("..")) name = "fayl";
            String id;
            synchronized (Picks.class) { id = System.currentTimeMillis() + "-" + (++n); }
            File d = new File(dir(c), id);
            if (!d.mkdirs()) return u;
            f = new File(d, name);
            long z = 0;
            try (InputStream i = r.openInputStream(u); OutputStream o = new FileOutputStream(f)) {
                if (i == null) return u;
                byte[] b = new byte[65536];
                for (int k; (k = i.read(b)) > 0; ) {
                    z += k;
                    if (z > MAX) { f.delete(); return u; }
                    o.write(b, 0, k);
                }
            }
            if (type != null) TYPES.put(id, type);
            return new Uri.Builder().scheme("content").authority(AUTH).appendPath(id).appendPath(name).build();
        } catch (IOException | RuntimeException e) {
            if (f != null) f.delete();
            return u;
        }
    }

    private File file(Uri u) throws FileNotFoundException {
        java.util.List<String> p = u.getPathSegments();
        if (p.size() != 2) throw new FileNotFoundException();
        try {
            File base = dir(getContext()).getCanonicalFile(), f = new File(new File(base, p.get(0)), p.get(1)).getCanonicalFile();
            if (!f.getPath().startsWith(base.getPath() + File.separator) || !f.isFile()) throw new FileNotFoundException();
            return f;
        } catch (IOException e) { throw new FileNotFoundException(); }
    }

    @Override
    public boolean onCreate() { return true; }

    @Override
    public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
        return ParcelFileDescriptor.open(file(u), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri u) {
        java.util.List<String> p = u.getPathSegments();
        String t = p.isEmpty() ? null : TYPES.get(p.get(0));
        return t == null ? "application/octet-stream" : t;
    }

    @Override
    public Cursor query(Uri u, String[] cols, String s, String[] a, String o) {
        File f;
        try { f = file(u); } catch (FileNotFoundException e) { return null; }
        if (cols == null) cols = new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        Object[] v = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) v[i] = f.getName();
            else if (OpenableColumns.SIZE.equals(cols[i])) v[i] = f.length();
            else if ("last_modified".equals(cols[i])) v[i] = f.lastModified();
            else if ("mime_type".equals(cols[i])) v[i] = getType(u);
        }
        MatrixCursor m = new MatrixCursor(cols, 1);
        m.addRow(v);
        return m;
    }

    @Override
    public Uri insert(Uri u, ContentValues v) { return null; }

    @Override
    public int delete(Uri u, String s, String[] a) { return 0; }

    @Override
    public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
