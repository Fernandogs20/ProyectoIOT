package com.example.appventure.services;

import android.util.Log;
import com.example.appventure.models.Usuario;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.Timestamp;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ChatServiceUniversal {
    private static final String TAG = "ChatServiceUniversal";

    private FirebaseFirestore db;
    private FirebaseAuth auth;

    public ChatServiceUniversal() {
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
    }

    // NUEVO: Crear chat real entre dos usuarios específicos
    public void crearChatReal(String otroUsuarioId, String tourId, OnChatRealCreatedListener listener) {
        String miId = auth.getCurrentUser().getUid();
        String chatId = generarChatId(miId, otroUsuarioId);

        // Verificar si ya existe
        db.collection("chats").document(chatId)
                .get()
                .addOnSuccessListener(document -> {
                    if (document.exists()) {
                        listener.onSuccess(chatId);
                    } else {
                        // Crear nuevo chat real
                        Map<String, Object> nuevoChat = new HashMap<>();
                        nuevoChat.put("participantes", List.of(miId, otroUsuarioId));
                        nuevoChat.put("tourId", tourId != null ? tourId : "tour_general");
                        nuevoChat.put("fechaCreacion", Timestamp.now());
                        nuevoChat.put("ultimoMensaje", "Chat iniciado");
                        nuevoChat.put("ultimoMensajeTimestamp", Timestamp.now());
                        nuevoChat.put("ultimoMensajePor", miId);

                        db.collection("chats").document(chatId)
                                .set(nuevoChat)
                                .addOnSuccessListener(aVoid -> {
                                    Log.d(TAG, "Chat real creado: " + chatId);
                                    listener.onSuccess(chatId);
                                })
                                .addOnFailureListener(e -> listener.onError(e.getMessage()));
                    }
                });
    }

    // NUEVO: Enviar mensaje real que aparezca en ambos dispositivos
    public void enviarMensajeReal(String otroUsuarioId, String texto, OnMensajeEnviadoListener listener) {
        String miId = auth.getCurrentUser().getUid();
        String chatId = generarChatId(miId, otroUsuarioId);

        // Obtener mi nombre
        db.collection("usuarios").document(miId)
                .get()
                .addOnSuccessListener(userDoc -> {
                    String miNombre = "Usuario";
                    if (userDoc.exists()) {
                        Usuario usuario = userDoc.toObject(Usuario.class);
                        if (usuario != null) {
                            miNombre = usuario.getNombreCompleto();
                        }
                    }

                    Map<String, Object> mensaje = new HashMap<>();
                    mensaje.put("texto", texto);
                    mensaje.put("autorId", miId);
                    mensaje.put("autorNombre", miNombre);
                    mensaje.put("timestamp", Timestamp.now());
                    mensaje.put("leido", false);

                    // Primero crear el chat si no existe
                    crearChatReal(otroUsuarioId, "tour_general", new OnChatRealCreatedListener() {
                        @Override
                        public void onSuccess(String chatIdCreated) {
                            // Luego agregar el mensaje
                            db.collection("chats").document(chatIdCreated)
                                    .collection("mensajes")
                                    .add(mensaje)
                                    .addOnSuccessListener(docRef -> {
                                        // Actualizar último mensaje del chat
                                        Map<String, Object> updates = new HashMap<>();
                                        updates.put("ultimoMensaje", texto);
                                        updates.put("ultimoMensajeTimestamp", Timestamp.now());
                                        updates.put("ultimoMensajePor", miId);

                                        db.collection("chats").document(chatIdCreated).update(updates);
                                        listener.onSuccess();
                                    })
                                    .addOnFailureListener(e -> listener.onError(e.getMessage()));
                        }

                        @Override
                        public void onError(String error) {
                            listener.onError(error);
                        }
                    });
                });
    }

    // NUEVO: Obtener chats reales del usuario actual
    public void obtenerChatsReales(OnChatsRealesListener listener) {
        String currentUserId = auth.getCurrentUser().getUid();

        db.collection("chats")
                .whereArrayContains("participantes", currentUserId)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Log.e(TAG, "Error obteniendo chats reales", error);
                        listener.onError(error.getMessage());
                        return;
                    }

                    if (value != null) {
                        List<ChatReal> chatsReales = new ArrayList<>();

                        for (QueryDocumentSnapshot document : value) {
                            try {
                                List<String> participantes = (List<String>) document.get("participantes");
                                String ultimoMensaje = document.getString("ultimoMensaje");
                                Timestamp timestamp = document.getTimestamp("ultimoMensajeTimestamp");
                                String ultimoMensajePor = document.getString("ultimoMensajePor");

                                if (participantes != null && participantes.size() >= 2) {
                                    // Encontrar el ID del otro usuario
                                    String otroUsuarioId = null;
                                    for (String participante : participantes) {
                                        if (!participante.equals(currentUserId)) {
                                            otroUsuarioId = participante;
                                            break;
                                        }
                                    }

                                    if (otroUsuarioId != null) {
                                        ChatReal chatReal = new ChatReal(
                                                document.getId(),
                                                otroUsuarioId,
                                                ultimoMensaje != null ? ultimoMensaje : "Sin mensajes",
                                                timestamp,
                                                ultimoMensajePor
                                        );
                                        chatsReales.add(chatReal);
                                    }
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error procesando chat: " + e.getMessage());
                            }
                        }

                        listener.onSuccess(chatsReales);
                    }
                });
    }

    // ACTUALIZADO: Usar chats reales primero, fallback a simulados
    public void obtenerChatsDeUsuariosReales(OnChatsLoadedListener listener) {
        // Intentar obtener chats reales primero
        obtenerChatsReales(new OnChatsRealesListener() {
            @Override
            public void onSuccess(List<ChatReal> chatsReales) {
                if (!chatsReales.isEmpty()) {
                    // Convertir chats reales a simulados para compatibilidad
                    convertirChatsReales(chatsReales, listener);
                } else {
                    // Fallback a chats simulados si no hay reales
                    obtenerChatsSimulados(listener);
                }
            }

            @Override
            public void onError(String error) {
                // Fallback a chats simulados si hay error
                obtenerChatsSimulados(listener);
            }
        });
    }

    private void convertirChatsReales(List<ChatReal> chatsReales, OnChatsLoadedListener listener) {
        List<ChatSimulado> chatsSimulados = new ArrayList<>();
        int processedCount = 0;

        for (ChatReal chatReal : chatsReales) {
            // Obtener información del otro usuario
            db.collection("usuarios").document(chatReal.otroUsuarioId)
                    .get()
                    .addOnSuccessListener(userDoc -> {
                        String nombre = "Usuario";
                        String tour = "Chat General";

                        if (userDoc.exists()) {
                            Usuario usuario = userDoc.toObject(Usuario.class);
                            if (usuario != null) {
                                nombre = usuario.getNombreCompleto();
                                tour = usuario.getRol() != null && usuario.getRol().equals("guia") ?
                                        "Servicios de Guía" : "Consulta de Tour";
                            }
                        }

                        String hora = "Ahora";
                        if (chatReal.ultimoMensajeTimestamp != null) {
                            SimpleDateFormat sdf = new SimpleDateFormat("hh:mm a", Locale.getDefault());
                            hora = sdf.format(chatReal.ultimoMensajeTimestamp.toDate());
                        }

                        ChatSimulado chatSim = new ChatSimulado(
                                nombre,
                                tour,
                                chatReal.ultimoMensaje,
                                hora,
                                0 // Por ahora no contamos mensajes no leídos
                        );

                        chatsSimulados.add(chatSim);

                        // Verificar si hemos procesado todos
                        if (chatsSimulados.size() == chatsReales.size()) {
                            listener.onSuccess(chatsSimulados);
                        }
                    })
                    .addOnFailureListener(e -> {
                        // Agregar chat con información básica si falla
                        ChatSimulado chatSim = new ChatSimulado(
                                "Usuario",
                                "Chat",
                                chatReal.ultimoMensaje,
                                "Ahora",
                                0
                        );
                        chatsSimulados.add(chatSim);

                        if (chatsSimulados.size() == chatsReales.size()) {
                            listener.onSuccess(chatsSimulados);
                        }
                    });
        }
    }

    private void obtenerChatsSimulados(OnChatsLoadedListener listener) {
        String currentUserId = auth.getCurrentUser().getUid();

        db.collection("usuarios").document(currentUserId)
                .get()
                .addOnSuccessListener(userDoc -> {
                    if (!userDoc.exists()) {
                        listener.onError("Usuario no encontrado");
                        return;
                    }

                    Usuario currentUser = userDoc.toObject(Usuario.class);
                    String currentUserRole = (currentUser != null && currentUser.getRol() != null)
                            ? currentUser.getRol() : "usuario";

                    String targetRole = currentUserRole.equals("guia") ? "usuario" : "guia";

                    db.collection("usuarios")
                            .whereEqualTo("rol", targetRole)
                            .limit(10)
                            .get()
                            .addOnSuccessListener(querySnapshot -> {
                                List<ChatSimulado> chats = new ArrayList<>();

                                for (QueryDocumentSnapshot document : querySnapshot) {
                                    try {
                                        Usuario otroUsuario = document.toObject(Usuario.class);
                                        if (otroUsuario != null) {
                                            ChatSimulado chat = new ChatSimulado(
                                                    otroUsuario.getNombreCompleto(),
                                                    currentUserRole.equals("guia") ? "Consulta Turista" : "Servicios Guía",
                                                    "Toca para iniciar conversación",
                                                    "Nuevo",
                                                    0
                                            );
                                            chats.add(chat);
                                        }
                                    } catch (Exception e) {
                                        Log.e(TAG, "Error procesando usuario: " + e.getMessage());
                                    }
                                }

                                listener.onSuccess(chats);
                            })
                            .addOnFailureListener(e -> listener.onError(e.getMessage()));
                })
                .addOnFailureListener(e -> listener.onError(e.getMessage()));
    }

    private String generarChatId(String userId1, String userId2) {
        return userId1.compareTo(userId2) < 0 ?
                "chat_" + userId1.substring(0, 8) + "_" + userId2.substring(0, 8) :
                "chat_" + userId2.substring(0, 8) + "_" + userId1.substring(0, 8);
    }




    // Clases de datos
    public static class ChatReal {
        public String chatId;
        public String otroUsuarioId;
        public String ultimoMensaje;
        public Timestamp ultimoMensajeTimestamp;
        public String ultimoMensajePor;

        public ChatReal(String chatId, String otroUsuarioId, String ultimoMensaje,
                        Timestamp ultimoMensajeTimestamp, String ultimoMensajePor) {
            this.chatId = chatId;
            this.otroUsuarioId = otroUsuarioId;
            this.ultimoMensaje = ultimoMensaje;
            this.ultimoMensajeTimestamp = ultimoMensajeTimestamp;
            this.ultimoMensajePor = ultimoMensajePor;
        }
    }

    public static class ChatSimulado {
        private String nombre;
        private String tour;
        private String ultimoMensaje;
        private String hora;
        private int mensajesNoLeidos;

        public ChatSimulado(String nombre, String tour, String ultimoMensaje, String hora, int mensajesNoLeidos) {
            this.nombre = nombre;
            this.tour = tour;
            this.ultimoMensaje = ultimoMensaje;
            this.hora = hora;
            this.mensajesNoLeidos = mensajesNoLeidos;
        }

        public String getNombre() { return nombre; }
        public String getTour() { return tour; }
        public String getUltimoMensaje() { return ultimoMensaje; }
        public String getHora() { return hora; }
        public int getMensajesNoLeidos() { return mensajesNoLeidos; }
    }

    // Interfaces
    public interface OnChatsLoadedListener {
        void onSuccess(List<ChatSimulado> chats);
        void onError(String error);
    }

    public interface OnChatsRealesListener {
        void onSuccess(List<ChatReal> chats);
        void onError(String error);
    }

    public interface OnChatRealCreatedListener {
        void onSuccess(String chatId);
        void onError(String error);
    }

    public interface OnMensajeEnviadoListener {
        void onSuccess();
        void onError(String error);
    }
}