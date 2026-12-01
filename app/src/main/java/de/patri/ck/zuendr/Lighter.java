package de.patri.ck.zuendr;

import android.content.Context;

/** Ein Eintrag (Clipper) aus der Server-Tabelle: _id, set_id, name, image, own, farbe, cap, pin, datum. */
public class Lighter {

    public long id = -1;
    /** 0 = keinem Set zugeordnet. */
    public long setId = 0;
    public String name = "";
    /** Bildname auf dem Server (ohne Endung), siehe RemoteImages. */
    public String image = "";
    public boolean own = true;
    public String farbe = "";
    /** Rohwert vom Server, z.B. "sc" oder "bc". */
    public String cap = "";
    /** Roter Pin vorhanden (Server-Feld "pin"). */
    public boolean redpin = false;
    /** Erfassungsdatum (Millisekunden seit 1970). */
    public long datum = 0;

    /** Nur zur Anzeige, kommt aus dem JOIN. */
    public String setName = "";

    public String displayName(String fallback) {
        return name.isEmpty() ? fallback : name;
    }

    /** Lesbare Kappe. sc/bc/gc sind eine Annahme (Silber/Schwarz/Gold); alles andere wird roh angezeigt. */
    public String capLabel(Context ctx) {
        switch (cap) {
            case "": return "";
            case "sc": return ctx.getString(R.string.cap_silver);
            case "bc": return ctx.getString(R.string.cap_black);
            case "gc": return ctx.getString(R.string.cap_gold);
            default: return cap;
        }
    }
}
