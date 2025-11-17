package com.example.appventure.Superadmin;

import android.graphics.Color;
import android.os.Bundle;
import android.widget.ImageButton;
import androidx.appcompat.app.AppCompatActivity;
import com.example.appventure.R;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.RadarChart;
import com.github.mikephil.charting.data.*;
import com.github.mikephil.charting.formatter.PercentFormatter;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.components.Description;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public class StatisticsActivitySuperadmin extends AppCompatActivity {
    
    private ImageButton buttonBack;
    private PieChart pieChartUsers;
    private BarChart barChartReservations;
    RadarChart radarChartLogs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_statistics_superadmin);
        
        initViews();
        setupClickListeners();
        setupCharts();
    }

    private void initViews() {
        buttonBack = findViewById(R.id.buttonBack);
        pieChartUsers = findViewById(R.id.pieChartUsers);
        barChartReservations = findViewById(R.id.barChartReservations);
        radarChartLogs = findViewById(R.id.radarChartLogs);
    }

    private void setupClickListeners() {
        buttonBack.setOnClickListener(v -> finish());
    }

    private void setupCharts() {
        if (pieChartUsers != null) setupUsersChart();
        if (barChartReservations != null) setupReservationsChart();
        if (radarChartLogs != null) setupLogsChart();
    }

    private void setupUsersChart() {

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("usuarios")
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    int countUsuarios = 0;
                    int countGuias = 0;
                    int countEmpresas = 0;

                    for (DocumentSnapshot doc : querySnapshot) {

                        if (doc.contains("rol")) {
                            String rol = doc.getString("rol");

                            if (rol == null) continue;

                            switch (rol) {
                                case "usuario":
                                    countUsuarios++;
                                    break;

                                case "guia":
                                    countGuias++;
                                    break;

                                case "admin_empresa":
                                    countEmpresas++;
                                    break;
                            }
                        }
                    }

                    // Si todos son cero, evita crash y muestra vacio
                    if (countUsuarios == 0 && countGuias == 0 && countEmpresas == 0) {
                        pieChartUsers.clear();
                        pieChartUsers.setNoDataText("No hay datos de usuarios");
                        pieChartUsers.invalidate();
                        return;
                    }

                    // Crear entradas del PieChart
                    ArrayList<PieEntry> entries = new ArrayList<>();
                    if (countUsuarios > 0) entries.add(new PieEntry(countUsuarios, "Clientes"));
                    if (countGuias > 0) entries.add(new PieEntry(countGuias, "Guías"));
                    if (countEmpresas > 0) entries.add(new PieEntry(countEmpresas, "Empresas"));

                    PieDataSet dataSet = new PieDataSet(entries, "Distribución de Usuarios");

                    int[] colors = {
                            Color.parseColor("#3464eb"), // Clientes
                            Color.parseColor("#4CAF50"), // Guías
                            Color.parseColor("#FF9800")  // Empresas
                    };

                    dataSet.setColors(colors);
                    dataSet.setValueTextSize(12f);
                    dataSet.setValueTextColor(Color.WHITE);

                    PieData data = new PieData(dataSet);
                    data.setValueFormatter(new PercentFormatter(pieChartUsers));

                    pieChartUsers.setData(data);
                    pieChartUsers.setUsePercentValues(true);

                    pieChartUsers.setDrawHoleEnabled(true);
                    pieChartUsers.setHoleColor(Color.WHITE);
                    pieChartUsers.setHoleRadius(50f);
                    pieChartUsers.setTransparentCircleRadius(55f);

                    pieChartUsers.setCenterText("Usuarios\nRegistrados");
                    pieChartUsers.setCenterTextSize(14f);
                    pieChartUsers.setCenterTextColor(Color.BLACK);

                    Legend legend = pieChartUsers.getLegend();
                    legend.setEnabled(true);
                    legend.setVerticalAlignment(Legend.LegendVerticalAlignment.BOTTOM);
                    legend.setHorizontalAlignment(Legend.LegendHorizontalAlignment.CENTER);
                    legend.setOrientation(Legend.LegendOrientation.HORIZONTAL);

                    pieChartUsers.animateY(1000);
                    pieChartUsers.invalidate();

                })
                .addOnFailureListener(e -> {
                    pieChartUsers.clear();
                    pieChartUsers.setNoDataText("Error al cargar datos");
                    pieChartUsers.invalidate();
                });
    }


    private void setupReservationsChart() {

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        // 1. Crear lista de últimos 6 meses
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(new Date());

        ArrayList<String> last6MonthsLabels = new ArrayList<>();
        ArrayList<Integer> last6MonthsValues = new ArrayList<>();
        ArrayList<String> internalKeys = new ArrayList<>();

        SimpleDateFormat keyFormat = new SimpleDateFormat("yyyy-MM");

        for (int i = 5; i >= 0; i--) {
            Calendar c = (Calendar) calendar.clone();
            c.add(Calendar.MONTH, -i);

            String key = keyFormat.format(c.getTime());
            internalKeys.add(key);

            last6MonthsLabels.add(
                    new SimpleDateFormat("MMM", new Locale("es", "ES")).format(c.getTime())
            );

            last6MonthsValues.add(0);
        }

        // 2. Leer Firestore
        db.collection("tour")
                .get()
                .addOnSuccessListener(q -> {

                    for (DocumentSnapshot doc : q) {

                        if (!doc.contains("fechaFin")) continue;

                        Timestamp fechaFin = doc.getTimestamp("fechaFin");
                        if (fechaFin == null) continue;

                        Date date = fechaFin.toDate();
                        String key = keyFormat.format(date);

                        // Si pertenece a los últimos 6 meses, incrementar
                        if (internalKeys.contains(key)) {
                            int index = internalKeys.indexOf(key);
                            last6MonthsValues.set(index, last6MonthsValues.get(index) + 1);
                        }
                    }

                    // 3. Crear entradas para el BarChart
                    ArrayList<BarEntry> entries = new ArrayList<>();

                    for (int i = 0; i < last6MonthsValues.size(); i++) {
                        entries.add(new BarEntry(i, last6MonthsValues.get(i)));
                    }

                    BarDataSet dataSet = new BarDataSet(entries, "Tours por Mes");
                    dataSet.setColor(Color.parseColor("#2D9596"));
                    dataSet.setValueTextColor(Color.BLACK);
                    dataSet.setValueTextSize(12f);
                    dataSet.setValueFormatter(new ValueFormatter() {
                        @Override
                        public String getFormattedValue(float value) {
                            // Mostrar solo enteros
                            return String.valueOf((int) value);
                        }
                    });

                    BarData data = new BarData(dataSet);
                    data.setBarWidth(0.6f);

                    barChartReservations.setData(data);
                    barChartReservations.setFitBars(true);

                    // 4. Configurar ejes
                    XAxis xAxis = barChartReservations.getXAxis();
                    xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
                    xAxis.setGranularity(1f);
                    xAxis.setValueFormatter(new IndexAxisValueFormatter(last6MonthsLabels));
                    xAxis.setDrawGridLines(false);
                    xAxis.setTextSize(12f);

                    YAxis leftAxis = barChartReservations.getAxisLeft();
                    leftAxis.setAxisMinimum(0);
                    leftAxis.setValueFormatter(new ValueFormatter() {
                        @Override
                        public String getFormattedValue(float value) {
                            return String.valueOf((int) value);
                        }
                    });

                    barChartReservations.getAxisRight().setEnabled(false);

                    // 5. Animación
                    barChartReservations.animateY(1000);
                    barChartReservations.getDescription().setEnabled(false);
                    barChartReservations.invalidate();
                })
                .addOnFailureListener(e -> {
                    barChartReservations.clear();
                    barChartReservations.setNoDataText("Error cargando tours");
                    barChartReservations.invalidate();
                });
    }


    private void setupLogsChart() {

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("logs")
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    Map<String, Integer> counts = new HashMap<>();

                    for (DocumentSnapshot doc : querySnapshot) {
                        if (!doc.contains("categoria")) continue;

                        String cat = doc.getString("categoria");
                        if (cat == null || cat.trim().isEmpty()) continue;

                        counts.put(cat, counts.getOrDefault(cat, 0) + 1);
                    }

                    if (counts.isEmpty()) {
                        radarChartLogs.clear();
                        radarChartLogs.setNoDataText("No hay logs para mostrar");
                        radarChartLogs.invalidate();
                        return;
                    }

                    // Convertimos categorías en ejes
                    ArrayList<String> categories = new ArrayList<>(counts.keySet());

                    // Valores del radar
                    ArrayList<RadarEntry> entries = new ArrayList<>();
                    for (String categoria : categories) {
                        entries.add(new RadarEntry(counts.get(categoria)));
                    }

                    RadarDataSet dataSet = new RadarDataSet(entries, "Logs por Categoría");
                    dataSet.setColor(Color.parseColor("#2D9596"));
                    dataSet.setFillColor(Color.parseColor("#2D9596"));
                    dataSet.setDrawFilled(true);
                    dataSet.setFillAlpha(180);
                    dataSet.setLineWidth(2f);
                    dataSet.setValueTextSize(10f);
                    dataSet.setValueTextColor(Color.BLACK);

                    // Mostrar valores sin decimales
                    dataSet.setValueFormatter(new ValueFormatter() {
                        @Override
                        public String getFormattedValue(float value) {
                            return String.valueOf((int) value);
                        }
                    });

                    RadarData data = new RadarData(dataSet);

                    radarChartLogs.setData(data);
                    radarChartLogs.getDescription().setEnabled(false);
                    radarChartLogs.setWebColor(Color.GRAY);
                    radarChartLogs.setWebLineWidth(1f);
                    radarChartLogs.setWebColorInner(Color.LTGRAY);
                    radarChartLogs.setWebAlpha(120);

                    // Etiquetas del eje X (categorías)
                    XAxis xAxis = radarChartLogs.getXAxis();
                    xAxis.setValueFormatter(new IndexAxisValueFormatter(categories));
                    xAxis.setTextSize(13f);
                    xAxis.setTextColor(Color.BLACK);

                    // Eje Y (valores, sin decimales)
                    YAxis yAxis = radarChartLogs.getYAxis();
                    yAxis.setAxisMinimum(0);
                    yAxis.setValueFormatter(new ValueFormatter() {
                        @Override
                        public String getFormattedValue(float value) {
                            return String.valueOf((int) value);
                        }
                    });

                    Legend legend = radarChartLogs.getLegend();
                    legend.setEnabled(true);
                    legend.setTextColor(Color.BLACK);

                    radarChartLogs.setExtraTopOffset(40f);
                    radarChartLogs.setExtraRightOffset(20f);
                    radarChartLogs.setExtraLeftOffset(20f);

                    radarChartLogs.animateXY(800, 800);
                    radarChartLogs.invalidate();

                })
                .addOnFailureListener(e -> {
                    radarChartLogs.clear();
                    radarChartLogs.setNoDataText("Error al cargar logs");
                    radarChartLogs.invalidate();
                });
    }


}