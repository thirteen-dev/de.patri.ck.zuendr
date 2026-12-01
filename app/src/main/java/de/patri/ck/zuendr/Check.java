package de.patri.ck.zuendr;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * "Clipper pruefen": Foto aufnehmen oder vom Geraet laden und mit den Server-Bildern der Eintraege vergleichen.
 * Zeigt, ob es schon einen (aehnlichen) Eintrag gibt.
 */
public class Check extends AppCompatActivity {

    /** Ab diesem Wert gilt ein Treffer als "wahrscheinlich schon vorhanden". */
    private static final float STRONG = 0.80f;
    /** Ab diesem Wert wird ein Eintrag als "aehnlich" angezeigt. */
    private static final float WEAK = 0.65f;
    private static final int MAX_ROWS = 3;
    private static final int COMPARE_PX = 256;

    private static final String STATE_PHOTO = "photo";
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    /** Signaturen der Server-Bilder, damit sie pro App-Start nur einmal berechnet werden. */
    private static final Map<String, ImageMatcher.Signature> SIGNATURES = new ConcurrentHashMap<>();

    private static final class Match {
        final Lighter lighter;
        final float score;

        Match(Lighter lighter, float score) {
            this.lighter = lighter;
            this.score = score;
        }
    }

    private ZuendrDB db;
    private PhotoPicker picker;
    private ImageView ivPhoto;
    private TextView tvPhotoHint, tvVerdict, tvNote;
    private LinearLayout list;

    private String photo = "";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.check);
        db = new ZuendrDB(this);

        ((MaterialToolbar) findViewById(R.id.toolbar)).setNavigationOnClickListener(v -> finish());

        ivPhoto     = findViewById(R.id.ivPhoto);
        tvPhotoHint = findViewById(R.id.tvPhotoHint);
        tvVerdict   = findViewById(R.id.tvVerdict);
        tvNote      = findViewById(R.id.tvNote);
        list        = findViewById(R.id.matches);

        picker = new PhotoPicker(this, new PhotoPicker.Listener() {
            @Override
            public void onPhoto(String fileName) {
                setPhoto(fileName);
            }

            @Override
            public void onRemove() {
                // im Dialog nicht angeboten
            }
        });

        findViewById(R.id.photoCard).setOnClickListener(v -> picker.show(false));
        findViewById(R.id.btnTake).setOnClickListener(v -> picker.takePhoto());
        findViewById(R.id.btnPick).setOnClickListener(v -> picker.pickFromGallery());

        if (state != null) photo = state.getString(STATE_PHOTO, "");
        if (photo.isEmpty()) showEmpty();
        else analyze();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_PHOTO, photo);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Das Pruef-Foto wird nirgends gespeichert
        if (isFinishing() && !photo.isEmpty()) PhotoStore.delete(getApplicationContext(), photo);
    }

    private void setPhoto(String fileName) {
        if (!photo.isEmpty()) PhotoStore.delete(this, photo);
        photo = fileName;
        analyze();
    }

    private void neutral(int textRes) {
        tvVerdict.setText(textRes);
        tvVerdict.setTextColor(ContextCompat.getColor(this, R.color.text));
    }

    private void showEmpty() {
        ImageLoader.load(ivPhoto, "", 720);
        tvPhotoHint.setVisibility(View.VISIBLE);
        neutral(R.string.check_start);
        tvNote.setVisibility(View.GONE);
        list.removeAllViews();
    }

    private void analyze() {
        ImageLoader.load(ivPhoto, photo, 720);
        tvPhotoHint.setVisibility(View.GONE);
        neutral(R.string.check_running);
        tvNote.setVisibility(View.GONE);
        list.removeAllViews();

        final String analyzed = photo;
        final Context app = getApplicationContext();
        final List<Lighter> all = db.search(null);

        EXEC.execute(() -> {
            Bitmap bmp = PhotoStore.decodeScaled(PhotoStore.file(app, analyzed), COMPARE_PX);
            if (bmp == null) {
                runOnUiThread(() -> {
                    if (analyzed.equals(photo)) tvVerdict.setText(R.string.photo_error);
                });
                return;
            }
            ImageMatcher.Signature sig = ImageMatcher.of(bmp);

            int total = 0;
            for (Lighter l : all) if (!l.image.isEmpty()) total++;

            int done = 0;
            int usable = 0;
            List<Match> matches = new ArrayList<>();
            for (Lighter l : all) {
                if (l.image.isEmpty()) continue;
                done++;
                if (!SIGNATURES.containsKey(l.image)) {
                    final int d = done;
                    final int t = total;
                    runOnUiThread(() -> {
                        if (analyzed.equals(photo)) tvVerdict.setText(getString(R.string.check_loading, d, t));
                    });
                    File f = RemoteImages.ensure(app, RemoteImages.KIND_ITEMS, l.image);
                    Bitmap other = f == null ? null : PhotoStore.decodeScaled(f, COMPARE_PX);
                    if (other == null) continue;
                    SIGNATURES.put(l.image, ImageMatcher.of(other));
                }
                usable++;
                matches.add(new Match(l, ImageMatcher.compare(sig, SIGNATURES.get(l.image))));
            }
            Collections.sort(matches, (a, b) -> Float.compare(b.score, a.score));

            final int count = usable;
            runOnUiThread(() -> {
                if (isDestroyed() || !analyzed.equals(photo)) return;
                showResult(matches, count);
            });
        });
    }

    private void showResult(List<Match> matches, int usable) {
        list.removeAllViews();
        tvNote.setVisibility(View.VISIBLE);

        if (usable == 0) {
            neutral(R.string.check_no_photos);
            return;
        }

        Match top = matches.get(0);
        if (top.score >= STRONG) {
            tvVerdict.setText(top.lighter.own ? R.string.check_found : R.string.check_found_missing);
            tvVerdict.setTextColor(ContextCompat.getColor(this, R.color.primary));
        } else if (top.score >= WEAK) {
            tvVerdict.setText(R.string.check_similar);
            tvVerdict.setTextColor(ContextCompat.getColor(this, R.color.primary));
        } else {
            tvVerdict.setText(R.string.check_not_found);
            tvVerdict.setTextColor(ContextCompat.getColor(this, R.color.ok));
        }

        LayoutInflater inf = LayoutInflater.from(this);
        int shown = 0;
        for (Match m : matches) {
            if (m.score < WEAK || shown >= MAX_ROWS) break;
            shown++;

            View row = inf.inflate(R.layout.item_match, list, false);
            ImageLoader.loadRemote(row.findViewById(R.id.ivPhoto), RemoteImages.KIND_ITEMS, m.lighter.image, 192);

            List<String> title = new ArrayList<>();
            if (!m.lighter.setName.isEmpty()) title.add(m.lighter.setName);
            if (!m.lighter.name.isEmpty()) title.add(m.lighter.name);
            ((TextView) row.findViewById(R.id.tvTitle)).setText(
                    title.isEmpty() ? getString(R.string.unnamed) : TextUtils.join(" ", title));

            List<String> meta = new ArrayList<>();
            if (!m.lighter.farbe.isEmpty()) meta.add(m.lighter.farbe);
            if (!m.lighter.own) meta.add(getString(R.string.not_owned));
            TextView tvMeta = row.findViewById(R.id.tvMeta);
            tvMeta.setText(TextUtils.join("  ·  ", meta));
            tvMeta.setVisibility(meta.isEmpty() ? View.GONE : View.VISIBLE);

            ((TextView) row.findViewById(R.id.tvScore)).setText(
                    getString(R.string.check_score, Math.round(m.score * 100)));

            final long id = m.lighter.id;
            row.setOnClickListener(v -> {
                Intent i = new Intent(this, Detail.class);
                i.putExtra(Detail.EXTRA_ID, id);
                startActivity(i);
            });
            list.addView(row);
        }
    }
}
