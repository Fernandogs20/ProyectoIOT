package com.example.appventure.Guia.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.appventure.R;
import com.example.appventure.models.Tour;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.GeoPoint;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TourAdapter extends RecyclerView.Adapter<TourAdapter.TourViewHolder> {

    public interface OnItemClickListener {
        void onVerDetalles(Tour tour);
        void onVerMapa(Tour tour);
    }

    private final List<Tour> lista;
    private final OnItemClickListener listener;

    public TourAdapter(List<Tour> lista, OnItemClickListener listener) {
        this.lista = lista;
        this.listener = listener;
    }

    @NonNull
    @Override
    public TourViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_tour_card, parent, false);
        return new TourViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull TourViewHolder holder, int position) {
        Tour t = lista.get(position);

        // Título
        holder.tvTitulo.setText(t.getTitulo() != null ? t.getTitulo() : "Sin título");

        // Valoración
        if (t.getValoracion() > 0) {
            holder.tvValoracion.setText(String.format(Locale.getDefault(), "%.1f", t.getValoracion()));
            holder.tvValoracion.setVisibility(View.VISIBLE);
        } else {
            holder.tvValoracion.setVisibility(View.GONE);
        }

        // Formato de fecha desde Date
        String fechaStr = "Sin fecha";
        if (t.getFechaInicio() != null) {
            try {
                Date date = t.getFechaInicio();
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale.getDefault());
                sdf.setTimeZone(java.util.TimeZone.getTimeZone("America/Lima"));
                fechaStr = sdf.format(date);
            } catch (Exception e) {
                fechaStr = "Fecha no disponible";
            }
        }
        holder.tvFecha.setText(fechaStr);

        // Estado con color
        String estado = t.getEstado() != null ? t.getEstado() : "Sin estado";
        holder.tvEstado.setText(formatEstado(estado));
        holder.tvEstado.setTextColor(getEstadoColor(holder.itemView, estado));

        // Imagen del tour desde Firebase Storage
        if (t.getFotos() != null && !t.getFotos().isEmpty()) {
            String primeraFoto = t.getFotos().get(0);
            Glide.with(holder.itemView.getContext())
                    .load(primeraFoto)
                    .placeholder(R.drawable.ic_image_placeholder)
                    .error(R.drawable.ic_image_placeholder)
                    .into(holder.imgTour);
        } else {
            holder.imgTour.setImageResource(R.drawable.ic_image_placeholder);
        }

        // Botones
        holder.btnVerDetalles.setText("Detalles");
        holder.btnVerMapa.setText("Mapa");

        holder.btnVerDetalles.setOnClickListener(v -> listener.onVerDetalles(t));
        holder.btnVerMapa.setOnClickListener(v -> listener.onVerMapa(t));
    }

    private String formatEstado(String estado) {
        switch (estado) {
            case "publicado":
                return "Próximo";
            case "en_curso":
                return "En Curso";
            case "finalizado":
                return "Finalizado";
            default:
                return estado;
        }
    }

    private int getEstadoColor(View view, String estado) {
        switch (estado) {
            case "publicado":
                return view.getContext().getColor(android.R.color.holo_green_dark);
            case "en_curso":
                return view.getContext().getColor(android.R.color.holo_orange_dark);
            case "finalizado":
                return view.getContext().getColor(android.R.color.darker_gray);
            default:
                return view.getContext().getColor(android.R.color.black);
        }
    }

    @Override
    public int getItemCount() {
        return lista.size();
    }

    static class TourViewHolder extends RecyclerView.ViewHolder {
        ImageView imgTour;
        TextView tvTitulo, tvFecha, tvEstado, tvValoracion;
        MaterialButton btnVerDetalles, btnVerMapa;

        public TourViewHolder(@NonNull View itemView) {
            super(itemView);
            imgTour = itemView.findViewById(R.id.imgTour);
            tvTitulo = itemView.findViewById(R.id.tvTitulo);
            tvValoracion = itemView.findViewById(R.id.tvValoracion);
            tvFecha = itemView.findViewById(R.id.tvFecha);
            tvEstado = itemView.findViewById(R.id.tvEstado);
            btnVerDetalles = itemView.findViewById(R.id.btnVerDetalles);
            btnVerMapa = itemView.findViewById(R.id.btnVerMapa);
        }
    }
}
