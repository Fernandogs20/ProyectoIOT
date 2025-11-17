package com.example.appventure.Usuario;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.example.appventure.R;
import com.example.appventure.Usuario.Fragment.CalificarExperienciaFragment;
import com.example.appventure.Usuario.Fragment.QrButtonsFragment;
import com.example.appventure.Usuario.Model.Reserva;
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
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.firebase.BuildConfig;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.maps.android.PolyUtil;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class DetalleReservaActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final String TAG = "DetalleReservaActivity";
    private static final int COLOR_BRAND = 0xFF006970;   // mismo color del resto de la app
    private static final int COLOR_ROUTE_REAL = 0xFF006970;  // un poco más oscuro para la ruta de Directions

    // UI
    private ImageView imgLugar;
    private TextView tvNombre, tvUbicacion, tvRating, tvFecha, tvPersonas, tvEmpresa, tvGuia;
    private TextView btnVerMapa;
    private View sectionQr, sectionRate;
    private MapView mapView;

    // Firebase
    private FirebaseFirestore db;
    private FirebaseAuth auth;

    // Mapa
    private GoogleMap gMap;
    private final List<LatLng> routePoints = new ArrayList<>();

    // Otros
    private String tourPath;


    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_usuario_detalle_reserva);

        // Firebase
        db   = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        // Toolbar back
        MaterialToolbar toolbar = findViewById(R.id.toolbarDetalle);
        if (toolbar != null) {
            toolbar.setNavigationOnClickListener(v -> onBackPressed());
        }

        // Extras del intent
        Intent intent = getIntent();
        String modo = null;
        Reserva reservaPayload = null;
        if (intent != null) {
            modo     = intent.getStringExtra("modo");
            tourPath = intent.getStringExtra("tourPath");   // p.ej. "tours/ABC123"
            Object r = intent.getSerializableExtra("reserva");
            if (r instanceof Reserva) {
                reservaPayload = (Reserva) r;
            }
        }

        // Validar tourPath
        if (TextUtils.isEmpty(tourPath)) {
            Toast.makeText(this, "Falta tourPath", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Referencias de vista
        imgLugar    = findViewById(R.id.imgLugar);
        tvNombre    = findViewById(R.id.tvNombre);
        tvUbicacion = findViewById(R.id.tvUbicacion);
        tvRating    = findViewById(R.id.tvRating);
        tvFecha     = findViewById(R.id.tvFecha);
        tvPersonas  = findViewById(R.id.tvPersonas);
        tvEmpresa   = findViewById(R.id.tvEmpresa);
        tvGuia      = findViewById(R.id.tvGuia);
        btnVerMapa  = findViewById(R.id.btnVerMapa);
        mapView     = findViewById(R.id.mapView);
        sectionQr   = findViewById(R.id.fragmentContainerQr);
        sectionRate = findViewById(R.id.fragmentContainerRate);

        // Mapa
        if (mapView != null) {
            mapView.onCreate(savedInstanceState);
            mapView.getMapAsync(this);
        }

        // Cargar fragment según modo (solo primera vez)
        if (savedInstanceState == null) {
            if ("QR".equalsIgnoreCase(modo)) {
                // Fragment de QR (cancelar reserva, etc.)
                Bundle args = new Bundle();
                args.putString("tourPath", tourPath);
                QrButtonsFragment f = new QrButtonsFragment();
                f.setArguments(args);

                getSupportFragmentManager().beginTransaction()
                        .replace(R.id.fragmentContainerQr, f)
                        .commit();

            } else if ("RATE".equalsIgnoreCase(modo)) {
                // Fragment de calificación
                CalificarExperienciaFragment f =
                        CalificarExperienciaFragment.newInstance(tourPath, reservaPayload);

                getSupportFragmentManager().beginTransaction()
                        .replace(R.id.fragmentContainerRate, f)
                        .commit();
            }
        }

        // Mostrar/ocultar secciones según "modo"
        if ("QR".equalsIgnoreCase(modo)) {
            show(sectionQr);
            hide(sectionRate);
        } else if ("RATE".equalsIgnoreCase(modo)) {
            show(sectionRate);
            hide(sectionQr);
        } else {
            hide(sectionQr);
            hide(sectionRate);
        }

        // Botón “Ver en el mapa”
        if (btnVerMapa != null) {
            btnVerMapa.setOnClickListener(v -> {
                Intent intentMapa = new Intent(this, ActivityUsuarioDetalleTour.class);
                intentMapa.putExtra("tourPath", tourPath);
                startActivity(intentMapa);
            });
        }

        // Cargar datos del tour
        if (!TextUtils.isEmpty(tourPath)) {
            cargarDetalleDeFirestore();
        } else {
            Log.w(TAG, "No llegó tourPath al DetalleReservaActivity");
        }
    }



    private void cargarDetalleDeFirestore() {
        db.document(tourPath).get().addOnSuccessListener(doc -> {
            if (!doc.exists()) {
                Log.w(TAG, "El tour no existe en Firestore");
                return;
            }

            // Foto
            List<String> fotos = (List<String>) doc.get("fotos");
            if (fotos != null && !fotos.isEmpty()) {
                loadImageSafe(fotos.get(0));
            }

            // Título
            setText(tvNombre, doc.getString("titulo"));

            // Ubicación (tomamos el primer punto)
            List<GeoPoint> ubicaciones = (List<GeoPoint>) doc.get("ubicaciones");
            if (ubicaciones != null && !ubicaciones.isEmpty()) {
                GeoPoint gp0 = ubicaciones.get(0);
                setText(tvUbicacion, formatUbicacionFromGeoPoint(gp0));

                // pasamos las ubicaciones al mapa
                routePoints.clear();
                for (GeoPoint g : ubicaciones) {
                    routePoints.add(new LatLng(g.getLatitude(), g.getLongitude()));
                }

                if (gMap != null) {
                    // Igual que en ActivityUsuarioDetalleTour:
                    drawPlannedRoute();              // primero dibuja línea directa
                    fetchAndDrawDirectionsRoute();   // luego intenta la ruta real
                }
            }

            // Valoración
            Double valoracion = doc.getDouble("valoracion");
            if (valoracion != null) {
                tvRating.setText(String.format(Locale.getDefault(), "%.1f", valoracion));
            }

            // Fecha
            Timestamp fechaInicio = doc.getTimestamp("fechaInicio");
            if (fechaInicio != null) {
                String fechaFormateada = new SimpleDateFormat("dd MMM yyyy", new Locale("es", "PE"))
                        .format(fechaInicio.toDate());
                tvFecha.setText(fechaFormateada);
            }

            // Empresa (referencia)
            DocumentReference empresaRef = doc.getDocumentReference("empresa");
            if (empresaRef != null) {
                empresaRef.get().addOnSuccessListener(emp -> {
                    if (emp.exists()) {
                        setText(tvEmpresa, emp.getString("nombre"));
                    }
                });
            }

            // Guía (referencia)
            DocumentReference guiaRef = doc.getDocumentReference("guia");
            if (guiaRef != null) {
                guiaRef.get().addOnSuccessListener(guia -> {
                    if (guia.exists()) {
                        String n = guia.getString("nombre");
                        String a = guia.getString("apellido");
                        setText(tvGuia, (n != null ? n : "") + " " + (a != null ? a : ""));
                    }
                });
            }

            // Personas de la reserva del usuario actual
            FirebaseUser user = auth.getCurrentUser();
            if (user != null) {
                db.collection(tourPath + "/reservas")
                        .whereEqualTo("clienteUid", user.getUid())
                        .limit(1)
                        .get()
                        .addOnSuccessListener(this::handleReservaSnapshot);
            }

        }).addOnFailureListener(e -> Log.e(TAG, "Error obteniendo tour", e));
    }

    // =========================================================
    // ===============  MAPA (misma lógica que DetalleTour)  ===
    // =========================================================
    @Override
    public void onMapReady(GoogleMap googleMap) {
        this.gMap = googleMap;


        gMap.getUiSettings().setMapToolbarEnabled(false);
        gMap.getUiSettings().setZoomControlsEnabled(true);


        if (!routePoints.isEmpty()) {
            drawPlannedRoute();
            fetchAndDrawDirectionsRoute();
        }
    }

    /**
     * Dibuja una ruta simple (línea directa) con marcadores numerados.
     * Esto es lo que se ve “al toque” mientras llega Directions.
     */
    private void drawPlannedRoute() {
        if (gMap == null) return;
        gMap.clear();

        if (routePoints.isEmpty()) return;

        // Marcadores numerados
        for (int i = 0; i < routePoints.size(); i++) {
            LatLng p = routePoints.get(i);
            gMap.addMarker(new MarkerOptions()
                    .position(p)
                    .icon(markerNumber(i + 1))
                    .title("Punto " + (i + 1)));
        }

        // Línea base
        if (routePoints.size() > 1) {
            gMap.addPolyline(new PolylineOptions()
                    .addAll(routePoints)
                    .width(8f)
                    .color(COLOR_BRAND)
                    .geodesic(true));
        }

        // Encuadre
        LatLngBounds.Builder b = LatLngBounds.builder();
        for (LatLng p : routePoints) b.include(p);
        int padding = (int) (getResources().getDisplayMetrics().widthPixels * 0.16f);
        gMap.moveCamera(CameraUpdateFactory.newLatLngBounds(b.build(), padding));
    }

    /**
     * Llama a Google Directions usando la API KEY del manifest,
     * decodifica el polyline y redibuja la ruta con la forma real.
     */
    private void fetchAndDrawDirectionsRoute() {
        if (routePoints.size() < 2) return; // no hay sentido llamar a Directions con un solo punto

        final String apiKey = getMapsApiKey();
        if (apiKey == null || apiKey.isEmpty()) {
            Log.w(TAG, "No hay API KEY para Directions");
            return;
        }

        // origin = primer punto, destination = último punto
        LatLng origin = routePoints.get(0);
        LatLng destination = routePoints.get(routePoints.size() - 1);

        // waypoints = puntos intermedios (si hay)
        StringBuilder waypointsBuilder = new StringBuilder();
        if (routePoints.size() > 2) {
            waypointsBuilder.append("&waypoints=");
            for (int i = 1; i < routePoints.size() - 1; i++) {
                LatLng wp = routePoints.get(i);
                waypointsBuilder.append(wp.latitude)
                        .append(",")
                        .append(wp.longitude);
                if (i < routePoints.size() - 2) {
                    waypointsBuilder.append("|");
                }
            }
        }

        String url = "https://maps.googleapis.com/maps/api/directions/json?"
                + "origin=" + origin.latitude + "," + origin.longitude
                + "&destination=" + destination.latitude + "," + destination.longitude
                + waypointsBuilder
                + "&key=" + apiKey;

        OkHttpClient client = new OkHttpClient();

        new Thread(() -> {
            try {
                Request request = new Request.Builder().url(url).build();
                Response response = client.newCall(request).execute();
                if (!response.isSuccessful()) {
                    Log.e(TAG, "Error en Directions: " + response.code());
                    response.close();
                    return;
                }

                String respStr = response.body().string();
                response.close();

                JSONObject json = new JSONObject(respStr);
                JSONArray routes = json.getJSONArray("routes");
                if (routes.length() == 0) {
                    Log.w(TAG, "Directions no devolvió rutas");
                    return;
                }

                JSONObject route0 = routes.getJSONObject(0);
                JSONObject overview = route0.getJSONObject("overview_polyline");
                String encoded = overview.getString("points");

                List<LatLng> decodedPath = PolyUtil.decode(encoded);

                // Volver al hilo principal para dibujar
                new Handler(Looper.getMainLooper()).post(() -> drawDirectionsPolyline(decodedPath));

            } catch (IOException ioe) {
                Log.e(TAG, "IO Directions", ioe);
            } catch (Exception e) {
                Log.e(TAG, "Error parseando Directions", e);
            }
        }).start();
    }

    /**
     * Dibuja la ruta real (la que viene de Directions) y vuelve a poner los marcadores numerados.
     */
    private void drawDirectionsPolyline(List<LatLng> realPath) {
        if (gMap == null || realPath == null || realPath.isEmpty()) return;

        gMap.clear();

        // Volvemos a poner los marcadores numerados según los puntos originales
        for (int i = 0; i < routePoints.size(); i++) {
            LatLng p = routePoints.get(i);
            gMap.addMarker(new MarkerOptions()
                    .position(p)
                    .icon(markerNumber(i + 1))
                    .title("Punto " + (i + 1)));
        }

        // Dibujamos la ruta real
        gMap.addPolyline(new PolylineOptions()
                .addAll(realPath)
                .width(9f)
                .color(COLOR_ROUTE_REAL)
                .geodesic(true));

        // Encuadre
        LatLngBounds.Builder b = LatLngBounds.builder();
        for (LatLng p : routePoints) b.include(p);
        int padding = (int) (getResources().getDisplayMetrics().widthPixels * 0.16f);
        gMap.moveCamera(CameraUpdateFactory.newLatLngBounds(b.build(), padding));
    }

    private void moveCameraToRoute(List<LatLng> points) {
        if (gMap == null || points == null || points.isEmpty()) return;

        if (points.size() == 1) {
            gMap.animateCamera(CameraUpdateFactory.newLatLngZoom(points.get(0), 13.5f)); // más abierto
            return;
        }

        LatLngBounds.Builder b = new LatLngBounds.Builder();
        for (LatLng p : points) b.include(p);

        // 2) Padding mayor (como el detalle-tour), reduce “detalle” percibido
        int padding = (int) (getResources().getDisplayMetrics().widthPixels * 0.16f);
        gMap.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(), padding));

        // 3) Quita tilt/bearing para evitar relieve extra
        LatLng center = new LatLng(
                (b.build().northeast.latitude + b.build().southwest.latitude) / 2d,
                (b.build().northeast.longitude + b.build().southwest.longitude) / 2d
        );
        gMap.animateCamera(CameraUpdateFactory.newCameraPosition(
                new com.google.android.gms.maps.model.CameraPosition.Builder()
                        .target(center)
                        .zoom(gMap.getCameraPosition().zoom)
                        .tilt(0)      // sin inclinación
                        .bearing(0)   // sin orientación
                        .build()
        ));
    }

    /**
     * Igual que en tu archivo de referencia: crea un círculo con número
     */
    private BitmapDescriptor markerNumber(int number) {
        float scale = getResources().getDisplayMetrics().density;
        int size = (int) (32 * scale);

        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(COLOR_BRAND);
        c.drawCircle(size / 2f, size / 2f, size / 2f, p);

        // número
        p.setColor(0xFFFFFFFF);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(14 * scale);
        Rect r = new Rect();
        String txt = String.valueOf(number);
        p.getTextBounds(txt, 0, txt.length(), r);
        float y = size / 2f - r.exactCenterY();
        c.drawText(txt, size / 2f, y, p);

        return BitmapDescriptorFactory.fromBitmap(bmp);
    }

    /**
     * Lee la API KEY que tienes en el AndroidManifest:
     * <meta-data android:name="com.google.android.geo.API_KEY" ... />
     */
    private String getMapsApiKey() {
        try {
            ApplicationInfo ai = getPackageManager()
                    .getApplicationInfo(getPackageName(), PackageManager.GET_META_DATA);
            Bundle bundle = ai.metaData;
            return bundle.getString("com.google.android.geo.API_KEY", "");
        } catch (Exception e) {
            Log.e(TAG, "No se pudo leer la API KEY del manifest", e);
            return "";
        }
    }

    // =========================================================
    // Ciclo de vida del MapView
    // =========================================================
    @Override protected void onResume() { super.onResume(); mapView.onResume(); }
    @Override protected void onPause() { super.onPause(); mapView.onPause(); }
    @Override protected void onDestroy() { super.onDestroy(); mapView.onDestroy(); }
    @Override public void onLowMemory() { super.onLowMemory(); mapView.onLowMemory(); }

    // =========================================================
    // Utils
    // =========================================================
    private void handleReservaSnapshot(QuerySnapshot snap) {
        if (snap != null && !snap.isEmpty()) {
            Long cantidad = snap.getDocuments().get(0).getLong("cantidad");
            if (cantidad != null) {
                tvPersonas.setText(String.valueOf(cantidad));
            }
        }
    }

    private void setText(TextView view, String text) {
        if (view != null) {
            view.setText(text != null && !text.isEmpty() ? text : "-");
        }
    }

    private void loadImageSafe(String url) {
        if (imgLugar != null && url != null && !url.isEmpty()) {
            Glide.with(this).load(url).centerCrop().into(imgLugar);
        }
    }

    private String formatUbicacionFromGeoPoint(GeoPoint geo) {
        if (geo == null) return "-";
        return String.format(Locale.getDefault(), "%.4f, %.4f",
                geo.getLatitude(), geo.getLongitude());
    }

    private void show(View v) { if (v != null) v.setVisibility(View.VISIBLE); }
    private void hide(View v) { if (v != null) v.setVisibility(View.GONE); }
}