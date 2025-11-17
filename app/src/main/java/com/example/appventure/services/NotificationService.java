package com.example.appventure.services;

import android.util.Log;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.functions.FirebaseFunctions;

import java.util.HashMap;
import java.util.Map;

public class NotificationService {
    private static final String TAG = "NotificationService";

    private FirebaseFirestore db;
    private FirebaseFunctions functions;

    public NotificationService() {
        db = FirebaseFirestore.getInstance();
        functions = FirebaseFunctions.getInstance();
    }

    public void enviarNotificacionMensaje(String otroUsuarioId, String miNombre, String mensaje) {
        // Obtener el token FCM del destinatario
        db.collection("usuarios").document(otroUsuarioId)
                .get()
                .addOnSuccessListener(document -> {
                    if (document.exists()) {
                        String fcmToken = document.getString("fcmToken");
                        if (fcmToken != null && !fcmToken.isEmpty()) {
                            // Preparar datos para Cloud Function
                            Map<String, Object> data = new HashMap<>();
                            data.put("token", fcmToken);
                            data.put("titulo", miNombre);
                            data.put("mensaje", mensaje);
                            data.put("tipo", "nuevo_mensaje");
                            data.put("otroUsuarioId", otroUsuarioId);

                            // Llamar a Cloud Function para enviar notificación
                            functions.getHttpsCallable("enviarNotificacion")
                                    .call(data)
                                    .addOnSuccessListener(result ->
                                            Log.d(TAG, "Notificación enviada"))
                                    .addOnFailureListener(e ->
                                            Log.e(TAG, "Error enviando notificación: " + e.getMessage()));
                        }
                    }
                })
                .addOnFailureListener(e ->
                        Log.e(TAG, "Error obteniendo token FCM: " + e.getMessage()));
    }
}