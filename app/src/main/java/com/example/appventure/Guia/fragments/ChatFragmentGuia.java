package com.example.appventure.Guia.fragments;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.appventure.Guia.adapters.ChatAdapter;
import com.example.appventure.Guia.models.Chat;
import com.example.appventure.R;
import com.example.appventure.databinding.FragmentGuiaChatBinding;
import com.example.appventure.services.ChatServiceUniversal;

import java.util.ArrayList;
import java.util.List;

public class ChatFragmentGuia extends Fragment {

    private FragmentGuiaChatBinding binding;
    private ChatAdapter adapter;
    private List<Chat> chatList;
    private List<Chat> chatListFull;
    private boolean filtroSoloActivos = false;
    private String query = "";

    private ChatServiceUniversal chatService;

    public ChatFragmentGuia() { }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        try {
            binding = FragmentGuiaChatBinding.inflate(inflater, container, false);

            chatService = new ChatServiceUniversal();

            setupRecyclerView();
            setupFilters();
            setupSearch();
            cargarChatsReales();

            return binding.getRoot();
        } catch (Exception e) {
            Log.e("ChatFragmentGuia", "Error en onCreateView", e);
            Toast.makeText(requireContext(), "Error al cargar chats: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            return null;
        }
    }

    private void setupRecyclerView() {
        try {
            chatList = new ArrayList<>();
            chatListFull = new ArrayList<>();

            if (binding != null && binding.recyclerChats != null) {
                adapter = new ChatAdapter(requireContext(), chatList);
                binding.recyclerChats.setLayoutManager(new LinearLayoutManager(requireContext()));
                binding.recyclerChats.setAdapter(adapter);
            } else {
                Log.e("ChatFragmentGuia", "binding o recyclerChats es null");
            }
        } catch (Exception e) {
            Log.e("ChatFragmentGuia", "Error en setupRecyclerView", e);
        }
    }

    private void setupSearch() {
        binding.etBuscar.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                query = s.toString().trim().toLowerCase();
                filtrarChats();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void setupFilters() {
        binding.chipTodos.setOnClickListener(v -> {
            filtroSoloActivos = false;
            seleccionarChip(true);
            filtrarChats();
        });

        binding.chipActivos.setOnClickListener(v -> {
            filtroSoloActivos = true;
            seleccionarChip(false);
            filtrarChats();
        });

        seleccionarChip(true);
    }

    private void cargarChatsReales() {
        if (chatService == null) {
            Log.e("ChatFragmentGuia", "chatService es null");
            cargarDatosFallback();
            return;
        }
        
        try {
            chatService.obtenerChatsDeUsuariosReales(new ChatServiceUniversal.OnChatsLoadedListener() {
                @Override
                public void onSuccess(List<ChatServiceUniversal.ChatSimulado> chatsSimulados) {
                    try {
                        if (!isAdded() || getContext() == null) {
                            Log.w("ChatFragmentGuia", "Fragment no está adjunto al contexto");
                            return;
                        }

                        chatList.clear();
                        chatListFull.clear();

                        if (chatsSimulados != null) {
                            for (ChatServiceUniversal.ChatSimulado chatSim : chatsSimulados) {
                                if (chatSim != null) {
                                    Chat chat = new Chat(
                                            chatSim.getNombre() != null ? chatSim.getNombre() : "Usuario",
                                            chatSim.getTour() != null ? chatSim.getTour() : "Sin tour",
                                            chatSim.getUltimoMensaje() != null ? chatSim.getUltimoMensaje() : "",
                                            chatSim.getHora() != null ? chatSim.getHora() : "",
                                            R.drawable.default_pfp,
                                            chatSim.getMensajesNoLeidos()
                                    );
                                    chatList.add(chat);
                                    chatListFull.add(chat);
                                }
                            }
                        }

                        if (adapter != null) {
                            adapter.notifyDataSetChanged();
                        }
                        Log.d("ChatFragmentGuia", "Cargados " + chatList.size() + " chats de turistas");

                        if (chatList.isEmpty() && isAdded()) {
                            Toast.makeText(requireContext(), "No hay chats disponibles", Toast.LENGTH_SHORT).show();
                        }
                    } catch (Exception e) {
                        Log.e("ChatFragmentGuia", "Error procesando chats", e);
                    }
                }

                @Override
                public void onError(String error) {
                    if (isAdded() && getContext() != null) {
                        Toast.makeText(requireContext(), "Error al cargar chats", Toast.LENGTH_SHORT).show();
                    }
                    Log.e("ChatFragmentGuia", "Error cargando chats: " + error);
                    cargarDatosFallback();
                }
            });
        } catch (Exception e) {
            Log.e("ChatFragmentGuia", "Error en cargarChatsReales", e);
            cargarDatosFallback();
        }
    }

    private void cargarDatosFallback() {
        try {
            if (chatList == null || chatListFull == null) {
                Log.e("ChatFragmentGuia", "chatList o chatListFull es null en fallback");
                return;
            }

            chatList.clear();
            chatListFull.clear();

            chatList.add(new Chat("Turista Demo", "Machu Picchu", "¿A qué hora nos encontramos?", "10:12 pm", R.drawable.default_pfp, 1));
            chatList.add(new Chat("Usuario Ejemplo", "Valle Sagrado", "Tú: El punto de encuentro es Plaza de Armas", "11:30 am", R.drawable.default_pfp, 0));

            chatListFull.addAll(chatList);
            
            if (adapter != null) {
                adapter.notifyDataSetChanged();
            }

            if (isAdded() && getContext() != null) {
                Toast.makeText(requireContext(), "Usando datos de ejemplo", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Log.e("ChatFragmentGuia", "Error en cargarDatosFallback", e);
        }
    }

    private void seleccionarChip(boolean todosSeleccionado) {
        int colorChip = 0xFF475467;

        if (todosSeleccionado) {
            binding.chipTodos.setBackgroundResource(R.drawable.bg_chip_filled);
            binding.chipTodos.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
            binding.chipActivos.setBackgroundResource(R.drawable.bg_chip_outlined);
            binding.chipActivos.setTextColor(colorChip);
        } else {
            binding.chipActivos.setBackgroundResource(R.drawable.bg_chip_filled);
            binding.chipActivos.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
            binding.chipTodos.setBackgroundResource(R.drawable.bg_chip_outlined);
            binding.chipTodos.setTextColor(colorChip);
        }
    }

    private void filtrarChats() {
        try {
            if (chatList == null || chatListFull == null) {
                Log.e("ChatFragmentGuia", "chatList o chatListFull es null en filtrarChats");
                return;
            }

            List<Chat> filtrados = new ArrayList<>();
            for (Chat c : chatListFull) {
                if (c == null) continue;

                boolean pasaTexto = query.isEmpty() ||
                        (c.getNombre() != null && c.getNombre().toLowerCase().contains(query)) ||
                        (c.getTour() != null && c.getTour().toLowerCase().contains(query));

                boolean pasaEstado = !filtroSoloActivos || c.getUnreadCount() > 0;

                if (pasaTexto && pasaEstado) {
                    filtrados.add(c);
                }
            }

            chatList.clear();
            chatList.addAll(filtrados);
            
            if (adapter != null) {
                adapter.notifyDataSetChanged();
            }
        } catch (Exception e) {
            Log.e("ChatFragmentGuia", "Error en filtrarChats", e);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}