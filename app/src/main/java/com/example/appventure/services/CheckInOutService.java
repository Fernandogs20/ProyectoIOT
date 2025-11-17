package com.example.appventure.services;

import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * Servicio para gestionar las operaciones de check-in y check-out
 * ADAPTADO para la estructura de Firebase del usuario
 */
public class CheckInOutService {

    private static final String TAG = "CheckInOutService";

    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public CheckInOutService() {
        this.db = FirebaseFirestore.getInstance();
        this.auth = FirebaseAuth.getInstance();
    }

    /**
     * Interface para callbacks de operaciones de check-in/check-out
     */
    public interface CheckInOutCallback {
        void onSuccess(String mensaje);
        void onError(String error);
        void onInfo(String info);
    }

    /**
     * Realiza el check-in de un usuario
     */
    public void realizarCheckIn(String tourId, String userId, CheckInOutCallback callback) {
        Log.d(TAG, "=== INICIANDO CHECK-IN ===");
        Log.d(TAG, "TourId: " + tourId);
        Log.d(TAG, "UserId: " + userId);

        // Buscar la reserva de este usuario en este tour
        buscarReservaUsuario(tourId, userId, new ReservaCallback() {
            @Override
            public void onReservaEncontrada(String reservaId, DocumentSnapshot reservaDoc) {
                // Verificar si ya hizo check-in
                Boolean checkedIn = reservaDoc.getBoolean("checkedIn");
                if (checkedIn != null && checkedIn) {
                    callback.onInfo("Este usuario ya realizó el check-in");
                    return;
                }

                // Realizar check-in
                ejecutarCheckIn(tourId, reservaId, userId, callback);
            }

            @Override
            public void onReservaNoEncontrada() {
                callback.onError("Este usuario no está registrado en el tour");
            }

            @Override
            public void onError(String error) {
                callback.onError("Error al verificar reserva: " + error);
            }
        });
    }

    /**
     * Realiza el check-out de un usuario
     */
    public void realizarCheckOut(String tourId, String userId, CheckInOutCallback callback) {
        Log.d(TAG, "=== INICIANDO CHECK-OUT ===");
        Log.d(TAG, "TourId: " + tourId);
        Log.d(TAG, "UserId: " + userId);

        // Buscar la reserva de este usuario en este tour
        buscarReservaUsuario(tourId, userId, new ReservaCallback() {
            @Override
            public void onReservaEncontrada(String reservaId, DocumentSnapshot reservaDoc) {
                // Verificar si ya hizo check-in
                Boolean checkedIn = reservaDoc.getBoolean("checkedIn");
                if (checkedIn == null || !checkedIn) {
                    callback.onError("Este usuario no ha realizado check-in aún");
                    return;
                }

                // Verificar si ya hizo check-out
                Boolean checkedOut = reservaDoc.getBoolean("checkedOut");
                if (checkedOut != null && checkedOut) {
                    callback.onInfo("Este usuario ya realizó el check-out");
                    return;
                }

                // Realizar check-out
                ejecutarCheckOut(tourId, reservaId, userId, callback);
            }

            @Override
            public void onReservaNoEncontrada() {
                callback.onError("Este usuario no está registrado en el tour");
            }

            @Override
            public void onError(String error) {
                callback.onError("Error al verificar reserva: " + error);
            }
        });
    }

    /**
     * Busca la reserva de un usuario en un tour específico
     */
    private void buscarReservaUsuario(String tourId, String userId, ReservaCallback callback) {
        db.collection("tour").document(tourId)
                .collection("reservas")
                .whereEqualTo("clienteUid", userId)
                .whereEqualTo("estado", "confirmada")
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    if (querySnapshot.isEmpty()) {
                        Log.d(TAG, "No se encontraron reservas para userId: " + userId);
                        callback.onReservaNoEncontrada();
                        return;
                    }

                    // Tomar la primera reserva encontrada
                    DocumentSnapshot reservaDoc = querySnapshot.getDocuments().get(0);
                    String reservaId = reservaDoc.getId();

                    Log.d(TAG, "Reserva encontrada: " + reservaId);
                    callback.onReservaEncontrada(reservaId, reservaDoc);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error al buscar reserva", e);
                    callback.onError(e.getMessage());
                });
    }

    /**
     * Ejecuta la operación de check-in
     */
    private void ejecutarCheckIn(String tourId, String reservaId, String userId, CheckInOutCallback callback) {
        // Crear datos para actualizar
        Map<String, Object> updateData = new HashMap<>();
        updateData.put("checkedIn", true);
        updateData.put("fechaCheckIn", new Date());
        updateData.put("guiaCheckInId", auth.getCurrentUser() != null ? auth.getCurrentUser().getUid() : null);

        // Actualizar la reserva
        db.collection("tour").document(tourId)
                .collection("reservas").document(reservaId)
                .update(updateData)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Check-in registrado exitosamente");

                    // Obtener nombre del usuario
                    obtenerNombreUsuario(userId, callback, "✓ Check-in registrado: ");
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error al registrar check-in", e);
                    callback.onError("Error al registrar check-in");
                });
    }

    /**
     * Ejecuta la operación de check-out
     */
    private void ejecutarCheckOut(String tourId, String reservaId, String userId, CheckInOutCallback callback) {
        // Crear datos para actualizar
        Map<String, Object> updateData = new HashMap<>();
        updateData.put("checkedOut", true);
        updateData.put("fechaCheckOut", new Date());
        updateData.put("guiaCheckOutId", auth.getCurrentUser() != null ? auth.getCurrentUser().getUid() : null);

        // Actualizar la reserva
        db.collection("tour").document(tourId)
                .collection("reservas").document(reservaId)
                .update(updateData)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Check-out registrado exitosamente");

                    // Obtener nombre del usuario
                    obtenerNombreUsuario(userId, callback, "✓ Check-out registrado: ");
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error al registrar check-out", e);
                    callback.onError("Error al registrar check-out");
                });
    }

    /**
     * Obtiene el nombre del usuario y ejecuta el callback de éxito
     */
    private void obtenerNombreUsuario(String userId, CheckInOutCallback callback, String prefijo) {
        db.collection("usuarios").document(userId)
                .get()
                .addOnSuccessListener(userDoc -> {
                    String nombreCompleto = "Usuario";
                    if (userDoc.exists()) {
                        String nombre = userDoc.getString("nombre");
                        String apellido = userDoc.getString("apellido");

                        if (nombre != null && apellido != null) {
                            nombreCompleto = nombre + " " + apellido;
                        } else if (nombre != null) {
                            nombreCompleto = nombre;
                        }
                    }

                    callback.onSuccess(prefijo + nombreCompleto);
                })
                .addOnFailureListener(e -> {
                    callback.onSuccess(prefijo + "Usuario");
                });
    }

    /**
     * Obtiene el estado de check-in/check-out de un usuario en un tour
     */
    public void obtenerEstadoUsuario(String tourId, String userId, EstadoUsuarioCallback callback) {
        buscarReservaUsuario(tourId, userId, new ReservaCallback() {
            @Override
            public void onReservaEncontrada(String reservaId, DocumentSnapshot reservaDoc) {
                Boolean checkedIn = reservaDoc.getBoolean("checkedIn");
                Boolean checkedOut = reservaDoc.getBoolean("checkedOut");

                boolean hasCheckIn = checkedIn != null && checkedIn;
                boolean hasCheckOut = checkedOut != null && checkedOut;

                Date fechaCheckIn = reservaDoc.getDate("fechaCheckIn");
                Date fechaCheckOut = reservaDoc.getDate("fechaCheckOut");

                callback.onEstadoObtenido(hasCheckIn, hasCheckOut, fechaCheckIn, fechaCheckOut);
            }

            @Override
            public void onReservaNoEncontrada() {
                callback.onError("Usuario no registrado en el tour");
            }

            @Override
            public void onError(String error) {
                callback.onError(error);
            }
        });
    }

    /**
     * Interface para callback de estado de usuario
     */
    public interface EstadoUsuarioCallback {
        void onEstadoObtenido(boolean hasCheckIn, boolean hasCheckOut, Date fechaCheckIn, Date fechaCheckOut);
        void onError(String error);
    }

    /**
     * Interface interna para manejo de reservas
     */
    private interface ReservaCallback {
        void onReservaEncontrada(String reservaId, DocumentSnapshot reservaDoc);
        void onReservaNoEncontrada();
        void onError(String error);
    }
}