package de.patri.ck.zuendr;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.List;

/** Nur-Lesen-Ansicht eines Sets mit seinen Slots (die Daten kommen vom Server). */
public class Collection extends AppCompatActivity {

    public static final String EXTRA_ID = "id";

    private ZuendrDB db;
    private long id;
    private TextView tvName, tvInfo, tvContentTitle;
    private LinearProgressIndicator progress;
    private SlotAdapter slotAdapter;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.collection);
        db = new ZuendrDB(this);
        id = getIntent().getLongExtra(EXTRA_ID, -1);

        ((MaterialToolbar) findViewById(R.id.toolbar)).setNavigationOnClickListener(v -> finish());
        tvName         = findViewById(R.id.tvName);
        tvInfo         = findViewById(R.id.tvInfo);
        tvContentTitle = findViewById(R.id.tvContentTitle);
        progress       = findViewById(R.id.progress);

        slotAdapter = new SlotAdapter(lighter -> {
            Intent i = new Intent(this, Detail.class);
            i.putExtra(Detail.EXTRA_ID, lighter.id);
            startActivity(i);
        });
        RecyclerView rvSlots = findViewById(R.id.rvSlots);
        rvSlots.setLayoutManager(new GridLayoutManager(this, 4));
        rvSlots.setAdapter(slotAdapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        List<Lighter> loose = id == LighterCollection.LOOSE_ID ? db.looseLighters(null) : null;
        LighterCollection c = loose == null
                ? db.findCollectionById(id)
                : loose.isEmpty() ? null : LighterCollection.loose(getString(R.string.no_set), loose.size());
        if (c == null) {
            finish();
            return;
        }
        ImageLoader.loadRemote((ImageView) findViewById(R.id.ivPhoto), RemoteImages.KIND_SETS, c.image, 720);
        tvName.setText(c.name.isEmpty() ? getString(R.string.unnamed) : c.name);

        List<String> info = new ArrayList<>();
        info.add(c.isLoose() ? getString(R.string.loose_sub) : getString(R.string.set_size, c.anzItems));
        if (!c.own) info.add(getString(R.string.not_owned));
        if (!c.visibleTags().isEmpty()) info.add(c.visibleTags());
        tvInfo.setText(android.text.TextUtils.join("  ·  ", info));

        List<Lighter> list = loose != null ? loose : db.lightersInCollection(c.id);
        c.count = list.size();
        slotAdapter.setData(list, c.anzItems);

        tvContentTitle.setText(getString(R.string.content_title, list.size(), c.anzItems));
        progress.setVisibility(c.isLoose() ? View.GONE : View.VISIBLE);
        int max = Math.max(1, c.anzItems);
        progress.setMax(max);
        progress.setProgressCompat(Math.min(list.size(), max), false);
        progress.setIndicatorColor(ContextCompat.getColor(this, c.isComplete() ? R.color.ok : R.color.primary));
    }
}
