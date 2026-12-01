package de.patri.ck.zuendr;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Schreibzugriff auf den Server: neuer Clipper oder neue Collection per POST (multipart) an
 * server/_api/clipper/add/index.php. Der Token muss mit API_TOKEN im PHP-Skript uebereinstimmen.
 * Hinweis: Der Token steckt in der APK und ist damit nur ein einfacher Schutz gegen Fremdzugriffe.
 */
public final class Api {

    public static final String ADD_URL = Sync.API + "add/";
    public static final String TOKEN = "************";

    public interface Callback {
        /** Auf dem Main-Thread. */
        void done(boolean ok, String message);
    }

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Api() {}

    /** fields: type=item|set plus die jeweiligen Felder; image darf null sein. */
    public static void add(Map<String, String> fields, File image, Callback cb) {
        EXEC.execute(() -> {
            boolean ok = false;
            String msg;
            try {
                msg = post(fields, image);
                ok = true;
            } catch (IOException e) {
                msg = String.valueOf(e.getMessage());
            }
            final boolean fOk = ok;
            final String fMsg = msg;
            MAIN.post(() -> cb.done(fOk, fMsg));
        });
    }

    private static String post(Map<String, String> fields, File image) throws IOException {
        String boundary = "----zuendr" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream body = new ByteArrayOutputStream();

        text(body, boundary, "token", TOKEN);
        for (Map.Entry<String, String> e : fields.entrySet()) text(body, boundary, e.getKey(), e.getValue());
        if (image != null && image.exists()) {
            body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"image\"; filename=\"foto.jpg\"\r\n"
                    + "Content-Type: image/jpeg\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            try (InputStream in = new FileInputStream(image)) {
                byte[] buf = new byte[16 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) body.write(buf, 0, n);
            }
            body.write("\r\n".getBytes(StandardCharsets.UTF_8));
        }
        body.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        byte[] data = body.toByteArray();

        HttpURLConnection c = (HttpURLConnection) new URL(ADD_URL).openConnection();
        try {
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setConnectTimeout(10000);
            c.setReadTimeout(30000);
            c.setRequestProperty("User-Agent", "Zuendr");
            c.setRequestProperty("X-Token", TOKEN);
            c.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            c.setFixedLengthStreamingMode(data.length);
            try (OutputStream out = c.getOutputStream()) {
                out.write(data);
            }

            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String text = in == null ? "" : read(in);
            String error = "HTTP " + code;
            try {
                JSONObject o = new JSONObject(text);
                if (o.optBoolean("ok", false)) return o.optString("image", "");
                error = o.optString("error", error);
            } catch (org.json.JSONException ignored) {
                // keine JSON-Antwort: Fehlertext bleibt "HTTP <code>"
            }
            throw new IOException(error);
        } finally {
            c.disconnect();
        }
    }

    private static void text(ByteArrayOutputStream out, String boundary, String name, String value) throws IOException {
        out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n")
                .getBytes(StandardCharsets.UTF_8));
        out.write((value == null ? "" : value).getBytes(StandardCharsets.UTF_8));
        out.write("\r\n".getBytes(StandardCharsets.UTF_8));
    }

    private static String read(InputStream in) throws IOException {
        try (InputStream i = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8 * 1024];
            int n;
            while ((n = i.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }
}
