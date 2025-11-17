package com.example.appventure.services;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;

import com.example.appventure.Guia.activities.ChatDetalleGuiaActivity;
import com.example.appventure.R;
import com.example.appventure.Usuario.ActivityChatUsuario;
import com.example.appventure.models.Usuario;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

public class MyFirebaseMessagingService extends FirebaseMessagingService {
    private static final String TAG = "FCMService";
    private static final String CHANNEL_ID = "chat_notifications";

    @Override
    public void onCreate() {
        super.onCreate();
        crearCanalNotificacion();
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);

        Log.d(TAG, "Mensaje FCM recibido: " + remoteMessage.getData());

        // Verificar si el mensaje contiene datos
        if (remoteMessage.getData().size() > 0) {
            String tipo = remoteMessage.getData().get("tipo");
            String nombreRemitente = remoteMessage.getData().get("nombreRemitente");
            String mensaje = remoteMessage.getData().get("mensaje");
            String chatId = remoteMessage.getData().get("chatId");
            String otroUsuarioId = remoteMessage.getData().get("otroUsuarioId");

            if ("nuevo_mensaje".equals(tipo)) {
                mostrarNotificacionMensaje(nombreRemitente, mensaje, chatId, otroUsuarioId);
            }
        }

        // También manejar notificaciones con payload de notificación
        if (remoteMessage.getNotification() != null) {
            String titulo = remoteMessage.getNotification().getTitle();
            String cuerpo = remoteMessage.getNotification().getBody();
            mostrarNotificacionSimple(titulo, cuerpo);
        }
    }

    @Override
    public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        Log.d(TAG, "Token FCM renovado: " + token);

        // Guardar el nuevo token en Firestore
        guardarTokenEnFirestore(token);
    }

    private void guardarTokenEnFirestore(String token) {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() != null) {
            String userId = auth.getCurrentUser().getUid();

            FirebaseFirestore.getInstance()
                    .collection("usuarios")
                    .document(userId)
                    .update("fcmToken", token)
                    .addOnSuccessListener(aVoid -> Log.d(TAG, "Token FCM guardado"))
                    .addOnFailureListener(e -> Log.e(TAG, "Error guardando token: " + e.getMessage()));
        }
    }

    private void crearCanalNotificacion() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            CharSequence nombre = "Mensajes de Chat";
            String descripcion = "Notificaciones de nuevos mensajes";
            int importancia = NotificationManager.IMPORTANCE_HIGH;

            NotificationChannel canal = new NotificationChannel(CHANNEL_ID, nombre, importancia);
            canal.setDescription(descripcion);
            canal.enableVibration(true);
            canal.enableLights(true);

            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            notificationManager.createNotificationChannel(canal);
        }
    }

    private void mostrarNotificacionMensaje(String nombreRemitente, String mensaje, String chatId, String otroUsuarioId) {
        Intent intent = crearIntentParaChat(nombreRemitente, otroUsuarioId);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification) // Necesitas agregar este icono
                .setContentTitle(nombreRemitente)
                .setContentText(mensaje)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setVibrate(new long[]{0, 500, 250, 500})
                .setStyle(new NotificationCompat.BigTextStyle().bigText(mensaje));

        NotificationManager notificationManager =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

        notificationManager.notify(chatId.hashCode(), builder.build());
    }

    private void mostrarNotificacionSimple(String titulo, String cuerpo) {
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(titulo != null ? titulo : "Nuevo mensaje")
                .setContentText(cuerpo != null ? cuerpo : "Tienes un nuevo mensaje")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);

        NotificationManager notificationManager =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

        notificationManager.notify(1, builder.build());
    }

    private Intent crearIntentParaChat(String nombreRemitente, String otroUsuarioId) {
        // Determinar si el usuario actual es guía o turista
        FirebaseAuth auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() != null) {
            // Por simplicidad, verificamos el rol desde las preferencias o asumimos
            // En una implementación más robusta, consultarías Firestore

            // Para guías, abrir ChatDetalleGuiaActivity
            Intent intent = new Intent(this, ChatDetalleGuiaActivity.class);
            intent.putExtra("nombre", nombreRemitente);
            intent.putExtra("tour", "Chat");
            intent.putExtra("avatar", R.drawable.default_pfp);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);

            return intent;
        }

        // Fallback genérico
        return new Intent(this, ActivityChatUsuario.class);
    }
}
