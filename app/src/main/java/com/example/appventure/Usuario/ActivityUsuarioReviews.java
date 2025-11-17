package com.example.appventure.Usuario;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.R;
import com.example.appventure.Usuario.Adapter.ReviewAdapter;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ActivityUsuarioReviews extends AppCompatActivity {

    private static final String TAG = "UsuarioReviews";

    private TextView tvToolbarTitle, tvAverage, tvReviewsCount;
    private ProgressBar pb1, pb2, pb3, pb4, pb5;
    private RecyclerView rvReviews;

    private String tourId;
    private String tourTitulo; // opcional para el toolbar

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_usuario_reviews);

        // Toolbar
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        tvToolbarTitle = findViewById(R.id.tvToolbarTitle);
        tvAverage      = findViewById(R.id.tvAverage);
        tvReviewsCount = findViewById(R.id.tvReviewsCount);

        pb1 = findViewById(R.id.pb1); pb2 = findViewById(R.id.pb2);
        pb3 = findViewById(R.id.pb3); pb4 = findViewById(R.id.pb4);
        pb5 = findViewById(R.id.pb5);

        rvReviews = findViewById(R.id.rvReviews);
        rvReviews.setLayoutManager(new LinearLayoutManager(this));
        rvReviews.setHasFixedSize(true);

        // Extras
        tourId     = getIntent().getStringExtra("tourId");
        tourTitulo = getIntent().getStringExtra("tourTitulo");
        if (!TextUtils.isEmpty(tourTitulo)) {
            tvToolbarTitle.setText("Reseñas"); // si quieres: tourTitulo
        }

        if (TextUtils.isEmpty(tourId)) {
            Log.e(TAG, "tourId no recibido"); finish(); return;
        }

        cargarResenas();
    }

    private void cargarResenas() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("tour").document(tourId).collection("resena")
                .get()
                .addOnSuccessListener(snap -> {
                    // Colecciones para el adapter
                    List<String> names = new ArrayList<>();
                    List<String> subs  = new ArrayList<>();
                    List<Float>  rates = new ArrayList<>();

                    // Para stats 1..5
                    int[] buckets = new int[6]; // indexa 1..5
                    List<DocumentReference> userRefs = new ArrayList<>();

                    for (QueryDocumentSnapshot r : snap) {
                        String contenido = r.getString("contenido");
                        Object v         = r.get("valoracion");
                        float rating     = (v instanceof Number) ? ((Number) v).floatValue() : 0f;

                        subs.add(contenido != null ? contenido : "—");
                        rates.add(rating);

                        int key = Math.min(5, Math.max(1, Math.round(rating)));
                        buckets[key]++;

                        DocumentReference uref = null;
                        try { uref = r.getDocumentReference("usuario"); } catch (Exception ignored) {}
                        userRefs.add(uref); // puede ser null
                    }

                    // Leer nombres reales de usuarios (displayName / nombre+apellido). Si no hay, “Anónimo”.
                    List<Task<DocumentSnapshot>> tasks = new ArrayList<>();
                    for (DocumentReference ref : userRefs) {
                        tasks.add(ref != null ? ref.get() : Tasks.forResult(null));
                    }
                    Tasks.whenAllSuccess(tasks).addOnSuccessListener(results -> {
                        for (Object o : results) {
                            String name = "Anónimo";
                            if (o instanceof DocumentSnapshot) {
                                DocumentSnapshot us = (DocumentSnapshot) o;
                                if (us != null && us.exists()) name = buildNombreApellido(us);
                            }
                            names.add(name);
                        }
                        // Set adapter
                        String[] arrNames = names.toArray(new String[0]);
                        String[] arrSubs  = subs.toArray(new String[0]);
                        float[]  arrRates = new float[rates.size()];
                        for (int i = 0; i < rates.size(); i++) arrRates[i] = rates.get(i);

                        rvReviews.setAdapter(new ReviewAdapter(arrNames, arrSubs, arrRates));

                        // Stats
                        int total = arrRates.length;
                        actualizarEstadisticas(buckets, total, arrRates);
                    }).addOnFailureListener(e -> {
                        // Fallback sin nombres
                        for (int i = 0; i < subs.size(); i++) names.add("Anónimo");
                        String[] arrNames = names.toArray(new String[0]);
                        String[] arrSubs  = subs.toArray(new String[0]);
                        float[]  arrRates = new float[rates.size()];
                        for (int i = 0; i < rates.size(); i++) arrRates[i] = rates.get(i);
                        rvReviews.setAdapter(new ReviewAdapter(arrNames, arrSubs, arrRates));
                        int total = arrRates.length;
                        actualizarEstadisticas(buckets, total, arrRates);
                    });

                })
                .addOnFailureListener(e -> Log.e(TAG, "Error cargando reseñas", e));
    }

    private void actualizarEstadisticas(int[] buckets, int total, float[] ratings) {
        // promedio
        float sum = 0f;
        for (float r : ratings) sum += r;
        float avg = (total > 0) ? (sum / total) : 0f;
        tvAverage.setText(String.format(Locale.getDefault(), "%.1f", avg));
        tvReviewsCount.setText(String.format(Locale.getDefault(), "Reseñas (%d)", total));

        // barras (porcentaje)
        setProgressPercent(pb1, buckets[1], total);
        setProgressPercent(pb2, buckets[2], total);
        setProgressPercent(pb3, buckets[3], total);
        setProgressPercent(pb4, buckets[4], total);
        setProgressPercent(pb5, buckets[5], total);
    }

    private void setProgressPercent(ProgressBar pb, int count, int total) {
        int pct = (total > 0) ? Math.round(100f * count / total) : 0;
        pb.setProgress(pct);
    }

    private String buildNombreApellido(DocumentSnapshot us) {
        String nombre   = getFirstNonEmpty(us.getString("nombre"), us.getString("nombres"));
        String apellido = getFirstNonEmpty(us.getString("apellido"), us.getString("apellidos"));
        String display  = us.getString("displayName");
        String full = (nombre + " " + apellido).trim();
        if (full.isEmpty()) full = display != null ? display : "Anónimo";
        return toTitleCase(full);
    }

    private String getFirstNonEmpty(String a, String b) {
        if (a != null && !a.trim().isEmpty()) return a.trim();
        if (b != null && !b.trim().isEmpty()) return b.trim();
        return "";
    }

    private String toTitleCase(String s) {
        if (s == null) return "";
        String[] parts = s.toLowerCase(Locale.getDefault()).split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.length()>1 ? p.substring(1) : "").append(' ');
        }
        return sb.toString().trim();
    }
}