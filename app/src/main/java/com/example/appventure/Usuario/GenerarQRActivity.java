package com.example.appventure.Usuario;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.appventure.R;
import com.example.appventure.services.CheckInOutService;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.util.Date;

public class GenerarQRActivity extends AppCompatActivity {

    private static final String TAG = "GenerarQRActivity";

    private ImageView ivQRCode;
    private TextView tvInstrucciones;
    private TextView tvEstadoCheckIn;
    private TextView tvEstadoCheckOut;
    private MaterialButton btnActualizar;

    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private CheckInOutService checkInOutService;

    private String tourId;
    private String tourTitulo;
    private String userId;

    // Para escuchar cambios en tiempo real
    private ListenerRegistration reservaListener;
    private Handler autoUpdateHandler;
    private Runnable autoUpdateRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_generar_qr);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
        checkInOutService = new CheckInOutService();

        // Obtener datos del intent
        tourId = getIntent().getStringExtra("tourId");
        tourTitulo = getIntent().getStringExtra("tourTitulo");

        if (auth.getCurrentUser() != null) {
            userId = auth.getCurrentUser().getUid();
        } else {
            Toast.makeText(this, "Error: Usuario no autenticado", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        setupToolbar();
        generateQRCode();
        iniciarActualizacionAutomatica();
        escucharCambiosReserva();
    }

    private void initViews() {
        ivQRCode = findViewById(R.id.ivQRCode);
        tvInstrucciones = findViewById(R.id.tvInstrucciones);
        tvEstadoCheckIn = findViewById(R.id.tvEstadoCheckIn);
        tvEstadoCheckOut = findViewById(R.id.tvEstadoCheckOut);
        btnActualizar = findViewById(R.id.btnActualizar);

        if (tourTitulo != null) {
            tvInstrucciones.setText("Muestra este código QR al guía del tour \"" + tourTitulo + "\" para registrar tu asistencia.");
        }

        btnActualizar.setOnClickListener(v -> verificarEstadoAsistencia());
    }

    private void setupToolbar() {
        MaterialToolbar toolbar = findViewById(R.id.toolbarQR);
        toolbar.setTitle("Código QR");
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void generateQRCode() {
        String qrContent = "usuario:" + userId;

        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix bitMatrix = writer.encode(qrContent, BarcodeFormat.QR_CODE, 512, 512);

            int width = bitMatrix.getWidth();
            int height = bitMatrix.getHeight();
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565);

            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    bitmap.setPixel(x, y, bitMatrix.get(x, y) ? Color.BLACK : Color.WHITE);
                }
            }

            ivQRCode.setImageBitmap(bitmap);

        } catch (WriterException e) {
            Log.e(TAG, "Error generando QR", e);
            Toast.makeText(this, "Error al generar código QR", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Inicia actualización automática cada 3 segundos
     */
    private void iniciarActualizacionAutomatica() {
        autoUpdateHandler = new Handler();
        autoUpdateRunnable = new Runnable() {
            @Override
            public void run() {
                verificarEstadoAsistencia();
                // Repetir cada 3 segundos
                autoUpdateHandler.postDelayed(this, 3000);
            }
        };

        // Iniciar la primera verificación inmediatamente
        verificarEstadoAsistencia();

        // Programar las siguientes verificaciones
        autoUpdateHandler.postDelayed(autoUpdateRunnable, 3000);
    }

    /**
     * Escucha cambios en tiempo real de la reserva
     */
    private void escucharCambiosReserva() {
        if (tourId == null || userId == null) return;

        // Escuchar cambios en la subcolección de reservas
        db.collection("tour").document(tourId)
                .collection("reservas")
                .whereEqualTo("clienteUid", userId)
                .whereEqualTo("estado", "confirmada")
                .addSnapshotListener((querySnapshot, e) -> {
                    if (e != null) {
                        Log.w(TAG, "Error escuchando cambios", e);
                        return;
                    }

                    if (querySnapshot != null && !querySnapshot.isEmpty()) {
                        // Actualizar estado cuando hay cambios
                        Log.d(TAG, "Cambios detectados en la reserva, actualizando...");
                        verificarEstadoAsistencia();
                    }
                });
    }

    private void verificarEstadoAsistencia() {
        if (tourId == null || userId == null) {
            return;
        }

        Log.d(TAG, "Verificando estado de asistencia...");

        checkInOutService.obtenerEstadoUsuario(tourId, userId, new CheckInOutService.EstadoUsuarioCallback() {
            @Override
            public void onEstadoObtenido(boolean hasCheckIn, boolean hasCheckOut, Date fechaCheckIn, Date fechaCheckOut) {
                runOnUiThread(() -> {
                    updateEstadoViews(hasCheckIn, hasCheckOut);

                    // Mostrar notificación si cambió el estado
                    if (hasCheckIn || hasCheckOut) {
                        String mensaje = "";
                        if (hasCheckIn && !hasCheckOut) {
                            mensaje = "✅ Check-in completado";
                        } else if (hasCheckIn && hasCheckOut) {
                            mensaje = "✅ Check-in y Check-out completados";
                        }

                        if (!mensaje.isEmpty()) {
                            Toast.makeText(GenerarQRActivity.this, mensaje, Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "Error al verificar estado: " + error);
                // No mostrar error al usuario para no ser molesto
            }
        });
    }

    private void updateEstadoViews(boolean hasCheckIn, boolean hasCheckOut) {
        // Actualizar Check-in
        if (hasCheckIn) {
            tvEstadoCheckIn.setText("Check-in: ✓ Realizado");
            tvEstadoCheckIn.setTextColor(getResources().getColor(R.color.green_500));
            tvEstadoCheckIn.setCompoundDrawablesWithIntrinsicBounds(
                    android.R.drawable.checkbox_on_background, 0, 0, 0);
        } else {
            tvEstadoCheckIn.setText("Check-in: Pendiente");
            tvEstadoCheckIn.setTextColor(getResources().getColor(R.color.orange_500));
            tvEstadoCheckIn.setCompoundDrawablesWithIntrinsicBounds(
                    android.R.drawable.ic_menu_recent_history, 0, 0, 0);
        }

        // Actualizar Check-out
        if (hasCheckOut) {
            tvEstadoCheckOut.setText("Check-out: ✓ Realizado");
            tvEstadoCheckOut.setTextColor(getResources().getColor(R.color.green_500));
            tvEstadoCheckOut.setCompoundDrawablesWithIntrinsicBounds(
                    android.R.drawable.checkbox_on_background, 0, 0, 0);
        } else {
            tvEstadoCheckOut.setText("Check-out: Pendiente");
            tvEstadoCheckOut.setTextColor(getResources().getColor(R.color.orange_500));
            tvEstadoCheckOut.setCompoundDrawablesWithIntrinsicBounds(
                    android.R.drawable.ic_menu_recent_history, 0, 0, 0);
        }

        Log.d(TAG, "Estado actualizado - Check-in: " + hasCheckIn + ", Check-out: " + hasCheckOut);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Verificar estado al regresar a la actividad
        verificarEstadoAsistencia();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        // Limpiar el handler para evitar memory leaks
        if (autoUpdateHandler != null && autoUpdateRunnable != null) {
            autoUpdateHandler.removeCallbacks(autoUpdateRunnable);
        }

        // Limpiar el listener de Firestore
        if (reservaListener != null) {
            reservaListener.remove();
        }
    }
}