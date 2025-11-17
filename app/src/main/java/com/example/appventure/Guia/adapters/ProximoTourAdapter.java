package com.example.appventure.Guia.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.R;
import com.example.appventure.models.Tour;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.GeoPoint;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ProximoTourAdapter extends RecyclerView.Adapter<ProximoTourAdapter.ViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(Tour tour);
    }

    private List<Tour> lista;
    private OnItemClickListener listener;

    public ProximoTourAdapter(List<Tour> lista, OnItemClickListener listener) {
        this.lista = lista;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_proximo_tour_card, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Tour t = lista.get(position);

        holder.txtNombreTour.setText(t.getTitulo() != null ? t.getTitulo() : "Sin título");
        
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
        holder.txtFechaTour.setText(fechaStr);

        // Ubicación desde primer GeoPoint
        String ubicacionStr = "Sin ubicación";
        if (t.getUbicaciones() != null && !t.getUbicaciones().isEmpty()) {
            GeoPoint geoPoint = t.getUbicaciones().get(0);
            ubicacionStr = String.format(Locale.getDefault(), 
                    "%.5f, %.5f", geoPoint.getLatitude(), geoPoint.getLongitude());
        }
        holder.txtUbicacionTour.setText(ubicacionStr);

        holder.btnVerMapa.setOnClickListener(v -> {
            if (listener != null) listener.onItemClick(t);
        });
        
        holder.btnIrChat.setOnClickListener(v -> {
            if (listener != null) listener.onItemClick(t);
        });
    }

    @Override
    public int getItemCount() {
        return lista.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView txtTituloProximo, txtNombreTour, txtFechaTour, txtUbicacionTour;
        MaterialButton btnVerMapa, btnIrChat;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            txtTituloProximo = itemView.findViewById(R.id.txtTituloProximo);
            txtNombreTour = itemView.findViewById(R.id.txtNombreTour);
            txtFechaTour = itemView.findViewById(R.id.txtFechaTour);
            txtUbicacionTour = itemView.findViewById(R.id.txtUbicacionTour);
            btnVerMapa = itemView.findViewById(R.id.btnVerMapa);
            btnIrChat = itemView.findViewById(R.id.btnIrChat);
        }
    }
}
