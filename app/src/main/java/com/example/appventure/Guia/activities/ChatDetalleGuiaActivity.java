package com.example.appventure.Guia.activities;

import android.os.Bundle;
import android.util.Log;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.Guia.adapters.MensajeAdapter;
import com.example.appventure.Guia.models.Mensaje;
import com.example.appventure.R;
import com.example.appventure.services.ChatServiceUniversal;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ChatDetalleGuiaActivity extends AppCompatActivity {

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
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_general_chat);

        // Inicializar Firebase
        chatService = new ChatServiceUniversal();
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        // Recibir datos del intent
        String nombre = getIntent().getStringExtra("nombre");
        String tour = getIntent().getStringExtra("tour");
        int avatarRes = getIntent().getIntExtra("avatar", R.drawable.default_pfp);

        // Toolbar
        ImageView ivAvatarChat = findViewById(R.id.ivAvatarChat);
        TextView tvNombreChat = findViewById(R.id.tvNombreChat);
        findViewById(R.id.toolbarChat).setOnClickListener(v -> onBackPressed());

        ivAvatarChat.setImageResource(avatarRes);
        tvNombreChat.setText(nombre + " (" + tour + ")");

        recyclerMensajes = findViewById(R.id.recyclerMensajes);
        edtMensaje = findViewById(R.id.edtMensaje);
        ImageButton btnEnviar = findViewById(R.id.btnEnviar);

        adapter = new MensajeAdapter(listaMensajes, this);
        recyclerMensajes.setLayoutManager(new LinearLayoutManager(this));
        recyclerMensajes.setAdapter(adapter);

        // Buscar el ID del otro usuario (turista) y configurar chat real
        buscarOtroUsuario(nombre);

        // Configurar envío de mensajes reales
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

                                Log.d("ChatDetalleGuia", "Encontrado turista: " + nombreCompleto + " ID: " + otroUsuarioId);

                                // Cargar mensajes reales del chat
                                cargarMensajesReales();
                                return;
                            }
                        } catch (Exception e) {
                            Log.e("ChatDetalleGuia", "Error procesando usuario: " + e.getMessage());
                        }
                    }

                    // Si no encuentra el usuario, usar modo demo
                    Log.w("ChatDetalleGuia", "No se encontró turista: " + nombreCompleto + ", usando modo demo");
                    cargarMensajesDemo(nombreCompleto);
                })
                .addOnFailureListener(e -> {
                    Log.e("ChatDetalleGuia", "Error buscando usuario: " + e.getMessage());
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
                        Log.e("ChatDetalleGuia", "Error cargando mensajes: " + error.getMessage());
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

                                    // Determinar si es mensaje saliente (del guía actual)
                                    boolean esSaliente = autorId.equals(currentUserId);
                                    if (esSaliente) {
                                        hora += " ✓✓";
                                    }

                                    Mensaje mensaje = new Mensaje(texto, hora, esSaliente);
                                    listaMensajes.add(mensaje);
                                }
                            } catch (Exception e) {
                                Log.e("ChatDetalleGuia", "Error procesando mensaje: " + e.getMessage());
                            }
                        }

                        adapter.notifyDataSetChanged();
                        if (!listaMensajes.isEmpty()) {
                            recyclerMensajes.scrollToPosition(listaMensajes.size() - 1);
                        }

                        Log.d("ChatDetalleGuia", "Cargados " + listaMensajes.size() + " mensajes reales");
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
                    Log.d("ChatDetalleGuia", "Mensaje enviado correctamente");
                    // Los mensajes se actualizarán automáticamente via el listener
                }

                @Override
                public void onError(String error) {
                    Toast.makeText(ChatDetalleGuiaActivity.this, "Error enviando mensaje: " + error, Toast.LENGTH_SHORT).show();
                    Log.e("ChatDetalleGuia", "Error enviando mensaje: " + error);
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

            // Respuesta automática del turista (demo)
            String nombreTurista = getIntent().getStringExtra("nombre");
            String respuestaTurista = generarRespuestaTurista(texto, nombreTurista);

            listaMensajes.add(new Mensaje(respuestaTurista, hora, false));
            adapter.notifyItemInserted(listaMensajes.size() - 1);
            recyclerMensajes.scrollToPosition(listaMensajes.size() - 1);
        }
    }

    private void cargarMensajesDemo(String nombreTurista) {
        // Mensajes demo contextuales para guías
        if ("Bruno Imanol".equals(nombreTurista)) {
            listaMensajes.add(new Mensaje("Buenas noches, ¿cuánto tiempo de tolerancia habrá?", "10:15 AM ✓✓", false));
            listaMensajes.add(new Mensaje("Hola Bruno, el tiempo de tolerancia es de 10 minutos.", "10:30 AM", true));
            listaMensajes.add(new Mensaje("Gracias por la aclaración", "10:35 AM ✓✓", false));
        } else if ("Sofía Vergara".equals(nombreTurista)) {
            listaMensajes.add(new Mensaje("¿El tour incluye almuerzo?", "09:15 AM ✓✓", false));
            listaMensajes.add(new Mensaje("Sí, incluye almuerzo típico", "09:20 AM", true));
            listaMensajes.add(new Mensaje("Perfecto, nos vemos mañana", "09:25 AM ✓✓", false));
        } else {
            // Mensajes genéricos
            listaMensajes.add(new Mensaje("Hola " + nombreTurista + ", este es tu chat del tour", "09:00 AM", true));
            listaMensajes.add(new Mensaje("¡Hola! Gracias por contactarme", "09:05 AM ✓✓", false));
        }

        adapter.notifyDataSetChanged();
        recyclerMensajes.scrollToPosition(listaMensajes.size() - 1);

        Toast.makeText(this, "Modo demo - Turista no encontrado en BD", Toast.LENGTH_SHORT).show();
    }

    private String generarRespuestaTurista(String mensajeGuia, String nombreTurista) {
        // Respuestas automáticas del turista para demo
        String texto = mensajeGuia.toLowerCase();

        if (texto.contains("encuentro") || texto.contains("plaza")) {
            return nombreTurista + ": Perfecto, estaré ahí puntual";
        } else if (texto.contains("llevar") || texto.contains("documento")) {
            return nombreTurista + ": Entendido, llevaré mi DNI";
        } else if (texto.contains("clima") || texto.contains("sol")) {
            return nombreTurista + ": Gracias, llevaré protector solar";
        } else if (texto.contains("transporte")) {
            return nombreTurista + ": Excelente, nos vemos mañana";
        } else if (texto.contains("tolerancia") || texto.contains("minutos")) {
            return nombreTurista + ": Perfecto, seré puntual";
        } else {
            return nombreTurista + ": Muchas gracias por la información";
        }
    }

    private String generarChatId(String userId1, String userId2) {
        return userId1.compareTo(userId2) < 0 ?
                "chat_" + userId1.substring(0, 8) + "_" + userId2.substring(0, 8) :
                "chat_" + userId2.substring(0, 8) + "_" + userId1.substring(0, 8);
    }
}