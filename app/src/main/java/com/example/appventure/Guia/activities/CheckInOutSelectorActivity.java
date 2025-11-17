package com.example.appventure.Guia.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.appventure.R;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CheckInOutSelectorActivity extends AppCompatActivity {

    private static final String TAG = "CheckInOutSelector";

    //Variables para la simulacion de pago
    private static final double ERROR_PAGO_PROB = 0.5;
    private final java.util.Random rng = new java.util.Random();
    private static final double FEE_FIJO_PAGO = 5.0;
    private double precioUnitTour = 0.0;

    private MaterialButton btnCheckIn, btnCheckOut;
    private TextView tvTourInfo;
    private TextView tvTotalClientes;
    private TextView tvCheckInRealizados;
    private TextView tvCheckOutRealizados;

    private FirebaseFirestore db;
    private FirebaseAuth auth;

    private String tourId;
    private String tourTitulo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_check_in_out_selector);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        // Obtener datos del intent
        tourId = getIntent().getStringExtra("tourId");
        tourTitulo = getIntent().getStringExtra("titulo");

        if (tourId == null) {
            Toast.makeText(this, "Error: ID de tour no válido", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        setupToolbar();
        cargarPrecioTour();
        cargarEstadisticas();
    }

    private void initViews() {
        btnCheckIn = findViewById(R.id.btnCheckIn);
        btnCheckOut = findViewById(R.id.btnCheckOut);
        tvTourInfo = findViewById(R.id.tvTourInfo);
        tvTotalClientes = findViewById(R.id.tvTotalClientes);
        tvCheckInRealizados = findViewById(R.id.tvCheckInRealizados);
        tvCheckOutRealizados = findViewById(R.id.tvCheckOutRealizados);

        if (tourTitulo != null) {
            tvTourInfo.setText(tourTitulo);
        }

        // Configurar listeners
        btnCheckIn.setOnClickListener(v -> abrirEscaner("checkin"));
        btnCheckOut.setOnClickListener(v -> abrirEscaner("checkout"));
    }
    private void cargarPrecioTour() {
        db.collection("tour").document(tourId).get()
                .addOnSuccessListener(snap -> {
                    Double p = snap.getDouble("precio");
                    precioUnitTour = (p != null) ? p : 0.0;
                    Log.d(TAG, "Precio del tour cargado: " + precioUnitTour);
                })
                .addOnFailureListener(e -> {
                    precioUnitTour = 0.0;
                    Log.e(TAG, "No se pudo cargar precio del tour", e);
                });
    }


    private void setupToolbar() {
        MaterialToolbar toolbar = findViewById(R.id.toolbarSelector);
        toolbar.setTitle("Asistencia del Tour");
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void abrirEscaner(String modo) {
        Intent intent = new Intent(this, EscanearQRActivity.class);
        intent.putExtra("tourId", tourId);
        intent.putExtra("titulo", tourTitulo);
        intent.putExtra("modo", modo);
        intent.putExtra("precioUnit", precioUnitTour);   // <-- NUEVO
        intent.putExtra("feeFijo", 5.0);                 // <-- NUEVO (constante)
        startActivity(intent);
    }

    private void cargarEstadisticas() {
        DocumentReference tourRef = db.collection("tour").document(tourId);

        tourRef.get().addOnSuccessListener(documentSnapshot -> {
            if (documentSnapshot.exists()) {
                List<DocumentReference> clientes = (List<DocumentReference>) documentSnapshot.get("clientes");
                List<DocumentReference> listaCheckIn = (List<DocumentReference>) documentSnapshot.get("listaCheckIn");
                List<DocumentReference> listaCheckOut = (List<DocumentReference>) documentSnapshot.get("listaCheckOut");

                int totalClientes = clientes != null ? clientes.size() : 0;
                int checkInRealizados = listaCheckIn != null ? listaCheckIn.size() : 0;
                int checkOutRealizados = listaCheckOut != null ? listaCheckOut.size() : 0;

                // Actualizar UI
                tvTotalClientes.setText(String.valueOf(totalClientes));
                tvCheckInRealizados.setText(String.valueOf(checkInRealizados));
                tvCheckOutRealizados.setText(String.valueOf(checkOutRealizados));

                // Cargar lista detallada de clientes
                if (clientes != null && !clientes.isEmpty()) {
                    cargarEstadoDetallado(clientes, listaCheckIn, listaCheckOut);
                }
            } else {
                Toast.makeText(this, "Tour no encontrado", Toast.LENGTH_SHORT).show();
                finish();
            }
        }).addOnFailureListener(e -> {
            Log.e(TAG, "Error al cargar estadísticas", e);
            Toast.makeText(this, "Error al cargar información del tour", Toast.LENGTH_SHORT).show();
        });
    }

    private void cargarEstadoDetallado(List<DocumentReference> clientes,
                                       List<DocumentReference> listaCheckIn,
                                       List<DocumentReference> listaCheckOut) {
        // Aquí puedes implementar un adapter personalizado para mostrar el estado de cada cliente
        // Por ahora, solo logueamos la información

        Log.d(TAG, "=== Estado detallado de clientes ===");
        for (DocumentReference clienteRef : clientes) {
            boolean hasCheckIn = listaCheckIn != null && listaCheckIn.contains(clienteRef);
            boolean hasCheckOut = listaCheckOut != null && listaCheckOut.contains(clienteRef);

            String estado = "Sin check-in";
            if (hasCheckIn && hasCheckOut) {
                estado = "Completado";
            } else if (hasCheckIn) {
                estado = "Check-in realizado";
            }

            Log.d(TAG, "Cliente: " + clienteRef.getId() + " - Estado: " + estado);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Recargar estadísticas cuando regresemos del escáner
        cargarEstadisticas();
    }
}