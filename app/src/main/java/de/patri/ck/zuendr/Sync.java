package de.patri.ck.zuendr;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Holt Sets und Eintraege als JSON vom Server und ersetzt damit den lokalen Cache. */
public final class Sync {

    public static final String API = "https://pfaucms.bplaced.net/api/clipper/";

    public interface Callback {
        /** Auf dem Main-Thread. */
        void done(boolean ok, String message);
    }

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Sync() {}

    public static void run(Context ctx, Callback cb) {
        final Context app = ctx.getApplicationContext();
        EXEC.execute(() -> {
            boolean ok;
            String msg;
            try {
                JSONArray sets = fetch(API + "sets/");
                JSONArray items = fetch(API + "items/");

                SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                List<LighterCollection> cs = new ArrayList<>();
                for (int i = 0; i < sets.length(); i++) {
                    JSONObject o = sets.getJSONObject(i);
                    LighterCollection c = new LighterCollection();
                    c.id = o.optLong("_id");
                    c.name = o.optString("name", "");
                    c.image = o.optString("image", "");
                    c.anzItems = o.optInt("anz_items", 4);
                    c.own = o.optInt("own", 1) != 0;
                    c.tags = o.optString("tags", "");
                    c.datum = date(df, o.optString("datum", ""));
                    cs.add(c);
                }
                List<Lighter> ls = new ArrayList<>();
                for (int i = 0; i < items.length(); i++) {
                    JSONObject o = items.getJSONObject(i);
                    Lighter l = new Lighter();
                    l.id = o.optLong("_id");
                    l.setId = o.optLong("set_id");
                    l.name = o.optString("name", "");
                    l.image = o.optString("image", "");
                    l.own = o.optInt("own", 1) != 0;
                    l.farbe = o.optString("farbe", "");
                    l.cap = o.optString("cap", "");
                    l.redpin = o.optInt("pin", 0) != 0;
                    l.datum = date(df, o.optString("datum", ""));
                    ls.add(l);
                }

                new ZuendrDB(app).replaceAll(cs, ls);
                RemoteImages.resetFailures();
                ok = true;
                msg = app.getString(R.string.sync_ok, ls.size(), cs.size());
            } catch (IOException | JSONException | RuntimeException e) {
                ok = false;
                msg = app.getString(R.string.sync_error, String.valueOf(e.getMessage()));
            }
            final boolean fOk = ok;
            final String fMsg = msg;
            MAIN.post(() -> cb.done(fOk, fMsg));
        });
    }

    private static long date(SimpleDateFormat df, String s) {
        try {
            java.util.Date d = df.parse(s);
            return d == null ? 0 : d.getTime();
        } catch (ParseException e) {
            return 0;
        }
    }

    /** Liest {"clipper":[...]} und liefert das Array. Wirft bei allem, was nicht danach aussieht. */
    private static JSONArray fetch(String url) throws IOException, JSONException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(10000);
            c.setReadTimeout(20000);
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("User-Agent", "Zuendr");
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[16 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            return new JSONObject(out.toString(StandardCharsets.UTF_8.name())).getJSONArray("clipper");
        } finally {
            c.disconnect();
        }
    }
}
