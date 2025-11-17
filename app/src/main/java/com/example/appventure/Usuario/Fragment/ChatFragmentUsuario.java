package com.example.appventure.Usuario.Fragment;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.R;
import com.example.appventure.Usuario.ActivityChatUsuario;
import com.example.appventure.Usuario.Adapter.ChatAdapter;
import com.example.appventure.Usuario.Model.ChatItem;
import com.example.appventure.services.ChatServiceUniversal;

import java.util.ArrayList;
import java.util.List;

public class ChatFragmentUsuario extends Fragment {

    private RecyclerView recyclerChats;
    private ChatServiceUniversal chatService;

    public ChatFragmentUsuario() { }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View root = inflater.inflate(R.layout.fragment_usuario_chat, container, false);

        recyclerChats = root.findViewById(R.id.recyclerChats);
        recyclerChats.setLayoutManager(new LinearLayoutManager(requireContext()));

        // Inicializar servicio de chat
        chatService = new ChatServiceUniversal();

        // Cargar chats reales desde Firebase
        cargarChatsReales();

        return root;
    }

    private void cargarChatsReales() {
        chatService.obtenerChatsDeUsuariosReales(new ChatServiceUniversal.OnChatsLoadedListener() {
            @Override
            public void onSuccess(List<ChatServiceUniversal.ChatSimulado> chatsSimulados) {
                List<ChatItem> chatItems = new ArrayList<>();

                // Convertir ChatSimulado a ChatItem
                for (ChatServiceUniversal.ChatSimulado chatSim : chatsSimulados) {
                    ChatItem item = ChatItem.fromChatSimulado(
                            chatSim.getNombre(),
                            chatSim.getTour(),
                            chatSim.getUltimoMensaje(),
                            chatSim.getHora(),
                            chatSim.getMensajesNoLeidos()
                    );
                    chatItems.add(item);
                }

                // Configurar adapter con datos reales
                ChatAdapter adapter = new ChatAdapter(chatItems, item -> {
                    // Abrir el Activity de chat
                    Intent i = new Intent(requireContext(), ActivityChatUsuario.class);
                    i.putExtra("nombre", item.getTituloToolbar());
                    i.putExtra("tour", item.tour);
                    i.putExtra("avatarResId", item.avatarResId);
                    startActivity(i);
                });

                recyclerChats.setAdapter(adapter);

                Log.d("ChatFragmentUsuario", "Cargados " + chatItems.size() + " chats de guías");

                if (chatItems.isEmpty()) {
                    Toast.makeText(requireContext(), "No hay guías con rol 'guia' en la BD", Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onError(String error) {
                Toast.makeText(requireContext(), "Error: " + error, Toast.LENGTH_SHORT).show();
                Log.e("ChatFragmentUsuario", "Error cargando chats: " + error);

                // Fallback a datos mock
                cargarDatosMock();
            }
        });
    }

    private void cargarDatosMock() {
        List<ChatItem> list = new ArrayList<>();
        list.add(new ChatItem(
                "Guía Demo", "Tour Recomendado",
                "El grupo es de máximo 8 personas", "10:12 pm",
                1, true, R.drawable.default_pfp));
        list.add(new ChatItem(
                "Carlos García", "Cusco Clásico",
                "Tú: ¿Cuánto tiempo de tolerancia hay?", "10:28 pm",
                0, true, R.drawable.default_pfp));
        list.add(new ChatItem(
                "Ana Martínez", "Lima Colonial",
                "Ana: Nos encontramos en Plaza de Armas", "2:45 pm",
                3, true, R.drawable.default_pfp));

        ChatAdapter adapter = new ChatAdapter(list, item -> {
            Intent i = new Intent(requireContext(), ActivityChatUsuario.class);
            i.putExtra("nombre", item.getTituloToolbar());
            i.putExtra("tour", item.tour);
            i.putExtra("avatarResId", item.avatarResId);
            startActivity(i);
        });

        recyclerChats.setAdapter(adapter);

        Toast.makeText(requireContext(), "Usando datos de ejemplo - Turista", Toast.LENGTH_SHORT).show();
    }
}