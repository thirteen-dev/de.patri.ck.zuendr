package de.patri.ck.zuendr;

import android.content.Context;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class CollectionAdapter extends RecyclerView.Adapter<CollectionAdapter.VH> {

    public interface OnItemClick {
        void onClick(LighterCollection collection);
    }

    private final List<LighterCollection> items = new ArrayList<>();
    private final OnItemClick listener;

    public CollectionAdapter(OnItemClick listener) {
        this.listener = listener;
    }

    public void setItems(List<LighterCollection> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_collection, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Context ctx = h.itemView.getContext();
        LighterCollection c = items.get(position);

        ImageLoader.loadRemote(h.photo, RemoteImages.KIND_SETS, c.image, 320);
        h.photo.setAlpha(c.own ? 1f : 0.4f);
        h.title.setText(c.name.isEmpty() ? ctx.getString(R.string.unnamed) : c.name);


        boolean done = c.isComplete() && !c.isLoose();
        int accent = ContextCompat.getColor(ctx, done ? R.color.ok : R.color.primary);

        // Gasstand: Fuellung waechst von unten nach oben. "Kein Set" hat kein Soll, also keine Anzeige.
        int max = Math.max(1, c.anzItems);
        ClipDrawable fill = new ClipDrawable(new ColorDrawable(accent), Gravity.BOTTOM, ClipDrawable.VERTICAL);
        fill.setLevel(10000 * Math.min(c.count, max) / max);
        h.gauge.setBackground(new LayerDrawable(new Drawable[] {
                new ColorDrawable(ContextCompat.getColor(ctx, R.color.primary_container)), fill }));
        h.gauge.setVisibility(c.isLoose() ? View.INVISIBLE : View.VISIBLE);

        h.count.setText(c.isLoose() ? String.valueOf(c.count) : c.count + "/" + c.anzItems);
        h.count.setBackgroundColor(accent);

        h.itemView.setOnClickListener(v -> listener.onClick(c));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView photo;
        final View gauge;
        final TextView title, count;

        VH(@NonNull View v) {
            super(v);
            photo    = v.findViewById(R.id.ivPhoto);
            title    = v.findViewById(R.id.tvTitle);
            count    = v.findViewById(R.id.tvCountOf);
            gauge    = v.findViewById(R.id.gauge);
        }
    }
}