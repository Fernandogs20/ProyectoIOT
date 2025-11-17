package com.example.appventure.Superadmin;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;

import com.example.appventure.MainActivity;
import com.example.appventure.R;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class HomeFragmentSuperadmin extends Fragment {

    // Métricas
    private TextView textViewDateTime;
    private TextView textViewTotalUsers;        // Logs totales
    private TextView textViewActiveGuides;      // Guías activos
    private TextView textViewTodayReservations; // Reservas hoy
    private TextView textViewCriticalLogs;      // Logs críticos

    // Accesos rápidos
    private CardView cardReports;
    private CardView cardStatistics;

    // Actividad reciente
    private LinearLayout containerRecentLogs;
    private TextView textViewNoRecentLogs;
    private ScrollView scrollRecentLogs;

    // Firestore
    private FirebaseFirestore db;

    public HomeFragmentSuperadmin() {
        // Required empty public constructor
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        View view = inflater.inflate(R.layout.fragment_superadmin_home, container, false);

        db = FirebaseFirestore.getInstance();

        initViews(view);
        setupClickListeners();
        setupMetrics();
        updateDateTime();

        return view;
    }

    private void initViews(View view) {
        textViewDateTime          = view.findViewById(R.id.textViewDateTime);
        textViewTotalUsers        = view.findViewById(R.id.textViewTotalUsers);
        textViewActiveGuides      = view.findViewById(R.id.textViewActiveGuides);
        textViewTodayReservations = view.findViewById(R.id.textViewTodayReservations);
        textViewCriticalLogs      = view.findViewById(R.id.textViewCriticalLogs);

        cardReports    = view.findViewById(R.id.cardReports);
        cardStatistics = view.findViewById(R.id.cardStatistics);

        // Actividad reciente
        containerRecentLogs = view.findViewById(R.id.containerRecentLogs);
        textViewNoRecentLogs = view.findViewById(R.id.textViewNoRecentLogs);
        scrollRecentLogs = view.findViewById(R.id.scrollRecentLogs);   // 👈

        // Evitar que el ScrollView padre intercepte el gesto cuando se hace scroll en los logs
        scrollRecentLogs.setOnTouchListener((v, event) -> {
            v.getParent().requestDisallowInterceptTouchEvent(true);
            return false;  // devolvemos false para que el ScrollView hijo siga manejando el scroll
        });

        MaterialButton btnCerrarSesion = view.findViewById(R.id.btnCerrarSesion);
        btnCerrarSesion.setOnClickListener(v -> showLogoutDialog());
    }

    private void setupClickListeners() {
        // Ir a Reportes
        cardReports.setOnClickListener(v -> {
            Intent i = new Intent(requireContext(), ReportsActivitySuperadmin.class);
            startActivity(i);
        });

        // Ir a Estadísticas
        cardStatistics.setOnClickListener(v -> {
            Intent i = new Intent(requireContext(), StatisticsActivitySuperadmin.class);
            startActivity(i);
        });
    }

    /**
     * Dispara la carga de todas las métricas desde Firestore.
     */
    private void setupMetrics() {
        // Estados iniciales mientras carga
        textViewTotalUsers.setText("—");
        textViewActiveGuides.setText("—");
        textViewTodayReservations.setText("—");
        textViewCriticalLogs.setText("—");

        // Actividad reciente: limpiar y ocultar
        containerRecentLogs.removeAllViews();
        textViewNoRecentLogs.setVisibility(View.GONE);

        loadTotalLogs();          // Logs totales
        loadActiveGuides();       // Guías activos
        loadTodayReservations();  // Reservas hoy
        loadCriticalLogs();       // Logs críticos
        loadRecentLogs();         // Últimos 3 logs
    }

    // ======================= MÉTRICAS PRINCIPALES =======================

    /**
     * 1) Logs totales: count de todos los docs en colección "logs".
     */
    private void loadTotalLogs() {
        db.collection("logs")
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    int totalLogs = querySnapshot.size();
                    textViewTotalUsers.setText(String.valueOf(totalLogs));
                })
                .addOnFailureListener(e -> textViewTotalUsers.setText("0"));
    }

    /**
     * 2) Guías activos:
     *    colección "usuarios" con:
     *      - rol == "guia"
     *      - estado == "activo"
     *      - estadoVerificacion == "aprobado"
     */
    private void loadActiveGuides() {
        db.collection("usuarios")
                .whereEqualTo("rol", "guia")
                .whereEqualTo("estado", "activo")
                .whereEqualTo("estadoVerificacion", "aprobado")
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    int totalActiveGuides = querySnapshot.size();
                    textViewActiveGuides.setText(String.valueOf(totalActiveGuides));
                })
                .addOnFailureListener(e -> textViewActiveGuides.setText("0"));
    }

    /**
     * 3) Reservas hoy:
     *    Se busca en TODAS las subcolecciones "reservas"
     *    y se cuenta sólo las que tengan updatedAt dentro del día actual.
     */
    private void loadTodayReservations() {
        Timestamp startOfToday = getStartOfToday();
        Timestamp startOfTomorrow = getStartOfTomorrow();

        db.collectionGroup("reservas")
                .whereGreaterThanOrEqualTo("updatedAt", startOfToday)
                .whereLessThan("updatedAt", startOfTomorrow)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    int countToday = querySnapshot.size();
                    textViewTodayReservations.setText(String.valueOf(countToday));
                })
                .addOnFailureListener(e -> textViewTodayReservations.setText("0"));
    }

    /**
     * 4) Logs críticos:
     *    colección "logs" donde categoria == "CRITICO".
     */
    private void loadCriticalLogs() {
        db.collection("logs")
                .whereEqualTo("categoria", "CRITICO")
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    int criticalCount = querySnapshot.size();
                    textViewCriticalLogs.setText(String.valueOf(criticalCount));
                })
                .addOnFailureListener(e -> textViewCriticalLogs.setText("0"));
    }

    // ======================= ACTIVIDAD RECIENTE =======================

    /**
     * Carga los últimos 3 logs desde la colección "logs",
     * ordenados por timestamp descendente, y los muestra
     * usando item_log_superadmin.xml.
     */
    private void loadRecentLogs() {
        // Limpiar la vista antes de pintar
        containerRecentLogs.removeAllViews();
        textViewNoRecentLogs.setVisibility(View.GONE);

        db.collection("logs")
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(1)  // 🔒 solo queremos los 3 más recientes
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    if (querySnapshot == null || querySnapshot.isEmpty()) {
                        textViewNoRecentLogs.setText("No hay actividad reciente");
                        textViewNoRecentLogs.setVisibility(View.VISIBLE);
                        return;
                    }

                    // Mismo formato que en LogsFragmentSuperadmin
                    java.text.SimpleDateFormat sdf =
                            new java.text.SimpleDateFormat("dd MMM yyyy, HH:mm:ss", java.util.Locale.getDefault());
                    sdf.setTimeZone(java.util.TimeZone.getTimeZone("America/Lima"));

                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {

                        // ====== CAMPOS DEL DOCUMENTO (MISMA LÓGICA QUE LogsFragmentSuperadmin) ======
                        String categoria      = doc.getString("categoria");
                        String descripcion    = doc.getString("descripcion");
                        String estadoSistema  = doc.getString("estadoSistema"); // (no lo usamos en la card, pero lo leo igual)
                        String logId          = doc.getString("logId");         // idem
                        String nombre         = doc.getString("nombre");
                        String usuario        = doc.getString("usuario");

                        // --- PRIORIDAD (CRITICAL, ERROR, WARNING, INFO) ---
                        String prioridad;
                        if ("CRITICAL".equalsIgnoreCase(categoria) || "CRITICO".equalsIgnoreCase(categoria)) {
                            prioridad = "CRITICAL";
                        } else if ("ERROR".equalsIgnoreCase(categoria)) {
                            prioridad = "ERROR";
                        } else if ("WARNING".equalsIgnoreCase(categoria) || "ADVERTENCIA".equalsIgnoreCase(categoria)) {
                            prioridad = "WARNING";
                        } else {
                            prioridad = "INFO";
                        }

                        // --- TIMESTAMP FLEXIBLE (Timestamp, String o Date) ---
                        Object tsObj = doc.get("timestamp");
                        String formattedTimestamp;

                        try {
                            if (tsObj instanceof com.google.firebase.Timestamp) {
                                com.google.firebase.Timestamp ts = (com.google.firebase.Timestamp) tsObj;
                                java.util.Date date = ts.toDate();
                                formattedTimestamp = sdf.format(date);
                            } else if (tsObj instanceof String) {
                                // logs antiguos con timestamp como texto
                                formattedTimestamp = (String) tsObj;
                            } else if (tsObj instanceof java.util.Date) {
                                formattedTimestamp = sdf.format((java.util.Date) tsObj);
                            } else {
                                formattedTimestamp = "Sin fecha";
                            }
                        } catch (Exception e) {
                            formattedTimestamp = "Sin fecha";
                            e.printStackTrace();
                        }

                        // ====== INFLAR item_log_superadmin Y ASIGNAR DATOS ======
                        View itemView = LayoutInflater.from(requireContext())
                                .inflate(R.layout.item_log_superadmin, containerRecentLogs, false);

                        // Ojo: en el XML pueden ser MaterialTextView/Chip, pero todos heredan de TextView
                        TextView textViewTimestamp   = itemView.findViewById(R.id.textViewTimestamp);
                        TextView chipPrioridad       = itemView.findViewById(R.id.chipPrioridad);
                        TextView textViewEvento      = itemView.findViewById(R.id.textViewEvento);
                        TextView textViewUsuario     = itemView.findViewById(R.id.textViewUsuario);
                        TextView textViewDescripcion = itemView.findViewById(R.id.textViewDescripcion);

                        // Timestamp
                        textViewTimestamp.setText(formattedTimestamp);

                        // Prioridad (INFO, WARNING, ERROR, CRITICAL)
                        chipPrioridad.setText(prioridad);

                        // Evento (en tu modelo era "nombre")
                        textViewEvento.setText(
                                nombre != null && !nombre.trim().isEmpty() ? nombre : "Sin título"
                        );

                        // Usuario
                        textViewUsuario.setText(
                                usuario != null && !usuario.trim().isEmpty() ? usuario : "Desconocido"
                        );

                        // Descripción
                        textViewDescripcion.setText(
                                descripcion != null && !descripcion.trim().isEmpty()
                                        ? descripcion
                                        : "Sin descripción"
                        );

                        // Añadir la card al contenedor
                        containerRecentLogs.addView(itemView);
                    }
                })
                .addOnFailureListener(e -> {
                    textViewNoRecentLogs.setText("No se pudo cargar la actividad reciente");
                    textViewNoRecentLogs.setVisibility(View.VISIBLE);
                    containerRecentLogs.removeAllViews();
                });
    }

    // ======================= HELPERS FECHA =======================

    private Timestamp getStartOfToday() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return new Timestamp(cal.getTime());
    }

    private Timestamp getStartOfTomorrow() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        cal.add(Calendar.DAY_OF_MONTH, 1);
        return new Timestamp(cal.getTime());
    }

    // ======================= HEADER / LOGOUT =======================

    private void updateDateTime() {
        SimpleDateFormat sdf = new SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault());
        String currentDate = sdf.format(new Date());
        textViewDateTime.setText("Dashboard de Control • " + currentDate);
    }

    private void showLogoutDialog() {
        Dialog dialog = new Dialog(requireContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_general_confirm_logout);
        dialog.setCancelable(true);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.CENTER);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.5f);
        }

        MaterialButton btnLogout = dialog.findViewById(R.id.btnLogout);
        MaterialButton btnCancel = dialog.findViewById(R.id.btnCancel);

        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();

            Intent i = new Intent(requireContext(), MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);

            dialog.dismiss();
            requireActivity().finish();
        });

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    @Override
    public void onResume() {
        super.onResume();
        setupMetrics();
        updateDateTime();
    }
}