package com.example.appventure.Guia.activities;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.appventure.R;
import com.example.appventure.services.CheckInOutService;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.journeyapps.barcodescanner.BarcodeCallback;
import com.journeyapps.barcodescanner.BarcodeResult;
import com.journeyapps.barcodescanner.DecoratedBarcodeView;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class EscanearQRActivity extends AppCompatActivity {

    private static final String TAG = "EscanearQRActivity";
    private static final int CAMERA_PERMISSION_REQUEST = 100;
    private static final double ERROR_PAGO_PROB = 0.5; // ajústalo
    private final java.util.Random rng = new java.util.Random();
    private double precioUnitTour = 0.0;
    private double feeFijoPago = 5.0;
    private int cantidadReserva = -1;

    private DecoratedBarcodeView barcodeScannerView;
    private MaterialButton btnToggleFlash;
    private TextView tvTourInfo;
    private boolean flashOn = false;

    private String tourId;
    private String tourTitulo;
    private String modo; // "checkin" o "checkout"

    private CheckInOutService checkInOutService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_escanear_qr);

        checkInOutService = new CheckInOutService();


        // Obtener datos del tour y modo
        tourId = getIntent().getStringExtra("tourId");
        tourTitulo = getIntent().getStringExtra("titulo");
        modo = getIntent().getStringExtra("modo"); // "checkin" o "checkout"

        if (modo == null) {
            modo = "checkin"; // Por defecto check-in
        }
        precioUnitTour = getIntent().getDoubleExtra("precioUnit", 0.0);
        feeFijoPago    = getIntent().getDoubleExtra("feeFijo", 5.0);

        if (precioUnitTour <= 0.0 && tourId != null) {
            FirebaseFirestore.getInstance().collection("tour").document(tourId).get()
                    .addOnSuccessListener(snap -> {
                        Double p = snap.getDouble("precio");
                        if (p != null) precioUnitTour = p;
                    })
                    .addOnFailureListener(e -> Log.w(TAG, "Fallback precio no disponible", e));
        }

        // Configurar la Toolbar - UNA SOLA VEZ
        MaterialToolbar toolbar = findViewById(R.id.toolbarEscaner);
        String modoTexto = modo.equals("checkout") ? "Check-Out" : "Check-In";
        toolbar.setTitle("Escáner QR - " + modoTexto);
        toolbar.setNavigationOnClickListener(v -> finish());

        // Views
        barcodeScannerView = findViewById(R.id.barcodeScannerView);
        btnToggleFlash = findViewById(R.id.btnToggleFlash);
        tvTourInfo = findViewById(R.id.tvTourInfo);

        if (tourTitulo != null) {
            tvTourInfo.setText("Tour: " + tourTitulo);
        }

        // Botón de linterna
        btnToggleFlash.setOnClickListener(v -> toggleFlash());

        // Verificar permiso de cámara
        if (checkCameraPermission()) {
            initScanner();
        } else {
            requestCameraPermission();
        }
    }

    private void initScanner() {
        // Configurar callback del scanner
        barcodeScannerView.decodeContinuous(new BarcodeCallback() {
            @Override
            public void barcodeResult(BarcodeResult result) {
                if (result != null && result.getText() != null) {
                    handleQRScanned(result.getText());
                }
            }
        });

        // Iniciar el scanner
        barcodeScannerView.resume();
    }

    private void handleQRScanned(String qrData) {
        // Pausar scanner mientras procesamos
        barcodeScannerView.pause();

        Log.d(TAG, "QR Escaneado: " + qrData + ", Modo: " + modo);

        // El QR debería contener el UID del usuario
        // Formato esperado: "usuario:<uid>" o simplemente el UID
        String userId = qrData.replace("usuario:", "").trim();

        // Usar el servicio para procesar el check-in/check-out
        if (modo.equals("checkout")) {
            realizarCheckOut(userId);
        } else {
            realizarCheckIn(userId);
        }
    }

    private void realizarCheckIn(String userId) {
        checkInOutService.realizarCheckIn(tourId, userId, new CheckInOutService.CheckInOutCallback() {
            @Override
            public void onSuccess(String mensaje) {
                mostrarExito(mensaje);
            }

            @Override
            public void onError(String error) {
                mostrarError(error);
            }

            @Override
            public void onInfo(String info) {
                mostrarInfo(info);
            }
        });
    }

    private void realizarCheckOut(String userId) {
        checkInOutService.realizarCheckOut(tourId, userId, new CheckInOutService.CheckInOutCallback() {
            @Override
            public void onSuccess(String mensaje) {
                ensurePrecioThenConsultarCantidad(userId, mensaje);
            }
            @Override public void onError(String error) { mostrarError(error); }
            @Override public void onInfo(String info)    { mostrarInfo(info); }
        });
    }
    private void consultarCantidadYSimularPago(@NonNull String userIdCliente, @NonNull String mensajeExitoCheckout) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference userRef = db.collection("usuarios").document(userIdCliente);
        DocumentReference tourRef = db.collection("tour").document(tourId);

        // --- Intento A: colección 'reservas' con referencias 'cliente' y 'tour'
        db.collection("reservas")
                .whereEqualTo("cliente", userRef)
                .whereEqualTo("tour", tourRef)
                .limit(1)
                .get()
                .addOnSuccessListener(q -> {
                    if (!q.isEmpty()) {
                        DocumentSnapshot d = q.getDocuments().get(0);
                        Long c = d.getLong("cantidad");
                        cantidadReserva = (c != null) ? c.intValue() : 1;
                        simularPagoYLog(userIdCliente, mensajeExitoCheckout);
                    } else {
                        // --- Intento B: subcolección 'usuarios/{id}/reservas' (por si tu esquema es así)
                        db.collection("usuarios").document(userIdCliente)
                                .collection("reservas")
                                .whereEqualTo("tour", tourRef)      // si guardas la referencia
                                .limit(1)
                                .get()
                                .addOnSuccessListener(q2 -> {
                                    if (!q2.isEmpty()) {
                                        DocumentSnapshot d2 = q2.getDocuments().get(0);
                                        Long c2 = d2.getLong("cantidad");
                                        if (c2 == null) c2 = d2.getLong("personas"); // fallback de nombre
                                        cantidadReserva = (c2 != null) ? c2.intValue() : 1;
                                    } else {
                                        // Intento C: si usas 'tourId' en vez de ref
                                        db.collection("usuarios").document(userIdCliente)
                                                .collection("reservas")
                                                .whereEqualTo("tourId", tourId)
                                                .limit(1)
                                                .get()
                                                .addOnSuccessListener(q3 -> {
                                                    if (!q3.isEmpty()) {
                                                        DocumentSnapshot d3 = q3.getDocuments().get(0);
                                                        Long c3 = d3.getLong("cantidad");
                                                        if (c3 == null) c3 = d3.getLong("personas");
                                                        cantidadReserva = (c3 != null) ? c3.intValue() : 1;
                                                    } else {
                                                        cantidadReserva = 1; // último fallback
                                                    }
                                                    simularPagoYLog(userIdCliente, mensajeExitoCheckout);
                                                })
                                                .addOnFailureListener(e3 -> {
                                                    cantidadReserva = 1;
                                                    simularPagoYLog(userIdCliente, mensajeExitoCheckout);
                                                });
                                        return;
                                    }
                                    simularPagoYLog(userIdCliente, mensajeExitoCheckout);
                                })
                                .addOnFailureListener(e2 -> {
                                    cantidadReserva = 1;
                                    simularPagoYLog(userIdCliente, mensajeExitoCheckout);
                                });
                    }
                })
                .addOnFailureListener(e -> {
                    cantidadReserva = 1;
                    simularPagoYLog(userIdCliente, mensajeExitoCheckout);
                });
    }

    private boolean shouldSimulateError() { return rng.nextDouble() < ERROR_PAGO_PROB; }

    private void simularPagoYLog(@NonNull String userIdCliente, @NonNull String mensajeExitoCheckout) {
        if (shouldSimulateError()) {
            // Pago FALLA → log de error (usuario = cliente)
            registrarLogPagoFallido(tourId, tourTitulo, userIdCliente);
            mostrarError("No pudo procesarse el pago, comuníquese con el usuario.");
        } else {
            // Pago OK → log de éxito (usuario = cliente)
            registrarLogPagoRealizadoPorUserId(
                    tourId, tourTitulo, cantidadReserva,
                    precioUnitTour, feeFijoPago, userIdCliente
            );
            mostrarExito(mensajeExitoCheckout);
        }
    }







    private void registrarLogPagoRealizadoPorUserId(String tourId, String tourTitulo,
                                                    int cantidad, double precioUnit, double feeFijo,
                                                    @NonNull String userIdCliente) {

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        double total = cantidad * precioUnit + feeFijo;

        db.collection("usuarios").document(userIdCliente).get()
                .addOnSuccessListener(snap -> {
                    String correo = snap.getString("correo");
                    if (correo == null || correo.trim().isEmpty()) correo = "desconocido";
                    escribirLogPagoRealizado(tourId, tourTitulo, correo, total);
                })
                .addOnFailureListener(e -> escribirLogPagoRealizado(tourId, tourTitulo, "desconocido", total));
    }

    // Implementación común para guardar el log de éxito
    private void escribirLogPagoRealizado(String tourId, String tourTitulo,
                                          @NonNull String correoCliente, double total) {

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        Map<String, Object> logDoc = new HashMap<>();
        logDoc.put("categoria", "INFO");
        logDoc.put("nombre", "Pago Realizado");
        logDoc.put("estadoSistema", "OK");
        logDoc.put("usuario", correoCliente); // SIEMPRE el usuario de la reserva
        logDoc.put("descripcion", "Pago realizado para el tour " +
                (tourTitulo != null ? tourTitulo : tourId) +
                " - S/ " + formatearMonto(total));
        logDoc.put("timestamp", Timestamp.now()); // para UI

        // Transacción para generar logId secuencial tipo LOG_INFO_000123
        DocumentReference countersRef = db.collection("metadata").document("counters");
        db.runTransaction(transaction -> {
            DocumentSnapshot snap = transaction.get(countersRef);
            long seqActual = (snap.exists() && snap.contains("logs_seq"))
                    ? snap.getLong("logs_seq")
                    : 0L;
            long seqNuevo = seqActual + 1L;

            Map<String, Object> upd = new HashMap<>();
            upd.put("logs_seq", seqNuevo);
            transaction.set(countersRef, upd, com.google.firebase.firestore.SetOptions.merge());

            String logId = String.format(Locale.US, "LOG_INFO_%06d", seqNuevo);
            logDoc.put("logId", logId);

            DocumentReference newLogRef = db.collection("logs").document();
            transaction.set(newLogRef, logDoc);
            return null;
        }).addOnSuccessListener(unused -> {
            Log.d("LOGS", "Log de Pago Realizado registrado correctamente.");
        }).addOnFailureListener(e -> {
            Log.e("LOGS", "Error registrando log de Pago Realizado: " + e.getMessage(), e);
        });
    }
    private void registrarLogPagoFallido(String tourId, String tourTitulo, @NonNull String userIdCliente) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("usuarios").document(userIdCliente).get()
                .addOnSuccessListener(userSnap -> {
                    String correoCliente = userSnap.getString("correo");
                    if (correoCliente == null || correoCliente.trim().isEmpty()) {
                        correoCliente = "desconocido";
                    }
                    escribirLogPagoFallido(tourId, tourTitulo, correoCliente);
                })
                .addOnFailureListener(e -> {
                    // Si falla la lectura, igual registramos el log con "desconocido"
                    escribirLogPagoFallido(tourId, tourTitulo, "desconocido");
                });
    }

    private void escribirLogPagoFallido(String tourId, String tourTitulo, @NonNull String correoCliente) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        Map<String, Object> logDoc = new HashMap<>();
        logDoc.put("categoria", "ERROR");
        logDoc.put("nombre", "Pago Fallido");
        logDoc.put("estadoSistema", "OK"); // según tu formato solicitado
        logDoc.put("usuario", correoCliente); // SIEMPRE el usuario de la reserva
        logDoc.put("descripcion", "No pudo procesarse el pago, comuníquese con el usuario respectivo");
        logDoc.put("timestamp", Timestamp.now());

        // Transacción para generar logId secuencial tipo LOG_ERROR_000012
        DocumentReference countersRef = db.collection("metadata").document("counters");
        db.runTransaction(transaction -> {
            DocumentSnapshot snap = transaction.get(countersRef);
            long seqActual = (snap.exists() && snap.contains("logs_seq_error"))
                    ? snap.getLong("logs_seq_error")
                    : 0L;
            long seqNuevo = seqActual + 1L;

            Map<String, Object> upd = new HashMap<>();
            upd.put("logs_seq_error", seqNuevo);
            transaction.set(countersRef, upd, com.google.firebase.firestore.SetOptions.merge());

            String logId = String.format(Locale.US, "LOG_ERROR_%06d", seqNuevo);
            logDoc.put("logId", logId);

            DocumentReference newLogRef = db.collection("logs").document();
            transaction.set(newLogRef, logDoc);
            return null;
        }).addOnSuccessListener(unused -> {
            Log.d("LOGS", "Log de Pago Fallido registrado correctamente.");
        }).addOnFailureListener(e -> {
            Log.e("LOGS", "Error registrando log de Pago Fallido: " + e.getMessage(), e);
        });
    }


    // ===== Helpers =====
    private String formatearMonto(double valor) {
        java.text.DecimalFormatSymbols sym = new java.text.DecimalFormatSymbols(java.util.Locale.US);
        sym.setDecimalSeparator('.');
        java.text.DecimalFormat df = new java.text.DecimalFormat("#0.00", sym);
        return df.format(valor);
    }

    private void ensurePrecioThenConsultarCantidad(@NonNull String userIdCliente, @NonNull String mensajeExitoCheckout) {
        if (precioUnitTour > 0.0) {
            consultarCantidadYSimularPago(userIdCliente, mensajeExitoCheckout);
            return;
        }
        FirebaseFirestore.getInstance().collection("tour").document(tourId).get()
                .addOnSuccessListener(snap -> {
                    Double p = snap.getDouble("precio");
                    if (p != null && p > 0) precioUnitTour = p;
                    consultarCantidadYSimularPago(userIdCliente, mensajeExitoCheckout);
                })
                .addOnFailureListener(e -> {
                    Log.w(TAG, "No se pudo recuperar precio a tiempo; usando 0.0", e);
                    consultarCantidadYSimularPago(userIdCliente, mensajeExitoCheckout);
                });
    }


    private String timestampLimaAhora() {
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("d 'de' MMMM 'de' yyyy, hh:mm:ss a 'UTC-5'", new Locale("es", "PE"));
        sdf.setTimeZone(java.util.TimeZone.getTimeZone("America/Lima"));
        String t = sdf.format(new java.util.Date());
        // Normaliza 'a' a "a.m." / "p.m." en minúsculas y con punto
        t = t.replace("AM", "a.m.").replace("PM", "p.m.").replace("a. m.", "a.m.").replace("p. m.", "p.m.");
        return t;
    }

    private void mostrarExito(String mensaje) {
        runOnUiThread(() -> {
            String titulo = modo.equals("checkout") ? "Check-out Exitoso" : "Check-in Exitoso";
            new AlertDialog.Builder(this)
                    .setTitle(titulo)
                    .setMessage(mensaje)
                    .setPositiveButton("Continuar", (dialog, which) -> {
                        dialog.dismiss();
                        // Reanudar scanner
                        barcodeScannerView.resume();
                    })
                    .setCancelable(false)
                    .show();
        });
    }

    private void mostrarInfo(String mensaje) {
        runOnUiThread(() -> {
            new AlertDialog.Builder(this)
                    .setTitle("Información")
                    .setMessage(mensaje)
                    .setPositiveButton("OK", (dialog, which) -> {
                        dialog.dismiss();
                        barcodeScannerView.resume();
                    })
                    .show();
        });
    }

    private void mostrarError(String mensaje) {
        runOnUiThread(() -> {
            Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show();
            // Reanudar scanner después de un breve delay
            barcodeScannerView.postDelayed(() -> barcodeScannerView.resume(), 2000);
        });
    }

    private void toggleFlash() {
        if (flashOn) {
            barcodeScannerView.setTorchOff();
            btnToggleFlash.setIcon(ContextCompat.getDrawable(this, android.R.drawable.ic_menu_revert));
            flashOn = false;
        } else {
            barcodeScannerView.setTorchOn();
            btnToggleFlash.setIcon(ContextCompat.getDrawable(this, android.R.drawable.ic_menu_rotate));
            flashOn = true;
        }
    }

    private boolean checkCameraPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestCameraPermission() {
        ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.CAMERA},
                CAMERA_PERMISSION_REQUEST);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_REQUEST) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                initScanner();
            } else {
                Toast.makeText(this, "Se requiere permiso de cámara para escanear QR",
                        Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (barcodeScannerView != null) {
            barcodeScannerView.resume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (barcodeScannerView != null) {
            barcodeScannerView.pause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (barcodeScannerView != null) {
            barcodeScannerView.pause();
        }
    }
}