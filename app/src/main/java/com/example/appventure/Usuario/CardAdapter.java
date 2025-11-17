package com.example.appventure.Usuario;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.R;
import com.example.appventure.models.MetodoPago;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.radiobutton.MaterialRadioButton;

import java.util.List;

public class CardAdapter extends RecyclerView.Adapter<CardAdapter.VH> {

    public interface OnItemLongClick { void onLongClick(MetodoPago m); }
    public interface OnSelectionChanged { void onSelectionChanged(boolean hasSelection); }

    private List<MetodoPago> data;
    private final OnItemLongClick longClick;
    private final OnSelectionChanged selectionChanged;

    private boolean deleteMode = false;
    private int selectedPos = RecyclerView.NO_POSITION;

    public CardAdapter(List<MetodoPago> data,
                       OnItemLongClick longClick,
                       OnSelectionChanged selectionChanged) {
        this.data = data;
        this.longClick = longClick;
        this.selectionChanged = selectionChanged;
    }

    public void setData(List<MetodoPago> newData) {
        this.data = newData;
        // Si la lista cambió, limpiamos selección si el índice ya no existe
        if (selectedPos != RecyclerView.NO_POSITION) {
            if (newData == null || selectedPos >= newData.size()) {
                selectedPos = RecyclerView.NO_POSITION;
                if (selectionChanged != null) selectionChanged.onSelectionChanged(false);
            }
        }
        notifyDataSetChanged();
    }

    public int getItemCountSafe() { return data == null ? 0 : data.size(); }
    @Override public int getItemCount() { return getItemCountSafe(); }

    public MetodoPago getItem(int position) {
        if (data == null || position < 0 || position >= data.size()) return null;
        return data.get(position);
    }

    public void setDeleteMode(boolean enabled) {
        deleteMode = enabled;
        notifyDataSetChanged();
    }

    public void clearSelection() {
        int old = selectedPos;
        selectedPos = RecyclerView.NO_POSITION;
        if (old != RecyclerView.NO_POSITION) notifyItemChanged(old);
        if (selectionChanged != null) selectionChanged.onSelectionChanged(false);
    }

    public MetodoPago getSelected() {
        return selectedPos == RecyclerView.NO_POSITION ? null : data.get(selectedPos);
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_payment_card, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        MetodoPago it = data.get(pos);

        String last4 = it.getLast4() == null ? "0000" : it.getLast4();
        String masked = it.getMasked();
        if (masked == null || masked.trim().isEmpty()) masked = "**** **** **** " + last4;

        h.tvMasked.setText(masked);
        h.tvHolder.setText(it.getHolder() == null ? "—" : it.getHolder());

        String mm = (it.getExpMonth() == null || it.getExpMonth().isEmpty()) ? "MM" : it.getExpMonth();
        String aa = (it.getExpYear()  == null || it.getExpYear().isEmpty())  ? "AA" : it.getExpYear();
        h.tvExp.setText(mm + "/" + aa);

        // Radios sólo en modo eliminar
        h.rb.setVisibility(deleteMode ? View.VISIBLE : View.GONE);
        h.rb.setChecked(pos == selectedPos);

        View.OnClickListener toggle = v -> {
            if (!deleteMode) return;
            int adapterPos = h.getBindingAdapterPosition();
            if (adapterPos == RecyclerView.NO_POSITION) return;

            if (selectedPos != adapterPos) {
                int old = selectedPos;
                selectedPos = adapterPos;
                if (old != RecyclerView.NO_POSITION) notifyItemChanged(old);
                notifyItemChanged(selectedPos);
                if (selectionChanged != null) selectionChanged.onSelectionChanged(true);
            }
        };

        h.rb.setOnClickListener(toggle);
        h.card.setOnClickListener(toggle);

        // Long-press para borrar directo (opcional)
        h.card.setOnLongClickListener(v -> {
            if (longClick != null && !deleteMode) longClick.onLongClick(it);
            return true;
        });
    }

    static class VH extends RecyclerView.ViewHolder {
        MaterialRadioButton rb;
        MaterialCardView card;
        TextView tvMasked, tvHolder, tvExp;
        VH(@NonNull View v) {
            super(v);
            rb      = v.findViewById(R.id.rbSelect);
            card    = v.findViewById(R.id.cardRoot);
            tvMasked= v.findViewById(R.id.tvMaskedNumber);
            tvHolder= v.findViewById(R.id.tvCardholder);
            tvExp   = v.findViewById(R.id.tvExp);
        }
    }
}
