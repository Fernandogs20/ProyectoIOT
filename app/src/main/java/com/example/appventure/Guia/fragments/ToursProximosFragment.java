package com.example.appventure.Guia.fragments;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.Guia.adapters.TourAdapter;
import com.example.appventure.R;
import com.example.appventure.models.Tour;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class ToursProximosFragment extends Fragment {

    private static final String TAG = "ToursProximosFragment";
    
    private RecyclerView recyclerView;
    private TourAdapter adapter;
    private List<Tour> tourList = new ArrayList<>();
    private View progressBar;
    
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    public ToursProximosFragment() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        Log.d(TAG, "onCreateView iniciado");
        try {
            View view = inflater.inflate(R.layout.fragment_guia_tours_list, container, false);
            Log.d(TAG, "Layout inflado correctamente");
            return view;
        } catch (Exception e) {
            Log.e(TAG, "Error al inflar layout", e);
            throw e;
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        try {
            // Firebase
            mAuth = FirebaseAuth.getInstance();
            db = FirebaseFirestore.getInstance();

            // Vistas
            recyclerView = view.findViewById(R.id.recyclerTours);
            progressBar = view.findViewById(R.id.progressBar);
            
            if (recyclerView == null) {
                Log.e(TAG, "ERROR: recyclerView es null");
                if (getContext() != null) {
                    Toast.makeText(getContext(), "Error al cargar la vista", Toast.LENGTH_SHORT).show();
                }
                return;
            }
            
            recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));

        // Adapter
        adapter = new TourAdapter(tourList, new TourAdapter.OnItemClickListener() {
            @Override
            public void onVerDetalles(Tour tour) {
                Fragment detalle = new DetalleTourFragment();
                Bundle args = new Bundle();
                args.putString("tourId", tour.getUid());
                args.putString("titulo", tour.getTitulo());
                detalle.setArguments(args);

                requireActivity().getSupportFragmentManager()
                        .beginTransaction()
                        .replace(R.id.content_container_guia, detalle)
                        .addToBackStack(null)
                        .commit();
            }

            @Override
            public void onVerMapa(Tour tour) {
                if (tour.getUbicaciones() != null && !tour.getUbicaciones().isEmpty()) {
                    abrirGoogleMapsConRuta(tour.getUbicaciones(), tour.getTitulo());
                } else {
                    Toast.makeText(getContext(), "No hay ubicaciones para mostrar", Toast.LENGTH_SHORT).show();
                }
            }
        });

            recyclerView.setAdapter(adapter);

            // Cargar tours próximos desde Firebase
            cargarToursProximos();
        } catch (Exception e) {
            Log.e(TAG, "Error al inicializar ToursProximosFragment", e);
            if (getContext() != null) {
                Toast.makeText(getContext(), "Error al cargar tours: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void cargarToursProximos() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            Toast.makeText(getContext(), "No hay usuario autenticado", Toast.LENGTH_SHORT).show();
            return;
        }

        String guiaUid = user.getUid();
        DocumentReference guiaRef = db.collection("usuarios").document(guiaUid);

        Log.d(TAG, "Buscando tours del guía UID: " + guiaUid);
        Log.d(TAG, "GuiaRef path: " + guiaRef.getPath());
        
        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);

        // Primero verificar todos los tours para debug
        db.collection("tour")
                .get()
                .addOnSuccessListener(allSnapshot -> {
                    Log.d(TAG, "=== DEBUG: Total tours en BD: " + allSnapshot.size());
                    for (QueryDocumentSnapshot doc : allSnapshot) {
                        Object guiaObj = doc.get("guia");
                        String estado = doc.getString("estado");
                        String titulo = doc.getString("titulo");
                        
                        Log.d(TAG, "Tour: " + titulo);
                        Log.d(TAG, "  Estado: " + estado);
                        if (guiaObj instanceof DocumentReference) {
                            DocumentReference ref = (DocumentReference) guiaObj;
                            Log.d(TAG, "  Guia (ref): " + ref.getPath());
                            Log.d(TAG, "  Match: " + ref.getPath().equals(guiaRef.getPath()));
                        } else {
                            Log.d(TAG, "  Guia (otro): " + guiaObj);
                        }
                    }
                });

        // Buscar tours del guía con estado = "publicado"
        db.collection("tour")
                .whereEqualTo("guia", guiaRef)
                .whereEqualTo("estado", "publicado")
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    // Verificar que el Fragment sigue adjunto
                    if (!isAdded() || getContext() == null) return;
                    
                    Log.d(TAG, "Tours próximos encontrados: " + querySnapshot.size());
                    
                    tourList.clear();

                    for (QueryDocumentSnapshot document : querySnapshot) {
                        try {
                            Tour tour = document.toObject(Tour.class);
                            tourList.add(tour);
                            Log.d(TAG, "Tour agregado: " + tour.getTitulo());
                        } catch (Exception e) {
                            Log.e(TAG, "Error al deserializar tour", e);
                        }
                    }

                    if (adapter != null) {
                        adapter.notifyDataSetChanged();
                    }
                    if (progressBar != null) progressBar.setVisibility(View.GONE);

                    if (tourList.isEmpty()) {
                        Toast.makeText(getContext(), "No tienes tours próximos", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    if (!isAdded() || getContext() == null) return;
                    
                    Log.e(TAG, "Error al cargar tours", e);
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                    Toast.makeText(getContext(), "Error al cargar tours: " + e.getMessage(), 
                            Toast.LENGTH_SHORT).show();
                });
    }

    /**
     * Abre Google Maps con la ruta completa del tour
     */
    private void abrirGoogleMapsConRuta(List<GeoPoint> ubicaciones, String titulo) {
        if (ubicaciones == null || ubicaciones.size() < 2) {
            // Si solo hay un punto, abre ubicación simple
            if (ubicaciones != null && ubicaciones.size() == 1) {
                GeoPoint punto = ubicaciones.get(0);
                Uri geoUri = Uri.parse("geo:" + punto.getLatitude() + "," + punto.getLongitude() 
                        + "?q=" + punto.getLatitude() + "," + punto.getLongitude() 
                        + "(" + Uri.encode(titulo != null ? titulo : "Tour") + ")");
                Intent mapIntent = new Intent(Intent.ACTION_VIEW, geoUri);
                mapIntent.setPackage("com.google.android.apps.maps");
                startActivity(mapIntent);
            }
            return;
        }

        // Construir URL para ruta con múltiples puntos
        GeoPoint origen = ubicaciones.get(0);
        GeoPoint destino = ubicaciones.get(ubicaciones.size() - 1);

        StringBuilder uri = new StringBuilder("https://www.google.com/maps/dir/?api=1");
        uri.append("&origin=").append(origen.getLatitude()).append(",").append(origen.getLongitude());
        uri.append("&destination=").append(destino.getLatitude()).append(",").append(destino.getLongitude());

        // Waypoints intermedios (máximo 20)
        if (ubicaciones.size() > 2) {
            uri.append("&waypoints=");
            int limit = Math.min(ubicaciones.size() - 2, 20);
            for (int i = 1; i <= limit; i++) {
                GeoPoint waypoint = ubicaciones.get(i);
                uri.append(waypoint.getLatitude()).append(",").append(waypoint.getLongitude());
                if (i < limit) uri.append("|");
            }
        }

        // Modo de viaje
        uri.append("&travelmode=walking");

        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri.toString()));
        intent.setPackage("com.google.android.apps.maps");
        startActivity(intent);
    }
}
