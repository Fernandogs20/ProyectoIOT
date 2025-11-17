package com.example.appventure.Guia.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.appventure.R;

import java.util.ArrayList;
import java.util.List;

public class ClienteCheckAdapter extends RecyclerView.Adapter<ClienteCheckAdapter.ClienteViewHolder> {

    private List<ClienteCheckItem> clientes;

    public ClienteCheckAdapter() {
        this.clientes = new ArrayList<>();
    }

    public void setClientes(List<ClienteCheckItem> clientes) {
        this.clientes = clientes;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ClienteViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_cliente_check, parent, false);
        return new ClienteViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ClienteViewHolder holder, int position) {
        ClienteCheckItem item = clientes.get(position);
        
        // Nombre
        holder.tvNombre.setText(item.getNombre() != null ? item.getNombre() : "Sin nombre");
        
        // Email
        holder.tvEmail.setText(item.getEmail() != null ? item.getEmail() : "Sin email");
        
        // Foto
        if (item.getFotoUrl() != null && !item.getFotoUrl().isEmpty()) {
            Glide.with(holder.itemView.getContext())
                    .load(item.getFotoUrl())
                    .placeholder(R.drawable.ic_profile)
                    .error(R.drawable.ic_profile)
                    .circleCrop()
                    .into(holder.ivFoto);
        } else {
            holder.ivFoto.setImageResource(R.drawable.ic_profile);
        }
        
        // Estado
        if (item.isCheckIn()) {
            holder.tvEstado.setText("Validado");
            holder.tvEstado.setTextColor(holder.itemView.getContext().getColor(R.color.check_in_text));
            holder.cvEstado.setCardBackgroundColor(holder.itemView.getContext().getColor(R.color.check_in_bg));
        } else {
            holder.tvEstado.setText("Sin validar");
            holder.tvEstado.setTextColor(holder.itemView.getContext().getColor(R.color.pendiente_text));
            holder.cvEstado.setCardBackgroundColor(holder.itemView.getContext().getColor(R.color.pendiente_bg));
        }
    }

    @Override
    public int getItemCount() {
        return clientes.size();
    }

    static class ClienteViewHolder extends RecyclerView.ViewHolder {
        ImageView ivFoto;
        TextView tvNombre, tvEmail, tvEstado;
        CardView cvEstado;

        ClienteViewHolder(View itemView) {
            super(itemView);
            ivFoto = itemView.findViewById(R.id.ivFotoCliente);
            tvNombre = itemView.findViewById(R.id.tvNombreCliente);
            tvEmail = itemView.findViewById(R.id.tvEmailCliente);
            tvEstado = itemView.findViewById(R.id.tvEstadoCliente);
            cvEstado = itemView.findViewById(R.id.cvEstadoCliente);
        }
    }

    /**
     * Clase auxiliar para mostrar información del cliente y su estado
     */
    public static class ClienteCheckItem {
        private String nombre;
        private String email;
        private String fotoUrl;
        private boolean checkIn;

        public ClienteCheckItem(String nombre, String email, String fotoUrl, boolean checkIn) {
            this.nombre = nombre;
            this.email = email;
            this.fotoUrl = fotoUrl;
            this.checkIn = checkIn;
        }

        public String getNombre() { return nombre; }
        public String getEmail() { return email; }
        public String getFotoUrl() { return fotoUrl; }
        public boolean isCheckIn() { return checkIn; }
    }
}
