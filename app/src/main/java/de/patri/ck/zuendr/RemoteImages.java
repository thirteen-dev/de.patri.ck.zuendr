package de.patri.ck.zuendr;

import android.content.Context;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Laedt Bilder vom Server und legt sie im Cache-Ordner ab (cache/remote/sets|items/name.png). */
public final class RemoteImages {

    /** Basis-URL der Bilder. Aufbau: BASE + kind + "/" + name + ".png". */
    public static final String BASE = "https://pfaucms.bplaced.net/repo/img/clipper/";
    public static final String KIND_SETS = "sets";
    public static final String KIND_ITEMS = "items";

    private static final Set<String> FAILED = Collections.synchronizedSet(new HashSet<>());

    private RemoteImages() {}

    public static File cached(Context ctx, String kind, String name) {
        File dir = new File(new File(ctx.getCacheDir(), "remote"), kind);
        return new File(dir, new File(name).getName() + ".png");
    }

    /** Liefert die lokale Datei, laedt sie bei Bedarf herunter. null, wenn es nicht klappt. */
    public static File ensure(Context ctx, String kind, String name) {
        if (name == null || name.isEmpty()) return null;
        File f = cached(ctx, kind, name);
        if (f.exists() && f.length() > 0) return f;

        String key = kind + "/" + name;
        if (FAILED.contains(key)) return null;

        File dir = f.getParentFile();
        if (dir != null && !dir.exists() && !dir.mkdirs()) return null;
        File tmp = new File(dir, f.getName() + ".part");
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(BASE + kind + "/" + Uri.encode(name) + ".png").openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(20000);
            c.setRequestProperty("User-Agent", "Zuendr");
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[16 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            if (tmp.length() == 0 || !tmp.renameTo(f)) throw new IOException("leer");
            return f;
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            FAILED.add(key); // bis zum naechsten Aktualisieren nicht erneut versuchen
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Vergessen, welche Downloads fehlgeschlagen sind (beim manuellen Aktualisieren). */
    public static void resetFailures() {
        FAILED.clear();
    }
}
