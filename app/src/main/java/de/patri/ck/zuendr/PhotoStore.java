package de.patri.ck.zuendr;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;

import androidx.exifinterface.media.ExifInterface;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Set;
import java.util.UUID;

/**
 * Foto-Ablage im privaten App-Ordner (filesDir/photos). In der DB steht nur der Dateiname.
 * Importierte Bilder werden auf max. 1280 px Kantenlaenge verkleinert, nach EXIF gedreht
 * und als JPEG (Qualitaet 85) gespeichert - eine 12-MP-Kamerafoto-Datei wird so zu ~200-400 KB.
 */
public final class PhotoStore {

    public static final int MAX_SIDE = 1280;
    private static final int JPEG_QUALITY = 85;
    private static final long ORPHAN_MIN_AGE_MS = 24L * 60 * 60 * 1000;

    private PhotoStore() {}

    public static File dir(Context ctx) {
        File d = new File(ctx.getFilesDir(), "photos");
        if (!d.exists()) {
            //noinspection ResultOfMethodCallIgnored
            d.mkdirs();
        }
        return d;
    }

    public static File file(Context ctx, String name) {
        // getName() verhindert, dass ein Dateiname aus der DB aus dem Ordner ausbricht
        return new File(dir(ctx), new File(name).getName());
    }

    /** Liest ein Bild (content:// oder file://), skaliert/dreht es und legt es in der Ablage ab. */
    public static String importFromUri(Context ctx, Uri src) throws IOException {
        ContentResolver cr = ctx.getContentResolver();

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = cr.openInputStream(src)) {
            if (in == null) throw new IOException("Kein Datenstrom");
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("Kein lesbares Bild");
        }

        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) {
            sample *= 2;
        }

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap bmp;
        try (InputStream in = cr.openInputStream(src)) {
            if (in == null) throw new IOException("Kein Datenstrom");
            bmp = BitmapFactory.decodeStream(in, null, opts);
        }
        if (bmp == null) throw new IOException("Bild konnte nicht dekodiert werden");

        int orientation = ExifInterface.ORIENTATION_NORMAL;
        try (InputStream in = cr.openInputStream(src)) {
            if (in != null) {
                orientation = new ExifInterface(in).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            }
        } catch (IOException ignored) {
            // Ohne EXIF-Info einfach ungedreht weiter
        }

        Matrix m = new Matrix();
        applyOrientation(m, orientation);
        int longest = Math.max(bmp.getWidth(), bmp.getHeight());
        if (longest > MAX_SIDE) {
            float s = MAX_SIDE / (float) longest;
            m.postScale(s, s);
        }

        Bitmap out = bmp;
        if (!m.isIdentity()) {
            out = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
            if (out != bmp) bmp.recycle();
        }

        String name = "p_" + UUID.randomUUID().toString().replace("-", "") + ".jpg";
        File target = new File(dir(ctx), name);
        try (FileOutputStream fos = new FileOutputStream(target)) {
            if (!out.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)) {
                throw new IOException("JPEG konnte nicht geschrieben werden");
            }
        } finally {
            out.recycle();
        }
        return name;
    }

    private static void applyOrientation(Matrix m, int orientation) {
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90:
                m.postRotate(90);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                m.postRotate(180);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                m.postRotate(270);
                break;
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                m.postScale(-1, 1);
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                m.postScale(1, -1);
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                m.postRotate(90);
                m.postScale(-1, 1);
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                m.postRotate(-90);
                m.postScale(-1, 1);
                break;
            default:
                break;
        }
    }

    /** Dekodiert verkleinert (fuer Listen/Vorschau); liefert null, wenn die Datei fehlt oder kaputt ist. */
    public static Bitmap decodeScaled(File f, int targetPx) {
        if (!f.exists()) return null;
        BitmapFactory.Options b = new BitmapFactory.Options();
        b.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), b);
        if (b.outWidth <= 0 || b.outHeight <= 0) return null;

        int sample = 1;
        while (b.outWidth / (sample * 2) >= targetPx && b.outHeight / (sample * 2) >= targetPx) {
            sample *= 2;
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
    }

    public static void delete(Context ctx, String name) {
        if (name == null || name.isEmpty()) return;
        //noinspection ResultOfMethodCallIgnored
        file(ctx, name).delete();
    }

    /**
     * Loescht Dateien, die nirgends mehr referenziert werden. Nur Dateien aelter als 24 h,
     * damit ein gerade aufgenommenes, noch nicht gespeichertes Foto nie versehentlich verschwindet.
     */
    public static void cleanOrphans(Context ctx, Set<String> referenced) {
        long cutoff = System.currentTimeMillis() - ORPHAN_MIN_AGE_MS;

        File[] files = dir(ctx).listFiles();
        if (files != null) {
            for (File f : files) {
                if (!referenced.contains(f.getName()) && f.lastModified() < cutoff) {
                    //noinspection ResultOfMethodCallIgnored
                    f.delete();
                }
            }
        }

        File[] temps = new File(ctx.getCacheDir(), "capture").listFiles();
        if (temps != null) {
            for (File f : temps) {
                if (f.lastModified() < cutoff) {
                    //noinspection ResultOfMethodCallIgnored
                    f.delete();
                }
            }
        }
    }
}
