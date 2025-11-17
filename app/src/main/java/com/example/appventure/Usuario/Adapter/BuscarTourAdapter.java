package com.example.appventure.Usuario.Adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.appventure.R;
import com.example.appventure.Utilities.GeoUtils;
import com.example.appventure.models.Tour;
import com.google.firebase.firestore.GeoPoint;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public class BuscarTourAdapter extends RecyclerView.Adapter<BuscarTourAdapter.VH> {
    public interface OnItemClick { void onClick(Tour item); }

    private final List<Tour> data;
    private final OnItemClick listener;

    public BuscarTourAdapter(List<Tour> data, OnItemClick listener) {
        this.data = data;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_usuario_tour_card, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Tour t = data.get(position);

        // Título
        h.txtTitulo.setText(t.getTitulo() != null ? t.getTitulo() : "");

        // Precio (double -> S/)
        NumberFormat nf = NumberFormat.getCurrencyInstance(new Locale("es","PE"));
        h.txtPrecio.setText(nf.format(t.getPrecio()));
        // Si quieres “por persona” fijo (el XML lo tiene):
        h.txtPorPersona.setText("/persona");

        // Ubicación (opción A: región con GeoUtils) — quita si prefieres lat,lng
        if (t.getUbicaciones()!=null && !t.getUbicaciones().isEmpty()) {
            GeoPoint gp = t.getUbicaciones().get(0);
            GeoUtils.setRegion(h.txtUbicacion, gp, false); // “Cusco”, no país
        } else {
            h.txtUbicacion.setText("Ubicación no definida");
        }

        // Rating (si no tienes, deja 0.0 formateado)
        h.txtRatingBottom.setText(String.format(Locale.getDefault(), "%.1f", t.getValoracion()));

        // Imagen: fotos[0]
        String thumb = (t.getFotos()!=null && !t.getFotos().isEmpty()) ? t.getFotos().get(0) : null;
        Glide.with(h.imgTour.getContext()).clear(h.imgTour);
        if (thumb != null && !thumb.isEmpty()) {
            Glide.with(h.imgTour.getContext()).load(thumb).centerCrop().into(h.imgTour);
        } else {
            h.imgTour.setImageDrawable(null); // o pon un drawable por defecto
            // h.imgTour.setImageResource(R.drawable.tu_drawable_defecto);
        }

        h.itemView.setOnClickListener(v -> { if (listener != null) listener.onClick(t); });
    }

    @Override public int getItemCount() { return data.size(); }

    static class VH extends RecyclerView.ViewHolder {
        ImageView imgTour;
        TextView txtTitulo, txtPrecio, txtPorPersona, txtUbicacion, txtRatingBottom;
        VH(@NonNull View v) {
            super(v);
            imgTour         = v.findViewById(R.id.imgTour);
            txtTitulo       = v.findViewById(R.id.txtTitulo);
            txtPrecio       = v.findViewById(R.id.txtPrecio);
            txtPorPersona   = v.findViewById(R.id.txtPorPersona);
            txtUbicacion    = v.findViewById(R.id.txtUbicacion);
            txtRatingBottom = v.findViewById(R.id.txtRatingBottom);
        }
    }
}
