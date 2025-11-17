package com.example.appventure;

import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.appventure.data.MetodosPagoRepo;
import com.example.appventure.models.MetodoPago;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

public class AddCardActivity extends AppCompatActivity {

    private TextInputEditText etCardNumber, etHolder, etExpiry, etCvv;
    private TextView tvMaskedNumber, tvCardholder, tvExp, tvBrand;
    private ImageView imgBrand;
    private MaterialButton btnSave;

    private final MetodosPagoRepo repo = new MetodosPagoRepo();

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_general_add_card); // tu XML

        MaterialToolbar tb = findViewById(R.id.toolBarAgregarTarjeta);
        tb.setNavigationOnClickListener(v -> finish());

        // Si tu layout usa <include layout="@layout/item_payment_card_preview"/>
        // y los ids son únicos, findViewById funciona directo:
        tvMaskedNumber = findViewById(R.id.tvMaskedNumber);
        tvCardholder   = findViewById(R.id.tvCardholder);
        tvExp          = findViewById(R.id.tvExp);
        tvBrand        = findViewById(R.id.tvBrand);
        imgBrand       = findViewById(R.id.imgBrand);

        etCardNumber = findViewById(R.id.etCardNumber);
        etHolder     = findViewById(R.id.etHolder);
        etExpiry     = findViewById(R.id.etExpiry);
        etCvv        = findViewById(R.id.etCvv);
        btnSave      = findViewById(R.id.btnSave);

        // Filtros
        etCardNumber.setFilters(new InputFilter[]{ new InputFilter.LengthFilter(19) }); // 16 dígitos + 3 espacios
        etExpiry.setFilters(new InputFilter[]{ new InputFilter.LengthFilter(5) });      // MM/AA
        etCvv.setFilters(new InputFilter[]{ new InputFilter.LengthFilter(4) });

        // Live preview
        etCardNumber.addTextChangedListener(maskCardWatcher);
        etHolder.addTextChangedListener(new SimpleTW(() ->
                tvCardholder.setText(textOf(etHolder).isEmpty() ? "—" : textOf(etHolder)) ));
        etExpiry.addTextChangedListener(expiryWatcher);

        // Botón siempre activo; validamos al guardar
        btnSave.setEnabled(true);
        btnSave.setOnClickListener(v -> guardar());
    }

    private void guardar() {
        String digits = textOf(etCardNumber).replaceAll("\\D", "");
        String holder = textOf(etHolder).trim();
        String exp    = textOf(etExpiry).trim();
        String cvv    = textOf(etCvv).trim();

        if (digits.length() != 16) { Toast.makeText(this, "Número inválido (16 dígitos).", Toast.LENGTH_SHORT).show(); return; }
        if (holder.isEmpty())      { Toast.makeText(this, "Ingresa el titular.", Toast.LENGTH_SHORT).show(); return; }
        if (!exp.matches("^\\d{2}/\\d{2}$")) { Toast.makeText(this, "Usa formato MM/AA.", Toast.LENGTH_SHORT).show(); return; }
        int mm = Integer.parseInt(exp.substring(0,2));
        if (mm < 1 || mm > 12) { Toast.makeText(this, "Mes inválido (01–12).", Toast.LENGTH_SHORT).show(); return; }
        if (cvv.length() < 3 || cvv.length() > 4) { Toast.makeText(this, "CVV inválido.", Toast.LENGTH_SHORT).show(); return; }

        String last4  = digits.substring(12);
        String masked = "**** **** **** " + last4;
        String brand  = detectBrand(digits);

        MetodoPago m = new MetodoPago();
        m.setHolder(holder);
        m.setExpMonth(exp.substring(0,2)); // String "MM"
        m.setExpYear(exp.substring(3,5));  // String "AA"
        m.setLast4(last4);
        m.setMasked(masked);
        m.setBrand(brand);
        m.setDefault(false);

        btnSave.setEnabled(false);
        repo.addCard(m)
                .addOnSuccessListener(r -> { Toast.makeText(this, "Tarjeta guardada", Toast.LENGTH_SHORT).show(); finish(); })
                .addOnFailureListener(e -> { btnSave.setEnabled(true); Toast.makeText(this, "Error: "+e.getMessage(), Toast.LENGTH_LONG).show(); });
    }

    // ===== Watchers para máscara y MM/AA =====

    private final TextWatcher maskCardWatcher = new SimpleTW(() -> {
        String raw = textOf(etCardNumber).replaceAll("\\D", "");
        if (raw.length() > 16) raw = raw.substring(0, 16);

        // 4 en 4 con espacios
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            if (i > 0 && i % 4 == 0) out.append(' ');
            out.append(raw.charAt(i));
        }
        String shown = textOf(etCardNumber);
        if (!shown.equals(out.toString())) {
            etCardNumber.removeTextChangedListener(this.maskCardWatcher);
            etCardNumber.setText(out.toString());
            etCardNumber.setSelection(out.length());
            etCardNumber.addTextChangedListener(this.maskCardWatcher);
        }

        // preview
        String last4 = raw.length() >= 4 ? raw.substring(raw.length() - 4) : "0000";
        tvMaskedNumber.setText("**** **** **** " + last4);
        tvBrand.setText(detectBrand(raw));
    });

    private final TextWatcher expiryWatcher = new SimpleTW(() -> {
        String raw = textOf(etExpiry).replaceAll("\\D", "");
        if (raw.length() > 4) raw = raw.substring(0, 4);
        String out;
        if (raw.length() >= 3) out = raw.substring(0,2) + "/" + raw.substring(2);
        else if (raw.length() == 2) out = raw + "/";
        else out = raw;

        String shown = textOf(etExpiry);
        if (!shown.equals(out)) {
            etExpiry.removeTextChangedListener(this.expiryWatcher);
            etExpiry.setText(out);
            etExpiry.setSelection(out.length());
            etExpiry.addTextChangedListener(this.expiryWatcher);
        }
        tvExp.setText(out.isEmpty() ? "MM/AA" : out);
    });

    private static class SimpleTW implements TextWatcher {
        private final Runnable after;
        SimpleTW(Runnable after){ this.after = after; }
        @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
        @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
        @Override public void afterTextChanged(Editable s) { if (after!=null) after.run(); }
    }

    private static String textOf(TextInputEditText et) { return et.getText()==null ? "" : et.getText().toString(); }

    private static String detectBrand(String digits) {
        if (digits == null) return "CARD";
        if (digits.startsWith("4")) return "VISA";
        if (digits.matches("^5[1-5].*")) return "MASTERCARD";
        if (digits.matches("^3[47].*")) return "AMEX";
        return "CARD";
    }
}
