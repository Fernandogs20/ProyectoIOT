package com.example.appventure.Guia.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.appventure.Guia.adapters.DetalleTourAdapter;
import com.example.appventure.Guia.activities.EscanearQRActivity;
import com.example.appventure.R;
import com.example.appventure.models.Tour;
import com.google.firebase.firestore.FirebaseFirestore;
import com.example.appventure.Guia.activities.CheckInOutSelectorActivity;
import java.util.Arrays;
import java.util.List;

public class DetalleTourFragment extends Fragment implements DetalleTourAdapter.OnDetalleListener {

    private static final String TAG = "DetalleTourFragment";
    
    // Claves de argumentos
    public static final String ARG_TOUR_ID = "tourId";
    public static final String ARG_TITULO = "titulo";

    private String tourId;
    private Tour tour;

    private ImageView imgHeader;
    private ImageButton btnBack;
    private RecyclerView recycler;
    private View progressBar;
    
    private FirebaseFirestore db;
    private DetalleTourAdapter adapter;

    public DetalleTourFragment() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_guia_detalle_tour, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        db = FirebaseFirestore.getInstance();
        
        imgHeader = view.findViewById(R.id.imgHeader);
        btnBack = view.findViewById(R.id.btnBack);
        recycler = view.findViewById(R.id.recyclerDetalleTour);
        progressBar = view.findViewById(R.id.progressBar);

        // Recuperar ID del tour
        if (getArguments() != null) {
            tourId = getArguments().getString(ARG_TOUR_ID);
        }

        // Configurar RecyclerView
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));

        // Back
        btnBack.setOnClickListener(v ->
                requireActivity().getOnBackPressedDispatcher().onBackPressed()
        );

        // Cargar datos del tour
        if (tourId != null && !tourId.isEmpty()) {
            cargarTour();
        } else {
            Toast.makeText(getContext(), "ID de tour no válido", Toast.LENGTH_SHORT).show();
        }
    }

    private void cargarTour() {
        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
        
        db.collection("tour")
                .document(tourId)
                .get()
                .addOnSuccessListener(document -> {
                    if (document.exists()) {
                        try {
                            tour = document.toObject(Tour.class);
                            if (tour != null) {
                                mostrarDatosTour();
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error al deserializar tour", e);
                            Toast.makeText(getContext(), "Error al cargar tour", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        Toast.makeText(getContext(), "Tour no encontrado", Toast.LENGTH_SHORT).show();
                    }
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error al cargar tour", e);
                    Toast.makeText(getContext(), "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                });
    }

    private void mostrarDatosTour() {
        // Cargar imagen
        if (tour.getFotos() != null && !tour.getFotos().isEmpty() && isAdded() && getContext() != null) {
            Glide.with(requireContext())
                    .load(tour.getFotos().get(0))
                    .placeholder(R.drawable.ic_image_placeholder)
                    .error(R.drawable.ic_image_placeholder)
                    .into(imgHeader);
        }

        // Configurar adapter con datos reales - agregando TYPE_RECORRIDO
        List<Integer> secciones = Arrays.asList(
                DetalleTourAdapter.TYPE_INFO,
                DetalleTourAdapter.TYPE_RECORRIDO,
                DetalleTourAdapter.TYPE_RESUMEN
        );

        adapter = new DetalleTourAdapter(
                secciones,
                this,
                tour
        );
        recycler.setAdapter(adapter);
    }

    // ====== Callbacks de botones dentro del detalle ======
    @Override
    public void onChatClick() {
        Fragment chat = new ChatFragmentGuia();
        Bundle args = new Bundle();
        args.putString("tourId", tourId);
        args.putString("titulo", tour != null ? tour.getTitulo() : "");
        chat.setArguments(args);
        
        requireActivity().getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.content_container_guia, chat)
                .addToBackStack(null)
                .commit();
    }

    @Override
    public void onQRClick() {
        Intent intent = new Intent(requireContext(), CheckInOutSelectorActivity.class);
        intent.putExtra("tourId", tourId);
        intent.putExtra("titulo", tour != null ? tour.getTitulo() : "");
        startActivity(intent);
    }

    @Override
    public void onMapClick() {
        Fragment mapa = new MapaRutaFragment();
        Bundle args = new Bundle();
        args.putString("tourId", tourId);
        args.putString("titulo", tour != null ? tour.getTitulo() : "");
        args.putBoolean("mostrarRecorrido", true); // TRUE para mostrar recorrido completo
        mapa.setArguments(args);
        
        requireActivity().getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.content_container_guia, mapa)
                .addToBackStack(null)
                .commit();
    }

    @Override
    public void onVerTodoClick() {
        Fragment listaClientes = ListaClientesFragment.newInstance(tourId);
        
        requireActivity().getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.content_container_guia, listaClientes)
                .addToBackStack(null)
                .commit();
    }
}
