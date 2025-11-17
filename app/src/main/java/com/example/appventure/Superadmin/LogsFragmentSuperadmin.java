package com.example.appventure.Superadmin;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.R;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class LogsFragmentSuperadmin extends Fragment implements LogSuperladminAdapter.OnLogClickListener {

    private RecyclerView recyclerViewLogs;
    private LogSuperladminAdapter logAdapter;
    private List<LogSuperladmin> allLogs;
    private List<LogSuperladmin> filteredLogs;
    private ChipGroup chipGroupFilters;
    private TextInputEditText searchEditText;
    private LinearLayout emptyStateLayout;
    private String currentFilter = "Todos";
    private String currentSearchText = "";
    private ListenerRegistration logsListener; // para detener el listener si se destruye el fragmento

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_superadmin_logs, container, false);

        initViews(view);
        setupRecyclerView(view);
        setupFilters();
        setupSearch();
        loadLogsFromFirestore(); // 🔥 reemplaza loadSampleData()

        return view;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // 🔒 Detener listener al salir del fragmento para evitar fugas de memoria
        if (logsListener != null) {
            logsListener.remove();
        }
    }

    private void initViews(View view) {
        chipGroupFilters = view.findViewById(R.id.chipGroupFilters);
        searchEditText = view.findViewById(R.id.searchEditText);
        emptyStateLayout = view.findViewById(R.id.emptyStateLayout);
    }

    private void setupRecyclerView(View view) {
        recyclerViewLogs = view.findViewById(R.id.recyclerViewLogs);
        allLogs = new ArrayList<>();
        filteredLogs = new ArrayList<>();

        logAdapter = new LogSuperladminAdapter(filteredLogs, this);
        recyclerViewLogs.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerViewLogs.setAdapter(logAdapter);
    }

    private void setupFilters() {
        chipGroupFilters.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                currentFilter = "Todos";
            } else {
                int checkedId = checkedIds.get(0);
                Chip checkedChip = chipGroupFilters.findViewById(checkedId);
                if (checkedChip != null) {
                    currentFilter = checkedChip.getText().toString();
                }
            }
            applyFilters();
        });
    }

    private void setupSearch() {
        searchEditText.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentSearchText = s.toString().toLowerCase().trim();
                applyFilters();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    // 🔥 NUEVO MÉTODO: carga en tiempo real desde Firestore
    private void loadLogsFromFirestore() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        logsListener = db.collection("logs")
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        error.printStackTrace();
                        return;
                    }
                    if (value == null) return;

                    allLogs.clear();

                    for (DocumentSnapshot doc : value.getDocuments()) {
                        String categoria = doc.getString("categoria");
                        String descripcion = doc.getString("descripcion");
                        String estadoSistema = doc.getString("estadoSistema");
                        String logId = doc.getString("logId");
                        String nombre = doc.getString("nombre");
                        String usuario = doc.getString("usuario");

                        // --- PRIORIDAD ---
                        String prioridad;
                        if ("CRITICAL".equalsIgnoreCase(categoria)) prioridad = "CRITICAL";
                        else if ("ERROR".equalsIgnoreCase(categoria)) prioridad = "ERROR";
                        else if ("WARNING".equalsIgnoreCase(categoria) || "ADVERTENCIA".equalsIgnoreCase(categoria)) prioridad = "WARNING";
                        else prioridad = "INFO";

                        // --- CREAR OBJETO LOG ---
                        LogSuperladmin log = new LogSuperladmin(
                                nombre != null ? nombre : "Sin título",
                                usuario != null ? usuario : "Desconocido",
                                descripcion != null ? descripcion : "Sin descripción",
                                prioridad
                        );

                        // --- TIMESTAMP FLEXIBLE ---
                        Object tsObj = doc.get("timestamp");
                        String formattedTimestamp = "";

                        try {
                            if (tsObj instanceof com.google.firebase.Timestamp) {
                                com.google.firebase.Timestamp ts = (com.google.firebase.Timestamp) tsObj;
                                java.util.Date date = ts.toDate();

                                java.text.SimpleDateFormat sdf =
                                        new java.text.SimpleDateFormat("dd MMM yyyy, HH:mm:ss", java.util.Locale.getDefault());
                                sdf.setTimeZone(java.util.TimeZone.getTimeZone("America/Lima"));
                                formattedTimestamp = sdf.format(date);

                            } else if (tsObj instanceof String) {
                                // Antiguos logs con timestamp guardado como texto
                                formattedTimestamp = (String) tsObj;
                            } else if (tsObj instanceof java.util.Date) {
                                // Si Firestore lo devuelve como Date (raro, pero posible)
                                java.text.SimpleDateFormat sdf =
                                        new java.text.SimpleDateFormat("dd MMM yyyy, HH:mm:ss", java.util.Locale.getDefault());
                                sdf.setTimeZone(java.util.TimeZone.getTimeZone("America/Lima"));
                                formattedTimestamp = sdf.format((java.util.Date) tsObj);
                            } else {
                                formattedTimestamp = "Sin fecha";
                            }
                        } catch (Exception e) {
                            formattedTimestamp = "Sin fecha";
                            e.printStackTrace();
                        }

                        log.setTimestamp(formattedTimestamp);

                        allLogs.add(log);
                    }

                    // 🔄 Aplica búsqueda y filtros
                    applyFilters();
                });
    }

    private void applyFilters() {

        filteredLogs.clear();

        // Normalizar texto de búsqueda
        String query = currentSearchText
                .toLowerCase(Locale.ENGLISH)
                .replace("á","a").replace("é","e").replace("í","i")
                .replace("ó","o").replace("ú","u");

        for (LogSuperladmin log : allLogs) {

            boolean matchesFilter = false;
            boolean matchesSearch = false;

            // -----------------------
            // FILTRO POR PRIORIDAD
            // -----------------------
            String prioridad = log.getPrioridad();

            switch (currentFilter) {
                case "Todos":
                    matchesFilter = true;
                    break;

                case "Info":
                    matchesFilter = prioridad.equalsIgnoreCase("INFO");
                    break;

                case "Advertencia":
                    matchesFilter = prioridad.equalsIgnoreCase("WARNING");
                    break;

                case "Error":
                    matchesFilter = prioridad.equalsIgnoreCase("ERROR");
                    break;

                case "Crítico":
                    matchesFilter = prioridad.equalsIgnoreCase("CRITICAL");
                    break;
            }

            // Si no coincide con el chip → descartar de frente
            if (!matchesFilter) continue;

            // -----------------------
            // FILTRO POR BÚSQUEDA
            // -----------------------

            // Si no hay texto, se acepta automáticamente
            if (query.isEmpty() || query.length() < 2) {
                matchesSearch = true;
            } else {
                String combined =
                        (log.getEvento() + " " +
                                log.getDescripcion() + " " +
                                log.getUsuario() + " " +
                                log.getPrioridad())
                                .toLowerCase(Locale.ENGLISH)
                                .replace("á","a").replace("é","e").replace("í","i")
                                .replace("ó","o").replace("ú","u");

                matchesSearch = combined.contains(query);
            }

            if (matchesSearch) {
                filteredLogs.add(log);
            }
        }

        // Actualiza la vista
        logAdapter.updateLogList(filteredLogs);
        updateEmptyState();
    }


    private void updateEmptyState() {
        if (filteredLogs.isEmpty()) {
            recyclerViewLogs.setVisibility(View.GONE);
            emptyStateLayout.setVisibility(View.VISIBLE);
        } else {
            recyclerViewLogs.setVisibility(View.VISIBLE);
            emptyStateLayout.setVisibility(View.GONE);
        }
    }

    @Override
    public void onLogClick(LogSuperladmin log) {
        android.content.Intent intent = new android.content.Intent(getContext(), LogDetailActivitySuperadmin.class);
        intent.putExtra("evento", log.getEvento());
        intent.putExtra("usuario", log.getUsuario());
        intent.putExtra("descripcion", log.getDescripcion());
        intent.putExtra("prioridad", log.getPrioridad());
        intent.putExtra("timestamp", log.getTimestamp());
        startActivity(intent);
    }
}