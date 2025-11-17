package com.example.appventure.Guia.fragments;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.Guia.adapters.GananciasAdapter;
import com.example.appventure.R;
import com.example.appventure.models.Tour;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class GananciasFragment extends Fragment {

    private static final String TAG = "GananciasFragment";
    
    private TextView tvGananciasMonto, tvCantidadTours;
    private RecyclerView recyclerGanancias;
    private GananciasAdapter adapter;
    private List<Tour> listaTours = new ArrayList<>();
    private View progressBar;
    
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    public GananciasFragment() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        try {
            Log.d(TAG, "onCreateView: Iniciando...");
            View view = inflater.inflate(R.layout.fragment_ganancias, container, false);

            // Firebase
            mAuth = FirebaseAuth.getInstance();
            db = FirebaseFirestore.getInstance();

            // Referencias de vistas
            MaterialToolbar toolbar = view.findViewById(R.id.toolbarGanancias);
            tvGananciasMonto = view.findViewById(R.id.tvGananciasMonto);
            tvCantidadTours = view.findViewById(R.id.tvCantidadTours);
            recyclerGanancias = view.findViewById(R.id.recyclerGanancias);
            progressBar = view.findViewById(R.id.progressBar);

            Log.d(TAG, "onCreateView: Vistas encontradas");

            // Flecha atrás
            if (toolbar != null) {
                toolbar.setNavigationOnClickListener(v -> requireActivity().onBackPressed());
            }

            // Configurar RecyclerView
            recyclerGanancias.setLayoutManager(new LinearLayoutManager(getContext()));
            adapter = new GananciasAdapter(listaTours);
            recyclerGanancias.setAdapter(adapter);

            Log.d(TAG, "onCreateView: RecyclerView configurado");

            // Mostrar cargando mientras se obtienen datos
            mostrarCargando(true);

            // Cargar tours del guía desde Firestore
            cargarToursDelGuia();

            Log.d(TAG, "onCreateView: Completado OK");
            return view;
            
        } catch (Exception e) {
            Log.e(TAG, "ERROR en onCreateView", e);
            Toast.makeText(getContext(), "Error al cargar vista: " + e.getMessage(), Toast.LENGTH_LONG).show();
            return inflater.inflate(R.layout.fragment_ganancias, container, false);
        }
    }

    private void cargarToursDelGuia() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            Toast.makeText(getContext(), "No hay usuario autenticado", Toast.LENGTH_SHORT).show();
            return;
        }

        String guiaUid = user.getUid();
        Log.d(TAG, "Cargando tours del guía: " + guiaUid);

        // Referencia al documento del guía
        DocumentReference guiaRef = db.collection("usuarios").document(guiaUid);

        // Buscar todos los tours donde guia == guiaRef
        db.collection("tour")
                .whereEqualTo("guia", guiaRef)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    try {
                        Log.d(TAG, "Tours encontrados: " + querySnapshot.size());
                        
                        listaTours.clear();
                        double totalGanancias = 0.0;

                        for (QueryDocumentSnapshot document : querySnapshot) {
                            try {
                                Log.d(TAG, "Procesando tour: " + document.getId());
                                Tour tour = document.toObject(Tour.class);
                                
                                Log.d(TAG, "Tour deserializado - titulo: " + tour.getTitulo() + ", estado: " + tour.getEstado());
                                
                                // ✅ Solo contar tours finalizados
                                if ("finalizado".equals(tour.getEstado())) {
                                    listaTours.add(tour);
                                    
                                    // Sumar pagoGuia
                                    if (tour.getPagoGuia() != null) {
                                        totalGanancias += tour.getPagoGuia();
                                        Log.d(TAG, "Agregado tour: " + tour.getTitulo() + " - S/ " + tour.getPagoGuia());
                                    }
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error al procesar tour " + document.getId(), e);
                            }
                        }

                        // Actualizar UI
                        tvGananciasMonto.setText(String.format(Locale.getDefault(), "S/ %.2f", totalGanancias));
                        tvCantidadTours.setText(listaTours.size() + " tours realizados");
                        adapter.notifyDataSetChanged();

                        // Ocultar loading
                        mostrarCargando(false);

                        Log.d(TAG, "Total ganancias: S/ " + totalGanancias);
                        
                    } catch (Exception e) {
                        Log.e(TAG, "Error en onSuccess", e);
                        mostrarCargando(false);
                        Toast.makeText(getContext(), "Error al procesar datos: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error al cargar tours", e);
                    mostrarCargando(false);
                    Toast.makeText(getContext(), "Error al cargar ganancias: " + e.getMessage(), 
                            Toast.LENGTH_SHORT).show();
                });
    }

    private void mostrarCargando(boolean mostrar) {
        if (progressBar != null) {
            progressBar.setVisibility(mostrar ? View.VISIBLE : View.GONE);
        }
        
        // Ocultar contenido mientras carga
        if (tvGananciasMonto != null) {
            tvGananciasMonto.setVisibility(mostrar ? View.INVISIBLE : View.VISIBLE);
        }
        if (tvCantidadTours != null) {
            tvCantidadTours.setVisibility(mostrar ? View.INVISIBLE : View.VISIBLE);
        }
        if (recyclerGanancias != null) {
            recyclerGanancias.setVisibility(mostrar ? View.INVISIBLE : View.VISIBLE);
        }
    }
}
