package com.example.appventure.Guia.fragments;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.Guia.adapters.OfertasDisponiblesAdapter;
import com.example.appventure.R;
import com.example.appventure.models.Tour;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class OfertasFragmentGuia extends Fragment {

    private static final String TAG = "OfertasFragmentGuia";

    private RecyclerView recyclerOfertas;
    private OfertasDisponiblesAdapter adapter;
    private List<Tour> ofertaList;
    private List<Tour> ofertaListFull; // copia completa para filtros

    private EditText edtBuscar;
    private ImageButton btnBack;
    private View chipTodo, chipCultural, chipNaturaleza, chipPlaya;
    private String categoriaSeleccionada = "Todo"; // Filtro activo
    private FirebaseFirestore db;

    public OfertasFragmentGuia() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_guia_ofertas, container, false);

        db = FirebaseFirestore.getInstance();

        recyclerOfertas = view.findViewById(R.id.recyclerOfertas);
        edtBuscar = view.findViewById(R.id.edtBuscar);
        btnBack = view.findViewById(R.id.btnBack);
        chipTodo = view.findViewById(R.id.chipTodo);
        chipCultural = view.findViewById(R.id.chipCultural);
        chipNaturaleza = view.findViewById(R.id.chipNaturaleza);
        chipPlaya = view.findViewById(R.id.chipPlaya);

        recyclerOfertas.setLayoutManager(new LinearLayoutManager(getContext()));

        ofertaList = new ArrayList<>();
        ofertaListFull = new ArrayList<>();

        // Configurar adapter
        adapter = new OfertasDisponiblesAdapter(ofertaList, requireActivity());
        recyclerOfertas.setAdapter(adapter);

        // Cargar ofertas desde Firebase
        cargarOfertasDisponibles();

        // ===== Buscar en tiempo real =====
        edtBuscar.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filtrarOfertas(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // ===== Botón retroceso =====
        btnBack.setOnClickListener(v -> {
            if (getParentFragmentManager() != null) {
                getParentFragmentManager().popBackStack();
            }
        });

        // ===== Filtros por categoría (chips) =====
        chipTodo.setOnClickListener(v -> {
            seleccionarChip("Todo");
            aplicarFiltros();
        });

        chipCultural.setOnClickListener(v -> {
            seleccionarChip("Cultural");
            aplicarFiltros();
        });

        chipNaturaleza.setOnClickListener(v -> {
            seleccionarChip("Naturaleza");
            aplicarFiltros();
        });

        chipPlaya.setOnClickListener(v -> {
            seleccionarChip("Playa");
            aplicarFiltros();
        });

        return view;
    }

    private void seleccionarChip(String categoria) {
        categoriaSeleccionada = categoria;
        
        int colorGris = 0xFF475467;
        int colorBlanco = 0xFFFFFFFF;
        
        // Chip Todo
        if (categoria.equals("Todo")) {
            chipTodo.setBackgroundResource(R.drawable.bg_chip_filled);
            ((android.widget.TextView) chipTodo).setTextColor(colorBlanco);
        } else {
            chipTodo.setBackgroundResource(R.drawable.bg_chip_outlined);
            ((android.widget.TextView) chipTodo).setTextColor(colorGris);
        }
        
        // Chip Cultural
        if (categoria.equals("Cultural")) {
            chipCultural.setBackgroundResource(R.drawable.bg_chip_filled);
            ((android.widget.TextView) chipCultural).setTextColor(colorBlanco);
        } else {
            chipCultural.setBackgroundResource(R.drawable.bg_chip_outlined);
            ((android.widget.TextView) chipCultural).setTextColor(colorGris);
        }
        
        // Chip Naturaleza
        if (categoria.equals("Naturaleza")) {
            chipNaturaleza.setBackgroundResource(R.drawable.bg_chip_filled);
            ((android.widget.TextView) chipNaturaleza).setTextColor(colorBlanco);
        } else {
            chipNaturaleza.setBackgroundResource(R.drawable.bg_chip_outlined);
            ((android.widget.TextView) chipNaturaleza).setTextColor(colorGris);
        }
        
        // Chip Playa
        if (categoria.equals("Playa")) {
            chipPlaya.setBackgroundResource(R.drawable.bg_chip_filled);
            ((android.widget.TextView) chipPlaya).setTextColor(colorBlanco);
        } else {
            chipPlaya.setBackgroundResource(R.drawable.bg_chip_outlined);
            ((android.widget.TextView) chipPlaya).setTextColor(colorGris);
        }
    }

    private void cargarOfertasDisponibles() {
        Log.d(TAG, "Cargando ofertas disponibles (guiaAsignado=false)");
        db.collection("tour")
                .whereEqualTo("guiaAsignado", false)  // Tours sin guía asignado
                .whereEqualTo("estado", "publicado")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    ofertaList.clear();
                    ofertaListFull.clear();
                    
                    Log.d(TAG, "Ofertas encontradas: " + queryDocumentSnapshots.size());
                    
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        try {
                            Tour tour = doc.toObject(Tour.class);
                            tour.setUid(doc.getId());
                            ofertaList.add(tour);
                            ofertaListFull.add(tour);
                        } catch (Exception e) {
                            Log.e(TAG, "Error al deserializar oferta", e);
                        }
                    }
                    
                    adapter.notifyDataSetChanged();
                    
                    if (ofertaList.isEmpty()) {
                        Toast.makeText(getContext(), "No hay ofertas disponibles", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error al cargar ofertas", e);
                    Toast.makeText(getContext(), "Error al cargar ofertas", Toast.LENGTH_SHORT).show();
                });
    }

    private void filtrarOfertas(String texto) {
        aplicarFiltros();
    }

    private void aplicarFiltros() {
        ofertaList.clear();
        String textoBusqueda = edtBuscar.getText().toString().toLowerCase();
        
        Log.d(TAG, "Filtrando por categoría: " + categoriaSeleccionada);
        
        for (Tour tour : ofertaListFull) {
            // Log para depuración
            if (tour.getCategoria() != null) {
                Log.d(TAG, "Tour: " + tour.getTitulo() + " - Categorías: " + tour.getCategoria().toString());
            }
            
            boolean coincideBusqueda = textoBusqueda.isEmpty() || 
                    (tour.getTitulo() != null && tour.getTitulo().toLowerCase().contains(textoBusqueda));
            
            // Comparación case-insensitive para categorías
            boolean coincideCategoria = categoriaSeleccionada.equals("Todo");
            if (!coincideCategoria && tour.getCategoria() != null) {
                for (String cat : tour.getCategoria()) {
                    if (cat.equalsIgnoreCase(categoriaSeleccionada)) {
                        coincideCategoria = true;
                        break;
                    }
                }
            }
            if (coincideBusqueda && coincideCategoria) {
                ofertaList.add(tour);
                Log.d(TAG, "✓ Tour agregado: " + tour.getTitulo());
            }
        }
        
        Log.d(TAG, "Tours filtrados: " + ofertaList.size() + " de " + ofertaListFull.size());
        adapter.notifyDataSetChanged();
        
        if (ofertaList.isEmpty() && !textoBusqueda.isEmpty()) {
            Toast.makeText(getContext(), "No se encontraron resultados", Toast.LENGTH_SHORT).show();
        }
    }
}
