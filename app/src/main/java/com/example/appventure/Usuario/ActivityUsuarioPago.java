package com.example.appventure.Usuario;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.CenterCrop;
import com.bumptech.glide.request.RequestOptions;
import com.example.appventure.R;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ActivityUsuarioPago extends AppCompatActivity {

    private static final String TAG = "ActivityUsuarioPago";

    // Toolbar
    private MaterialToolbar toolbar;
    private TextView tvToolbarTitle;

    // Header
    private ImageView imgLugar;
    private TextView tvTituloTour;
    private TextView tvUbicacion;

    // Rating pill
    private LinearLayout ratingPill;
    private ImageView ivStar;
    private TextView tvRatingNumber;

    // Precio / fecha / cantidad
    private TextView tvMoneda, tvUnidad, tvFecha;
    private MaterialButton btnMenos, btnMas;
    private TextView tvCantidad;

    // Adicionales UI
    private MaterialButton btnElegirAdicionales;
    private LinearLayout containerAdicionalesSeleccionados; // chips
    private TextView tvSubtotalAdicionalesLabel, tvSubtotalAdicionales;

    // Empresa / contacto
    private TextView tvEmpresa, tvTelefono;

    // Totales
    private TextView tvTotalLabel, tvTotal, tvCuota, tvPrecioFinal;

    // CTA
    private MaterialButton btnPagar;

    // --------- Extras recibidos ---------
    private String tourId;
    private String tourTitulo;
    private double tourPrecio = 0.0;
    private String regionText;
    private String heroUrl;
    private ArrayList<LatLng> routePoints;
    private long fechaInicioMillis = 0L;
    private double calificacion = 0.0;

    // Adicionales
    private ArrayList<String> adicionalesRaw;         // como llega del Intent
    private final ArrayList<Adicional> adicionales = new ArrayList<>(); // parseados
    private final Set<Integer> seleccionados = new LinkedHashSet<>();   // índices seleccionados
    private double extrasSubtotalPorPersona = 0.0;    // suma de precios unitarios seleccionados

    // Otros
    private final NumberFormat nfPen = NumberFormat.getCurrencyInstance(new Locale("es", "PE"));
    private final SimpleDateFormat sdfFecha = new SimpleDateFormat("dd/MM/yyyy", new Locale("es", "PE"));
    private int cantidad = 1;
    private double cuotaFija = 5.00; // ajústalo si cambia tu comisión
    private String metodoPago = "Seleccionar método de pago"; // única opción para el bottomsheet de pago

    // ---------- Ciclo de vida ----------
    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_usuario_pago);

        sdfFecha.setTimeZone(TimeZone.getTimeZone("America/Lima"));

        bindViews();
        setupToolbar();
        readExtras();
        parseAdicionales();
        bindDataToViews();
        setupPaymentBottomSheetResult();
        setupInteractions();
        updateTotales();
        getSupportFragmentManager().setFragmentResultListener(
                "reservarPaquete", this, (requestKey, bundle) -> reservarPaquete());
    }

    private void reservarPaquete() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Toast.makeText(this, "Inicia sesión", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(tourId)) {
            Toast.makeText(this, "Tour inválido", Toast.LENGTH_SHORT).show();
            return;
        }

        final int cantidad = Math.max(1, this.cantidad);
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        DocumentReference tourRef = db.collection("tour").document(tourId);
        DocumentReference userRef = db.collection("usuarios").document(user.getUid());
        DocumentReference reservaRef = tourRef.collection("reservas").document(user.getUid());

        // --- 1) Pre-check rápido de capacidad ---
        tourRef.get(com.google.firebase.firestore.Source.SERVER)
                .addOnSuccessListener(snap -> {
                    Long capActL = snap.getLong("capacidadActual");
                    Long capMaxL = snap.getLong("capacidadMaxima");
                    long capAct = capActL == null ? 0L : capActL;
                    long capMax = capMaxL == null ? 0L : capMaxL;
                    long restante = Math.max(0, capMax - capAct);

                    if (cantidad > restante) {
                        String msg = (restante == 0)
                                ? "No hay cupos disponibles para este tour."
                                : "La reserva supera la capacidad. Máximo permitido: " + restante + " persona(s).";
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                        return;
                    }

                    // --- 2) Transacción para crear reserva ---
                    db.runTransaction(tr -> {
                        DocumentSnapshot s = tr.get(tourRef);
                        long ca = s.getLong("capacidadActual") == null ? 0L : s.getLong("capacidadActual");
                        long cm = s.getLong("capacidadMaxima") == null ? 0L : s.getLong("capacidadMaxima");
                        long rest = Math.max(0, cm - ca);
                        if (cantidad > rest) {
                            throw new FirebaseFirestoreException(
                                    rest == 0 ? "No hay cupos disponibles para este tour."
                                            : "La reserva supera la capacidad. Máximo permitido: " + rest + " persona(s).",
                                    FirebaseFirestoreException.Code.ABORTED
                            );
                        }

                        Map<String, Object> data = new HashMap<>();
                        data.put("cliente", userRef);
                        data.put("clienteUid", user.getUid());
                        data.put("cantidad", cantidad);
                        data.put("checkedIn", false);
                        data.put("checkedOut", false);
                        data.put("estado", "confirmada");
                        data.put("createdAt", FieldValue.serverTimestamp());
                        data.put("updatedAt", FieldValue.serverTimestamp());
                        tr.set(reservaRef, data);

                        tr.update(tourRef, "capacidadActual", FieldValue.increment(cantidad));
                        return null;
                    }).addOnSuccessListener(v -> {
                        // --- 3) Post-proceso fuera de la transacción ---
                        userRef.update("tours", FieldValue.arrayUnion(tourRef));
                        Toast.makeText(this, "¡Reserva registrada!", Toast.LENGTH_SHORT).show();

                        // --- 4) Registrar log en Firestore ---
                        registrarLogReserva(db, userRef, tourRef, cantidad);

                    }).addOnFailureListener(e -> {
                        Toast.makeText(this, e.getMessage() == null ? "No se pudo reservar" : e.getMessage(), Toast.LENGTH_LONG).show();
                        Log.e("Reserva", "Fallo", e);
                    });

                }).addOnFailureListener(e -> {
                    Toast.makeText(this, "Error al validar cupos: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void registrarLogReserva(FirebaseFirestore db, DocumentReference userRef, DocumentReference tourRef, int cantidad) {
        // Leer correo del usuario y título del tour
        userRef.get().addOnSuccessListener(userSnap -> {
            String correo = userSnap.getString("correo");

            tourRef.get().addOnSuccessListener(tourSnap -> {
                String tituloTour = tourSnap.getString("titulo");
                String descripcion = "Reserva creada para el tour " + tituloTour + " - " + cantidad + " persona(s)";

                // --- Generar logId automático ---
                DocumentReference counterRef = db.collection("counters").document("INFO");
                db.runTransaction(tr -> {
                            DocumentSnapshot cSnap = tr.get(counterRef);
                            long next = (cSnap.exists() && cSnap.getLong("nextSeq") != null) ? cSnap.getLong("nextSeq") : 1;
                            String logId = "LOG_INFO_" + String.format(Locale.getDefault(), "%06d", next);

                            Map<String, Object> logData = new HashMap<>();
                            logData.put("logId", logId);
                            logData.put("timestamp", FieldValue.serverTimestamp());
                            logData.put("nombre", "Reserva creada");
                            logData.put("descripcion", descripcion);
                            logData.put("usuario", correo != null ? correo : "desconocido");
                            logData.put("categoria", "INFO");
                            logData.put("estadoSistema", "OK");

                            tr.set(db.collection("logs").document(), logData);
                            tr.set(counterRef, Map.of("nextSeq", next + 1), SetOptions.merge());
                            return null;
                        }).addOnSuccessListener(v -> Log.i("Logs", "Log de reserva registrado"))
                        .addOnFailureListener(e -> Log.w("Logs", "No se pudo registrar log", e));

            }).addOnFailureListener(e -> Log.w("Logs", "No se pudo leer el tour", e));
        }).addOnFailureListener(e -> Log.w("Logs", "No se pudo leer el usuario", e));
    }







    // ---------- Bind ----------
    private void bindViews() {
        toolbar        = findViewById(R.id.toolbar);
        tvToolbarTitle = findViewById(R.id.tvToolbarTitle);

        imgLugar     = findViewById(R.id.imgLugar);
        tvTituloTour = findViewById(R.id.tvTituloTour);
        tvUbicacion  = findViewById(R.id.tvUbicacion);

        ratingPill     = findViewById(R.id.ratingPill);
        ivStar         = findViewById(R.id.tvCalificacion);
        tvRatingNumber = findRatingNumberTextView(ratingPill);

        tvMoneda   = findViewById(R.id.tvMoneda);
        tvUnidad   = findViewById(R.id.tvUnidad);
        tvFecha    = findViewById(R.id.tvFecha);
        btnMenos   = findViewById(R.id.btnMenos);
        btnMas     = findViewById(R.id.btnMas);
        tvCantidad = findViewById(R.id.tvCantidad);

        btnElegirAdicionales = findViewById(R.id.btnElegirAdicionales);
        containerAdicionalesSeleccionados = findViewById(R.id.containerAdicionalesSeleccionados);
        tvSubtotalAdicionalesLabel = findViewById(R.id.tvSubtotalAdicionalesLabel);
        tvSubtotalAdicionales      = findViewById(R.id.tvSubtotalAdicionales);

        tvEmpresa  = findViewById(R.id.tvEmpresa);
        tvTelefono = findViewById(R.id.tvTelefono);

        tvTotalLabel  = findViewById(R.id.tvTotalLabel);
        tvTotal       = findViewById(R.id.tvTotal);
        tvCuota       = findViewById(R.id.tvCuota);
        tvPrecioFinal = findViewById(R.id.tvPrecioFinal);

        btnPagar = findViewById(R.id.btnPagar);
    }

    private TextView findRatingNumberTextView(@Nullable ViewGroup container) {
        if (container == null) return null;
        for (int i = 0; i < container.getChildCount(); i++) {
            View v = container.getChildAt(i);
            if (v instanceof TextView) return (TextView) v;
        }
        return null;
    }

    private void setupToolbar() {
        toolbar.setNavigationOnClickListener(v -> finish());
        tvToolbarTitle.setText("Pago");
    }

    // ---------- Extras ----------
    private void readExtras() {
        Intent i = getIntent();
        if (i == null) return;

        tourId      = i.getStringExtra("tourId");
        tourTitulo  = i.getStringExtra("tourTitulo");
        tourPrecio  = i.getDoubleExtra("tourPrecio", 0.0);
        regionText  = i.getStringExtra("region");
        heroUrl     = i.getStringExtra("fotoPortada");
        routePoints = i.getParcelableArrayListExtra("routePoints");

        fechaInicioMillis = i.getLongExtra("fechaInicio", 0L);
        calificacion      = i.getDoubleExtra("calificacion", 0.0);

        adicionalesRaw    = i.getStringArrayListExtra("adicionales");
    }

    // ---------- UI ----------
    private void bindDataToViews() {
        if (!TextUtils.isEmpty(tourTitulo)) tvTituloTour.setText(tourTitulo);
        if (!TextUtils.isEmpty(regionText)) tvUbicacion.setText(regionText);

        if (!TextUtils.isEmpty(heroUrl)) {
            try {
                Glide.with(this)
                        .load(heroUrl)
                        .apply(new RequestOptions().transform(new CenterCrop()))
                        .into(imgLugar);
            } catch (Exception e) {
                Log.w(TAG, "No se pudo cargar fotoPortada: " + e.getMessage());
            }
        }

        tvMoneda.setText(nfPen.format(tourPrecio));
        tvUnidad.setText(" /persona");

        if (tvRatingNumber != null) {
            tvRatingNumber.setText(String.format(Locale.getDefault(), " %.1f", calificacion));
        }
        if (ivStar != null) {
            ivStar.setContentDescription(String.format(Locale.getDefault(), "Calificación %.1f estrellas", calificacion));
        }

        if (fechaInicioMillis > 0L) {
            tvFecha.setText(sdfFecha.format(new Date(fechaInicioMillis)));
        } else {
            tvFecha.setText("—");
        }

        // Empresa/Contacto placeholders
        if (tvEmpresa != null)  tvEmpresa.setText("–");
        if (tvTelefono != null) tvTelefono.setText("–");

        // Intentar completar empresa/telefono desde Firestore si tenemos tourId
        if (!TextUtils.isEmpty(tourId)) {
            cargarEmpresaYContactoDesdeTour(tourId);
        }

        tvCantidad.setText(String.valueOf(cantidad));

        // Etiqueta de adicionales (el usuario la dejó como "Adicionales")
        if (tvSubtotalAdicionalesLabel != null) tvSubtotalAdicionalesLabel.setText("Adicionales");
        tvSubtotalAdicionales.setText(nfPen.format(0));
        refreshAdicionalesChips();
    }

    // ---------- Interacciones ----------
    private void setupPaymentBottomSheetResult() {
        // Reutiliza tu listener si tu bottomsheet de pago usa Fragment Result API
        getSupportFragmentManager().setFragmentResultListener(
                "metodoPagoResult", this, (requestKey, bundle) -> {
                    String metodo = bundle.getString("metodo", "Añadir tarjeta");
                    metodoPago = metodo;
                    btnPagar.setText(metodoPago);
                }
        );
    }

    private void setupInteractions() {
        btnMas.setOnClickListener(v -> {
            if (cantidad < 99) {
                cantidad++;
                tvCantidad.setText(String.valueOf(cantidad));
                updateTotales();
            }
        });

        btnMenos.setOnClickListener(v -> {
            if (cantidad > 1) {
                cantidad--;
                tvCantidad.setText(String.valueOf(cantidad));
                updateTotales();
            }
        });

        btnElegirAdicionales.setOnClickListener(v -> openAdicionalesBottomSheet());

        btnPagar.setText(metodoPago);
        btnPagar.setOnClickListener(v -> {
            try {
                // Tu flow original: bottomsheet de método de pago (solo "Añadir tarjeta")
                PagoTourBottomSheet bottomSheet  = PagoTourBottomSheet.newInstance(tourId);
                bottomSheet.show(getSupportFragmentManager(), "PagoTourBottomSheet");
            } catch (Exception e) {
                Toast.makeText(this, "No pude abrir el selector de método de pago.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    // ---------- Adicionales: parse, sheet, chips, totales ----------
    private void parseAdicionales() {
        adicionales.clear();
        if (adicionalesRaw == null || adicionalesRaw.isEmpty()) {
            btnElegirAdicionales.setEnabled(false);
            return;
        }
        for (String raw : adicionalesRaw) {
            adicionales.add(AdicionalParser.parse(raw));
        }
        btnElegirAdicionales.setEnabled(true);
    }

    private void openAdicionalesBottomSheet() {
        if (adicionales.isEmpty()) {
            Toast.makeText(this, "No hay adicionales disponibles.", Toast.LENGTH_SHORT).show();
            return;
        }

        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View root = getLayoutInflater().inflate(R.layout.bottomsheet_usuario_adicionales, null);

        // 1) Usa el contenedor de la lista del XML
        LinearLayout list = root.findViewById(R.id.listAdicionales);
        // (Opcional) título si existe en tu XML
        TextView tvwTitle = root.findViewById(R.id.tvwTitle);
        if (tvwTitle != null) {
            tvwTitle.setText("Elige adicionales");
        }

        // 2) Pinta las filas con checkbox dentro de 'list'
        for (int idx = 0; idx < adicionales.size(); idx++) {
            final int position = idx;
            Adicional ad = adicionales.get(idx);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(8), 0, dp(8));
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);

            CheckBox cb = new CheckBox(this);
            cb.setChecked(seleccionados.contains(position));
            row.addView(cb);

            TextView tv = new TextView(this);
            tv.setText(ad.nombre + (ad.precioUnit != null ? ("  " + formatMoney(ad.precioUnit)) : ""));
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tv.setPadding(dp(8), 0, 0, 0);
            row.addView(tv);

            cb.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) seleccionados.add(position); else seleccionados.remove(position);
            });
            row.setOnClickListener(v -> cb.setChecked(!cb.isChecked()));

            list.addView(row); // <<< AQUÍ va en la lista, no en 'root'
        }

        // 3) Botones de acción del XML
        MaterialButton btnAplicar  = root.findViewById(R.id.btnAplicar);
        MaterialButton btnCancelar = root.findViewById(R.id.btnCancelar);

        if (btnAplicar != null) {
            btnAplicar.setOnClickListener(v -> {
                dialog.dismiss();
                recalcExtrasAndRefresh();
            });
        }
        if (btnCancelar != null) {
            btnCancelar.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.setContentView(root);
        dialog.show();
    }

    private void recalcExtrasAndRefresh() {
        extrasSubtotalPorPersona = 0.0;
        for (Integer idx : seleccionados) {
            if (idx >= 0 && idx < adicionales.size()) {
                Adicional ad = adicionales.get(idx);
                if (ad.precioUnit != null) extrasSubtotalPorPersona += ad.precioUnit;
            }
        }
        refreshAdicionalesChips();
        updateTotales();
    }

    private void refreshAdicionalesChips() {
        containerAdicionalesSeleccionados.removeAllViews();
        if (seleccionados.isEmpty()) return;

        for (Integer idx : seleccionados) {
            if (idx < 0 || idx >= adicionales.size()) continue;
            Adicional ad = adicionales.get(idx);
            containerAdicionalesSeleccionados.addView(makeChip(this, ad.nombre));
        }
    }

    private View makeChip(Context ctx, String text) {
        TextView chip = new TextView(ctx);
        chip.setText(text);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        chip.setPadding(dp(10), dp(6), dp(10), dp(6));
        chip.setBackgroundResource(R.drawable.bg_chip_adicional); // crea un rounded con #EEF2F6, radios 16dp
        chip.setTextColor(0xFF0F172A);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(6);
        lp.bottomMargin = dp(6);
        chip.setLayoutParams(lp);
        return chip;
    }

    // ---------- Totales ----------
    private void updateTotales() {
        // Etiquetas
        tvTotalLabel.setText("Total (" + cantidad + (cantidad == 1 ? " persona)" : " personas)"));
        if (tvSubtotalAdicionalesLabel != null) tvSubtotalAdicionalesLabel.setText("Adicionales");

        // Cálculos
        double totalBase = tourPrecio * cantidad;
        double extrasSubtotal = extrasSubtotalPorPersona * cantidad;
        double precioFinal = totalBase + extrasSubtotal + cuotaFija;

        // Render
        tvTotal.setText(nfPen.format(totalBase));
        tvSubtotalAdicionales.setText(nfPen.format(extrasSubtotal));
        tvCuota.setText(nfPen.format(cuotaFija));
        tvPrecioFinal.setText(nfPen.format(precioFinal));
    }

    // ---------- Firestore: empresa/contacto robusto ----------
    private void cargarEmpresaYContactoDesdeTour(@NonNull String tourId) {
        FirebaseFirestore.getInstance()
                .collection("tour")
                .document(tourId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc == null || !doc.exists()) return;

                    Object empresaField = doc.get("empresa");
                    String empresaStr = null;
                    DocumentReference empresaRef = null;

                    if (empresaField instanceof String) {
                        empresaStr = ((String) empresaField).trim();
                    } else if (empresaField instanceof DocumentReference) {
                        empresaRef = (DocumentReference) empresaField;
                    } else if (empresaField instanceof java.util.Map) {
                        Object nombre = ((java.util.Map<?, ?>) empresaField).get("nombre");

                        if (nombre instanceof String) empresaStr = ((String) nombre).trim();
                    }

                    if (isEmpty(empresaStr)) {
                        empresaStr = firstNonEmpty(
                                safeString(doc.get("nombreEmpresa")),
                                safeString(doc.get("razonSocial"))
                        );
                    }
                    if (!isEmpty(empresaStr) && "–".contentEquals(tvEmpresa.getText())) {
                        tvEmpresa.setText(empresaStr);
                    }

                    String telTour = firstNonEmpty(
                            safeString(doc.get("telefono")),
                            safeString(doc.get("phone")),
                            safeString(doc.get("celular")),
                            safeString(doc.get("contacto"))
                    );
                    if (!isEmpty(telTour) && "–".contentEquals(tvTelefono.getText())) {
                        tvTelefono.setText(telTour);
                    }

                    if (empresaRef == null) {
                        Object refAlt = doc.get("empresaRef");
                        if (refAlt instanceof DocumentReference) {
                            empresaRef = (DocumentReference) refAlt;
                        }
                    }

                    if (empresaRef != null) {
                        empresaRef.get().addOnSuccessListener(empDoc -> {
                            if (empDoc != null && empDoc.exists()) {
                                String nombre = firstNonEmpty(
                                        safeString(empDoc.get("nombreEmpresa")),
                                        safeString(empDoc.get("razonSocial")),
                                        safeString(empDoc.get("displayName"))
                                );
                                if (!isEmpty(nombre) && "–".contentEquals(tvEmpresa.getText())) {
                                    tvEmpresa.setText(nombre);
                                }

                                String phone = firstNonEmpty(
                                        safeString(empDoc.get("telefono")),
                                        safeString(empDoc.get("phone")),
                                        safeString(empDoc.get("celular")),
                                        safeString(empDoc.get("contacto"))
                                );
                                if (!isEmpty(phone) && "–".contentEquals(tvTelefono.getText())) {
                                    tvTelefono.setText(phone);
                                }
                            }
                        });
                    }
                })
                .addOnFailureListener(err -> Log.w(TAG, "No se pudo leer empresa/contacto: ", err));
    }

    // ---------- Utils ----------
    private String formatMoney(double value) {
        try {
            return nfPen.format(value);
        } catch (Exception e) {
            return "S/." + String.format(Locale.getDefault(), "%.2f", value);
        }
    }

    private int dp(int v) {
        return (int) (getResources().getDisplayMetrics().density * v + 0.5f);
    }

    private boolean isEmpty(@Nullable String s) {
        return s == null || s.trim().isEmpty() || "null".equalsIgnoreCase(s.trim());
    }

    @Nullable
    private String safeString(@Nullable Object o) {
        return (o instanceof String) ? ((String) o).trim() : null;
    }

    @Nullable
    private String firstNonEmpty(@Nullable String... vals) {
        if (vals == null) return null;
        for (String v : vals) {
            if (!isEmpty(v)) return v;
        }
        return null;
    }

    // ======= Modelo interno para adicionales =======
    private static class Adicional {
        final String nombre;
        final Double precioUnit; // por persona; puede ser null si no se detectó
        final String moneda;     // "PEN", "USD" o null

        Adicional(String nombre, Double precioUnit, String moneda) {
            this.nombre = nombre;
            this.precioUnit = precioUnit;
            this.moneda = moneda;
        }
    }

    // ======= Parser de adicionales =======
    private static final class AdicionalParser {
        private static final Pattern PATTERN = Pattern.compile(
                "(?i)^\\s*(.*?)\\s*(?:[-:–]\\s*)?" +        // 1 nombre
                        "(?:\\s*(S/?\\.?|\\$|USD)\\s*)?" +          // 2 moneda pre
                        "([0-9]+(?:[.,][0-9]{1,2})?)\\s*" +         // 3 monto
                        "(?:\\s*(USD))?\\s*" +                      // 4 moneda post
                        "(?:\\s*/\\s*persona|\\s*por\\s*persona)?\\s*$"
        );

        static Adicional parse(String raw) {
            if (raw == null) return new Adicional("", null, null);
            String s = raw.trim();
            Matcher m = PATTERN.matcher(s);
            if (!m.find()) {
                return new Adicional(s, null, null);
            }
            String nombre = safe(m.group(1)).trim();
            String curPre = safe(m.group(2)).toUpperCase(Locale.ROOT);
            String monto  = safe(m.group(3)).replace(',', '.').trim();
            String curPos = safe(m.group(4)).toUpperCase(Locale.ROOT);

            String moneda = null;
            String cur = !curPre.isEmpty() ? curPre : curPos;
            if ("$".equals(cur) || "USD".equals(cur)) moneda = "USD";
            else if (cur.startsWith("S")) moneda = "PEN";

            Double precio = null;
            try { precio = Double.parseDouble(monto); } catch (Exception ignored) {}

            if (nombre.isEmpty()) nombre = s;
            return new Adicional(nombre, precio, moneda);
        }

        private static String safe(String x) { return x == null ? "" : x; }
    }
}
