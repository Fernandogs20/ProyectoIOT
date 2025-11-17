package com.example.appventure.Usuario.Adapter;

import android.util.Log;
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

public class TourDestacadoAdapter extends RecyclerView.Adapter<TourDestacadoAdapter.VH> {
    private static final String TAG = "TourDestacadoAdapter";

    private final List<Tour> data;
    private final OnItemClick listener;

    public interface OnItemClick { void onClick(Tour item); }

    public TourDestacadoAdapter(List<Tour> data, OnItemClick listener) {
        this.data = data;
        this.listener = listener;
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_tour_popular, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Tour t = data.get(position);
        Log.d(TAG, "bind(pos=" + position + ") titulo=" + t.getTitulo()
                + " | precio=" + t.getPrecio()
                + " | valoracion=" + t.getValoracion()
                + " | fotos0=" + ((t.getFotos()!=null && !t.getFotos().isEmpty()) ? t.getFotos().get(0) : "null"));


        // Thumbnail desde fotos[0]
        String thumb = (t.getFotos()!=null && !t.getFotos().isEmpty()) ? t.getFotos().get(0) : null;

        // Limpia antes de cargar (por el reciclado)
        // Glide.with(h.imgFondo.getContext()).clear(h.imgFondo); // opcional

        if (thumb != null && !thumb.isEmpty()) {
            Glide.with(h.imgFondo.getContext())
                    .load(thumb)
                    .centerCrop()                // opcional
                    .into(h.imgFondo);
        } else {
            h.imgFondo.setImageDrawable(null); // o un drawable fijo si prefieres
        }

        h.txtTitulo.setText(t.getTitulo() != null ? t.getTitulo() : "");

        if (t.getUbicaciones() != null && !t.getUbicaciones().isEmpty()) {
            GeoPoint gp = t.getUbicaciones().get(0);     // tomamos el 1er punto como “principal”
            GeoUtils.setRegion(h.txtUbicacion, gp, /*includeCountry=*/true);
        } else {
            h.txtUbicacion.setText("Ubicación no definida");
        }

        NumberFormat nf = NumberFormat.getCurrencyInstance(new Locale("es", "PE"));
        h.txtPrecio.setText(nf.format(t.getPrecio()));

        h.txtRating.setText(String.format(Locale.getDefault(), "%.1f", t.getValoracion()));
        h.itemView.setOnClickListener(v -> { if (listener != null) listener.onClick(t); });
    }


    @Override public int getItemCount() { return data.size(); }

    static class VH extends RecyclerView.ViewHolder {
        ImageView imgFondo;
        TextView txtTitulo, txtUbicacion, txtPrecio, txtRating;
        VH(@NonNull View v) {
            super(v);
            imgFondo    = v.findViewById(R.id.imgFondo);
            txtTitulo   = v.findViewById(R.id.txtTitulo);
            txtUbicacion= v.findViewById(R.id.txtUbicacion);
            txtPrecio   = v.findViewById(R.id.txtPrecio);
            txtRating   = v.findViewById(R.id.txtRating);
        }
    }
}
