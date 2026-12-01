package de.patri.ck.zuendr;

/**
 * Ein Set (z.B. ein 4er- oder 8er-Pack) aus der Server-Tabelle: _id, name, image, anz_items, own, tags, datum.
 * Der Klassenname vermeidet bewusst eine Kollision mit java.util.Collection.
 */
public class LighterCollection {
    public long id = -1;
    public String name = "";
    /** Bildname auf dem Server (ohne Endung), siehe RemoteImages. */
    public String image = "";
    /** Soll-Anzahl Clipper im Set. */
    public int anzItems = 4;
    public boolean own = true;
    /** Rohwert vom Server (aktuell eine Zahl, Bedeutung unklar). */
    public String tags = "";
    public long datum = 0;

    /** Nur zur Anzeige, kommt aus der Abfrage: wie viele Eintraege zugeordnet sind. */
    public int count = 0;

    /** ID der virtuellen Collection fuer Clipper ohne Set. */
    public static final long LOOSE_ID = 0;

    public static LighterCollection loose(String name, int count) {
        LighterCollection c = new LighterCollection();
        c.id = LOOSE_ID;
        c.name = name;
        c.anzItems = count;
        c.count = count;
        return c;
    }

    public boolean isLoose() {
        return id == LOOSE_ID;
    }

    public boolean isComplete() {
        return anzItems > 0 && count >= anzItems;
    }

    /** Tags nur anzeigen, wenn es Text ist (reine Zahlen sind vermutlich IDs). */
    public String visibleTags() {
        return tags.matches("\\d*") ? "" : tags;
    }
}
