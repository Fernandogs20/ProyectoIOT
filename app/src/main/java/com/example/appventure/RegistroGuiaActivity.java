package com.example.appventure;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.ProgressDialog;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.appventure.models.Usuario;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import de.hdodenhof.circleimageview.CircleImageView;

public class RegistroGuiaActivity extends AppCompatActivity {

    private CircleImageView imagePerfil;
    private MaterialButton btnSeleccionarFoto, btnRegistrarGuia;
    private TextInputEditText etNombre, etApellidos, etTipoDoc, etNumDoc, etFechaNac,
            etEmail, etPassword, etTelefono, etDomicilio, etIdiomas;
    private TextInputLayout layoutIdiomas;

    private boolean[] checkedIdiomas;
    private final String[] listaIdiomas = {
            "Español", "Inglés", "Francés", "Alemán",
            "Italiano", "Chino", "Japonés"
    };
    private final List<String> idiomasSeleccionados = new ArrayList<>();

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private FirebaseStorage storage;
    private ProgressDialog progress;

    private Uri selectedImageUri = null;
    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    selectedImageUri = uri;
                    Glide.with(this).load(uri).into(imagePerfil);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_registro_guia);

        // === Referencias UI ===
        imagePerfil = findViewById(R.id.imagePerfilGuia);
        btnSeleccionarFoto = findViewById(R.id.btnSeleccionarFotoGuia);
        btnRegistrarGuia = findViewById(R.id.btnRegistrarGuia);

        etNombre = findViewById(R.id.etNombreGuia);
        etApellidos = findViewById(R.id.etApellidosGuia);
        etTipoDoc = findViewById(R.id.etTipoDocGuia);
        etNumDoc = findViewById(R.id.etNumDocGuia);
        etFechaNac = findViewById(R.id.etFechaNacGuia);
        etEmail = findViewById(R.id.etEmailGuia);
        etPassword = findViewById(R.id.etPasswordGuia);
        etTelefono = findViewById(R.id.etTelefonoGuia);
        etDomicilio = findViewById(R.id.etDomicilioGuia);
        layoutIdiomas = findViewById(R.id.layoutIdiomasGuia);
        etIdiomas = findViewById(R.id.etIdiomasGuia);

        // === Firebase ===
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        storage = FirebaseStorage.getInstance();

        progress = new ProgressDialog(this);
        progress.setCancelable(false);

        // === Eventos ===
        btnSeleccionarFoto.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        etFechaNac.setOnClickListener(v -> showDatePicker());
        etIdiomas.setOnClickListener(v -> mostrarDialogoIdiomas());
        btnRegistrarGuia.setOnClickListener(v -> attemptRegister());

        // Inicializar arreglo booleano
        checkedIdiomas = new boolean[listaIdiomas.length];
    }

    private void showDatePicker() {
        Calendar c = Calendar.getInstance();
        DatePickerDialog dpd = new DatePickerDialog(this,
                (view, year, month, dayOfMonth) -> {
                    String fecha = String.format(Locale.getDefault(),
                            "%02d/%02d/%04d", dayOfMonth, month + 1, year);
                    etFechaNac.setText(fecha);
                },
                c.get(Calendar.YEAR),
                c.get(Calendar.MONTH),
                c.get(Calendar.DAY_OF_MONTH));
        dpd.show();
    }

    private void mostrarDialogoIdiomas() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Selecciona los idiomas que hablas");
        builder.setMultiChoiceItems(listaIdiomas, checkedIdiomas, (dialog, which, isChecked) -> {
            if (isChecked) {
                if (!idiomasSeleccionados.contains(listaIdiomas[which])) {
                    idiomasSeleccionados.add(listaIdiomas[which]);
                }
            } else {
                idiomasSeleccionados.remove(listaIdiomas[which]);
            }
        });

        builder.setPositiveButton("Aceptar", (dialog, which) -> {
            etIdiomas.setText(TextUtils.join(", ", idiomasSeleccionados));
            dialog.dismiss();
        });

        builder.setNegativeButton("Cancelar", (dialog, which) -> dialog.dismiss());
        builder.show();
    }

    private void attemptRegister() {
        String nombre = safe(etNombre);
        String apellidos = safe(etApellidos);
        String tipoDoc = safe(etTipoDoc);
        String numDoc = safe(etNumDoc);
        String fechaNac = safe(etFechaNac);
        String email = safe(etEmail);
        String pass = safe(etPassword);
        String telefono = safe(etTelefono);
        String domicilio = safe(etDomicilio);

        // Validaciones
        if (nombre.isEmpty()) { etNombre.setError("Obligatorio"); etNombre.requestFocus(); return; }
        if (apellidos.isEmpty()) { etApellidos.setError("Obligatorio"); etApellidos.requestFocus(); return; }
        if (tipoDoc.isEmpty()) { etTipoDoc.setError("Obligatorio"); etTipoDoc.requestFocus(); return; }
        if (numDoc.isEmpty()) { etNumDoc.setError("Obligatorio"); etNumDoc.requestFocus(); return; }
        if (fechaNac.isEmpty()) { etFechaNac.setError("Obligatorio"); etFechaNac.requestFocus(); return; }
        if (email.isEmpty()) { etEmail.setError("Obligatorio"); etEmail.requestFocus(); return; }
        if (pass.isEmpty()) { etPassword.setError("Obligatorio"); etPassword.requestFocus(); return; }
        if (telefono.isEmpty()) { etTelefono.setError("Obligatorio"); etTelefono.requestFocus(); return; }
        if (domicilio.isEmpty()) { etDomicilio.setError("Obligatorio"); etDomicilio.requestFocus(); return; }
        if (idiomasSeleccionados.isEmpty()) {
            Toast.makeText(this, "Selecciona al menos un idioma", Toast.LENGTH_SHORT).show();
            return;
        }

        progress.setMessage("Creando cuenta...");
        progress.show();

        mAuth.createUserWithEmailAndPassword(email, pass)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser firebaseUser = mAuth.getCurrentUser();
                    if (firebaseUser == null) {
                        progress.dismiss();
                        Toast.makeText(this, "Error creando usuario", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    String uid = firebaseUser.getUid();

                    if (selectedImageUri != null) {
                        StorageReference ref = storage.getReference().child("fotos_perfil/" + uid + ".jpg");
                        ref.putFile(selectedImageUri)
                                .continueWithTask(task -> ref.getDownloadUrl())
                                .addOnSuccessListener(uri -> guardarGuia(
                                        firebaseUser,
                                        nombre, apellidos, tipoDoc, numDoc, fechaNac,
                                        email, telefono, domicilio, uri.toString(),
                                        new ArrayList<>(idiomasSeleccionados)
                                ))
                                .addOnFailureListener(e -> {
                                    progress.dismiss();
                                    Toast.makeText(this, "Error subiendo foto: " + e.getMessage(), Toast.LENGTH_LONG).show();
                                });
                    } else {
                        guardarGuia(
                                firebaseUser,
                                nombre, apellidos, tipoDoc, numDoc, fechaNac,
                                email, telefono, domicilio, "",
                                new ArrayList<>(idiomasSeleccionados)
                        );
                    }

                })
                .addOnFailureListener(e -> {
                    progress.dismiss();
                    Toast.makeText(this, "Error en registro: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void guardarGuia(FirebaseUser firebaseUser,
                             String nombre, String apellidos, String tipoDoc, String numDoc, String fechaNac,
                             String email, String telefono, String domicilio, String fotoUrl,
                             List<String> idiomas) {

        // Envía correo de verificación
        firebaseUser.sendEmailVerification();

        // 🔹 Usamos Map para poder usar FieldValue.serverTimestamp()
        Map<String, Object> guia = new HashMap<>();
        guia.put("uid", firebaseUser.getUid());
        guia.put("nombre", nombre);
        guia.put("apellido", apellidos);
        guia.put("correo", email);
        guia.put("contacto", parseLongOrNull(telefono));
        guia.put("domicilio", domicilio);
        guia.put("estado", "activo");
        guia.put("foto", fotoUrl);
        guia.put("rol", "guia");
        guia.put("tipoDocumento", tipoDoc);
        guia.put("numeroDocumento", parseLongOrNull(numDoc));
        guia.put("tours", new ArrayList<>());           // lista vacía
        guia.put("fechaNacimiento", fechaNac);          // string (puedes cambiar a Timestamp si luego parseas)
        guia.put("idiomas", idiomas);                   // lista de idiomas
        guia.put("estadoVerificacion", "pendiente");    // guía aún no aprobada
        guia.put("creadoEn", FieldValue.serverTimestamp()); // ✅ timestamp de servidor
        guia.put("fechaRegistro", fechaActualLegible());    // string bonito para mostrar

        db.collection("usuarios").document(firebaseUser.getUid())
                .set(guia)
                .addOnSuccessListener(aVoid -> {
                    progress.dismiss();
                    new AlertDialog.Builder(this)
                            .setTitle("Solicitud enviada")
                            .setMessage("Tu cuenta fue creada correctamente y está pendiente de aprobación por el SuperAdmin.")
                            .setPositiveButton("Entendido", (d, w) -> {
                                d.dismiss();
                                finish();
                            })
                            .setCancelable(false)
                            .show();
                })
                .addOnFailureListener(e -> {
                    progress.dismiss();
                    Toast.makeText(this, "Error guardando datos: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private static Long parseLongOrNull(String s) {
        try { return Long.parseLong(s); }
        catch (Exception e) { return null; }
    }

    @NonNull
    private static String safe(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }

    private String fechaActualLegible() {
        Locale esPE = new Locale("es", "PE");
        SimpleDateFormat sdf = new SimpleDateFormat("d 'de' MMMM 'de' yyyy, hh:mm a", esPE);
        sdf.setTimeZone(TimeZone.getTimeZone("America/Lima"));
        return sdf.format(new Date());
    }
}
