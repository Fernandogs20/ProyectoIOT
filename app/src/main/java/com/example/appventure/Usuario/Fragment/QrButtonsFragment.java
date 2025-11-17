package com.example.appventure.Usuario.Fragment;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.fragment.app.Fragment;

import com.example.appventure.R;
import com.example.appventure.Usuario.GenerarQRActivity;
import com.example.appventure.services.CheckInOutService;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class QrButtonsFragment extends Fragment {

    private static final String TAG = "QrButtonsFragment";

    // Views
    private MaterialButton btnCancelarTour, btnCheckIn, btnCheckOut;

    // Firebase
    private FirebaseFirestore db;
    private FirebaseAuth auth;

    // Args
    private String tourPath;   // "tours/{idTour}"
    private String tourId;     // Solo el ID del tour
    private String tourTitulo; // Título del tour para mostrar

    // Resueltos desde DB:
    private String idReserva;  // doc id en subcolección "reservar"
    private int personas = 1;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_usuario_qr_btn, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(v, savedInstanceState);

        db   = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        btnCancelarTour = v.findViewById(R.id.btnCancelarTour);
        btnCheckIn      = v.findViewById(R.id.btnCheckIn);
        btnCheckOut     = v.findViewById(R.id.btnCheckOut);

        // Deshabilitar hasta resolver datos
        btnCheckIn.setEnabled(true);
        btnCheckOut.setEnabled(true);
        btnCheckIn.setAlpha(1f);
        btnCheckOut.setAlpha(1f);

        btnCancelarTour.setEnabled(false);
        btnCancelarTour.setAlpha(0.5f);

        // Args
        Bundle args = getArguments();
        if (args != null) {
            tourPath = args.getString("tourPath");
            tourTitulo = args.getString("tourTitulo");


            // Extraer el ID del tour del path
            if (tourPath != null && tourPath.contains("/")) {
                tourId = tourPath.substring(tourPath.lastIndexOf("/") + 1);
            }
        }

        if (TextUtils.isEmpty(tourPath)) {
            Toast.makeText(getContext(), "Falta tourPath (tours/{id})", Toast.LENGTH_SHORT).show();
            return;
        }

        // Resolviendo la reserva del usuario actual en Firestore
        resolverReservaDelUsuario();

        // Listeners - AHORA CON FUNCIONALIDAD REAL
        btnCancelarTour.setOnClickListener(view -> confirmarCancelacion());
        btnCheckIn.setOnClickListener(view -> abrirGeneradorQR());
        btnCheckOut.setOnClickListener(view -> abrirGeneradorQR());
    }

    private void abrirGeneradorQR() {
        if (getContext() == null || tourId == null) {
            Toast.makeText(getContext(), "Error: No se pudo obtener información del tour", Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(getContext(), GenerarQRActivity.class);
        intent.putExtra("tourId", tourId);
        intent.putExtra("tourTitulo", tourTitulo);
        startActivity(intent);
    }

    private void setEnabledButtons(boolean enabled) {
        MaterialButton[] arr = { btnCancelarTour, btnCheckIn, btnCheckOut };
        for (MaterialButton b : arr) {
            if (b == null) continue;
            b.setEnabled(enabled);
            b.setAlpha(enabled ? 1f : 0.5f);
        }
    }

    private void resolverReservaDelUsuario() {
        DocumentReference userRef = db.collection("usuarios")
                .document(auth.getCurrentUser().getUid());

        DocumentReference tourDoc = db.document(tourPath);

        // Consulta sencilla: todas las reservas de este usuario para este tour.
        // SIN orderBy para evitar índices compuestos.
        tourDoc.collection("reservas")          // ⚠️ cambia a "reservas" si tu subcolección se llama así
                .whereEqualTo("cliente", userRef)
                .limit(1)                          // opcional, por si solo guardas 1 activa
                .get()
                .addOnSuccessListener(qs -> {
                    if (qs.isEmpty()) {
                        Toast.makeText(getContext(), "No se encontró una reserva activa para este tour.", Toast.LENGTH_SHORT).show();
                        Log.d(TAG, "No hay docs en 'reservar' para uid=" + userRef + " y tourPath=" + tourPath);
                        return;
                    }

                    DocumentSnapshot doc = qs.getDocuments().get(0);

                    // Si manejas campo estado y quieres evitar CANCELADA:
                    String estado = doc.getString("estado");
                    if (estado != null && estado.equalsIgnoreCase("CANCELADA")) {
                        Toast.makeText(getContext(), "Tu última reserva de este tour está cancelada.", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    idReserva = doc.getId();
                    Long p = doc.getLong("personas");
                    personas = (p != null) ? p.intValue() : 1;

                    Log.d(TAG, "Reserva resuelta: idReserva=" + idReserva + ", personas=" + personas);

                    // Ahora sí habilitamos Cancelar tour
                    btnCancelarTour.setEnabled(true);
                    btnCancelarTour.setAlpha(1f);

                    // Verificar estado de check-in/check-out para actualizar botones
                    verificarEstadoAsistencia();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Fallo consultando reservas", e);
                    Toast.makeText(getContext(), "Error consultando reserva: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    // No habilitamos cancelar porque no tenemos idReserva, pero no tocamos check-in/out
                });
    }

    private void verificarEstadoAsistencia() {
        if (tourId == null || auth.getCurrentUser() == null) {
            return;
        }

        String userId = auth.getCurrentUser().getUid();

        // Usar el CheckInOutService para obtener el estado real
        CheckInOutService checkInOutService = new CheckInOutService();

        checkInOutService.obtenerEstadoUsuario(tourId, userId, new CheckInOutService.EstadoUsuarioCallback() {
            @Override
            public void onEstadoObtenido(boolean hasCheckIn, boolean hasCheckOut, Date fechaCheckIn, Date fechaCheckOut) {
                // Ejecutar en el hilo principal
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        // Actualizar texto de los botones según el estado
                        if (hasCheckIn) {
                            btnCheckIn.setText("✓ Check-in Realizado");
                            btnCheckIn.setIconResource(android.R.drawable.checkbox_on_background);
                        } else {
                            btnCheckIn.setText("Mostrar QR para Check-in");
                            btnCheckIn.setIconResource(android.R.drawable.ic_menu_camera);
                        }

                        if (hasCheckOut) {
                            btnCheckOut.setText("✓ Check-out Realizado");
                            btnCheckOut.setIconResource(android.R.drawable.checkbox_on_background);
                        } else {
                            btnCheckOut.setText("Mostrar QR para Check-out");
                            btnCheckOut.setIconResource(android.R.drawable.ic_menu_camera);
                        }

                        Log.d(TAG, "Estados actualizados - CheckIn: " + hasCheckIn + ", CheckOut: " + hasCheckOut);
                    });
                }
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "Error al verificar estado de asistencia: " + error);
                // No mostrar error al usuario para evitar molestias
            }
        });
    }

    private void confirmarCancelacion() {
        if (getContext() == null) return;

        if (TextUtils.isEmpty(tourPath)) {
            Toast.makeText(getContext(), "tourPath vacío: no se puede cancelar.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(idReserva)) {
            Toast.makeText(getContext(), "No se pudo resolver la reserva.", Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(requireContext())
                .setTitle("Cancelar tour")
                .setMessage("¿Deseas cancelar tu tour? Esta acción no se puede deshacer.")
                .setNegativeButton("No", (d, w) -> d.dismiss())
                .setPositiveButton("Sí, cancelar", (d, w) -> ejecutarCancelacion())
                .show();
    }

    private void ejecutarCancelacion() {
        String uid = (auth.getCurrentUser() != null) ? auth.getCurrentUser().getUid() : null;
        if (TextUtils.isEmpty(uid)) {
            Toast.makeText(getContext(), "No hay sesión de usuario.", Toast.LENGTH_SHORT).show();
            return;
        }

        // tourPath DEBE ser algo tipo "tour/ABC123"
        DocumentReference tourDoc    = db.document(tourPath);
        DocumentReference reservaDoc = tourDoc.collection("reservas").document(idReserva);
        DocumentReference userDoc    = db.collection("usuarios").document(uid);

        Log.d(TAG, "Cancelar -> tourDoc: " + tourDoc.getPath());
        Log.d(TAG, "Cancelar -> reservaDoc: " + reservaDoc.getPath());
        Log.d(TAG, "Cancelar -> userDoc: " + userDoc.getPath());

        // 1) Eliminar reserva
        reservaDoc.delete()
                .addOnSuccessListener(unused -> {
                    Log.d(TAG, "Reserva eliminada OK");

                    // 2) Actualizar usuario (quitar tour guardado)
                    userDoc.update("tours", FieldValue.arrayRemove(tourDoc))
                            .addOnSuccessListener(unused2 -> {
                                Log.d(TAG, "Usuario actualizado OK");

                                // 3) Remover usuario de listas de check-in/check-out si está presente
                                tourDoc.update(
                                        "clientes", FieldValue.arrayRemove(userDoc),
                                        "listaCheckIn", FieldValue.arrayRemove(userDoc),
                                        "listaCheckOut", FieldValue.arrayRemove(userDoc),
                                        "capacidadActual", FieldValue.increment(-personas)
                                ).addOnSuccessListener(unused3 -> {
                                    Log.d(TAG, "Tour actualizado OK (capacidad y listas)");

                                    // 4) Eliminar registro de check-in si existe
                                    tourDoc.collection("checkins").document(uid)
                                            .delete()
                                            .addOnSuccessListener(unused4 -> {
                                                Log.d(TAG, "Registro de check-in eliminado OK");
                                                terminarCancelacionExito();
                                            })
                                            .addOnFailureListener(e4 -> {
                                                Log.w(TAG, "No se pudo eliminar registro de check-in (puede que no exista)", e4);
                                                terminarCancelacionExito(); // Continuar de todos modos
                                            });
                                }).addOnFailureListener(e3 -> {
                                    Log.e(TAG, "Error al actualizar tour (capacidad y listas). Lo ignoro para el usuario.", e3);
                                    terminarCancelacionExito();
                                });
                            })
                            .addOnFailureListener(e2 -> {
                                Log.e(TAG, "Error al actualizar usuario", e2);
                                Toast.makeText(getContext(), "Error actualizando usuario: " + e2.getMessage(), Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(e1 -> {
                    Log.e(TAG, "Error al actualizar reserva", e1);
                    Toast.makeText(getContext(), "Error al cancelar reserva: " + e1.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void terminarCancelacionExito() {
        Toast.makeText(getContext(), "Tour cancelado correctamente.", Toast.LENGTH_SHORT).show();
        registrarLogCancelacion(tourId, tourTitulo, personas);
        if (isAdded() && getActivity() != null) {
            requireActivity().finish();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        // Actualizar estado cuando regresemos del GenerarQRActivity
        if (tourId != null) {
            verificarEstadoAsistencia();
        }
    }

    private void registrarLogCancelacion(String tourId, @Nullable String tourTitulo, int personas) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        FirebaseAuth auth = FirebaseAuth.getInstance();
        String uid = (auth.getCurrentUser() != null) ? auth.getCurrentUser().getUid() : null;
        if (uid == null) return;

        DocumentReference userRef = db.collection("usuarios").document(uid);
        DocumentReference tourRef = db.collection("tour").document(tourId);

        // 1) Leer correo del usuario
        userRef.get().addOnSuccessListener(userSnap -> {
            String correo = userSnap.getString("correo");

            // 2) Si no tenemos título, lo leemos y LUEGO creamos el log SIN reasignar la variable externa
            if (tourTitulo == null) {
                tourRef.get().addOnSuccessListener(tourSnap -> {
                    String tituloDesdeDB = tourSnap.getString("titulo");
                    if (tituloDesdeDB == null) tituloDesdeDB = "(sin título)";
                    crearLogCancelacion(db, correo, tituloDesdeDB, personas);
                }).addOnFailureListener(e -> {
                    // Si falla la lectura del tour, igual registra el log con placeholder
                    crearLogCancelacion(db, correo, "(sin título)", personas);
                });
            } else {
                // 3) Ya tenemos título -> crear log directo
                crearLogCancelacion(db, correo, tourTitulo, personas);
            }
        }).addOnFailureListener(e -> Log.w("Logs", "No se pudo leer usuario para log", e));
    }

    private void crearLogCancelacion(FirebaseFirestore db, String correo, String tourTitulo, int personas) {
        final String descripcion = "Reserva cancelada para el tour " + tourTitulo + " - " + personas + " persona(s)";
        final DocumentReference counterRef = db.collection("counters").document("INFO");

        db.runTransaction(tr -> {
                    DocumentSnapshot snap = tr.get(counterRef);
                    long next = (snap.exists() && snap.getLong("nextSeq") != null) ? snap.getLong("nextSeq") : 1;
                    String logId = "LOG_INFO_" + String.format(Locale.getDefault(), "%06d", next);

                    Map<String, Object> logData = new HashMap<>();
                    logData.put("logId", logId);
                    logData.put("timestamp", FieldValue.serverTimestamp());
                    logData.put("nombre", "Reserva cancelada");
                    logData.put("descripcion", descripcion);
                    logData.put("usuario", correo);
                    logData.put("categoria", "INFO");
                    logData.put("estadoSistema", "OK");

                    tr.set(db.collection("logs").document(), logData);

                    Map<String, Object> nextMap = new HashMap<>();
                    nextMap.put("nextSeq", next + 1);
                    tr.set(counterRef, nextMap, com.google.firebase.firestore.SetOptions.merge());

                    return null;
                }).addOnSuccessListener(v -> Log.i("Logs", "Log de cancelación creado"))
                .addOnFailureListener(e -> Log.w("Logs", "No se pudo crear log de cancelación", e));
    }


}