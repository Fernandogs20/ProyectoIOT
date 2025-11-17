package com.example.appventure.Superadmin;

import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.R;
import com.example.appventure.Superadmin.Adapter.CompanyReportAdapter;
import com.example.appventure.Superadmin.Model.CompanyReport;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

public class ReportsActivitySuperadmin extends AppCompatActivity implements CompanyReportAdapter.OnReportClickListener {

    private FirebaseFirestore db;
    private ImageButton buttonBack;
    private ChipGroup chipGroupPeriod;
    private Chip chipAll, chipToday, chipWeek, chipMonth, chipYear;

    // Métricas generales
    private TextView textViewTotalRevenue;
    private TextView textViewCompletedReservations;

    // Botones de exportación
    private MaterialButton buttonExportPdf;
    private MaterialButton buttonExportExcel;

    // RecyclerView components
    private RecyclerView recyclerViewCompanyReports;
    private CompanyReportAdapter reportAdapter;
    private List<CompanyReport> companyReports;
    private double totalRevenueAllCompanies = 0.0;

    // Período seleccionado
    private String selectedPeriod = "ALL";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reports_superadmin);

        initViews();
        setupClickListeners();
        loadReportData();
    }

    private void initViews() {
        buttonBack = findViewById(R.id.buttonBack);
        chipGroupPeriod = findViewById(R.id.chipGroupPeriod);
        chipAll = findViewById(R.id.chipAll);
        chipToday = findViewById(R.id.chipToday);
        chipWeek = findViewById(R.id.chipWeek);
        chipMonth = findViewById(R.id.chipMonth);
        chipYear = findViewById(R.id.chipYear);

        textViewTotalRevenue = findViewById(R.id.textViewTotalRevenue);
        textViewCompletedReservations = findViewById(R.id.textViewCompletedReservations);

        buttonExportPdf = findViewById(R.id.buttonExportPdf);
        buttonExportExcel = findViewById(R.id.buttonExportExcel);

        db = FirebaseFirestore.getInstance();

        // Alinear UI con lógica: empezar en "Todo"
        chipGroupPeriod.check(R.id.chipAll);
        selectedPeriod = "ALL";

        // Initialize RecyclerView
        recyclerViewCompanyReports = findViewById(R.id.recyclerViewCompanyReports);
        setupRecyclerView();
    }

    private void setupRecyclerView() {
        if (recyclerViewCompanyReports == null) {
            android.util.Log.e("ReportsActivity", "RecyclerView not found! Check XML layout.");
            return;
        }

        companyReports = new ArrayList<>();
        reportAdapter = new CompanyReportAdapter(companyReports);
        reportAdapter.setOnReportClickListener(this);

        recyclerViewCompanyReports.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewCompanyReports.setAdapter(reportAdapter);
    }

    private void setupClickListeners() {
        // Botón de volver
        buttonBack.setOnClickListener(v -> finish());

        // Chips de período
        chipGroupPeriod.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                int checkedId = checkedIds.get(0);

                if (checkedId == R.id.chipAll) {
                    selectedPeriod = "ALL";
                } else if (checkedId == R.id.chipToday) {
                    selectedPeriod = "TODAY";
                } else if (checkedId == R.id.chipWeek) {
                    selectedPeriod = "WEEK";
                } else if (checkedId == R.id.chipMonth) {
                    selectedPeriod = "MONTH";
                } else if (checkedId == R.id.chipYear) {
                    selectedPeriod = "YEAR";
                }

                // Recargar datos según el período seleccionado
                loadReportData();
            }
        });

        // Botón de exportación
        if (buttonExportPdf != null) {
            buttonExportPdf.setOnClickListener(v -> exportToPdf());
        }

        /*
        if (buttonExportExcel != null) {
            buttonExportExcel.setOnClickListener(v -> exportToExcel());
        }
        */
    }

    private void loadReportData() {
        // Reiniciar ingresos totales mientras se carga
        totalRevenueAllCompanies = 0.0;
        textViewTotalRevenue.setText("S/0.00");
        textViewCompletedReservations.setText("0");

        Timestamp start = null;
        Timestamp end = null;

        if (!"ALL".equals(selectedPeriod)) {
            Timestamp[] bounds = getPeriodBounds(selectedPeriod);
            start = bounds[0];
            end = bounds[1];
        }

        // Contar reservas completadas (según universo de tours)
        fetchCompletedReservationsCount(start, end);

        // Cargar empresas, tours e ingresos (según universo de tours)
        loadCompanyReportsFromFirestore(start, end);
    }

    private void loadCompanyReportsFromFirestore(Timestamp start, Timestamp end) {
        if (db == null) {
            db = FirebaseFirestore.getInstance();
        }

        if (companyReports == null) {
            companyReports = new ArrayList<>();
        }

        companyReports.clear();
        if (reportAdapter != null) {
            reportAdapter.updateReports(companyReports); // limpiar vista
        }
        totalRevenueAllCompanies = 0.0;
        textViewTotalRevenue.setText("S/0.00");

        db.collection("usuarios")
                .whereEqualTo("rol", "admin_empresa")
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    if (querySnapshot.isEmpty()) {
                        android.util.Log.d("ReportsActivity",
                                "No se encontraron empresas (admin_empresa).");
                        if (reportAdapter != null) {
                            reportAdapter.updateReports(companyReports);
                        }
                        return;
                    }

                    for (DocumentSnapshot userDoc : querySnapshot.getDocuments()) {

                        String nombre = userDoc.getString("nombre");
                        if (nombre == null || nombre.trim().isEmpty()) {
                            nombre = "(Sin nombre)";
                        }

                        final String empresaNombre = nombre;
                        final DocumentReference empresaRef = userDoc.getReference();

                        // Query base de tours de esta empresa
                        com.google.firebase.firestore.Query tourQuery =
                                db.collection("tour")
                                        .whereEqualTo("empresa", empresaRef);

                        // Si NO es "Todo", filtramos por fechaFin
                        if (start != null && end != null) {
                            tourQuery = tourQuery
                                    .whereGreaterThanOrEqualTo("fechaFin", start)
                                    .whereLessThan("fechaFin", end);
                        }

                        tourQuery.get()
                                .addOnSuccessListener(tourSnapshot -> {
                                    final int toursCount = tourSnapshot.size();

                                    if (toursCount == 0) {
                                        CompanyReport report = new CompanyReport(
                                                empresaNombre,
                                                0,
                                                "S/0.00",
                                                true
                                        );
                                        companyReports.add(report);

                                        if (reportAdapter != null) {
                                            reportAdapter.updateReports(new ArrayList<>(companyReports));
                                        }
                                        return;
                                    }

                                    final double[] totalRevenueForCompany = {0.0};
                                    final int[] pendingTours = {toursCount};

                                    for (DocumentSnapshot tourDoc : tourSnapshot.getDocuments()) {
                                        final double precioTour = getPrecioFromTour(tourDoc);
                                        final DocumentReference tourRef = tourDoc.getReference();

                                        tourRef.collection("reservas")
                                                .get()
                                                .addOnSuccessListener(reservasSnapshot -> {
                                                    long totalCantidad = 0;

                                                    for (DocumentSnapshot reservaDoc : reservasSnapshot.getDocuments()) {
                                                        Boolean checkedIn = reservaDoc.getBoolean("checkedIn");
                                                        Boolean checkedOut = reservaDoc.getBoolean("checkedOut");

                                                        if (Boolean.TRUE.equals(checkedIn) &&
                                                                Boolean.TRUE.equals(checkedOut)) {

                                                            Long cantidadLong = reservaDoc.getLong("cantidad");
                                                            long cantidad = (cantidadLong != null) ? cantidadLong : 0L;

                                                            totalCantidad += cantidad;
                                                        }
                                                    }

                                                    totalRevenueForCompany[0] += precioTour * totalCantidad;
                                                    pendingTours[0]--;

                                                    if (pendingTours[0] == 0) {
                                                        String revenueStr = String.format("S/%.2f", totalRevenueForCompany[0]);

                                                        totalRevenueAllCompanies += totalRevenueForCompany[0];
                                                        textViewTotalRevenue.setText(
                                                                String.format("S/%.2f", totalRevenueAllCompanies)
                                                        );

                                                        CompanyReport report = new CompanyReport(
                                                                empresaNombre,
                                                                toursCount,
                                                                revenueStr,
                                                                true
                                                        );

                                                        companyReports.add(report);

                                                        if (reportAdapter != null) {
                                                            reportAdapter.updateReports(
                                                                    new ArrayList<>(companyReports)
                                                            );
                                                        }
                                                    }
                                                })
                                                .addOnFailureListener(e -> {
                                                    android.util.Log.e("ReportsActivity",
                                                            "Error al obtener reservas del tour para empresa " + empresaNombre, e);

                                                    pendingTours[0]--;
                                                    if (pendingTours[0] == 0) {
                                                        String revenueStr = String.format("S/%.2f", totalRevenueForCompany[0]);

                                                        totalRevenueAllCompanies += totalRevenueForCompany[0];
                                                        textViewTotalRevenue.setText(
                                                                String.format("S/%.2f", totalRevenueAllCompanies)
                                                        );

                                                        CompanyReport report = new CompanyReport(
                                                                empresaNombre,
                                                                toursCount,
                                                                revenueStr,
                                                                true
                                                        );
                                                        companyReports.add(report);
                                                        if (reportAdapter != null) {
                                                            reportAdapter.updateReports(new ArrayList<>(companyReports));
                                                        }
                                                    }
                                                });
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    android.util.Log.e("ReportsActivity",
                                            "Error al obtener tours de la empresa " + empresaNombre, e);
                                });
                    }
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("ReportsActivity",
                            "Error al obtener empresas admin_empresa", e);
                });
    }

    /**
     * Cuenta reservas completadas:
     *  - Solo reservas con checkedIn == true y checkedOut == true
     *  - Mismo universo de tours que se usa para ingresos (ALL o filtrado por fechaFin)
     */
    private void fetchCompletedReservationsCount(Timestamp start, Timestamp end) {
        if (db == null) {
            db = FirebaseFirestore.getInstance();
        }

        // Query base de tours
        com.google.firebase.firestore.Query toursQuery = db.collection("tour");

        // Si hay rango, filtramos por fechaFin (semana/mes/año/hoy)
        if (start != null && end != null) {
            toursQuery = toursQuery
                    .whereGreaterThanOrEqualTo("fechaFin", start)
                    .whereLessThan("fechaFin", end);
        }

        toursQuery.get()
                .addOnSuccessListener(toursSnapshot -> {
                    if (toursSnapshot.isEmpty()) {
                        textViewCompletedReservations.setText("0");
                        return;
                    }

                    final int[] pendingTours = {toursSnapshot.size()};
                    final int[] totalReservations = {0};

                    for (DocumentSnapshot tourDoc : toursSnapshot.getDocuments()) {
                        DocumentReference tourRef = tourDoc.getReference();
                        tourRef.collection("reservas")
                                .get()
                                .addOnSuccessListener(resSnapshot -> {
                                    for (DocumentSnapshot reservaDoc : resSnapshot.getDocuments()) {
                                        Boolean checkedIn = reservaDoc.getBoolean("checkedIn");
                                        Boolean checkedOut = reservaDoc.getBoolean("checkedOut");

                                        if (Boolean.TRUE.equals(checkedIn) &&
                                                Boolean.TRUE.equals(checkedOut)) {
                                            totalReservations[0]++;   // solo reservas completadas
                                        }
                                    }

                                    pendingTours[0]--;
                                    if (pendingTours[0] == 0) {
                                        textViewCompletedReservations.setText(
                                                String.valueOf(totalReservations[0])
                                        );
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    android.util.Log.e("ReportsActivity",
                                            "Error al obtener reservas para contar completadas", e);
                                    pendingTours[0]--;
                                    if (pendingTours[0] == 0) {
                                        textViewCompletedReservations.setText(
                                                String.valueOf(totalReservations[0])
                                        );
                                    }
                                });
                    }
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("ReportsActivity",
                            "Error al obtener tours para contar reservas completadas", e);
                    textViewCompletedReservations.setText("0");
                });
    }

    /**
     * Límites de período:
     *  - TODAY: hoy 00:00 -> ahora
     *  - WEEK:  primer día de la semana (Calendar.getFirstDayOfWeek) 00:00 -> ahora
     *  - MONTH: día 1 del mes actual 00:00 -> ahora
     *  - YEAR:  1 de enero del año actual 00:00 -> ahora
     */
    private Timestamp[] getPeriodBounds(String periodKey) {
        Calendar cal = Calendar.getInstance();
        Date endDate = cal.getTime();   // Fin = ahora

        switch (periodKey) {
            case "TODAY":
                cal.set(Calendar.HOUR_OF_DAY, 0);
                cal.set(Calendar.MINUTE, 0);
                cal.set(Calendar.SECOND, 0);
                cal.set(Calendar.MILLISECOND, 0);
                break;

            case "WEEK":
                // Semana calendario: desde el primer día de la semana (ej. lunes) a las 00:00
                cal.set(Calendar.HOUR_OF_DAY, 0);
                cal.set(Calendar.MINUTE, 0);
                cal.set(Calendar.SECOND, 0);
                cal.set(Calendar.MILLISECOND, 0);
                cal.set(Calendar.DAY_OF_WEEK, cal.getFirstDayOfWeek());
                break;

            case "MONTH":
                // Mes calendario: día 1 del mes actual a las 00:00
                cal.set(Calendar.DAY_OF_MONTH, 1);
                cal.set(Calendar.HOUR_OF_DAY, 0);
                cal.set(Calendar.MINUTE, 0);
                cal.set(Calendar.SECOND, 0);
                cal.set(Calendar.MILLISECOND, 0);
                break;

            case "YEAR":
                cal.set(Calendar.MONTH, Calendar.JANUARY);
                cal.set(Calendar.DAY_OF_MONTH, 1);
                cal.set(Calendar.HOUR_OF_DAY, 0);
                cal.set(Calendar.MINUTE, 0);
                cal.set(Calendar.SECOND, 0);
                cal.set(Calendar.MILLISECOND, 0);
                break;

            default:
                // Por defecto, últimos 30 días
                cal.add(Calendar.DAY_OF_YEAR, -30);
                break;
        }

        Date startDate = cal.getTime();
        return new Timestamp[] {
                new Timestamp(startDate),
                new Timestamp(endDate)
        };
    }

    private void exportToPdf() {
        Toast.makeText(this,
                "Exportando reporte a PDF para período: " + getSelectedPeriodText(),
                Toast.LENGTH_SHORT).show();
    }

    private void exportToExcel() {
        Toast.makeText(this,
                "Exportando reporte a Excel para período: " + getSelectedPeriodText(),
                Toast.LENGTH_SHORT).show();
    }

    private String getSelectedPeriodText() {
        switch (selectedPeriod) {
            case "ALL":   return "Todo";
            case "TODAY": return "Hoy";
            case "WEEK":  return "Esta Semana";
            case "MONTH": return "Este Mes";
            case "YEAR":  return "Este Año";
            default:      return "Todo";
        }
    }

    // Obtiene el precio del tour manejando distintos tipos posibles en Firestore
    private double getPrecioFromTour(DocumentSnapshot tourDoc) {
        Double precioDouble = tourDoc.getDouble("precio");
        if (precioDouble != null) return precioDouble;

        Long precioLong = tourDoc.getLong("precio");
        if (precioLong != null) return precioLong.doubleValue();

        String precioStr = tourDoc.getString("precio");
        if (precioStr != null) {
            try {
                return Double.parseDouble(precioStr);
            } catch (NumberFormatException ignored) {}
        }

        return 0.0; // por defecto si no se encuentra o no es numérico
    }

    @Override
    public void onReportClick(CompanyReport report) {
        Toast.makeText(this,
                "Detalles de " + report.getCompanyName() + ": " +
                        report.getTotalTours() + " tours, " + report.getRevenue(),
                Toast.LENGTH_SHORT).show();
        // TODO: Abrir actividad de detalles de la empresa
    }

    // Clase helper (por ahora ya no la usamos, pero la dejo por si la necesitas luego)
    private static class ReportData {
        private String totalRevenue;
        private int completedReservations;

        public ReportData(String totalRevenue, int completedReservations) {
            this.totalRevenue = totalRevenue;
            this.completedReservations = completedReservations;
        }

        public String getTotalRevenue() {
            return totalRevenue;
        }

        public int getCompletedReservations() {
            return completedReservations;
        }
    }
}