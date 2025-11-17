package com.example.appventure.Usuario;

import android.os.Bundle;
import android.util.Log;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.Guia.adapters.MensajeAdapter;
import com.example.appventure.Guia.models.Mensaje;
import com.example.appventure.R;
import com.example.appventure.services.ChatServiceUniversal;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ActivityChatUsuario extends AppCompatActivity {

    private RecyclerView recyclerMensajes;
    private MensajeAdapter adapter;
    private List<Mensaje> listaMensajes = new ArrayList<>();
    private EditText edtMensaje;

    private ChatServiceUniversal chatService;
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private String otroUsuarioId;
    private String chatId;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_general_chat);

        // Inicializar Firebase
        chatService = new ChatServiceUniversal();
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        MaterialToolbar toolbar = findViewById(R.id.toolbarChat);
        ImageView ivAvatarChat = toolbar.findViewById(R.id.ivAvatarChat);
        TextView tvNombreChat = toolbar.findViewById(R.id.tvNombreChat);
        ImageButton btnOpciones = toolbar.findViewById(R.id.btnOpciones);

        String nombre = getIntent().getStringExtra("nombre");
        String tour = getIntent().getStringExtra("tour");
        int avatarResId = getIntent().getIntExtra("avatarResId", R.drawable.default_pfp);

        tvNombreChat.setText(nombre + " (" + tour + ")");
        ivAvatarChat.setImageResource(avatarResId);

        toolbar.setNavigationOnClickListener(v -> finish());
        btnOpciones.setOnClickListener(v -> {
            // TODO: mostrar menú (acciones del chat)
        });

        // Configurar RecyclerView de mensajes
        recyclerMensajes = findViewById(R.id.recyclerMensajes);
        edtMensaje = findViewById(R.id.edtMensaje);
        ImageButton btnEnviar = findViewById(R.id.btnEnviar);

        adapter = new MensajeAdapter(listaMensajes, this);
        recyclerMensajes.setLayoutManager(new LinearLayoutManager(this));
        recyclerMensajes.setAdapter(adapter);

        // Buscar el ID del otro usuario y configurar chat real
        buscarOtroUsuario(nombre);

        // Configurar envío de mensajes
        btnEnviar.setOnClickListener(v -> enviarMensajeReal());
    }

    private void buscarOtroUsuario(String nombreCompleto) {
        db.collection("usuarios")
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    for (QueryDocumentSnapshot document : querySnapshot) {
                        try {
                            String nombre = document.getString("nombre");
                            String apellido = document.getString("apellido");
                            String nombreCompletoDoc = (nombre != null ? nombre : "") +
                                    (apellido != null ? " " + apellido : "");

                            if (nombreCompletoDoc.trim().equals(nombreCompleto.trim())) {
                                otroUsuarioId = document.getId();
                                chatId = generarChatId(auth.getCurrentUser().getUid(), otroUsuarioId);

                                Log.d("ActivityChatUsuario", "Encontrado usuario: " + nombreCompleto + " ID: " + otroUsuarioId);

                                // Cargar mensajes reales del chat
                                cargarMensajesReales();
                                return;
                            }
                        } catch (Exception e) {
                            Log.e("ActivityChatUsuario", "Error procesando usuario: " + e.getMessage());
                        }
                    }

                    // Si no encuentra el usuario, usar modo demo
                    Log.w("ActivityChatUsuario", "No se encontró usuario: " + nombreCompleto + ", usando modo demo");
                    cargarMensajesDemo(nombreCompleto);
                })
                .addOnFailureListener(e -> {
                    Log.e("ActivityChatUsuario", "Error buscando usuario: " + e.getMessage());
                    cargarMensajesDemo(nombreCompleto);
                });
    }

    private void cargarMensajesReales() {
        if (chatId == null) return;

        db.collection("chats").document(chatId)
                .collection("mensajes")
                .orderBy("timestamp", Query.Direction.ASCENDING)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Log.e("ActivityChatUsuario", "Error cargando mensajes: " + error.getMessage());
                        return;
                    }

                    if (value != null) {
                        listaMensajes.clear();
                        String currentUserId = auth.getCurrentUser().getUid();

                        for (QueryDocumentSnapshot doc : value) {
                            try {
                                String texto = doc.getString("texto");
                                String autorId = doc.getString("autorId");
                                com.google.firebase.Timestamp timestamp = doc.getTimestamp("timestamp");

                                if (texto != null && autorId != null && timestamp != null) {
                                    SimpleDateFormat sdf = new SimpleDateFormat("hh:mm a", Locale.getDefault());
                                    String hora = sdf.format(timestamp.toDate());

                                    // Determinar si es mensaje saliente (del usuario actual)
                                    boolean esSaliente = autorId.equals(currentUserId);
                                    if (esSaliente) {
                                        hora += " ✓✓";
                                    }

                                    Mensaje mensaje = new Mensaje(texto, hora, esSaliente);
                                    listaMensajes.add(mensaje);
                                }
                            } catch (Exception e) {
                                Log.e("ActivityChatUsuario", "Error procesando mensaje: " + e.getMessage());
                            }
                        }

                        adapter.notifyDataSetChanged();
                        if (!listaMensajes.isEmpty()) {
                            recyclerMensajes.scrollToPosition(listaMensajes.size() - 1);
                        }

                        Log.d("ActivityChatUsuario", "Cargados " + listaMensajes.size() + " mensajes reales");
                    }
                });
    }

    private void enviarMensajeReal() {
        String texto = edtMensaje.getText().toString().trim();
        if (!texto.isEmpty() && otroUsuarioId != null) {
            chatService.enviarMensajeReal(otroUsuarioId, texto, new ChatServiceUniversal.OnMensajeEnviadoListener() {
                @Override
                public void onSuccess() {
                    edtMensaje.setText("");
                    Log.d("ActivityChatUsuario", "Mensaje enviado correctamente");
                    // Los mensajes se actualizarán automáticamente via el listener
                }

                @Override
                public void onError(String error) {
                    Toast.makeText(ActivityChatUsuario.this, "Error enviando mensaje: " + error, Toast.LENGTH_SHORT).show();
                    Log.e("ActivityChatUsuario", "Error enviando mensaje: " + error);
                }
            });
        } else if (otroUsuarioId == null) {
            // Fallback al sistema demo si no hay conexión real
            enviarMensajeDemo();
        }
    }

    private void enviarMensajeDemo() {
        String texto = edtMensaje.getText().toString().trim();
        if (!texto.isEmpty()) {
            String hora = new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(new Date());

            listaMensajes.add(new Mensaje(texto, hora + " ✓✓", true));
            adapter.notifyItemInserted(listaMensajes.size() - 1);
            recyclerMensajes.scrollToPosition(listaMensajes.size() - 1);
            edtMensaje.setText("");

            // Respuesta automática demo
            String nombreGuia = getIntent().getStringExtra("nombre");
            String respuestaGuia = generarRespuestaGuia(texto, nombreGuia);

            listaMensajes.add(new Mensaje(respuestaGuia, hora, false));
            adapter.notifyItemInserted(listaMensajes.size() - 1);
            recyclerMensajes.scrollToPosition(listaMensajes.size() - 1);
        }
    }

    private void cargarMensajesDemo(String nombreGuia) {
        // Mensajes demo para cuando no hay conexión real
        listaMensajes.add(new Mensaje("Hola " + nombreGuia + ", ¿cómo está el clima para el tour?", "09:00 AM ✓✓", true));
        listaMensajes.add(new Mensaje("El clima está perfecto para el tour", "09:05 AM", false));
        listaMensajes.add(new Mensaje("¡Perfecto! Nos vemos mañana", "09:10 AM ✓✓", true));

        adapter.notifyDataSetChanged();
        recyclerMensajes.scrollToPosition(listaMensajes.size() - 1);

        Toast.makeText(this, "Modo demo - Usuario no encontrado en BD", Toast.LENGTH_SHORT).show();
    }

    private String generarRespuestaGuia(String mensajeTurista, String nombreGuia) {
        String texto = mensajeTurista.toLowerCase();

        if (texto.contains("hora") || texto.contains("tiempo")) {
            return nombreGuia + ": El encuentro es a las 6:00 AM";
        } else if (texto.contains("lugar") || texto.contains("donde")) {
            return nombreGuia + ": En Plaza de Armas, frente a la catedral";
        } else if (texto.contains("documento") || texto.contains("llevar")) {
            return nombreGuia + ": Solo tu DNI y ropa cómoda";
        } else if (texto.contains("clima") || texto.contains("lluvia")) {
            return nombreGuia + ": El clima está perfecto para el tour";
        } else if (texto.contains("transporte")) {
            return nombreGuia + ": Sí, incluye transporte desde el hotel";
        } else if (texto.contains("gracias")) {
            return nombreGuia + ": ¡De nada! Nos vemos mañana";
        } else {
            return nombreGuia + ": Perfecto, cualquier duda me avisas";
        }
    }

    private String generarChatId(String userId1, String userId2) {
        return userId1.compareTo(userId2) < 0 ?
                "chat_" + userId1.substring(0, 8) + "_" + userId2.substring(0, 8) :
                "chat_" + userId2.substring(0, 8) + "_" + userId1.substring(0, 8);
    }
}