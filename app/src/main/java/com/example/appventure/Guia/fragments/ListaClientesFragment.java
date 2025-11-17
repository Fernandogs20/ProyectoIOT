package com.example.appventure.Guia.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.appventure.R;
import com.example.appventure.Guia.activities.EscanearQRActivity;
import com.example.appventure.Guia.adapters.ClienteCheckAdapter;
import com.example.appventure.models.Tour;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class ListaClientesFragment extends Fragment {

    private static final String ARG_TOUR_ID = "tourId";

    private String tourId;
    private FirebaseFirestore db;

    private TextView tvTotalClientes, tvCheckInRealizados, tvPendientes;
    private TextView tvSubtituloLista;
    private RecyclerView rvClientes;
    private TextView tvNoClientes;
    private FrameLayout loadingContainer;
    private ClienteCheckAdapter adapter;
    private MaterialButton btnChatTour, btnEscanearQR;

    public static ListaClientesFragment newInstance(String tourId) {
        ListaClientesFragment fragment = new ListaClientesFragment();
        Bundle args = new Bundle();
        args.putString(ARG_TOUR_ID, tourId);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            tourId = getArguments().getString(ARG_TOUR_ID);
        }
        db = FirebaseFirestore.getInstance();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_lista_clientes, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Toolbar
        Toolbar toolbar = view.findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> {
            if (getActivity() != null) {
                getActivity().getSupportFragmentManager().popBackStack();
            }
        });

        // Views
        tvTotalClientes = view.findViewById(R.id.tvTotalClientes);
        tvCheckInRealizados = view.findViewById(R.id.tvCheckInRealizados);
        tvPendientes = view.findViewById(R.id.tvPendientes);
        tvSubtituloLista = view.findViewById(R.id.tvSubtituloLista);
        rvClientes = view.findViewById(R.id.rvClientes);
        tvNoClientes = view.findViewById(R.id.tvNoClientes);
        loadingContainer = view.findViewById(R.id.loadingContainer);
        btnChatTour = view.findViewById(R.id.btnChatTour);
        btnEscanearQR = view.findViewById(R.id.btnEscanearQR);

        // RecyclerView
        adapter = new ClienteCheckAdapter();
        rvClientes.setLayoutManager(new LinearLayoutManager(getContext()));
        rvClientes.setAdapter(adapter);

        // Botones
        btnChatTour.setOnClickListener(v -> {
            // TODO: Implementar chat del tour
            Toast.makeText(getContext(), "Chat del tour - Por implementar", Toast.LENGTH_SHORT).show();
        });

        btnEscanearQR.setOnClickListener(v -> {
            Intent intent = new Intent(getContext(), EscanearQRActivity.class);
            intent.putExtra("tourId", tourId);
            startActivity(intent);
        });

        // Cargar datos
        cargarClientes();
    }

    private void cargarClientes() {
        if (tourId == null || tourId.isEmpty()) {
            Toast.makeText(getContext(), "ID del tour no válido", Toast.LENGTH_SHORT).show();
            return;
        }

        loadingContainer.setVisibility(View.VISIBLE);

        db.collection("tour").document(tourId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        Tour tour = documentSnapshot.toObject(Tour.class);
                        if (tour != null) {
                            procesarClientes(tour);
                        } else {
                            mostrarError("No se pudo cargar el tour");
                        }
                    } else {
                        mostrarError("Tour no encontrado");
                    }
                })
                .addOnFailureListener(e -> {
                    mostrarError("Error al cargar clientes: " + e.getMessage());
                });
    }

    private void procesarClientes(Tour tour) {
        List<DocumentReference> clientesRefs = tour.getClientes();
        List<DocumentReference> checkInRefs = tour.getListaCheckIn();

        // Debug: Ver qué valores tiene el tour
        android.util.Log.d("ListaClientes", "CapacidadActual: " + tour.getCapacidadActual());
        android.util.Log.d("ListaClientes", "Clientes size: " + (clientesRefs != null ? clientesRefs.size() : "null"));
        android.util.Log.d("ListaClientes", "CheckIn size: " + (checkInRefs != null ? checkInRefs.size() : "null"));

        // Actualizar resumen usando capacidadActual
        int total = tour.getCapacidadActual() != null ? tour.getCapacidadActual().intValue() : 0; // Total de cupos disponibles
        int checkIn = checkInRefs != null ? checkInRefs.size() : 0; // Check-ins realizados
        int pendientes = total - checkIn; // Pendientes por hacer check-in

        tvTotalClientes.setText(String.valueOf(total));
        tvCheckInRealizados.setText(String.valueOf(checkIn));
        tvPendientes.setText(String.valueOf(pendientes));
        
        // Actualizar subtítulo con número de clientes registrados
        int clientesRegistrados = clientesRefs != null ? clientesRefs.size() : 0;
        tvSubtituloLista.setText("Lista de Check-in (" + clientesRegistrados + ")");

        // Verificar si hay clientes registrados
        if (clientesRefs == null || clientesRefs.isEmpty()) {
            tvNoClientes.setVisibility(View.VISIBLE);
            rvClientes.setVisibility(View.GONE);
            loadingContainer.setVisibility(View.GONE);
            return;
        }

        // Cargar información de cada cliente
        List<Task<DocumentSnapshot>> tasks = new ArrayList<>();
        for (DocumentReference ref : clientesRefs) {
            tasks.add(ref.get());
        }

        Tasks.whenAllSuccess(tasks)
                .addOnSuccessListener(results -> {
                    List<ClienteCheckAdapter.ClienteCheckItem> items = new ArrayList<>();

                    for (int i = 0; i < results.size(); i++) {
                        DocumentSnapshot doc = (DocumentSnapshot) results.get(i);
                        if (doc.exists()) {
                            String nombre = doc.getString("nombre");
                            String email = doc.getString("correo");  // Cambiado de "email" a "correo"
                            String fotoUrl = doc.getString("foto");   // Cambiado de "fotoUrl" a "foto"

                            // Verificar si hizo check-in
                            boolean tieneCheckIn = false;
                            if (checkInRefs != null) {
                                for (DocumentReference checkRef : checkInRefs) {
                                    if (checkRef.getId().equals(doc.getId())) {
                                        tieneCheckIn = true;
                                        break;
                                    }
                                }
                            }

                            items.add(new ClienteCheckAdapter.ClienteCheckItem(
                                    nombre, email, fotoUrl, tieneCheckIn
                            ));
                        }
                    }

                    adapter.setClientes(items);
                    
                    if (items.isEmpty()) {
                        tvNoClientes.setVisibility(View.VISIBLE);
                        rvClientes.setVisibility(View.GONE);
                    } else {
                        tvNoClientes.setVisibility(View.GONE);
                        rvClientes.setVisibility(View.VISIBLE);
                    }

                    loadingContainer.setVisibility(View.GONE);
                })
                .addOnFailureListener(e -> {
                    mostrarError("Error al cargar información de clientes: " + e.getMessage());
                });
    }

    private void mostrarError(String mensaje) {
        loadingContainer.setVisibility(View.GONE);
        Toast.makeText(getContext(), mensaje, Toast.LENGTH_SHORT).show();
    }
}
