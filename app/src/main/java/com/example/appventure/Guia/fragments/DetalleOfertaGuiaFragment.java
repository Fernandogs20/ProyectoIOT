package com.example.appventure.Guia.fragments;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.example.appventure.R;
import com.example.appventure.models.Postulacion;
import com.example.appventure.models.Tour;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.MapView;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class DetalleOfertaGuiaFragment extends Fragment {

    private static final String TAG = "DetalleOfertaGuia";
    private static final int COLOR_BRAND = 0xFF006970;

    private ImageButton btnBack;
    private TextView tvTitulo, tvDescripcion, btnVerMasDescripcion, btnVerMapa,
            tvFechas, tvPago, tvPuntoEncuentro, tvPuntoFinal, tvEmpresa, tvServicios;
    private ImageView imgHero;
    private MapView mapView;
    private Button btnRechazar, btnAceptar;
    private ProgressBar progressBar;

    private boolean descripcionExpandida = false;
    
    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    private String tourId;
    private Tour tour;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_guia_detalle_oferta, container, false);

        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();

        // Inicializar vistas
        btnBack = view.findViewById(R.id.btnBack);
        tvTitulo = view.findViewById(R.id.tvTitulo);
        tvDescripcion = view.findViewById(R.id.tvDescripcion);
        btnVerMasDescripcion = view.findViewById(R.id.btnVerMasDescripcion);
        btnVerMapa = view.findViewById(R.id.btnVerMapa);
        tvFechas = view.findViewById(R.id.tvFechas);
        tvPago = view.findViewById(R.id.tvPago);
        tvPuntoEncuentro = view.findViewById(R.id.tvPuntoEncuentro);
        tvPuntoFinal = view.findViewById(R.id.tvPuntoFinal);
        tvEmpresa = view.findViewById(R.id.tvEmpresa);
        tvServicios = view.findViewById(R.id.tvServicios);
        imgHero = view.findViewById(R.id.imgHero);
        mapView = view.findViewById(R.id.mapView);
        btnRechazar = view.findViewById(R.id.btnRechazar);
        btnAceptar = view.findViewById(R.id.btnAceptar);
        progressBar = view.findViewById(R.id.progressBar);

        // Obtener tourId de los argumentos
        if (getArguments() != null) {
            tourId = getArguments().getString("tourId");
        }

        if (tourId != null) {
            cargarDetalleOferta();
        } else {
            Toast.makeText(getContext(), "Error: No se encontró el ID del tour", Toast.LENGTH_SHORT).show();
            getParentFragmentManager().popBackStack();
        }

        // Ver más / ver menos en descripción
        btnVerMasDescripcion.setOnClickListener(v -> {
            descripcionExpandida = !descripcionExpandida;
            if (descripcionExpandida) {
                tvDescripcion.setMaxLines(Integer.MAX_VALUE);
                btnVerMasDescripcion.setText("Ver menos");
            } else {
                tvDescripcion.setMaxLines(3);
                btnVerMasDescripcion.setText("Ver más");
            }
        });

        // Ver mapa expandido / contraído
        btnVerMapa.setOnClickListener(v -> {
            // Abrir Google Maps con el recorrido completo
            if (tour != null && tour.getUbicaciones() != null && !tour.getUbicaciones().isEmpty()) {
                abrirGoogleMapsConRuta(tour.getUbicaciones(), tour.getTitulo());
            } else {
                Toast.makeText(getContext(), "No hay ubicaciones disponibles", Toast.LENGTH_SHORT).show();
            }
        });

        // Botón atrás
        btnBack.setOnClickListener(v -> {
            if (getParentFragmentManager() != null) {
                getParentFragmentManager().popBackStack();
            }
        });

        // Botones inferiores
        btnRechazar.setOnClickListener(v -> rechazarOferta());
        btnAceptar.setOnClickListener(v -> aceptarOferta());

        return view;
    }

    private void cargarDetalleOferta() {
        progressBar.setVisibility(View.VISIBLE);
        
        db.collection("tour").document(tourId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    progressBar.setVisibility(View.GONE);
                    
                    if (documentSnapshot.exists()) {
                        tour = documentSnapshot.toObject(Tour.class);
                        if (tour != null) {
                            tour.setUid(documentSnapshot.getId());
                            mostrarDatosTour();
                        }
                    } else {
                        Toast.makeText(getContext(), "Tour no encontrado", Toast.LENGTH_SHORT).show();
                        getParentFragmentManager().popBackStack();
                    }
                })
                .addOnFailureListener(e -> {
                    progressBar.setVisibility(View.GONE);
                    Log.e(TAG, "Error al cargar oferta", e);
                    Toast.makeText(getContext(), "Error al cargar la oferta", Toast.LENGTH_SHORT).show();
                });
    }

    private void mostrarDatosTour() {
        // Título
        tvTitulo.setText(tour.getTitulo() != null ? tour.getTitulo() : "Sin título");

        // Descripción
        String descripcion = tour.getDescripcion() != null ? tour.getDescripcion() : "Sin descripción";
        tvDescripcion.setText(descripcion);
        
        // Mostrar "Ver más" solo si la descripción es larga
        tvDescripcion.post(() -> {
            if (tvDescripcion.getLineCount() > 3) {
                btnVerMasDescripcion.setVisibility(View.VISIBLE);
            } else {
                btnVerMasDescripcion.setVisibility(View.GONE);
            }
        });

        // Fechas
        String fechasStr = "Sin fecha";
        if (tour.getFechaInicio() != null && tour.getFechaFin() != null) {
            SimpleDateFormat sdfFecha = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            SimpleDateFormat sdfHora = new SimpleDateFormat("HH:mm", Locale.getDefault());
            
            // Establecer zona horaria de Perú (UTC-5)
            java.util.TimeZone timeZonePeru = java.util.TimeZone.getTimeZone("America/Lima");
            sdfFecha.setTimeZone(timeZonePeru);
            sdfHora.setTimeZone(timeZonePeru);
            
            // Asegurar que fechaInicio sea menor que fechaFin
            Date inicio = tour.getFechaInicio();
            Date fin = tour.getFechaFin();
            
            // Si las fechas están invertidas, intercambiarlas
            if (inicio.after(fin)) {
                Date temp = inicio;
                inicio = fin;
                fin = temp;
            }
            
            String fechaInicio = sdfFecha.format(inicio);
            String horaInicio = sdfHora.format(inicio);
            String fechaFin = sdfFecha.format(fin);
            String horaFin = sdfHora.format(fin);
            
            // Si es el mismo día, mostrar: 12/09/2025 • 08:00 - 17:00
            if (fechaInicio.equals(fechaFin)) {
                fechasStr = fechaInicio + " • " + horaInicio + " - " + horaFin;
            } else {
                // Si son diferentes días: 12/09/2025 08:00 - 13/09/2025 17:00
                fechasStr = fechaInicio + " " + horaInicio + " - " + fechaFin + " " + horaFin;
            }
        }
        tvFechas.setText(fechasStr);

        // Pago
        String pagoStr = tour.getPagoGuia() != null 
                ? String.format(Locale.getDefault(), "S/ %.2f", tour.getPagoGuia())
                : "No especificado";
        tvPago.setText(pagoStr);

        // Punto de encuentro - primera coordenada
        if (tour.getUbicaciones() != null && !tour.getUbicaciones().isEmpty()) {
            GeoPoint puntoInicio = tour.getUbicaciones().get(0);
            obtenerNombreLugar(puntoInicio.getLatitude(), puntoInicio.getLongitude(), tvPuntoEncuentro);
            
            // Punto final - última coordenada
            if (tour.getUbicaciones().size() > 1) {
                GeoPoint puntoFinal = tour.getUbicaciones().get(tour.getUbicaciones().size() - 1);
                obtenerNombreLugar(puntoFinal.getLatitude(), puntoFinal.getLongitude(), tvPuntoFinal);
            } else {
                tvPuntoFinal.setText("Mismo que punto de encuentro");
            }
        } else {
            tvPuntoEncuentro.setText("No definido");
            tvPuntoFinal.setText("No definido");
        }

        // Empresa (cargar desde DocumentReference)
        if (tour.getEmpresa() != null) {
            tour.getEmpresa().get().addOnSuccessListener(empresaDoc -> {
                if (empresaDoc.exists()) {
                    String nombreEmpresa = empresaDoc.getString("nombre");
                    tvEmpresa.setText(nombreEmpresa != null ? nombreEmpresa : "N/A");
                }
            });
        } else {
            tvEmpresa.setText("N/A");
        }

        // Servicios incluidos
        if (tour.getServiciosIncluidos() != null && !tour.getServiciosIncluidos().isEmpty()) {
            StringBuilder servicios = new StringBuilder();
            for (int i = 0; i < tour.getServiciosIncluidos().size(); i++) {
                servicios.append("• ").append(tour.getServiciosIncluidos().get(i));
                if (i < tour.getServiciosIncluidos().size() - 1) {
                    servicios.append("\n");
                }
            }
            tvServicios.setText(servicios.toString());
        } else {
            tvServicios.setText("No especificado");
        }

        // Cargar imagen principal con Glide
        if (tour.getFotos() != null && !tour.getFotos().isEmpty() && isAdded() && getContext() != null) {
            Glide.with(requireContext())
                    .load(tour.getFotos().get(0))
                    .placeholder(R.drawable.ic_image_placeholder)
                    .error(R.drawable.ic_image_placeholder)
                    .centerCrop()
                    .into(imgHero);
        } else {
            imgHero.setImageResource(R.drawable.ic_image_placeholder);
        }

        // Configurar mapa
        configurarMapa();
    }

    private void configurarMapa() {
        if (mapView == null) {
            Log.e(TAG, "MapView es null");
            return;
        }
        
        if (tour == null) {
            Log.e(TAG, "Tour es null, no se puede configurar el mapa");
            return;
        }
        
        if (tour.getUbicaciones() == null || tour.getUbicaciones().isEmpty()) {
            Log.w(TAG, "Tour no tiene ubicaciones, ocultando mapa");
            mapView.setVisibility(android.view.View.GONE);
            return;
        }
        
        Log.d(TAG, "Configurando mapa con " + tour.getUbicaciones().size() + " ubicaciones...");
        
        try {
            mapView.setVisibility(android.view.View.VISIBLE);
            mapView.onCreate(null);
            mapView.onResume();
            
            mapView.getMapAsync(googleMap -> {
                Log.d(TAG, "Mapa cargado exitosamente");
                googleMap.getUiSettings().setMapToolbarEnabled(false);
                googleMap.getUiSettings().setZoomControlsEnabled(true);
                
                if (tour.getUbicaciones() != null && !tour.getUbicaciones().isEmpty()) {
                    Log.d(TAG, "Dibujando ruta con " + tour.getUbicaciones().size() + " puntos");
                List<LatLng> routePoints = new ArrayList<>();
                for (GeoPoint gp : tour.getUbicaciones()) {
                    if (gp != null) {
                        routePoints.add(new LatLng(gp.getLatitude(), gp.getLongitude()));
                    }
                }
                
                if (!routePoints.isEmpty()) {
                    // Dibujar polyline
                    PolylineOptions polyline = new PolylineOptions()
                            .addAll(routePoints)
                            .width(10f)
                            .geodesic(true)
                            .color(COLOR_BRAND);
                    googleMap.addPolyline(polyline);
                    
                    // Agregar marcadores de inicio y fin
                    if (routePoints.size() > 0) {
                        googleMap.addMarker(new MarkerOptions()
                                .position(routePoints.get(0))
                                .title("Inicio"));
                    }
                    if (routePoints.size() > 1) {
                        googleMap.addMarker(new MarkerOptions()
                                .position(routePoints.get(routePoints.size() - 1))
                                .title("Fin"));
                    }
                    
                    // Ajustar cámara para mostrar toda la ruta
                    LatLngBounds.Builder builder = LatLngBounds.builder();
                    for (LatLng point : routePoints) {
                        builder.include(point);
                    }
                    googleMap.moveCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 100));
                    Log.d(TAG, "Polyline y marcadores agregados exitosamente");
                } else {
                    Log.w(TAG, "No hay puntos de ruta válidos");
                }
            } else {
                Log.w(TAG, "Tour no tiene ubicaciones en getMapAsync");
            }
        });
        } catch (Exception e) {
            Log.e(TAG, "Error al configurar el mapa", e);
        }
    }

    private void aceptarOferta() {
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(getContext(), "Debes iniciar sesión", Toast.LENGTH_SHORT).show();
            return;
        }

        if (tour == null || tour.getEmpresa() == null) {
            Toast.makeText(getContext(), "Error: información del tour incompleta", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        btnAceptar.setEnabled(false);
        btnRechazar.setEnabled(false);

        // Crear referencias
        DocumentReference guiaRef = db.collection("usuarios").document(currentUser.getUid());
        DocumentReference empresaRef = tour.getEmpresa();
        DocumentReference tourRef = db.collection("tour").document(tourId);

        // Crear postulación con estado "pendiente"
        Postulacion postulacion = new Postulacion(empresaRef, guiaRef, tourRef, "pendiente");

        db.collection("postulaciones")
                .add(postulacion)
                .addOnSuccessListener(documentReference -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(getContext(), "¡Postulación enviada! Espera la aceptación de la empresa", 
                            Toast.LENGTH_LONG).show();
                    getParentFragmentManager().popBackStack();
                })
                .addOnFailureListener(e -> {
                    progressBar.setVisibility(View.GONE);
                    btnAceptar.setEnabled(true);
                    btnRechazar.setEnabled(true);
                    Log.e(TAG, "Error al crear postulación", e);
                    Toast.makeText(getContext(), "Error al enviar la postulación", Toast.LENGTH_SHORT).show();
                });
    }

    private void rechazarOferta() {
        // Simplemente volver atrás
        Toast.makeText(getContext(), "Oferta rechazada", Toast.LENGTH_SHORT).show();
        getParentFragmentManager().popBackStack();
    }

    private void obtenerNombreLugar(double lat, double lng, TextView textView) {
        // Verificar que tenemos un contexto válido
        if (getContext() == null || !isAdded()) {
            Log.w(TAG, "Fragment no está adjunto, usando coordenadas");
            textView.setText(String.format(Locale.getDefault(), "%.5f, %.5f", lat, lng));
            return;
        }
        
        // Mostrar coordenadas temporalmente mientras se busca
        textView.setText("Buscando ubicación...");
        
        // Ejecutar Geocoder en un thread separado
        new Thread(() -> {
            try {
                // Verificar que Geocoder está disponible
                if (!android.location.Geocoder.isPresent()) {
                    Log.w(TAG, "Geocoder no está disponible en este dispositivo");
                    if (getActivity() != null && isAdded()) {
                        getActivity().runOnUiThread(() -> 
                            textView.setText(String.format(Locale.getDefault(), "%.5f, %.5f", lat, lng))
                        );
                    }
                    return;
                }
                
                android.location.Geocoder geocoder = new android.location.Geocoder(requireContext(), java.util.Locale.getDefault());
                // Obtener múltiples resultados para tener más opciones
                java.util.List<android.location.Address> addresses = geocoder.getFromLocation(lat, lng, 5);
                
                if (addresses != null && !addresses.isEmpty()) {
                    android.location.Address address = addresses.get(0);
                    
                    Log.d(TAG, "=== Geocoder para (" + lat + ", " + lng + ") ===");
                    Log.d(TAG, "Total de direcciones encontradas: " + addresses.size());
                    
                    // Log de TODAS las propiedades disponibles
                    for (int i = 0; i < Math.min(addresses.size(), 3); i++) {
                        android.location.Address addr = addresses.get(i);
                        Log.d(TAG, "--- Dirección " + i + " ---");
                        Log.d(TAG, "  AddressLine(0): " + addr.getAddressLine(0));
                        Log.d(TAG, "  FeatureName: " + addr.getFeatureName());
                        Log.d(TAG, "  Premises: " + addr.getPremises());
                        Log.d(TAG, "  Thoroughfare: " + addr.getThoroughfare());
                        Log.d(TAG, "  SubThoroughfare: " + addr.getSubThoroughfare());
                        Log.d(TAG, "  SubLocality: " + addr.getSubLocality());
                        Log.d(TAG, "  Locality: " + addr.getLocality());
                        Log.d(TAG, "  SubAdminArea: " + addr.getSubAdminArea());
                        Log.d(TAG, "  AdminArea: " + addr.getAdminArea());
                        Log.d(TAG, "  CountryName: " + addr.getCountryName());
                    }
                    
                    // Intentar construir el mejor nombre posible
                    StringBuilder resultado = new StringBuilder();
                    boolean encontrado = false;
                    
                    // Prioridad 1: Locality (ciudad/distrito) - más específico
                    if (address.getLocality() != null 
                            && !address.getLocality().equalsIgnoreCase("Perú")
                            && !address.getLocality().equalsIgnoreCase("Peru")) {
                        resultado.append(address.getLocality());
                        encontrado = true;
                    }
                    
                    // Prioridad 2: SubAdminArea (provincia) si no tenemos Locality
                    if (!encontrado && address.getSubAdminArea() != null 
                            && !address.getSubAdminArea().equalsIgnoreCase("Perú")
                            && !address.getSubAdminArea().equalsIgnoreCase("Peru")) {
                        resultado.append(address.getSubAdminArea());
                        encontrado = true;
                    }
                    
                    // Prioridad 3: SubLocality
                    if (!encontrado && address.getSubLocality() != null 
                            && !address.getSubLocality().equalsIgnoreCase("Perú")
                            && !address.getSubLocality().equalsIgnoreCase("Peru")) {
                        resultado.append(address.getSubLocality());
                        encontrado = true;
                    }
                    
                    // Prioridad 4: FeatureName (punto de interés)
                    if (!encontrado && address.getFeatureName() != null 
                            && !address.getFeatureName().equalsIgnoreCase("Perú")
                            && !address.getFeatureName().equalsIgnoreCase("Peru")
                            && !address.getFeatureName().matches("^-?\\d+(\\.\\d+)?$")) { // No es un número
                        resultado.append(address.getFeatureName());
                        encontrado = true;
                    }
                    
                    // Prioridad 5: Thoroughfare (calle)
                    if (!encontrado && address.getThoroughfare() != null) {
                        resultado.append(address.getThoroughfare());
                        encontrado = true;
                    }
                    
                    // Siempre agregar AdminArea (departamento) si es diferente de lo que ya tenemos
                    if (address.getAdminArea() != null 
                            && !address.getAdminArea().equalsIgnoreCase("Perú")
                            && !address.getAdminArea().equalsIgnoreCase("Peru")
                            && (resultado.length() == 0 || !resultado.toString().contains(address.getAdminArea()))) {
                        if (resultado.length() > 0) resultado.append(", ");
                        resultado.append(address.getAdminArea());
                    }
                    
                    Log.d(TAG, "Resultado final: " + resultado.toString());
                    
                    String resultadoFinal;
                    if (resultado.length() == 0 || resultado.toString().trim().equalsIgnoreCase("Perú")) {
                        Log.w(TAG, "No se pudo obtener nombre específico, usando coordenadas");
                        resultadoFinal = String.format(Locale.getDefault(), "%.5f, %.5f", lat, lng);
                    } else {
                        resultadoFinal = resultado.toString();
                    }
                    
                    // Actualizar UI en el thread principal
                    final String nombreFinal = resultadoFinal;
                    if (getActivity() != null && isAdded()) {
                        getActivity().runOnUiThread(() -> {
                            if (textView != null) {
                                textView.setText(nombreFinal);
                            }
                        });
                    }
                } else {
                    Log.w(TAG, "Geocoder no encontró direcciones");
                    if (getActivity() != null && isAdded()) {
                        getActivity().runOnUiThread(() -> {
                            if (textView != null) {
                                textView.setText(String.format(Locale.getDefault(), "%.5f, %.5f", lat, lng));
                            }
                        });
                    }
                }
            } catch (IllegalArgumentException e) {
                Log.e(TAG, "Coordenadas inválidas: " + lat + ", " + lng, e);
                if (getActivity() != null && isAdded()) {
                    getActivity().runOnUiThread(() -> {
                        if (textView != null) {
                            textView.setText("Coordenadas inválidas");
                        }
                    });
                }
            } catch (Exception e) {
                Log.e(TAG, "Error al obtener nombre del lugar", e);
                if (getActivity() != null && isAdded()) {
                    getActivity().runOnUiThread(() -> {
                        if (textView != null) {
                            textView.setText(String.format(Locale.getDefault(), "%.5f, %.5f", lat, lng));
                        }
                    });
                }
            }
        }).start();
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

        Intent mapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri.toString()));
        mapIntent.setPackage("com.google.android.apps.maps");
        startActivity(mapIntent);
    }

    // Lifecycle methods para MapView
    @Override
    public void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mapView != null) mapView.onPause();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mapView != null) mapView.onDestroy();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        if (mapView != null) mapView.onLowMemory();
    }
}
