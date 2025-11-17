package com.example.appventure.Superadmin;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.*;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.R;
import com.example.appventure.models.Usuario;
import com.google.android.material.chip.Chip;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.firestore.*;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Fragmento del Superadmin para gestionar guías turísticos.
 * - Carga dinámica desde Firestore.
 * - Filtros por estado (pendiente, aprobado, rechazado).
 * - Aprobación / rechazo con confirmación.
 */
public class GuiasFragmentSuperadmin extends Fragment implements GuideSuperadminAdapter.OnGuideActionListener {

    private RecyclerView recyclerViewGuides;
    private GuideSuperadminAdapter guideAdapter;
    private final List<Usuario> allGuides = new ArrayList<>();
    private List<Usuario> filteredGuides = new ArrayList<>();

    private TextInputEditText searchEditText;
    private Chip chipTodo, chipPendiente, chipAprobado, chipRechazado;
    private View emptyStateLayout;
    private ProgressBar progressBar;

    private FirebaseFirestore db;
    private ListenerRegistration listenerRegistration;

    // ============================================================
    // CICLO DE VIDA
    // ============================================================
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_guias_superadmin, container, false);

        db = FirebaseFirestore.getInstance();
        initViews(view);
        setupRecyclerView();
        setupSearchAndFilters();
        loadGuidesFromFirestore();

        return view;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (listenerRegistration != null) listenerRegistration.remove();
    }

    // ============================================================
    // INICIALIZACIÓN
    // ============================================================
    private void initViews(View view) {
        recyclerViewGuides = view.findViewById(R.id.recyclerViewGuides);
        searchEditText = view.findViewById(R.id.searchEditText);
        chipTodo = view.findViewById(R.id.chipTodo);
        chipPendiente = view.findViewById(R.id.chipPendiente);
        chipAprobado = view.findViewById(R.id.chipAprobado);
        chipRechazado = view.findViewById(R.id.chipRechazado);
        emptyStateLayout = view.findViewById(R.id.emptyStateLayout);
        progressBar = view.findViewById(R.id.progressBarLoading);
    }

    private void setupRecyclerView() {
        guideAdapter = new GuideSuperadminAdapter(filteredGuides, this);
        recyclerViewGuides.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerViewGuides.setAdapter(guideAdapter);
    }

    private void setupSearchAndFilters() {
        // Búsqueda por texto
        searchEditText.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) { filterGuides(); }
            public void afterTextChanged(Editable s) {}
        });

        // Filtros rápidos
        View.OnClickListener chipClickListener = v -> filterGuides();
        chipTodo.setOnClickListener(chipClickListener);
        chipPendiente.setOnClickListener(chipClickListener);
        chipAprobado.setOnClickListener(chipClickListener);
        chipRechazado.setOnClickListener(chipClickListener);
    }

    // ============================================================
    // CARGAR GUÍAS DESDE FIRESTORE
    // ============================================================
    private void loadGuidesFromFirestore() {
        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
        recyclerViewGuides.setVisibility(View.GONE);
        emptyStateLayout.setVisibility(View.GONE);

        listenerRegistration = db.collection("usuarios")
                .whereEqualTo("rol", "guia")
                .addSnapshotListener((value, error) -> {
                    if (!isAdded()) return; // evitar crash si el fragment fue cerrado
                    if (progressBar != null) progressBar.setVisibility(View.GONE);

                    if (error != null) {
                        Toast.makeText(getContext(), "Error cargando guías: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (value == null || value.isEmpty()) {
                        allGuides.clear();
                        filterGuides();
                        return;
                    }

                    allGuides.clear();
                    for (DocumentSnapshot doc : value.getDocuments()) {
                        Usuario guia = doc.toObject(Usuario.class);
                        if (guia != null) {
                            guia.setUid(doc.getId()); // aseguramos UID
                            allGuides.add(guia);
                        }
                    }

                    filterGuides();
                });
    }

    // ============================================================
    // FILTROS Y BÚSQUEDA
    // ============================================================
    private void filterGuides() {
        if (searchEditText == null) return;

        String searchQuery = searchEditText.getText() != null
                ? searchEditText.getText().toString().toLowerCase().trim()
                : "";

        filteredGuides = allGuides.stream()
                .filter(g -> {
                    boolean matchesSearch =
                            searchQuery.isEmpty()
                                    || (g.getNombre() != null && g.getNombre().toLowerCase().contains(searchQuery))
                                    || (g.getCorreo() != null && g.getCorreo().toLowerCase().contains(searchQuery))
                                    || (g.getIdiomas() != null && g.getIdiomas().toString().toLowerCase().contains(searchQuery));

                    String estado = g.getEstadoVerificacion() != null ? g.getEstadoVerificacion().toLowerCase() : "pendiente";

                    boolean matchesFilter = chipTodo.isChecked()
                            || (chipPendiente.isChecked() && estado.equals("pendiente"))
                            || (chipAprobado.isChecked() && estado.equals("aprobado"))
                            || (chipRechazado.isChecked() && estado.equals("rechazado"));

                    return matchesSearch && matchesFilter;
                })
                .sorted((g1, g2) -> {
                    String e1 = g1.getEstadoVerificacion() == null ? "pendiente" : g1.getEstadoVerificacion().toLowerCase();
                    String e2 = g2.getEstadoVerificacion() == null ? "pendiente" : g2.getEstadoVerificacion().toLowerCase();

                    if (e1.equals("pendiente") && !e2.equals("pendiente")) return -1;
                    if (!e1.equals("pendiente") && e2.equals("pendiente")) return 1;
                    return 0;
                })
                .collect(Collectors.toList());

        guideAdapter.updateGuideList(filteredGuides);
        updateEmptyState();
    }

    private void updateEmptyState() {
        if (filteredGuides.isEmpty()) {
            recyclerViewGuides.setVisibility(View.GONE);
            emptyStateLayout.setVisibility(View.VISIBLE);
        } else {
            recyclerViewGuides.setVisibility(View.VISIBLE);
            emptyStateLayout.setVisibility(View.GONE);
        }
    }

    // ============================================================
    // ACCIONES DE SUPERVISIÓN (CONFIRMADAS)
    // ============================================================
    @Override
    public void onGuideClick(Usuario guia) {
        if (guia == null) return;
        Toast.makeText(getContext(), "Guía: " + guia.getNombreCompleto(), Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onApproveGuide(Usuario guia) {
        mostrarDialogoConfirmacion(guia, "aprobar");
    }

    @Override
    public void onRejectGuide(Usuario guia) {
        mostrarDialogoConfirmacion(guia, "rechazar");
    }

    private void mostrarDialogoConfirmacion(Usuario guia, String accion) {
        if (getContext() == null || guia == null) return;

        String mensaje = "¿Deseas " + accion + " al guía \"" + guia.getNombreCompleto() + "\"?";
        new AlertDialog.Builder(getContext())
                .setTitle("Confirmar acción")
                .setMessage(mensaje)
                .setPositiveButton("Sí, " + capitalize(accion), (dialog, which) -> {
                    String nuevoEstado = accion.equals("aprobar") ? "aprobado" : "rechazado";
                    actualizarEstado(guia, nuevoEstado);
                })
                .setNegativeButton("Cancelar", (dialog, which) -> dialog.dismiss())
                .setCancelable(true)
                .show();
    }

    private void actualizarEstado(Usuario guia, String nuevoEstado) {
        if (guia.getUid() == null) {
            Toast.makeText(getContext(), "Error: guía sin UID", Toast.LENGTH_SHORT).show();
            return;
        }

        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);

        db.collection("usuarios").document(guia.getUid())
                .update("estadoVerificacion", nuevoEstado)
                .addOnSuccessListener(a -> {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                    Toast.makeText(getContext(),
                            "Estado actualizado a \"" + capitalize(nuevoEstado) + "\"",
                            Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                    Toast.makeText(getContext(),
                            "Error al actualizar: " + e.getMessage(),
                            Toast.LENGTH_SHORT).show();
                });
    }

    private String capitalize(String s) {
        if (s == null || s.isEmpty()) return "";
        return s.substring(0, 1).toUpperCase() + s.substring(1).toLowerCase();
    }
}
