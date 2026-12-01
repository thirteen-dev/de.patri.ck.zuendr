package de.patri.ck.zuendr;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;

import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

/** Nur-Lesen-Ansicht eines Eintrags (die Daten kommen vom Server). */
public class Detail extends AppCompatActivity {

    public static final String EXTRA_ID = "id";

    private LinearLayout info;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.detail);

        ZuendrDB db = new ZuendrDB(this);
        Lighter l = db.findById(getIntent().getLongExtra(EXTRA_ID, -1));
        if (l == null) {
            finish();
            return;
        }

        ((MaterialToolbar) findViewById(R.id.toolbar)).setNavigationOnClickListener(v -> finish());
        info = findViewById(R.id.info);

        ImageLoader.loadRemote(findViewById(R.id.ivPhoto), RemoteImages.KIND_ITEMS, l.image, 720);
        ((TextView) findViewById(R.id.tvName)).setText(l.displayName(getString(R.string.unnamed)));

        if (!l.setName.isEmpty()) {
            final long setId = l.setId;
            addRow(R.string.label_set, l.setName).setOnClickListener(v -> {
                Intent i = new Intent(this, Collection.class);
                i.putExtra(Collection.EXTRA_ID, setId);
                startActivity(i);
            });
        }
        addRow(R.string.label_color, l.farbe);
        addRow(R.string.label_cap, l.capLabel(this));
        addRow(R.string.label_own, getString(l.own ? R.string.yes : R.string.no));
        addRow(R.string.label_redpin, getString(l.redpin ? R.string.yes : R.string.no));
        if (l.datum > 0) {
            addRow(R.string.label_date, DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.GERMANY).format(new Date(l.datum)));
        }
    }

    /** Fuegt eine Zeile "Label  Wert" hinzu; leere Werte werden uebersprungen (liefert dann eine unsichtbare Zeile). */
    private View addRow(int labelRes, String value) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_info, info, false);
        ((TextView) row.findViewById(R.id.tvLabel)).setText(labelRes);
        ((TextView) row.findViewById(R.id.tvValue)).setText(value);
        if (value == null || value.isEmpty()) row.setVisibility(View.GONE);
        info.addView(row);
        return row;
    }
}
