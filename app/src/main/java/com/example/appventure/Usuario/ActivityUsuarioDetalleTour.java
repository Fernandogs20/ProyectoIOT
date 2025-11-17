package com.example.appventure.Usuario;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Layout;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.CenterCrop;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;
import com.bumptech.glide.request.RequestOptions;
import com.example.appventure.R;
import com.example.appventure.Usuario.Adapter.ReviewAdapter;
import com.example.appventure.Utilities.GeoUtils;
import com.example.appventure.models.Tour;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.MapView;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.JointType;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.maps.android.PolyUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;     // Asegúrate de NO tener el import de Glide Request
import okhttp3.Response;

/**
 * Detalle del Tour:
 * - Carga por tourId (Firestore)
 * - Galería de fotos, adicionales, reseñas (ReviewAdapter)
 * - Mapa con polyline base y por calles (Directions API)
 * - "Ver en el mapa" (abre Google Maps con la ruta)
 * - "Reservar ahora" → ActivityUsuarioPago (flujo de pago)
 */
public class ActivityUsuarioDetalleTour extends AppCompatActivity implements OnMapReadyCallback {

    private static final String TAG = "DetalleTour";
    private static final String KEY_DESC_EXP = "desc_exp";
    private static final String KEY_ADI_EXP  = "adi_exp";

    // UI
    private ImageView ivHero;
    private TextView tvToolbarTitle, tvTitulo, tvUbicacion, tvRating, tvPrecioUnitDetalle;
    private TextView tvDescripcion, btnVerMasDescripcion, tvAdicional, btnVerMasAdicional;
    private TextView tvVerTodoReviews, tvVerEnMapa;
    private RecyclerView rvFotos, rvResenas;

    // Map
    private MapView mapView;
    private GoogleMap gmap;
    private LatLng pendingLatLng;
    private String pendingTitle;
    private final List<LatLng> routePoints = new ArrayList<>();

    // Data
    private final List<String> fotos = new ArrayList<>();
    private FotosAdapter fotosAdapter;
    private boolean isDescriptionExpanded = false, isAdicionalExpanded = false;
    private final NumberFormat nfPen = NumberFormat.getCurrencyInstance(new Locale("es","PE"));
    private String currentTourId;

    private Long currentFechaInicioMillis;

    // Reserva/Pago: datos a pasar
    private double currentTourPrecio = 0.0;
    private String currentHeroUrl = null;
    private String currentTourTitulo = null;
    private double currentTourCalificacion = 0.0;
    // HTTP client para Directions
    private List<String> adicionalesRaw;
    private final OkHttpClient http = new OkHttpClient();
    private TextView tvServiciosIncluidosTitulo;
    private TextView tvServiciosIncluidosLista;


    // Colores
    private static final int COLOR_BRAND = 0xFF006970; // tu color
    private static final int COLOR_ROUTE = 0xFF006970; // ruta por calles (mismo color)

    private TextView tvIdiomasLista;
    private TextView tvIdiomasTitulo;


    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_usuario_detalle_tour);

        // ---- Bind UI ----
        ivHero               = findViewById(R.id.iv_machu_picchu);
        tvToolbarTitle       = findViewById(R.id.tv_toolbar_title);
        tvTitulo             = findViewById(R.id.tvTitulo);
        tvUbicacion          = findViewById(R.id.tvUbicacion);
        tvRating             = findViewById(R.id.tvRating);
        tvPrecioUnitDetalle  = findViewById(R.id.tvPrecioUnitDetalle);
        tvDescripcion        = findViewById(R.id.tvDescripcion);
        btnVerMasDescripcion = findViewById(R.id.btnVerMasDescripcion);
        tvAdicional          = findViewById(R.id.tvAdicional);
        btnVerMasAdicional   = findViewById(R.id.btnVerMasAdicional);
        tvVerTodoReviews     = findViewById(R.id.btnVerTodasResenas);
        tvVerEnMapa          = findViewById(R.id.btnVerMapa);
        rvFotos              = findViewById(R.id.rvFotos);
        rvResenas            = findViewById(R.id.rvResenas);
        mapView              = findViewById(R.id.mapView);
        tvIdiomasLista  = findViewById(R.id.tvIdiomasLista);
        tvIdiomasTitulo = findViewById(R.id.tvIdiomasTitulo);
        tvServiciosIncluidosTitulo = findViewById(R.id.tvServiciosIncluidosTitulo);
        tvServiciosIncluidosLista  = findViewById(R.id.tvServiciosIncluidosLista);


        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        // Reservar ahora → PAGO
        Button btnReservar = findViewById(R.id.btn_reservar);
        btnReservar.setOnClickListener(v -> navigateToPago());

        // Galería horizontal
        rvFotos.setLayoutManager(new LinearLayoutManager(this, RecyclerView.HORIZONTAL, false));
        rvFotos.setHasFixedSize(true);
        fotosAdapter = new FotosAdapter(fotos);
        rvFotos.setAdapter(fotosAdapter);

        // Reseñas
        rvResenas.setLayoutManager(new LinearLayoutManager(this));
        rvResenas.setHasFixedSize(true);

        if (savedInstanceState != null) {
            isDescriptionExpanded = savedInstanceState.getBoolean(KEY_DESC_EXP, false);
            isAdicionalExpanded   = savedInstanceState.getBoolean(KEY_ADI_EXP,  false);
        }

        // MapView lifecycle + callback
        if (mapView != null) {
            mapView.onCreate(savedInstanceState);
            mapView.getMapAsync(this);
        }

        // Ver todo reviews
        if (tvVerTodoReviews != null) {
            tvVerTodoReviews.setOnClickListener(v -> {
                if (currentTourId == null) return;
                Intent i = new Intent(this, ActivityUsuarioReviews.class);
                i.putExtra("tourId", currentTourId);
                i.putExtra("tourTitulo", tvTitulo.getText().toString());
                startActivity(i);
            });
        }

        // Ver en el mapa (ruta con origin/waypoints/destination)
        if (tvVerEnMapa != null) {
            tvVerEnMapa.setOnClickListener(v -> openRouteInGoogleMaps());
        }

        // Obtener tourId y cargar
        currentTourId = getIntent().getStringExtra("tourId");
        if (TextUtils.isEmpty(currentTourId)) { finish(); return; }
        cargarDetalle(currentTourId);
    }

    // -----------------------------
    // Firestore: cargar detalle
    // -----------------------------
    private void cargarDetalle(String tourId) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("tour").document(tourId).get()
                .addOnSuccessListener(this::pintarDetalle)
                .addOnFailureListener(e -> { Log.e(TAG, "Error al cargar tour", e); finish(); });
    }

    private void pintarDetalle(DocumentSnapshot doc) {
        if (!doc.exists()) { Log.w(TAG, "No existe el tour"); finish(); return; }

        // Mapeo mínimo y seguro
        Tour t = new Tour();

        t.setUid(doc.getId());
        t.setTitulo(doc.getString("titulo"));
        Double precio = doc.getDouble("precio");          t.setPrecio(precio != null ? precio : 0.0);
        Double val    = doc.getDouble("valoracion");      t.setValoracion(val != null ? val : 0.0);
        t.setDescripcion(doc.getString("descripcion"));
        t.setFechaInicio(doc.getTimestamp("fechaInicio"));
        @SuppressWarnings("unchecked") List<String> f    = (List<String>) doc.get("fotos");
        t.setFotos(f != null ? f : new ArrayList<>());
        @SuppressWarnings("unchecked") List<GeoPoint> ubic = (List<GeoPoint>) doc.get("ubicaciones");
        t.setUbicaciones(ubic != null ? ubic : new ArrayList<>());
        adicionalesRaw = (List<String>) doc.get("serviciosAdicionales");

        @SuppressWarnings("unchecked")
        List<String> idiomas = (List<String>) doc.get("idiomas");
        renderIdiomasComoLista(idiomas);

        @SuppressWarnings("unchecked")
        List<String> serviciosIncluidos = (List<String>) doc.get("serviciosIncluidos");

        if (serviciosIncluidos == null || serviciosIncluidos.isEmpty()) {
            tvServiciosIncluidosTitulo.setVisibility(View.GONE);
            tvServiciosIncluidosLista.setVisibility(View.GONE);
        } else {
            StringBuilder sb = new StringBuilder();
            for (String s : serviciosIncluidos) {
                if (s == null) continue;
                String line = s.trim();
                if (line.isEmpty()) continue;
                sb.append("• ").append(line).append('\n');
            }
            if (sb.length() > 0 && sb.charAt(sb.length() - 1) == '\n') {
                sb.setLength(sb.length() - 1);
            }
            tvServiciosIncluidosTitulo.setVisibility(View.VISIBLE);
            tvServiciosIncluidosLista.setVisibility(View.VISIBLE);
            tvServiciosIncluidosLista.setText(sb.toString());
        }

        // ---------------- UI ----------------
        String titulo = t.getTitulo() != null ? t.getTitulo() : "";
        tvTitulo.setText(titulo);
        tvToolbarTitle.setText(titulo);
        tvRating.setText(String.format(Locale.getDefault(), "%.1f", t.getValoracion()));
        tvPrecioUnitDetalle.setText(nfPen.format(t.getPrecio()));
        setExpandableText(tvDescripcion, btnVerMasDescripcion,
                !TextUtils.isEmpty(t.getDescripcion()) ? t.getDescripcion() : "—",
                isDescriptionExpanded);

        // Guarda datos para pago MODIFICAR ACA TODO LO QUE TENGA QUE VER CON PASAR PARAMETROS A LA PASARELA DE PAGO
        currentTourTitulo = titulo;
        currentTourPrecio = t.getPrecio();
        currentTourCalificacion =  t.getValoracion();
        Date fechaInicio = t.getFechaInicio();
        if (fechaInicio != null) {
            // Prioriza epoch millis para el Intent
            currentFechaInicioMillis = fechaInicio.getTime();
        } else {
            currentFechaInicioMillis = null;
        }

        // Ubicación + puntos de ruta
        routePoints.clear();
        if (t.getUbicaciones() != null && !t.getUbicaciones().isEmpty()) {
            for (GeoPoint gp : t.getUbicaciones()) {
                if (gp != null) routePoints.add(new LatLng(gp.getLatitude(), gp.getLongitude()));
            }
            GeoPoint first = t.getUbicaciones().get(0);
            GeoUtils.setRegion(tvUbicacion, first, false);
            pendingLatLng = new LatLng(first.getLatitude(), first.getLongitude());
            pendingTitle  = (t.getTitulo() != null ? t.getTitulo() : "Punto del tour");

            if (gmap != null) {
                drawPlannedRoute();
                if (routePoints.size() >= 2) {
                    fetchAndDrawDirectionsRoute(routePoints);
                }
            }
        } else {
            tvUbicacion.setText("Ubicación no definida");
        }

        // Galería
        String hero = (!t.getFotos().isEmpty()) ? t.getFotos().get(0) : null;
        currentHeroUrl = hero;
        Glide.with(this).clear(ivHero);
        if (!TextUtils.isEmpty(hero)) Glide.with(this).load(hero).centerCrop().into(ivHero);
        fotos.clear(); fotos.addAll(t.getFotos()); fotosAdapter.notifyDataSetChanged();

        // Adicionales
        String adicionalesTexto = formatearAdicionales(adicionalesRaw);
        setExpandableText(tvAdicional, btnVerMasAdicional, adicionalesTexto, isAdicionalExpanded);

        // Reseñas
        cargarResenasConReviewAdapter(currentTourId);
    }

    // -----------------------------
    // Directions API (REST)
    // -----------------------------

    private void renderIdiomasComoLista(@androidx.annotation.Nullable List<String> idiomas) {
        if (idiomas == null || idiomas.isEmpty()) {
            tvIdiomasTitulo.setVisibility(View.GONE);
            tvIdiomasLista.setVisibility(View.GONE);
            return;
        }

        // Normaliza y arma las viñetas, una por línea
        StringBuilder sb = new StringBuilder();
        for (String idioma : idiomas) {
            if (idioma == null) continue;
            String txt = idioma.trim();
            if (txt.isEmpty()) continue;
            sb.append("• ").append(capitalize(txt)).append('\n');
        }
        // Quita el último salto si quedó
        if (sb.length() > 0 && sb.charAt(sb.length() - 1) == '\n') {
            sb.setLength(sb.length() - 1);
        }

        tvIdiomasTitulo.setVisibility(View.VISIBLE);
        tvIdiomasLista.setVisibility(View.VISIBLE);
        tvIdiomasLista.setText(sb.toString());
    }




    private String capitalize(String s) {
        if (s.isEmpty()) return s;
        return s.substring(0, 1).toUpperCase() + s.substring(1);
    }


    private void fetchAndDrawDirectionsRoute(List<LatLng> pts) {
        if (pts == null || pts.size() < 2) return;

        LatLng origin = pts.get(0);
        LatLng destination = pts.get(pts.size() - 1);

        StringBuilder url = new StringBuilder("https://maps.googleapis.com/maps/api/directions/json?");
        url.append("origin=").append(origin.latitude).append(",").append(origin.longitude);
        url.append("&destination=").append(destination.latitude).append(",").append(destination.longitude);

        if (pts.size() > 2) {
            url.append("&waypoints=optimize:true|");
            for (int i = 1; i < pts.size() - 1; i++) {
                LatLng w = pts.get(i);
                url.append(w.latitude).append(",").append(w.longitude);
                if (i < pts.size() - 2) url.append("|");
            }
        }
        url.append("&mode=walking"); // driving|walking|bicycling|transit
        url.append("&key=").append(getMapsApiKey());

        Request req = new Request.Builder().url(url.toString()).build();
        http.newCall(req).enqueue(new Callback() {
            @Override public void onFailure(@NonNull Call call, @NonNull IOException e) {
                Log.e(TAG, "Directions error", e);
            }

            @Override public void onResponse(@NonNull Call call, @NonNull Response resp) throws IOException {
                if (!resp.isSuccessful()) { Log.e(TAG, "Directions HTTP " + resp.code()); return; }
                String body = resp.body().string();
                try {
                    JSONObject json = new JSONObject(body);
                    JSONArray routes = json.getJSONArray("routes");
                    if (routes.length() == 0) return;

                    String encoded = routes.getJSONObject(0)
                            .getJSONObject("overview_polyline")
                            .getString("points");

                    List<LatLng> decoded = PolyUtil.decode(encoded);
                    runOnUiThread(() -> drawDirectionsPolyline(decoded));
                } catch (Exception e) {
                    Log.e(TAG, "Parse directions", e);
                }
            }
        });
    }

    /** Dibuja la ruta por calles (sustituye polyline base, re-coloca marcadores numerados) */
    private void drawDirectionsPolyline(List<LatLng> path) {
        if (gmap == null || path == null || path.isEmpty()) return;

        gmap.clear();

        // Marcadores numerados de tus puntos originales (1, 2, 3, etc.)
        if (!routePoints.isEmpty()) {
            for (int i = 0; i < routePoints.size(); i++) {
                LatLng p = routePoints.get(i);
                gmap.addMarker(new MarkerOptions().position(p).title(String.valueOf(i + 1)).icon(markerNumber(i + 1)));
            }
        }

        // Polyline de Directions
        PolylineOptions poly = new PolylineOptions()
                .addAll(path)
                .width(9f)
                .geodesic(true)
                .color(COLOR_ROUTE)
                .jointType(JointType.ROUND);
        gmap.addPolyline(poly);

        // Encuadre a la ruta por calles
        LatLngBounds.Builder b = LatLngBounds.builder();
        for (LatLng p : path) b.include(p);
        int padding = (int) (getResources().getDisplayMetrics().widthPixels * 0.16f);
        gmap.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(), padding));
    }

    /** Dibuja la polyline “planeada” uniendo tus puntos (por si falla Directions) */
    private void drawPlannedRoute() {
        if (gmap == null || routePoints.isEmpty()) {
            if (pendingLatLng != null && gmap != null) showMarkerOnMap(pendingLatLng, pendingTitle);
            return;
        }

        gmap.clear();

        // Línea base entre puntos guardados
        PolylineOptions poly = new PolylineOptions()
                .addAll(routePoints)
                .width(8f)
                .geodesic(true)
                .color(COLOR_BRAND)
                .jointType(JointType.ROUND);
        gmap.addPolyline(poly);

        // Marcadores numerados (1, 2, 3, etc.)
        for (int i = 0; i < routePoints.size(); i++) {
            LatLng p = routePoints.get(i);
            gmap.addMarker(new MarkerOptions().position(p).title(String.valueOf(i + 1)).icon(markerNumber(i + 1)));
        }

        // Encuadre
        LatLngBounds.Builder b = LatLngBounds.builder();
        for (LatLng p : routePoints) b.include(p);
        int padding = (int) (getResources().getDisplayMetrics().widthPixels * 0.16f);
        gmap.moveCamera(CameraUpdateFactory.newLatLngBounds(b.build(), padding));
    }

    // -----------------------------
    // Reseñas → ReviewAdapter
    // -----------------------------
    private void cargarResenasConReviewAdapter(String tourId) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("tour").document(tourId).collection("resena")
                .get()
                .addOnSuccessListener(snap -> {
                    List<String> subsList  = new ArrayList<>();
                    List<Float>  ratesList = new ArrayList<>();
                    List<DocumentReference> userRefs = new ArrayList<>();

                    for (QueryDocumentSnapshot rdoc : snap) {
                        subsList.add(nullSafe(rdoc.getString("contenido"), "—"));
                        Object v = rdoc.get("valoracion");
                        ratesList.add(v instanceof Number ? ((Number) v).floatValue() : 0f);
                        DocumentReference uref = null;
                        try { uref = rdoc.getDocumentReference("usuario"); } catch (Exception ignored) {}
                        userRefs.add(uref);
                    }

                    List<Task<DocumentSnapshot>> tasks = new ArrayList<>();
                    for (DocumentReference ref : userRefs) tasks.add(ref != null ? ref.get() : Tasks.forResult(null));

                    Tasks.whenAllSuccess(tasks).addOnSuccessListener(results -> {
                        List<String> namesList = new ArrayList<>();
                        for (Object o : results) {
                            String name = "Anónimo";
                            if (o instanceof DocumentSnapshot) {
                                DocumentSnapshot us = (DocumentSnapshot) o;
                                if (us != null && us.exists()) name = buildNombreApellido(us);
                            }
                            namesList.add(name);
                        }
                        setReviewAdapter(namesList, subsList, ratesList);
                    }).addOnFailureListener(e -> {
                        List<String> namesList = new ArrayList<>();
                        for (int i = 0; i < subsList.size(); i++) namesList.add("Anónimo");
                        setReviewAdapter(namesList, subsList, ratesList);
                    });
                })
                .addOnFailureListener(e -> Log.e(TAG, "Error cargando reseñas", e));
    }

    private void setReviewAdapter(List<String> namesList, List<String> subsList, List<Float> ratesList) {
        String[] names = namesList.toArray(new String[0]);
        String[] subs  = subsList.toArray(new String[0]);
        float[]  rates = new float[ratesList.size()];
        for (int i = 0; i < ratesList.size(); i++) rates[i] = ratesList.get(i);
        rvResenas.setAdapter(new ReviewAdapter(names, subs, rates));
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
            sb.append(Character.toUpperCase(p.charAt(0)))
                    .append(p.length()>1 ? p.substring(1) : "")
                    .append(' ');
        }
        return sb.toString().trim();
    }

    private String nullSafe(String a, String def) {
        if (a == null) return def;
        String t = a.trim();
        return t.isEmpty() ? def : t;
    }

    // ---------------------------------------
    // Helpers: expand/collapse + adicionales
    // ---------------------------------------
    private void setExpandableText(TextView tv, TextView btn, String text, boolean expanded) {
        tv.setText(text);
        tv.setMaxLines(expanded ? Integer.MAX_VALUE : 2);
        tv.setEllipsize(expanded ? null : TextUtils.TruncateAt.END);
        btn.setText(expanded ? "Ver menos" : "Ver más");
        decideShowMore(tv, btn, 2);
        btn.setOnClickListener(v -> {
            boolean now = tv.getMaxLines() != 2;
            setExpandableText(tv, btn, text, now ? false : true);
            fade(tv);
        });
    }

    private void decideShowMore(TextView tv, TextView btn, int collapsedLines) {
        btn.setVisibility(View.GONE);
        tv.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override public void onGlobalLayout() {
                ViewTreeObserver vto = tv.getViewTreeObserver();
                if (vto.isAlive()) vto.removeOnGlobalLayoutListener(this);
                Layout layout = tv.getLayout();
                if (layout == null) return;
                int lineCount = layout.getLineCount();
                int last = Math.max(0, lineCount - 1);
                boolean needsMore = lineCount > collapsedLines || layout.getEllipsisCount(last) > 0;
                btn.setVisibility(needsMore ? View.VISIBLE : View.GONE);
            }
        });
    }

    private void fade(View v) {
        v.animate().cancel();
        v.setAlpha(0.7f);
        v.animate().alpha(1f).setDuration(200).start();
    }

    private String formatearAdicionales(List<String> adicionalesRaw) {
        if (adicionalesRaw == null || adicionalesRaw.isEmpty()) return "—";
        StringBuilder sb = new StringBuilder();
        for (String item : adicionalesRaw) {
            if (TextUtils.isEmpty(item)) continue;
            String nombre = item;
            String precioStr = null;
            int comma = item.indexOf(',');
            if (comma >= 0) {
                nombre = item.substring(0, comma).trim();
                precioStr = item.substring(comma + 1).trim();
            } else {
                nombre = item.trim();
            }
            sb.append("• ").append(nombre);
            if (!TextUtils.isEmpty(precioStr)) {
                Double precioNum = parsePrecio(precioStr);
                if (precioNum != null) sb.append(" — ").append(nfPen.format(precioNum));
                else sb.append(" — ").append(precioStr);
            }
            sb.append('\n');
        }
        if (sb.length() > 0) sb.setLength(sb.length() - 1);
        return sb.toString();
    }

    private @Nullable Double parsePrecio(String s) {
        try {
            String norm = s.replace("S/", "").replace(" ", "");
            if (norm.contains(",") && !norm.contains(".")) norm = norm.replace(",", ".");
            return Double.parseDouble(norm);
        } catch (Exception ignored) { return null; }
    }

    // --------------------------
    // Adapter mínimo de fotos
    // --------------------------
    static class FotosAdapter extends RecyclerView.Adapter<FotosAdapter.FotoVH> {
        private final List<String> data;
        FotosAdapter(List<String> data) { this.data = data; }

        @Override public int getItemCount() { return data.size(); }

        @NonNull @Override
        public FotoVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ImageView iv = new ImageView(parent.getContext());
            int w = (int) (parent.getResources().getDisplayMetrics().density * 160);
            int h = (int) (parent.getResources().getDisplayMetrics().density * 120);
            iv.setLayoutParams(new RecyclerView.LayoutParams(w, h));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            int m = (int) (parent.getResources().getDisplayMetrics().density * 6);
            iv.setPadding(m, 0, m, 0);
            return new FotoVH(iv);
        }

        private int dp(View v, int dps) {
            return (int) (v.getResources().getDisplayMetrics().density * dps);
        }

        @Override
        public void onBindViewHolder(@NonNull FotoVH h, int position) {
            String url = data.get(position);
            Glide.with(h.iv.getContext()).clear(h.iv);
            if (!TextUtils.isEmpty(url)) {
                RequestOptions ro = new RequestOptions().transform(new CenterCrop(), new RoundedCorners(dp(h.iv, 12)));
                Glide.with(h.iv.getContext()).load(url).apply(ro).into(h.iv);
            } else {
                h.iv.setImageDrawable(null);
            }
        }

        static class FotoVH extends RecyclerView.ViewHolder {
            ImageView iv;
            FotoVH(@NonNull View itemView) { super(itemView); iv = (ImageView) itemView; }
        }
    }

    // --------------------------
    // Map callbacks
    // --------------------------
    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        gmap = googleMap;
        gmap.getUiSettings().setMapToolbarEnabled(false);
        gmap.getUiSettings().setZoomControlsEnabled(true);

        if (!routePoints.isEmpty()) {
            drawPlannedRoute();
            if (routePoints.size() >= 2) {
                fetchAndDrawDirectionsRoute(routePoints);
            }
        } else if (pendingLatLng != null) {
            showMarkerOnMap(pendingLatLng, pendingTitle);
        }
    }

    private void showMarkerOnMap(@NonNull LatLng latLng, @NonNull String title) {
        gmap.clear();
        gmap.addMarker(new MarkerOptions().position(latLng).title(title));
        gmap.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 14f));
    }

    /** Ícono circular con número (1..n) del color de marca */
    private BitmapDescriptor markerNumber(int number) {
        float scale = getResources().getDisplayMetrics().density;
        int size = (int)(32 * scale);
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(bmp);

        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(COLOR_BRAND); // fondo círculo
        c.drawCircle(size/2f, size/2f, size/2f, p);

        // Texto (número)
        p.setColor(0xFFFFFFFF);
        p.setTextAlign(android.graphics.Paint.Align.CENTER);
        p.setTextSize(14 * scale);
        android.graphics.Rect r = new android.graphics.Rect();
        String txt = String.valueOf(number);
        p.getTextBounds(txt, 0, txt.length(), r);
        float y = size/2f - r.exactCenterY();
        c.drawText(txt, size/2f, y, p);

        return BitmapDescriptorFactory.fromBitmap(bmp);
    }

    // Forwarders MapView lifecycle
    @Override protected void onResume() { super.onResume(); if (mapView != null) mapView.onResume(); }
    @Override protected void onStart()  { super.onStart();  if (mapView != null) mapView.onStart(); }
    @Override protected void onStop()   { super.onStop();   if (mapView != null) mapView.onStop(); }
    @Override public void onLowMemory() { super.onLowMemory(); if (mapView != null) mapView.onLowMemory(); }
    @Override protected void onDestroy(){ super.onDestroy();if (mapView != null) mapView.onDestroy(); }
    @Override protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (mapView != null) mapView.onSaveInstanceState(outState);
    }

    // --------------------------
    // Abrir Google Maps con la ruta completa
    // --------------------------
    private void openRouteInGoogleMaps() {
        if (routePoints != null && routePoints.size() >= 2) {
            LatLng origin = routePoints.get(0);
            LatLng destination = routePoints.get(routePoints.size() - 1);

            StringBuilder uri = new StringBuilder("https://www.google.com/maps/dir/?api=1");
            uri.append("&origin=").append(origin.latitude).append(",").append(origin.longitude);
            uri.append("&destination=").append(destination.latitude).append(",").append(destination.longitude);

            if (routePoints.size() > 2) {
                uri.append("&waypoints=");
                int limit = Math.min(routePoints.size() - 2, 20);
                for (int i = 1; i <= limit; i++) {
                    LatLng w = routePoints.get(i);
                    uri.append(w.latitude).append(",").append(w.longitude);
                    if (i < limit) uri.append("|");
                }
            }

            uri.append("&travelmode=walking");

            Intent mapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri.toString()));
            mapIntent.setPackage("com.google.android.apps.maps");
            startActivity(mapIntent);
            return;
        }

        // Fallback: un solo punto
        LatLng target = (pendingLatLng != null) ? pendingLatLng :
                (routePoints != null && !routePoints.isEmpty() ? routePoints.get(0) : null);
        if (target != null) {
            Uri geo = Uri.parse("geo:" + target.latitude + "," + target.longitude
                    + "?q=" + target.latitude + "," + target.longitude + "(" + Uri.encode(tvTitulo.getText().toString()) + ")");
            Intent mapIntent = new Intent(Intent.ACTION_VIEW, geo);
            mapIntent.setPackage("com.google.android.apps.maps");
            startActivity(mapIntent);
        }
    }

    // --------------------------
    // API key desde manifest
    // --------------------------
    private String getMapsApiKey() {
        try {
            android.content.pm.ApplicationInfo ai = getPackageManager()
                    .getApplicationInfo(getPackageName(), android.content.pm.PackageManager.GET_META_DATA);
            return ai.metaData.getString("com.google.android.geo.API_KEY", "");
        } catch (Exception e) {
            Log.e(TAG, "No se pudo leer la API KEY del manifest", e);
            return "";
        }
    }

    // --------------------------
    // Flujo de pago (ActivityUsuarioPago)
    // --------------------------
    /** Abre directamente ActivityUsuarioPago y pasa los extras estándar. */
    private void navigateToPago() {
        try {
            Intent i = new Intent(this, ActivityUsuarioPago.class); // mismo package

            // Requeridos
            i.putExtra("tourId", currentTourId);
            i.putExtra("tourTitulo", currentTourTitulo != null ? currentTourTitulo : tvTitulo.getText().toString());
            i.putExtra("tourPrecio", currentTourPrecio);
            i.putExtra("region", tvUbicacion != null ? tvUbicacion.getText().toString() : "");

            i.putExtra("fechaInicio", currentFechaInicioMillis);

            i.putExtra("calificacion", currentTourCalificacion); // double

            ArrayList adicionalesArray = new ArrayList<>();
            for (Object o : (List<?>) adicionalesRaw) {
                if (o != null) adicionalesArray.add(String.valueOf(o)); // a String por seguridad
            }
            i.putStringArrayListExtra("adicionales", new ArrayList<>(adicionalesArray));

            // Portada (opcional)
            if (currentHeroUrl != null) {
                i.putExtra("fotoPortada", currentHeroUrl);
            }



            startActivity(i);
        } catch (Exception e) {
            Log.e(TAG, "No se pudo abrir ActivityUsuarioPago", e);
            Toast.makeText(this, "No se pudo abrir la pantalla de pago.", Toast.LENGTH_LONG).show();
        }
    }

}
