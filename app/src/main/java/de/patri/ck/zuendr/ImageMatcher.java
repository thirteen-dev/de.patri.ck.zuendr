package de.patri.ck.zuendr;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;

/**
 * Einfacher, rein lokaler Bildvergleich ohne ML-Modell. Verglichen werden die Farbverteilung
 * der bunten Pixel (unbunte wie Weiss/Grau/Schwarz zaehlen nicht, damit der Hintergrund kaum stoert)
 * und die grobe Hell-Dunkel-Struktur der Bildmitte. Transparente Server-Bilder (PNG) werden vorher
 * auf Weiss gelegt. Das ist eine Naeherung: aehnlich gefaerbte Clipper koennen verwechselt,
 * gleiche bei anderem Licht oder Winkel uebersehen werden. Das Ergebnis ist ein Hinweis, kein Beweis.
 */
public final class ImageMatcher {

    private static final int HUE_BINS = 12;
    private static final int SAT_BINS = 3;
    private static final int CHROMA_BINS = HUE_BINS * SAT_BINS;
    private static final int HIST_PX = 32;
    private static final int GRID = 12;
    /** Anteil des Bildrands, der abgeschnitten wird (Hintergrund). */
    private static final float CROP = 0.1f;
    /** Ab diesem Anteil bunter Pixel zaehlt ein Bild als "farbig". */
    private static final float MIN_CHROMA = 0.03f;
    private static final float LUMA_WEIGHT = 0.2f;

    private ImageMatcher() {}

    public static final class Signature {
        final float[] hist = new float[CHROMA_BINS];
        final float[] luma = new float[GRID * GRID];
        float chroma;
        boolean flat;
    }

    public static Signature of(Bitmap source) {
        // Auf weissen Grund legen (transparente PNGs) und Rand abschneiden
        Bitmap src = Bitmap.createBitmap(source.getWidth(), source.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(src);
        canvas.drawColor(Color.WHITE);
        canvas.drawBitmap(source, 0, 0, null);

        int w = src.getWidth();
        int h = src.getHeight();
        int cx = (int) (w * CROP);
        int cy = (int) (h * CROP);
        Bitmap crop = Bitmap.createBitmap(src, cx, cy, Math.max(1, w - 2 * cx), Math.max(1, h - 2 * cy));

        Signature s = new Signature();

        // ---- Farbhistogramm nur ueber bunte Pixel
        Bitmap big = Bitmap.createScaledBitmap(crop, HIST_PX, HIST_PX, true);
        int[] px = new int[HIST_PX * HIST_PX];
        big.getPixels(px, 0, HIST_PX, 0, 0, HIST_PX, HIST_PX);
        float[] hsv = new float[3];
        float[] raw = new float[CHROMA_BINS];
        int chromatic = 0;
        for (int c : px) {
            Color.colorToHSV(c, hsv);
            if (hsv[1] < 0.2f || hsv[2] < 0.2f) continue;
            int hue = Math.min(HUE_BINS - 1, (int) (hsv[0] / 360f * HUE_BINS));
            int sat = Math.min(SAT_BINS - 1, (int) (hsv[1] * SAT_BINS));
            raw[hue * SAT_BINS + sat] += 1f;
            chromatic++;
        }
        s.chroma = chromatic / (float) px.length;
        if (chromatic > 0) {
            // Benachbarte Farbtoene leicht verschmieren (Licht/Kamera verschiebt Toene minimal)
            for (int hue = 0; hue < HUE_BINS; hue++) {
                for (int sat = 0; sat < SAT_BINS; sat++) {
                    int prev = ((hue + HUE_BINS - 1) % HUE_BINS) * SAT_BINS + sat;
                    int next = ((hue + 1) % HUE_BINS) * SAT_BINS + sat;
                    s.hist[hue * SAT_BINS + sat] = (0.25f * raw[prev] + 0.5f * raw[hue * SAT_BINS + sat] + 0.25f * raw[next]) / chromatic;
                }
            }
        }

        // ---- Hell-Dunkel-Raster, auf Mittelwert 0 / Streuung 1 normiert
        Bitmap small = Bitmap.createScaledBitmap(crop, GRID, GRID, true);
        int[] sp = new int[GRID * GRID];
        small.getPixels(sp, 0, GRID, 0, 0, GRID, GRID);
        double mean = 0;
        for (int i = 0; i < sp.length; i++) {
            int c = sp[i];
            s.luma[i] = 0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c);
            mean += s.luma[i];
        }
        mean /= sp.length;
        double var = 0;
        for (float v : s.luma) var += (v - mean) * (v - mean);
        double std = Math.sqrt(var / sp.length);
        if (std < 1e-3) {
            s.flat = true;
        } else {
            for (int i = 0; i < s.luma.length; i++) s.luma[i] = (float) ((s.luma[i] - mean) / std);
        }
        return s;
    }

    /** 0 (verschieden) bis 1 (praktisch identisch). */
    public static float compare(Signature a, Signature b) {
        boolean aColor = a.chroma >= MIN_CHROMA;
        boolean bColor = b.chroma >= MIN_CHROMA;
        float colorSim;
        if (aColor && bColor) {
            colorSim = 0f;
            for (int i = 0; i < CHROMA_BINS; i++) colorSim += Math.min(a.hist[i], b.hist[i]);
        } else if (!aColor && !bColor) {
            colorSim = 0.5f; // beide praktisch unbunt: Farbe sagt nichts
        } else {
            colorSim = 0.2f;
        }

        float corr = 0f;
        if (!a.flat && !b.flat) {
            float dot = 0f;
            for (int i = 0; i < a.luma.length; i++) dot += a.luma[i] * b.luma[i];
            corr = Math.max(0f, dot / a.luma.length);
        }
        return (1f - LUMA_WEIGHT) * colorSim + LUMA_WEIGHT * corr;
    }
}
