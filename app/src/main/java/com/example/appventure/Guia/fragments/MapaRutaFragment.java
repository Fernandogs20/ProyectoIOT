package com.example.appventure.Guia.fragments;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.appventure.R;
import com.example.appventure.models.Tour;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.MapView;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.JointType;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;

import java.util.ArrayList;
import java.util.List;

public class MapaRutaFragment extends Fragment implements OnMapReadyCallback {

    private static final String TAG = "MapaRutaFragment";
    private static final int COLOR_BRAND = 0xFF006970;

    private MapView mapView;
    private GoogleMap gMap;
    private String tourId;
    private String tourTitulo;
    private boolean mostrarRecorrido = false; // Por defecto solo punto final
    private Tour tour;
    private FirebaseFirestore db;

    public MapaRutaFragment() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_guia_mapa_ruta, container, false);

        db = FirebaseFirestore.getInstance();

        // Ocultar el bottom navigation cuando se abre este fragmento
        ocultarBottomNavigation();

        // Obtener datos del tour
        if (getArguments() != null) {
            tourId = getArguments().getString("tourId");
            tourTitulo = getArguments().getString("titulo");
            mostrarRecorrido = getArguments().getBoolean("mostrarRecorrido", false);
        }

        // Inicializar MapView
        mapView = view.findViewById(R.id.mapView);
        mapView.onCreate(savedInstanceState);
        mapView.getMapAsync(this);

        // Botón back
        ImageView btnBack = view.findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> requireActivity().onBackPressed());

        // Cargar tour desde Firebase
        if (tourId != null && !tourId.isEmpty()) {
            cargarTour();
        }

        return view;
    }

    private void cargarTour() {
        db.collection("tour")
                .document(tourId)
                .get()
                .addOnSuccessListener(document -> {
                    if (document.exists()) {
                        try {
                            tour = document.toObject(Tour.class);
                            if (tour != null && gMap != null) {
                                mostrarRutaEnMapa();
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error al deserializar tour", e);
                            Toast.makeText(getContext(), "Error al cargar tour", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error al cargar tour", e);
                    Toast.makeText(getContext(), "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        gMap = googleMap;
        gMap.getUiSettings().setZoomControlsEnabled(true);
        gMap.getUiSettings().setMapToolbarEnabled(true);

        // Si ya tenemos el tour cargado, mostrarlo
        if (tour != null) {
            mostrarRutaEnMapa();
        }
    }

    private void mostrarRutaEnMapa() {
        if (gMap == null || tour == null) return;

        List<GeoPoint> ubicaciones = tour.getUbicaciones();
        
        if (ubicaciones == null || ubicaciones.isEmpty()) {
            Toast.makeText(getContext(), "Este tour no tiene ubicaciones definidas", Toast.LENGTH_SHORT).show();
            return;
        }

        // Limpiar mapa
        gMap.clear();

        if (mostrarRecorrido) {
            // Mostrar RECORRIDO COMPLETO (solo desde vista de detalles)
            mostrarRecorridoCompleto(ubicaciones);
        } else {
            // Mostrar SOLO PUNTO FINAL (desde lista de tours)
            mostrarPuntoFinal(ubicaciones);
        }
    }

    /**
     * Muestra el recorrido completo con polyline y marcadores numerados
     */
    private void mostrarRecorridoCompleto(List<GeoPoint> ubicaciones) {
        // Convertir GeoPoints a LatLng
        List<LatLng> routePoints = new ArrayList<>();
        for (GeoPoint gp : ubicaciones) {
            if (gp != null) {
                routePoints.add(new LatLng(gp.getLatitude(), gp.getLongitude()));
            }
        }

        if (routePoints.isEmpty()) return;

        // Dibujar polyline
        PolylineOptions polyline = new PolylineOptions()
                .addAll(routePoints)
                .width(10f)
                .geodesic(true)
                .color(COLOR_BRAND)
                .jointType(JointType.ROUND);
        gMap.addPolyline(polyline);

        // Agregar marcadores numerados
        for (int i = 0; i < routePoints.size(); i++) {
            LatLng point = routePoints.get(i);
            String title;
            if (i == 0) {
                title = "Inicio";
            } else if (i == routePoints.size() - 1) {
                title = "Fin";
            } else {
                title = "Parada " + (i + 1);
            }
            
            gMap.addMarker(new MarkerOptions()
                    .position(point)
                    .title(title)
                    .icon(createNumberedMarker(i + 1)));
        }

        // Ajustar cámara para mostrar toda la ruta
        LatLngBounds.Builder builder = LatLngBounds.builder();
        for (LatLng point : routePoints) {
            builder.include(point);
        }
        
        try {
            int padding = (int) (getResources().getDisplayMetrics().widthPixels * 0.1f);
            gMap.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), padding));
        } catch (Exception e) {
            Log.e(TAG, "Error al ajustar cámara", e);
            // Fallback: centrar en el primer punto
            gMap.moveCamera(CameraUpdateFactory.newLatLngZoom(routePoints.get(0), 14));
        }
    }

    /**
     * Muestra solo el punto final (última ubicación) con un marcador
     */
    private void mostrarPuntoFinal(List<GeoPoint> ubicaciones) {
        // Obtener la última ubicación (punto final)
        GeoPoint puntoFinal = ubicaciones.get(ubicaciones.size() - 1);
        LatLng latLng = new LatLng(puntoFinal.getLatitude(), puntoFinal.getLongitude());

        // Agregar marcador en el punto final
        gMap.addMarker(new MarkerOptions()
                .position(latLng)
                .title(tourTitulo != null ? tourTitulo : "Destino")
                .snippet("Punto final del tour"));

        // Centrar cámara en el punto final
        gMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15));
    }

    /**
     * Crea un marcador circular con número
     */
    private BitmapDescriptor createNumberedMarker(int number) {
        float scale = getResources().getDisplayMetrics().density;
        int size = (int)(40 * scale);
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bmp);

        // Círculo de fondo
        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setColor(COLOR_BRAND);
        canvas.drawCircle(size/2f, size/2f, size/2f, paint);

        // Texto del número
        paint.setColor(0xFFFFFFFF);
        paint.setTextAlign(android.graphics.Paint.Align.CENTER);
        paint.setTextSize(16 * scale);
        android.graphics.Rect rect = new android.graphics.Rect();
        String text = String.valueOf(number);
        paint.getTextBounds(text, 0, text.length(), rect);
        float y = size/2f - rect.exactCenterY();
        canvas.drawText(text, size/2f, y, paint);

        return BitmapDescriptorFactory.fromBitmap(bmp);
    }

    /**
     * Oculta el bottom navigation de la actividad principal
     */
    private void ocultarBottomNavigation() {
        try {
            View bottomNav = requireActivity().findViewById(R.id.bottom_nav_guia);
            if (bottomNav != null) {
                bottomNav.setVisibility(View.GONE);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error al ocultar bottom navigation", e);
        }
    }
    /**
     * Muestra el bottom navigation de la actividad principal
     */
    private void mostrarBottomNavigation() {
        try {
            View bottomNav = requireActivity().findViewById(R.id.bottom_nav_guia);
            if (bottomNav != null) {
                bottomNav.setVisibility(View.VISIBLE);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error al mostrar bottom navigation", e);
        }
    }

    // Ciclo de vida del MapView
    @Override public void onResume() { super.onResume(); if (mapView != null) mapView.onResume(); }
    @Override public void onPause() { super.onPause(); if (mapView != null) mapView.onPause(); }
    
    @Override 
    public void onDestroy() { 
        super.onDestroy(); 
        if (mapView != null) mapView.onDestroy();
        // Mostrar el bottom navigation cuando se cierra este fragmento
        mostrarBottomNavigation();
    }
    
    @Override public void onLowMemory() { super.onLowMemory(); if (mapView != null) mapView.onLowMemory(); }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (mapView != null) {
            mapView.onSaveInstanceState(outState);
        }
    }
}
