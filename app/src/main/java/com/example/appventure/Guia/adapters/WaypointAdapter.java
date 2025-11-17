package com.example.appventure.Guia.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.R;
import com.google.firebase.firestore.GeoPoint;

import java.util.List;
import java.util.Locale;

public class WaypointAdapter extends RecyclerView.Adapter<WaypointAdapter.WaypointViewHolder> {

    private final List<GeoPoint> ubicaciones;

    public WaypointAdapter(List<GeoPoint> ubicaciones) {
        this.ubicaciones = ubicaciones;
    }

    @NonNull
    @Override
    public WaypointViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_waypoint, parent, false);
        return new WaypointViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull WaypointViewHolder holder, int position) {
        GeoPoint ubicacion = ubicaciones.get(position);
        
        // Número de parada
        holder.tvNumeroParada.setText(String.valueOf(position + 1));
        
        // Título según posición
        String titulo;
        if (position == 0) {
            titulo = "Inicio del recorrido";
        } else if (position == ubicaciones.size() - 1) {
            titulo = "Fin del recorrido";
        } else {
            titulo = "Parada " + (position + 1);
        }
        holder.tvTituloParada.setText(titulo);
        
        // Coordenadas
        String coordenadas = String.format(Locale.getDefault(), 
                "%.4f, %.4f", 
                ubicacion.getLatitude(), 
                ubicacion.getLongitude());
        holder.tvCoordenadas.setText(coordenadas);
    }

    @Override
    public int getItemCount() {
        return ubicaciones != null ? ubicaciones.size() : 0;
    }

    static class WaypointViewHolder extends RecyclerView.ViewHolder {
        TextView tvNumeroParada, tvTituloParada, tvCoordenadas;

        public WaypointViewHolder(@NonNull View itemView) {
            super(itemView);
            tvNumeroParada = itemView.findViewById(R.id.tvNumeroParada);
            tvTituloParada = itemView.findViewById(R.id.tvTituloParada);
            tvCoordenadas = itemView.findViewById(R.id.tvCoordenadas);
        }
    }
}
