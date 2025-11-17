package com.example.appventure.Guia.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.R;
import com.example.appventure.models.Tour;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

public class GananciasAdapter extends RecyclerView.Adapter<GananciasAdapter.ViewHolder> {

    private List<Tour> listaTours;

    public GananciasAdapter(List<Tour> listaTours) {
        this.listaTours = listaTours;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_ganancia, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Tour tour = listaTours.get(position);

        // Nombre del tour
        holder.tvTourNombre.setText(tour.getTitulo() != null ? tour.getTitulo() : "Sin título");

        // Fecha del tour
        if (tour.getFechaInicio() != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", new Locale("es", "ES"));
            String fecha = sdf.format(tour.getFechaInicio());
            holder.tvTourFecha.setText(fecha);
        } else {
            holder.tvTourFecha.setText("Sin fecha");
        }

        // Monto ganado
        Double pagoGuia = tour.getPagoGuia();
        if (pagoGuia != null && pagoGuia > 0) {
            holder.tvMonto.setText(String.format(Locale.getDefault(), "S/ %.2f", pagoGuia));
        } else {
            holder.tvMonto.setText("S/ 0.00");
        }
    }

    @Override
    public int getItemCount() {
        return listaTours != null ? listaTours.size() : 0;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTourNombre, tvTourFecha, tvMonto;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTourNombre = itemView.findViewById(R.id.tvTourNombre);
            tvTourFecha = itemView.findViewById(R.id.tvTourFecha);
            tvMonto = itemView.findViewById(R.id.tvMonto);
        }
    }
}
