package de.patri.ck.zuendr;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Minimaler Bild-Lader: holt/dekodiert im Hintergrund, cached im Speicher und setzt das Bitmap nur,
 * wenn der ImageView in der Zwischenzeit nicht (z.B. durch Recycling) fuer ein anderes Bild
 * angefordert wurde. Ohne Bild erscheint die Flamme als Platzhalter.
 * Quellen: lokale Fotos (PhotoStore) und Server-Bilder (RemoteImages).
 */
public final class ImageLoader {

    private interface Source {
        /** Darf blockieren (Download). */
        File get(Context app);
    }

    private static final ExecutorService EXEC = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> CACHE =
            new LruCache<String, Bitmap>(12 * 1024 * 1024) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount();
                }
            };

    private ImageLoader() {}

    /** Lokales Foto aus dem App-Ordner (PhotoStore). */
    public static void load(ImageView iv, String fileName, int targetPx) {
        start(iv, "L:" + fileName, fileName, targetPx, false, app -> PhotoStore.file(app, fileName));
    }

    /** Server-Bild (RemoteImages.KIND_SETS oder KIND_ITEMS). */
    public static void loadRemote(ImageView iv, String kind, String name, int targetPx) {
        start(iv, kind + ":" + name, name, targetPx, true, app -> RemoteImages.ensure(app, kind, name));
    }

    private static void start(ImageView iv, String id, String name, int targetPx, boolean fit, Source src) {
        if (name == null || name.isEmpty()) {
            iv.setTag(null);
            showPlaceholder(iv);
            return;
        }

        String key = id + "@" + targetPx;
        iv.setTag(key);

        Bitmap cached = CACHE.get(key);
        if (cached != null) {
            show(iv, cached, fit);
            return;
        }

        showPlaceholder(iv);
        Context app = iv.getContext().getApplicationContext();
        EXEC.execute(() -> {
            File f = src.get(app);
            if (f == null) return;
            Bitmap b = PhotoStore.decodeScaled(f, targetPx);
            if (b == null) return;
            CACHE.put(key, b);
            MAIN.post(() -> {
                if (key.equals(iv.getTag())) show(iv, b, fit);
            });
        });
    }

    private static void show(ImageView iv, Bitmap b, boolean fit) {
        iv.setScaleType(fit ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
        iv.setImageBitmap(b);
    }

    private static void showPlaceholder(ImageView iv) {
        iv.setScaleType(ImageView.ScaleType.CENTER);
        iv.setImageResource(R.drawable.ic_flame);
    }
}
