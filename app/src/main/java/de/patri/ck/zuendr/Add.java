package de.patri.ck.zuendr;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Neuen Clipper oder neue Collection anlegen. Das Ergebnis wird auf dem Server gespeichert (siehe Api). */
public class Add extends AppCompatActivity {

    public static final String EXTRA_TYPE = "type";
    public static final String TYPE_LIGHTER = "lighter";
    public static final String TYPE_COLLECTION = "collection";

    private static final String STATE_PHOTO = "photo";
    private static final String STATE_SET = "set";
    private static final String STATE_CAP = "cap";

    /** Reihenfolge = R.array.caps */
    private static final String[] CAP_CODES = {"", "sc", "bc", "gc"};

    private boolean isLighter;
    private ZuendrDB db;
    private PhotoPicker picker;

    private TextInputEditText etName, etColor, etSize;
    private TextInputLayout tilSize;
    private MaterialAutoCompleteTextView etSet, etCap;
    private MaterialSwitch swOwn, swPin;
    private MaterialButton btnSave;
    private ImageView ivPhoto;
    private TextView tvPhotoHint;

    private List<LighterCollection> sets = new ArrayList<>();
    private int setIndex = 0; // 0 = kein Set, sonst Position + 1
    private int capIndex = 0;
    private String photo = "";
    private boolean busy = false;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.add);
        db = new ZuendrDB(this);
        isLighter = !TYPE_COLLECTION.equals(getIntent().getStringExtra(EXTRA_TYPE));

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(isLighter ? R.string.add_lighter_title : R.string.add_coll_title);
        toolbar.setNavigationOnClickListener(v -> finish());

        etName      = findViewById(R.id.etName);
        etColor     = findViewById(R.id.etColor);
        etSize      = findViewById(R.id.etSize);
        tilSize     = findViewById(R.id.tilSize);
        etSet       = findViewById(R.id.etSet);
        etCap       = findViewById(R.id.etCap);
        swOwn       = findViewById(R.id.swOwn);
        swPin       = findViewById(R.id.swPin);
        btnSave     = findViewById(R.id.btnSave);
        ivPhoto     = findViewById(R.id.ivPhoto);
        tvPhotoHint = findViewById(R.id.tvPhotoHint);

        findViewById(R.id.groupLighter).setVisibility(isLighter ? View.VISIBLE : View.GONE);
        findViewById(R.id.groupCollection).setVisibility(isLighter ? View.GONE : View.VISIBLE);
        ((TextInputLayout) findViewById(R.id.tilName)).setHint(
                getString(isLighter ? R.string.hint_name_optional : R.string.hint_coll_name));

        if (state != null) {
            photo = state.getString(STATE_PHOTO, "");
            setIndex = state.getInt(STATE_SET, 0);
            capIndex = state.getInt(STATE_CAP, 0);
        }

        picker = new PhotoPicker(this, new PhotoPicker.Listener() {
            @Override
            public void onPhoto(String fileName) {
                setPhoto(fileName);
            }

            @Override
            public void onRemove() {
                setPhoto(null);
            }
        });
        findViewById(R.id.photoCard).setOnClickListener(v -> picker.show(!photo.isEmpty()));
        bindPhoto();

        if (isLighter) {
            // false = Dropdown nicht mit dem Text filtern, sonst waere nur ein Eintrag sichtbar
            sets = db.searchCollections(null);
            List<String> names = new ArrayList<>();
            names.add(getString(R.string.no_set));
            for (LighterCollection c : sets) names.add(c.name.isEmpty() ? getString(R.string.unnamed) : c.name);
            if (setIndex >= names.size()) setIndex = 0;
            etSet.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names));
            etSet.setText(names.get(setIndex), false);
            etSet.setOnItemClickListener((p, v, position, id) -> setIndex = position);

            String[] capLabels = getResources().getStringArray(R.array.caps);
            etCap.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, capLabels));
            etCap.setText(capLabels[capIndex], false);
            etCap.setOnItemClickListener((p, v, position, id) -> capIndex = position);
        } else {
            etSize.setText("4");
            findViewById(R.id.chip4).setOnClickListener(v -> etSize.setText("4"));
            findViewById(R.id.chip8).setOnClickListener(v -> etSize.setText("8"));
        }

        btnSave.setOnClickListener(v -> save());
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_PHOTO, photo);
        outState.putInt(STATE_SET, setIndex);
        outState.putInt(STATE_CAP, capIndex);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Das Foto liegt nach dem Speichern auf dem Server; die lokale Kopie wird nicht gebraucht.
        if (isFinishing() && !photo.isEmpty()) PhotoStore.delete(getApplicationContext(), photo);
    }

    private void setPhoto(String fileName) {
        if (!photo.isEmpty()) PhotoStore.delete(this, photo);
        photo = fileName == null ? "" : fileName;
        bindPhoto();
    }

    private void bindPhoto() {
        ImageLoader.load(ivPhoto, photo, 720);
        tvPhotoHint.setVisibility(photo.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void save() {
        if (busy) return;
        String name = text(etName);

        Map<String, String> f = new LinkedHashMap<>();
        f.put("own", swOwn.isChecked() ? "1" : "0");
        f.put("name", name);

        if (isLighter) {
            if (name.isEmpty() && photo.isEmpty()) {
                Toast.makeText(this, R.string.need_name_or_photo, Toast.LENGTH_SHORT).show();
                return;
            }
            f.put("type", "item");
            f.put("set_id", String.valueOf(setIndex == 0 ? 0 : sets.get(setIndex - 1).id));
            f.put("farbe", text(etColor));
            f.put("cap", CAP_CODES[capIndex]);
            f.put("pin", swPin.isChecked() ? "1" : "0");
        } else {
            if (name.isEmpty()) {
                Toast.makeText(this, R.string.need_name, Toast.LENGTH_SHORT).show();
                return;
            }
            int size = -1;
            try {
                size = Integer.parseInt(text(etSize));
            } catch (NumberFormatException ignored) {
                // faellt in die Fehlermeldung
            }
            if (size < 1 || size > 99) {
                tilSize.setError(getString(R.string.size_error));
                return;
            }
            tilSize.setError(null);
            f.put("type", "set");
            f.put("anz_items", String.valueOf(size));
        }

        setBusy(true);
        File image = photo.isEmpty() ? null : PhotoStore.file(this, photo);
        Api.add(f, image, (ok, message) -> {
            if (isDestroyed()) return;
            if (!ok) {
                setBusy(false);
                Toast.makeText(this, getString(R.string.add_error, message), Toast.LENGTH_LONG).show();
                return;
            }
            // Daten neu vom Server holen, damit der neue Eintrag in der Liste steht
            Sync.run(this, (syncOk, syncMessage) -> {
                Toast.makeText(this, syncOk ? getString(R.string.saved) : syncMessage, Toast.LENGTH_SHORT).show();
                if (!isDestroyed()) finish();
            });
        });
    }

    private void setBusy(boolean b) {
        busy = b;
        btnSave.setEnabled(!b);
        btnSave.setText(b ? R.string.saving : R.string.save);
    }

    private static String text(TextView v) {
        CharSequence cs = v.getText();
        return cs == null ? "" : cs.toString().trim();
    }
}
