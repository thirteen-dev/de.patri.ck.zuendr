package de.patri.ck.zuendr;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.Collections;
import java.util.List;

public class Main extends AppCompatActivity {

  private static boolean syncedThisRun  = false;

  private ZuendrDB db;
  private CollectionAdapter collAdapter;
  private RecyclerView rv;

  private TextView tvSub, tvEmpty;
  private View emptyView;
  private TextInputEditText etSearch;
  private ExtendedFloatingActionButton fab;

  @Override
  protected void onCreate(Bundle savedInstanceState) {

    super.onCreate(savedInstanceState);
    setContentView(R.layout.main);

    db = new ZuendrDB(this);

    final android.content.Context app = getApplicationContext();
    new Thread(() -> PhotoStore.cleanOrphans(app, Collections.emptySet())).start();

    MaterialToolbar toolbar = findViewById(R.id.toolbar);
    toolbar.inflateMenu(R.menu.main);
    toolbar.setOnMenuItemClickListener(item -> {
      int id = item.getItemId();
      if (id == R.id.action_refresh) {
        refresh(true);
        return true;
      } else if (id == R.id.add_lighter || id == R.id.add_collection) {
        Intent i = new Intent(this, Add.class);
        i.putExtra(Add.EXTRA_TYPE, id == R.id.add_lighter ? Add.TYPE_LIGHTER : Add.TYPE_COLLECTION);
        startActivity(i);
        return true;
      }
      return false;
    });

    tvSub     = findViewById(R.id.tvSub);
    tvEmpty   = findViewById(R.id.tvEmpty);
    emptyView = findViewById(R.id.empty);
    etSearch  = findViewById(R.id.etSearch);
    fab       = findViewById(R.id.fab);
    rv        = findViewById(R.id.rv);

    collAdapter = new CollectionAdapter(c -> {
      Intent i = new Intent(this, Collection.class);
      i.putExtra(Collection.EXTRA_ID, c.id);
      startActivity(i);
    });
    rv.setLayoutManager(new GridLayoutManager(this, 3));
    rv.setAdapter(collAdapter);

    etSearch.addTextChangedListener(new TextWatcher() {
      @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
      @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
      @Override public void afterTextChanged(Editable s) { reload(); }
    });

    fab.setOnClickListener(v -> startActivity(new Intent(this, Check.class)));

    if (!syncedThisRun) {
      syncedThisRun = true;
      refresh(false);
    }
  }

  @Override
  protected void onResume() {
    super.onResume();
    reload();
  }

  /** Holt die Daten vom Server. Beim automatischen Start nur Fehler melden, beim manuellen auch den Erfolg. */
  private void refresh(boolean manual) {
    if (manual) Toast.makeText(this, R.string.sync_running, Toast.LENGTH_SHORT).show();
    Sync.run(this, (ok, message) -> {
      if (isDestroyed()) return;
      if (!ok || manual) Toast.makeText(this, message, Toast.LENGTH_LONG).show();
      reload();
    });
  }

  private void reload() {
    String q = etSearch.getText() == null ? "" : etSearch.getText().toString();
    boolean searching = !q.trim().isEmpty();

    List<LighterCollection> list = db.searchCollections(q);
    // Clipper ohne Set waeren ohne Einzelansicht nicht erreichbar -> eigener Eintrag am Ende.
    if (!db.looseLighters(q).isEmpty()) {
      list.add(LighterCollection.loose(getString(R.string.no_set), db.looseLighters(null).size()));
    }
    collAdapter.setItems(list);

    int owned = (int) db.countOwned();
    tvSub.setText(getResources().getQuantityString(R.plurals.pieces, owned, owned));

    emptyView.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    tvEmpty.setText(searching ? R.string.empty_search : R.string.empty_collections);
  }

}
