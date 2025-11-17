package com.example.appventure.Usuario.Adapter;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.RatingBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.appventure.R;
import com.example.appventure.Usuario.Model.Reserva;

import java.util.ArrayList;
import java.util.List;

public class ReservasListaAdapter extends RecyclerView.Adapter<ReservasListaAdapter.ReservaVH> {

    public interface OnReservaClick {
        void onClick(Reserva r, int position);
    }

    private final List<Reserva> data;
    private final OnReservaClick listener;

    public ReservasListaAdapter(List<Reserva> data, OnReservaClick listener) {
        this.data = data != null ? data : new ArrayList<Reserva>();
        this.listener = listener;
    }

    public void replaceAll(List<Reserva> nuevos) {
        this.data.clear();
        if (nuevos != null) this.data.addAll(nuevos);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ReservaVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_reserva, parent, false);
        return new ReservaVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull final ReservaVH h, int position) {
        final Reserva r = data.get(position);

        if (!TextUtils.isEmpty(r.getImagenUrl())) {
            Glide.with(h.imgLugar.getContext())
                    .load(r.getImagenUrl())
                    .centerCrop()
                    .into(h.imgLugar);
        } else {
            h.imgLugar.setImageResource(R.drawable.machu_picchu);
        }

        h.tvNombre.setText(text(r.getNombreLugar()));
        h.tvUbicacion.setText(text(r.getUbicacion()));
        h.tvFecha.setText(text(r.getFecha()));
        h.tvRating.setText(TextUtils.isEmpty(r.getRating()) ? "-" : r.getRating());

        h.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) {
                    int pos = h.getBindingAdapterPosition();
                    if (pos != RecyclerView.NO_POSITION) {
                        listener.onClick(r, pos);
                    }
                }
            }
        });
    }

    @Override
    public int getItemCount() { return data.size(); }

    static class ReservaVH extends RecyclerView.ViewHolder {
        ImageView imgLugar;
        TextView tvNombre, tvUbicacion, tvFecha, tvRating;

        ReservaVH(@NonNull View itemView) {
            super(itemView);
            imgLugar   = itemView.findViewById(R.id.imgLugar);
            tvNombre   = itemView.findViewById(R.id.tvNombre);
            tvUbicacion= itemView.findViewById(R.id.tvUbicacion);
            tvFecha    = itemView.findViewById(R.id.tvFecha);
            tvRating   = itemView.findViewById(R.id.tvRating);
        }
    }

    private static String text(String s) { return (s == null || s.trim().isEmpty()) ? "-" : s.trim(); }
}