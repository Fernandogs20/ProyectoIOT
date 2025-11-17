package com.example.appventure.Guia.fragments;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.appventure.Guia.adapters.OfertasDisponiblesAdapter;
import com.example.appventure.R;
import com.example.appventure.models.Tour;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HomeFragmentGuia extends Fragment {

    private static final String TAG = "HomeFragmentGuia";

    // Firebase
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    // Elementos UI - Perfil
    private ImageView imgPerfil;
    private TextView txtNombre, txtPersonUbicacion;

    // Elementos UI - Próximo Tour
    private CardView cardProximoTour;
    private TextView txtTituloProximo, txtNombreTour, txtFechaTour, txtUbicacionTour;
    private com.google.android.material.button.MaterialButton btnVerMapa, btnIrChat;
    private TextView txtNoProximoTour;

    // Elementos UI - Ofertas
    private TextView txtVerMas;
    private RecyclerView recyclerOfertasHome;
    private OfertasDisponiblesAdapter adapter;
    private List<Tour> ofertasDisponibles;

    // Tour próximo del guía
    private Tour proximoTour;
    private String proximoTourId;

    public HomeFragmentGuia() {
        // Constructor vacío requerido
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(R.layout.fragment_guia_home, container, false);

        // Firebase
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Referencias UI - Perfil
        imgPerfil = view.findViewById(R.id.imgPerfil);
        txtNombre = view.findViewById(R.id.txtNombre);
        txtPersonUbicacion = view.findViewById(R.id.txtPersonUbicacion);

        // Referencias UI - Próximo Tour
        cardProximoTour = view.findViewById(R.id.cardProximoTour);
        txtTituloProximo = view.findViewById(R.id.txtTituloProximo);
        txtNombreTour = view.findViewById(R.id.txtNombreTour);
        txtFechaTour = view.findViewById(R.id.txtFechaTour);
        txtUbicacionTour = view.findViewById(R.id.txtUbicacionTour);
        btnVerMapa = view.findViewById(R.id.btnVerMapa);
        btnIrChat = view.findViewById(R.id.btnIrChat);
        txtNoProximoTour = view.findViewById(R.id.txtNoProximoTour);

        // Referencias UI - Ofertas
        txtVerMas = view.findViewById(R.id.txtVerMas);
        recyclerOfertasHome = view.findViewById(R.id.recyclerOfertasHome);

        // RecyclerView para ofertas disponibles
        recyclerOfertasHome.setLayoutManager(
                new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false)
        );
        ofertasDisponibles = new ArrayList<>();
        adapter = new OfertasDisponiblesAdapter(ofertasDisponibles, requireActivity());
        recyclerOfertasHome.setAdapter(adapter);

        // Cargar datos del perfil del guía
        cargarPerfilGuia();

        // Cargar próximo tour del guía
        cargarProximoTour();

        // Cargar ofertas disponibles (sin guía asignado)
        cargarOfertasDisponibles();

        // ==========================
        // Acciones
        // ==========================

        // CardView para abrir detalle del próximo tour
        cardProximoTour.setOnClickListener(v -> {
            if (proximoTour != null && proximoTourId != null) {
                abrirDetalleTour();
            }
        });

        // Botón Ver Mapa
        btnVerMapa.setOnClickListener(v -> {
            if (proximoTour != null && proximoTour.getUbicaciones() != null && !proximoTour.getUbicaciones().isEmpty()) {
                abrirGoogleMapsConRuta(proximoTour.getUbicaciones(), proximoTour.getTitulo());
            } else {
                Toast.makeText(getContext(), "No hay ubicaciones para mostrar", Toast.LENGTH_SHORT).show();
            }
        });

        // Botón Ir al Chat
        btnIrChat.setOnClickListener(v -> {
            if (proximoTour != null) {
                Toast.makeText(getContext(), "Chat del tour: " + proximoTour.getTitulo(), 
                        Toast.LENGTH_SHORT).show();
                // TODO: Implementar navegación al chat
            }
        });

        // Botón Ver más (ofertas)
        txtVerMas.setOnClickListener(v -> {
            Fragment ofertas = new OfertasFragmentGuia();
            openFragment(ofertas);
        });

        return view;
    }

    private void cargarPerfilGuia() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) return;

        db.collection("usuarios").document(user.getUid())
                .get()
                .addOnSuccessListener(document -> {
                    if (document.exists()) {
                        String nombre = document.getString("nombre");
                        String apellido = document.getString("apellido");
                        String foto = document.getString("foto");
                        
                        if (nombre != null) {
                            txtNombre.setText(nombre + (apellido != null ? " " + apellido : ""));
                        }

                        if (foto != null && !foto.isEmpty() && isAdded() && getContext() != null) {
                            Glide.with(requireContext())
                                    .load(foto)
                                    .circleCrop()
                                    .placeholder(R.drawable.default_pfp)
                                    .error(R.drawable.default_pfp)
                                    .into(imgPerfil);
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error al cargar perfil", e);
                });
    }

    private void cargarProximoTour() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            mostrarSinProximoTour();
            return;
        }

        String guiaUid = user.getUid();
        DocumentReference guiaRef = db.collection("usuarios").document(guiaUid);

        Log.d(TAG, "Buscando próximo tour del guía: " + guiaUid);

        // Buscar tours con guía asignado y estado "publicado"
        // Consulta simplificada sin índice compuesto
        db.collection("tour")
                .whereEqualTo("guia", guiaRef)
                .whereEqualTo("guiaAsignado", true)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    // Verificar que el Fragment sigue adjunto
                    if (!isAdded() || getContext() == null) return;
                    
                    if (querySnapshot.isEmpty()) {
                        Log.d(TAG, "No hay próximos tours");
                        mostrarSinProximoTour();
                        return;
                    }

                    // Filtrar por estado "publicado" y encontrar el más próximo manualmente
                    Tour tourMasProximo = null;
                    String tourMasProximoId = null;
                    Date fechaMasProxima = null;

                    for (QueryDocumentSnapshot document : querySnapshot) {
                        try {
                            String estado = document.getString("estado");
                            if (!"publicado".equals(estado)) {
                                continue;
                            }

                            Tour tour = document.toObject(Tour.class);
                            if (tour.getFechaInicio() != null) {
                                if (fechaMasProxima == null || tour.getFechaInicio().before(fechaMasProxima)) {
                                    fechaMasProxima = tour.getFechaInicio();
                                    tourMasProximo = tour;
                                    tourMasProximoId = document.getId();
                                }
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error al procesar tour", e);
                        }
                    }

                    if (tourMasProximo != null) {
                        proximoTourId = tourMasProximoId;
                        proximoTour = tourMasProximo;
                        mostrarProximoTour();
                        Log.d(TAG, "Próximo tour cargado: " + proximoTour.getTitulo());
                    } else {
                        Log.d(TAG, "No hay próximos tours publicados");
                        mostrarSinProximoTour();
                    }
                })
                .addOnFailureListener(e -> {
                    if (!isAdded() || getContext() == null) return;
                    Log.e(TAG, "Error al cargar próximo tour", e);
                    mostrarSinProximoTour();
                });
    }

    private void mostrarProximoTour() {
        if (proximoTour == null) {
            mostrarSinProximoTour();
            return;
        }

        // Mostrar card, ocultar mensaje
        cardProximoTour.setVisibility(View.VISIBLE);
        txtNoProximoTour.setVisibility(View.GONE);

        // Título
        txtNombreTour.setText(proximoTour.getTitulo() != null ? proximoTour.getTitulo() : "Sin título");

        // Fecha
        if (proximoTour.getFechaInicio() != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale.getDefault());
            sdf.setTimeZone(java.util.TimeZone.getTimeZone("America/Lima"));
            txtFechaTour.setText(sdf.format(proximoTour.getFechaInicio()));
        } else {
            txtFechaTour.setText("Sin fecha");
        }

        // Ubicación (primer punto)
        if (proximoTour.getUbicaciones() != null && !proximoTour.getUbicaciones().isEmpty()) {
            txtUbicacionTour.setText("Ubicación inicial");
        } else {
            txtUbicacionTour.setText("Sin ubicación");
        }
    }

    private void mostrarSinProximoTour() {
        cardProximoTour.setVisibility(View.GONE);
        txtNoProximoTour.setVisibility(View.VISIBLE);
    }

    private void cargarOfertasDisponibles() {
        Log.d(TAG, "Cargando ofertas disponibles (sin guía asignado)");

        // Buscar tours publicados sin guía asignado (guiaAsignado = false o no existe)
        db.collection("tour")
                .whereEqualTo("estado", "publicado")
                .whereEqualTo("guiaAsignado", false)
                .limit(10)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    // Verificar que el Fragment sigue adjunto
                    if (!isAdded() || getContext() == null) return;
                    
                    Log.d(TAG, "Ofertas encontradas: " + querySnapshot.size());

                    ofertasDisponibles.clear();

                    for (QueryDocumentSnapshot document : querySnapshot) {
                        try {
                            Tour tour = document.toObject(Tour.class);
                            tour.setUid(document.getId());
                            ofertasDisponibles.add(tour);
                            Log.d(TAG, "Oferta agregada: " + tour.getTitulo());
                        } catch (Exception e) {
                            Log.e(TAG, "Error al deserializar oferta", e);
                        }
                    }

                    if (adapter != null) {
                        adapter.notifyDataSetChanged();
                    }

                    if (ofertasDisponibles.isEmpty() && isAdded() && getContext() != null) {
                        Toast.makeText(getContext(), "No hay ofertas disponibles", 
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    if (!isAdded() || getContext() == null) return;
                    Log.e(TAG, "Error al cargar ofertas", e);
                    Toast.makeText(getContext(), "Error al cargar ofertas", 
                            Toast.LENGTH_SHORT).show();
                });
    }

    private void abrirDetalleTour() {
        Fragment detalle = new DetalleTourFragment();
        Bundle args = new Bundle();
        args.putString("tourId", proximoTourId);
        args.putString("titulo", proximoTour.getTitulo());
        detalle.setArguments(args);
        openFragment(detalle);
    }

    private void openFragment(Fragment fragment) {
        FragmentTransaction transaction = getParentFragmentManager().beginTransaction();
        transaction.replace(R.id.content_container_guia, fragment);
        transaction.addToBackStack(null);
        transaction.commit();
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
