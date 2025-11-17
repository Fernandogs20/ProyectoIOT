package com.example.appventure.Usuario;

import android.app.Dialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.appventure.AddCardActivity;
import com.example.appventure.R;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.radiobutton.MaterialRadioButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

public class PagoTourBottomSheet extends BottomSheetDialogFragment {

    private LinearLayout containerMetodos;

    private LinearLayout rowVisa;
    private RadioButton rbVisa;
    private MaterialButton btnConfirmar;
    private RadioButton lastChecked = null;

    private String idTour; // se recibe desde el ActivityUsuarioPago

    public PagoTourBottomSheet() {
        // Constructor vacío requerido
    }

    public static PagoTourBottomSheet newInstance(String idTour) {
        PagoTourBottomSheet fragment = new PagoTourBottomSheet();
        Bundle args = new Bundle();
        args.putString("idTour", idTour);
        fragment.setArguments(args);
        return fragment;
    }

    private final ActivityResultLauncher<Intent> addCardLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                // Si se añadió o editó un método, recargamos
                cargarMetodosPago();
            });

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        containerMetodos = view.findViewById(R.id.containerMetodos);
        rowVisa          = view.findViewById(R.id.rowVisa);
        rbVisa           = view.findViewById(R.id.rbVisa);

        cargarMetodosPago(); // pinta dinámico; si no hay, deja el fallback

        view.findViewById(R.id.btnConfirmar).setOnClickListener(v -> {
            // NO enviamos método de pago; solo disparamos el resultado como antes
            reservarPaquete();
        });

        view.findViewById(R.id.rowAddCard).setOnClickListener(v -> {
            // Abre tu actividad/pantalla actual para registrar tarjeta
            Intent i = new Intent(requireContext(), AddCardActivity.class); // usa el nombre real
            addCardLauncher.launch(i);
        });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.bottomsheet_usuario_pago_tour, container, false);

        // Referencias UI
        rowVisa = view.findViewById(R.id.rowVisa);
        rbVisa = view.findViewById(R.id.rbVisa);
        btnConfirmar = view.findViewById(R.id.btnConfirmar);

        // Recuperar idTour del Bundle
        if (getArguments() != null) {
            idTour = getArguments().getString("idTour");
        }

        // Seleccionar método de pago (solo visual)
        rowVisa.setOnClickListener(v -> rbVisa.setChecked(true));

        // Acción de reservar paquete
        btnConfirmar.setOnClickListener(v -> reservarPaquete());

        return view;
    }

    void reservarPaquete() {
        if (idTour == null || idTour.isEmpty()) {
            Toast.makeText(getContext(), "Error: ID del tour no encontrado", Toast.LENGTH_SHORT).show();
            return;
        }
        // Notifica al Activity que debe reservar en Firestore
        Bundle result = new Bundle();
        result.putString("idTour", idTour); // por si el Activity lo quiere usar
        getParentFragmentManager().setFragmentResult("reservarPaquete", result);

        // Cierra el BottomSheet
        dismiss();
    }

    private void cargarMetodosPago() {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() == null) { // sin login: usa fallback
            mostrarFallback();
            return;
        }

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String uid = auth.getCurrentUser().getUid();

        db.collection("usuarios").document(uid)
                .collection("metodosPago")
                .get()
                .addOnSuccessListener(snap -> {
                    if (snap.isEmpty()) {
                        mostrarFallback();
                        return;
                    }

                    // hay métodos: ocultamos el hardcode y dibujamos filas
                    rowVisa.setVisibility(View.GONE);
                    containerMetodos.removeAllViews();
                    lastChecked = null;

                    // preseleccionar el primero o el isDefault=true
                    String defaultId = null;

                    for (QueryDocumentSnapshot doc : snap) {
                        if (Boolean.TRUE.equals(doc.getBoolean("isDefault")) && defaultId == null) {
                            defaultId = doc.getId();
                        }
                        View row = crearFilaMetodo(doc, containerMetodos);
                        containerMetodos.addView(row);
                    }

                    // marcar seleccionado
                    if (defaultId != null) {
                        marcarPorTag(defaultId);
                    } else if (containerMetodos.getChildCount() > 0) {
                        View first = containerMetodos.getChildAt(0);
                        RadioButton rb = first.findViewById(android.R.id.checkbox);
                        if (rb != null) rb.performClick();
                    }
                })
                .addOnFailureListener(e -> mostrarFallback());
    }

    private void mostrarFallback() {
        rowVisa.setVisibility(View.VISIBLE);
        // opcional: podrías desmarcar lastChecked si lo deseas
        lastChecked = null;
    }

    /** crea una fila (icono + texto + radio) a partir del doc */
    private View crearFilaMetodo(QueryDocumentSnapshot doc, ViewGroup parent) {
        // contenedor horizontal
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        int pad = dp(12);
        row.setPadding(pad, pad, pad, pad);
        // si tienes un fondo para la fila, ponlo aquí (opcional)
        // row.setBackgroundResource(R.drawable.bg_radio_row);

        // icono según brand
        ImageView icon = new ImageView(requireContext());
        LinearLayout.LayoutParams lpIcon = new LinearLayout.LayoutParams(dp(28), dp(28));
        icon.setLayoutParams(lpIcon);
        icon.setImageResource(resolveBrandIcon(safe(doc.getString("brand"))));

        // texto (brand + masked/last4 + holder opcional)
        TextView tv = new TextView(requireContext());
        LinearLayout.LayoutParams lpText = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tv.setLayoutParams(lpText);
        tv.setTextSize(16);
        tv.setPadding(dp(12), 0, 0, 0);

        String brand  = formatBrand(safe(doc.getString("brand")));        // “Visa” / “Mastercard”
        String masked = safe(doc.getString("masked"));                    // "**** **** **** 4444"
        String last4  = safe(doc.getString("last4"));
        String holder = safe(doc.getString("holder"));                    // "Bruno Camarena"

        String numberPart = !masked.isEmpty() ? masked : (!last4.isEmpty() ? "•••• " + last4 : "");
        String label = numberPart.isEmpty() ? brand : brand + " (" + numberPart + ")";
        if (!holder.isEmpty()) label = label + "  •  " + holder;
        tv.setText(label);

        // radio (selección visual)
        RadioButton rb = new RadioButton(requireContext());
        rb.setId(android.R.id.checkbox);               // id fijo para localizarlo
        rb.setTag(doc.getId());                        // para preseleccionar por isDefault
        rb.setOnClickListener(v -> {
            if (lastChecked != null && lastChecked != rb) lastChecked.setChecked(false);
            lastChecked = rb;
        });

        // clic en toda la fila también selecciona el radio
        row.setOnClickListener(v -> rb.performClick());

        // ensamblar
        row.addView(icon);
        row.addView(tv);
        row.addView(rb);

        // guardamos el id del método en el tag de la fila (por si quieres usarlo luego)
        row.setTag(doc.getId());
        return row;
    }

    private void marcarPorTag(String metodoId) {
        for (int i = 0; i < containerMetodos.getChildCount(); i++) {
            View r = containerMetodos.getChildAt(i);
            if (metodoId.equals(r.getTag())) {
                RadioButton rb = r.findViewById(android.R.id.checkbox);
                if (rb != null) rb.performClick();
                break;
            }
        }
    }

    private int resolveBrandIcon(String brandRaw) {
        String b = brandRaw == null ? "" : brandRaw.trim().toLowerCase();
        if (b.contains("visa"))        return R.drawable.visa_logo;
        if (b.contains("mastercard"))  return R.drawable.mastercard_logo;
        // fallback genérico (si no tienes, usa visa)
        return R.drawable.visa_logo;
    }

    private String formatBrand(String brandRaw) {
        String b = safe(brandRaw);
        if (b.isEmpty()) return "Tarjeta";
        String lower = b.toLowerCase();
        if (lower.contains("visa"))        return "Visa";
        if (lower.contains("mastercard"))  return "Mastercard";
        return b.substring(0,1).toUpperCase() + b.substring(1).toLowerCase();
    }

    private String safe(String s) { return s == null ? "" : s.trim(); }
    private int dp(int v) { float d = getResources().getDisplayMetrics().density; return (int) (v * d + 0.5f); }


}