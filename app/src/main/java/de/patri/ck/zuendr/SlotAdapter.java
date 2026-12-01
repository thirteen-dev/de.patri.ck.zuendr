package de.patri.ck.zuendr;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * Raster der Slots einer Collection: belegte Slots zeigen das Foto des Feuerzeugs,
 * freie Slots einen Strich.
 */
public class SlotAdapter extends RecyclerView.Adapter<SlotAdapter.VH> {

    public interface Listener {
        void onFilled(Lighter lighter);
    }

    private final List<Lighter> lighters = new ArrayList<>();
    private int slots = 0;
    private final Listener listener;

    public SlotAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setData(List<Lighter> data, int slotCount) {
        lighters.clear();
        lighters.addAll(data);
        slots = Math.max(slotCount, data.size());
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_slot, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        if (position < lighters.size()) {
            Lighter l = lighters.get(position);
            h.photo.setVisibility(View.VISIBLE);
            ImageLoader.loadRemote(h.photo, RemoteImages.KIND_ITEMS, l.image, 256);
            h.label.setVisibility(View.VISIBLE);
            h.label.setText(l.displayName(h.itemView.getContext().getString(R.string.unnamed)));
            h.plus.setVisibility(View.GONE);
            h.itemView.setOnClickListener(v -> listener.onFilled(l));
        } else {
            h.photo.setVisibility(View.GONE);
            h.label.setVisibility(View.GONE);
            h.plus.setVisibility(View.VISIBLE);
            h.itemView.setOnClickListener(null);
            h.itemView.setClickable(false);
        }
    }

    @Override
    public int getItemCount() {
        return slots;
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView photo;
        final TextView label, plus;

        VH(@NonNull View v) {
            super(v);
            photo = v.findViewById(R.id.ivSlot);
            label = v.findViewById(R.id.tvSlotLabel);
            plus = v.findViewById(R.id.tvPlus);
        }
    }
}
