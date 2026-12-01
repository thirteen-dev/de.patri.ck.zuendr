package de.patri.ck.zuendr;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class ZuendrDB extends SQLiteOpenHelper {

    private static final String DB_NAME = "zuendr.db";
    private static final int DB_VERSION = 3;

    private static final String LIGHTER_SELECT    = "SELECT l.*, COALESCE(c.name, '') AS coll_name FROM lighters l " + "LEFT JOIN collections c ON c._id = l.set_id";
    private static final String COLLECTION_SELECT = "SELECT c.*, (SELECT COUNT(*) FROM lighters l WHERE l.set_id = c._id) AS cnt " + "FROM collections c";

    public ZuendrDB(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE collections ("
                + "_id INTEGER PRIMARY KEY,"
                + "name TEXT NOT NULL DEFAULT '',"
                + "image TEXT NOT NULL DEFAULT '',"
                + "anz_items INTEGER NOT NULL DEFAULT 4,"
                + "own INTEGER NOT NULL DEFAULT 1,"
                + "tags TEXT NOT NULL DEFAULT '',"
                + "datum INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE lighters ("
                + "_id INTEGER PRIMARY KEY,"
                + "set_id INTEGER NOT NULL DEFAULT 0,"
                + "name TEXT NOT NULL DEFAULT '',"
                + "image TEXT NOT NULL DEFAULT '',"
                + "own INTEGER NOT NULL DEFAULT 1,"
                + "farbe TEXT NOT NULL DEFAULT '',"
                + "cap TEXT NOT NULL DEFAULT '',"
                + "redpin INTEGER NOT NULL DEFAULT 0,"
                + "datum INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX idx_lighters_set ON lighters(set_id)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS lighters");
        db.execSQL("DROP TABLE IF EXISTS collections");
        onCreate(db);
    }

    public void replaceAll(List<LighterCollection> collections, List<Lighter> lighters) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("lighters", null, null);
            db.delete("collections", null, null);
            for (LighterCollection c : collections) {
                ContentValues v = new ContentValues();
                v.put("_id", c.id);
                v.put("name", c.name);
                v.put("image", c.image);
                v.put("anz_items", c.anzItems);
                v.put("own", c.own ? 1 : 0);
                v.put("tags", c.tags);
                v.put("datum", c.datum);
                db.insert("collections", null, v);
            }
            for (Lighter l : lighters) {
                ContentValues v = new ContentValues();
                v.put("_id", l.id);
                v.put("set_id", l.setId);
                v.put("name", l.name);
                v.put("image", l.image);
                v.put("own", l.own ? 1 : 0);
                v.put("farbe", l.farbe);
                v.put("cap", l.cap);
                v.put("redpin", l.redpin ? 1 : 0);
                v.put("datum", l.datum);
                db.insert("lighters", null, v);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // ================================================================== Eintraege

    public Lighter findById(long id) {
        List<Lighter> r = queryLighters(LIGHTER_SELECT + " WHERE l._id = ?", new String[]{String.valueOf(id)});
        return r.isEmpty() ? null : r.get(0);
    }

    public List<Lighter> search(String q) {
        String where = "";
        String[] args = new String[0];
        if (q != null && !q.trim().isEmpty()) {
            String like = "%" + q.trim() + "%";
            where = " WHERE l.name LIKE ? OR l.farbe LIKE ? OR c.name LIKE ?";
            args = new String[]{like, like, like};
        }
        return queryLighters(LIGHTER_SELECT + where + " ORDER BY c.name COLLATE NOCASE ASC, l.name ASC, l._id ASC", args);
    }

    public List<Lighter> lightersInCollection(long collectionId) {
        return queryLighters(LIGHTER_SELECT + " WHERE l.set_id = ? ORDER BY l.name ASC, l._id ASC", new String[]{String.valueOf(collectionId)});
    }

    /** Clipper ohne (vorhandenes) Set, optional nach Name/Farbe gefiltert. */
    public List<Lighter> looseLighters(String q) {
        String where = " WHERE c._id IS NULL";
        String[] args = new String[0];
        if (q != null && !q.trim().isEmpty()) {
            String like = "%" + q.trim() + "%";
            where += " AND (l.name LIKE ? OR l.farbe LIKE ?)";
            args = new String[]{like, like};
        }
        return queryLighters(LIGHTER_SELECT + where + " ORDER BY l.name ASC, l._id ASC", args);
    }

    public long countOwned() {
        return DatabaseUtils.queryNumEntries(getReadableDatabase(), "lighters", "own = 1");
    }

    // ================================================================== Sets

    public LighterCollection findCollectionById(long id) {
        List<LighterCollection> r = queryCollections(COLLECTION_SELECT + " WHERE c._id = ?",
                new String[]{String.valueOf(id)});
        return r.isEmpty() ? null : r.get(0);
    }

    public List<LighterCollection> searchCollections(String q) {
        String where = "";
        String[] args = new String[0];
        if (q != null && !q.trim().isEmpty()) {
            String like = "%" + q.trim() + "%";
            // Auch Name/Farbe der enthaltenen Clipper durchsuchen.
            where = " WHERE c.name LIKE ? OR EXISTS (SELECT 1 FROM lighters s WHERE s.set_id = c._id"
                    + " AND (s.name LIKE ? OR s.farbe LIKE ?))";
            args = new String[]{like, like, like};
        }
        return queryCollections(COLLECTION_SELECT + where + " ORDER BY c.name COLLATE NOCASE ASC, c._id ASC", args);
    }

    // ================================================================== intern

    private List<Lighter> queryLighters(String sql, String[] args) {
        List<Lighter> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(sql, args)) {
            while (c.moveToNext()) out.add(lighterFrom(c));
        }
        return out;
    }

    private List<LighterCollection> queryCollections(String sql, String[] args) {
        List<LighterCollection> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(sql, args)) {
            while (c.moveToNext()) out.add(collectionFrom(c));
        }
        return out;
    }

    private static Lighter lighterFrom(Cursor c) {
        Lighter l = new Lighter();
        l.id = c.getLong(c.getColumnIndexOrThrow("_id"));
        l.setId = c.getLong(c.getColumnIndexOrThrow("set_id"));
        l.name = str(c, "name");
        l.image = str(c, "image");
        l.own = c.getInt(c.getColumnIndexOrThrow("own")) != 0;
        l.farbe = str(c, "farbe");
        l.cap = str(c, "cap");
        l.redpin = c.getInt(c.getColumnIndexOrThrow("redpin")) != 0;
        l.datum = c.getLong(c.getColumnIndexOrThrow("datum"));
        l.setName = str(c, "coll_name");
        return l;
    }

    private static LighterCollection collectionFrom(Cursor c) {
        LighterCollection x = new LighterCollection();
        x.id = c.getLong(c.getColumnIndexOrThrow("_id"));
        x.name = str(c, "name");
        x.image = str(c, "image");
        x.anzItems = c.getInt(c.getColumnIndexOrThrow("anz_items"));
        x.own = c.getInt(c.getColumnIndexOrThrow("own")) != 0;
        x.tags = str(c, "tags");
        x.datum = c.getLong(c.getColumnIndexOrThrow("datum"));
        x.count = c.getInt(c.getColumnIndexOrThrow("cnt"));
        return x;
    }

    private static String str(Cursor c, String col) {
        String s = c.getString(c.getColumnIndexOrThrow(col));
        return s == null ? "" : s;
    }
}
