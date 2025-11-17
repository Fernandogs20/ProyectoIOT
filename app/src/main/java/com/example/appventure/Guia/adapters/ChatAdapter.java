package com.example.appventure.Guia.adapters;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.Guia.activities.ChatDetalleGuiaActivity;
import com.example.appventure.Guia.models.Chat;
import com.example.appventure.R;

import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.ChatViewHolder> {

    private final Context context;
    private final List<Chat> chatList;

    // ✅ Constructor: primero Context, luego Lista
    public ChatAdapter(Context context, List<Chat> chatList) {
        this.context = context;
        this.chatList = chatList;
    }

    @NonNull
    @Override
    public ChatViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_chat, parent, false);
        return new ChatViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ChatViewHolder holder, int position) {
        try {
            if (position < 0 || position >= chatList.size()) {
                return;
            }

            Chat chat = chatList.get(position);
            if (chat == null) {
                return;
            }

            // Asignar valores con validaciones
            String nombre = chat.getNombre() != null ? chat.getNombre() : "Usuario";
            String tour = chat.getTour() != null ? chat.getTour() : "Sin tour";
            String mensaje = chat.getUltimoMensaje() != null ? chat.getUltimoMensaje() : "";
            String hora = chat.getHora() != null ? chat.getHora() : "";

            holder.tvNombreTour.setText(nombre + "  (" + tour + ")");
            holder.tvPreview.setText(mensaje);
            holder.tvHora.setText(hora);
            holder.ivAvatar.setImageResource(chat.getAvatar());

            // Badge de mensajes no leídos
            if (chat.getUnreadCount() > 0) {
                holder.badge.setVisibility(View.VISIBLE);
                holder.tvBadgeCount.setText(String.valueOf(chat.getUnreadCount()));
            } else {
                holder.badge.setVisibility(View.GONE);
            }

            // Click → abrir ChatDetalleGuiaActivity
            holder.itemView.setOnClickListener(v -> {
                try {
                    Intent intent = new Intent(context, ChatDetalleGuiaActivity.class);
                    intent.putExtra("nombre", nombre);
                    intent.putExtra("tour", tour);
                    intent.putExtra("avatar", chat.getAvatar());
                    context.startActivity(intent);
                } catch (Exception e) {
                    android.util.Log.e("ChatAdapter", "Error al abrir chat detalle", e);
                }
            });
        } catch (Exception e) {
            android.util.Log.e("ChatAdapter", "Error en onBindViewHolder", e);
        }
    }

    @Override
    public int getItemCount() {
        return chatList != null ? chatList.size() : 0;
    }

    public static class ChatViewHolder extends RecyclerView.ViewHolder {
        ImageView ivAvatar;
        TextView tvNombreTour, tvPreview, tvHora, tvBadgeCount;
        FrameLayout badge;

        public ChatViewHolder(@NonNull View itemView) {
            super(itemView);
            ivAvatar = itemView.findViewById(R.id.ivAvatar);
            tvNombreTour = itemView.findViewById(R.id.tvNombreTour);
            tvPreview = itemView.findViewById(R.id.tvPreview);
            tvHora = itemView.findViewById(R.id.tvHora);
            badge = itemView.findViewById(R.id.badge);
            tvBadgeCount = itemView.findViewById(R.id.tvBadgeCount);
        }
    }
}
