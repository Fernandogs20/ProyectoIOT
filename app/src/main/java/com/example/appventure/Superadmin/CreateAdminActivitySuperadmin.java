package com.example.appventure.Superadmin;

import android.app.ProgressDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.appventure.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.Date;

public class CreateAdminActivitySuperadmin extends AppCompatActivity {

    private ImageButton buttonBack;
    private TextInputEditText editNombreEmpresa;
    private TextInputEditText editRuc;
    private TextInputEditText editEmail;
    private TextInputEditText editTelefono;
    private TextInputEditText editDireccion;
    private AutoCompleteTextView autoCompleteRegion;
    private TextInputEditText editDescripcion;
    private AutoCompleteTextView autoCompleteEspecialidad;

    private MaterialButton buttonSave;
    private MaterialButton buttonCancel;

    private FirebaseFirestore db;
    private FirebaseAuth primaryAuth;
    private FirebaseAuth secondaryAuth;
    private ProgressDialog progressDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_admin_superadmin);

        initViews();
        initFirebase();
        setupDropdowns();
        setupClickListeners();
    }

    private void initViews() {
        buttonBack = findViewById(R.id.buttonBack);
        editNombreEmpresa = findViewById(R.id.editNombreEmpresa);
        editRuc = findViewById(R.id.editRuc);
        editEmail = findViewById(R.id.editEmail);
        editTelefono = findViewById(R.id.editTelefono);
        editDireccion = findViewById(R.id.editDireccion);
        autoCompleteRegion = findViewById(R.id.autoCompleteRegion);
        editDescripcion = findViewById(R.id.editDescripcion);
        autoCompleteEspecialidad = findViewById(R.id.autoCompleteEspecialidad);

        buttonSave = findViewById(R.id.buttonSave);
        buttonCancel = findViewById(R.id.buttonCancel);

        progressDialog = new ProgressDialog(this);
        progressDialog.setCancelable(false);
        progressDialog.setMessage("Registrando empresa...");
    }

    private void initFirebase() {
        db = FirebaseFirestore.getInstance();
        primaryAuth = FirebaseAuth.getInstance();

        // 🔹 Creamos un Auth secundario para no cerrar la sesión del SuperAdmin
        FirebaseApp defaultApp = FirebaseApp.getInstance();
        try {
            FirebaseApp secondaryApp = FirebaseApp.getInstance("secondary");
            secondaryAuth = FirebaseAuth.getInstance(secondaryApp);
        } catch (IllegalStateException e) {
            FirebaseOptions options = defaultApp.getOptions();
            FirebaseApp secondaryApp = FirebaseApp.initializeApp(this, options, "secondary");
            secondaryAuth = FirebaseAuth.getInstance(secondaryApp);
        }
    }

    private void setupDropdowns() {
        // Regiones del Perú
        String[] regiones = {
                "Lima", "Cusco", "Arequipa", "La Libertad", "Piura", "Lambayeque",
                "Cajamarca", "Junín", "Ica", "Huancavelica", "Ancash", "Ayacucho",
                "Apurímac", "Tacna", "Moquegua", "Puno", "Huánuco", "San Martín",
                "Loreto", "Amazonas", "Ucayali", "Madre de Dios", "Pasco", "Tumbes", "Callao"
        };

        ArrayAdapter<String> regionAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_dropdown_item_1line,
                regiones
        );
        autoCompleteRegion.setAdapter(regionAdapter);

        // Especialidades turísticas
        String[] especialidades = {
                "Turismo Cultural", "Turismo de Aventura", "Turismo Gastronómico",
                "Turismo Ecológico", "Turismo Histórico", "Turismo Rural",
                "Turismo de Naturaleza", "Turismo Arqueológico", "Turismo Vivencial",
                "Turismo de Montaña", "Turismo Místico", "Turismo Urbano"
        };

        ArrayAdapter<String> especialidadAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_dropdown_item_1line,
                especialidades
        );
        autoCompleteEspecialidad.setAdapter(especialidadAdapter);
    }

    private void setupClickListeners() {
        buttonBack.setOnClickListener(v -> finish());
        buttonCancel.setOnClickListener(v -> finish());
        buttonSave.setOnClickListener(v -> saveAdminEmpresa());
    }

    private void saveAdminEmpresa() {
        // Lectura de campos
        String nombreEmpresa = getText(editNombreEmpresa);
        String ruc = getText(editRuc);
        String email = getText(editEmail);
        String telefono = getText(editTelefono);
        String direccion = getText(editDireccion);
        String region = getText(autoCompleteRegion);
        String especialidad = getText(autoCompleteEspecialidad);
        String descripcion = getText(editDescripcion);

        // ✅ Validaciones mínimas
        boolean isValid = true;

        if (TextUtils.isEmpty(nombreEmpresa)) {
            editNombreEmpresa.setError("Nombre de empresa requerido");
            isValid = false;
        }

        if (TextUtils.isEmpty(ruc)) {
            editRuc.setError("RUC requerido");
            isValid = false;
        } else if (ruc.length() != 11) {
            editRuc.setError("RUC debe tener 11 dígitos");
            isValid = false;
        }

        if (TextUtils.isEmpty(email)) {
            editEmail.setError("Email requerido");
            isValid = false;
        } else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            editEmail.setError("Email inválido");
            isValid = false;
        }

        if (TextUtils.isEmpty(telefono)) {
            editTelefono.setError("Teléfono requerido");
            isValid = false;
        } else if (telefono.length() != 9) {
            editTelefono.setError("Teléfono debe tener 9 dígitos");
            isValid = false;
        }

        if (TextUtils.isEmpty(direccion)) {
            editDireccion.setError("Dirección requerida");
            isValid = false;
        }

        if (TextUtils.isEmpty(region)) {
            autoCompleteRegion.setError("Región requerida");
            isValid = false;
        }

        if (TextUtils.isEmpty(especialidad)) {
            autoCompleteEspecialidad.setError("Especialidad requerida");
            isValid = false;
        }

        if (!isValid) {
            Toast.makeText(this, "Corrige los campos marcados", Toast.LENGTH_SHORT).show();
            return;
        }

        progressDialog.show();

        // 🔑 Password temporal (no se usa realmente porque se enviará reset)
        String tempPassword = "AppVenture!" + ruc;

        // Crear usuario en Auth usando el Auth secundario
        secondaryAuth.createUserWithEmailAndPassword(email, tempPassword)
                .addOnSuccessListener(this::onAuthEmpresaCreated)
                .addOnFailureListener(e -> {
                    progressDialog.dismiss();
                    Toast.makeText(this, "Error creando usuario Auth: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void onAuthEmpresaCreated(@NonNull AuthResult authResult) {
        FirebaseUser newUser = authResult.getUser();
        if (newUser == null) {
            progressDialog.dismiss();
            Toast.makeText(this, "No se pudo obtener el usuario creado", Toast.LENGTH_SHORT).show();
            return;
        }

        String uid = newUser.getUid();

        String nombreEmpresa = getText(editNombreEmpresa);
        String ruc = getText(editRuc);
        String email = getText(editEmail);
        String telefono = getText(editTelefono);
        String direccion = getText(editDireccion);
        String region = getText(autoCompleteRegion);
        String especialidad = getText(autoCompleteEspecialidad);
        String descripcion = getText(editDescripcion);

        // 🔹 Mapa para Firestore (colección "usuarios")
        Map<String, Object> empresa = new HashMap<>();
        empresa.put("uid", uid);
        empresa.put("nombre", nombreEmpresa);           // Nombre de la empresa
        empresa.put("apellido", "");                    // No aplica
        empresa.put("correo", email);
        empresa.put("contacto", parseLongOrNull(telefono));
        empresa.put("domicilio", direccion + " - " + region);
        empresa.put("estado", "activo");
        empresa.put("foto", "");
        empresa.put("rol", "admin_empresa");
        empresa.put("tipoDocumento", "RUC");
        empresa.put("numeroDocumento", parseLongOrNull(ruc));
        empresa.put("tours", new ArrayList<>());        // Lista vacía
        empresa.put("especialidadTuristica", especialidad);
        empresa.put("descripcion", descripcion);
        empresa.put("creadoEn", FieldValue.serverTimestamp());
        empresa.put("fechaRegistro", fechaActualLegible());

        db.collection("usuarios")
                .document(uid)
                .set(empresa)
                .addOnSuccessListener(aVoid -> enviarCorreosVerificacionYReset(newUser, email))
                .addOnFailureListener(e -> {
                    progressDialog.dismiss();
                    Toast.makeText(this, "Error guardando empresa en Firestore: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void enviarCorreosVerificacionYReset(FirebaseUser newUser, String email) {
        // ✅ Enviar correo de verificación
        newUser.sendEmailVerification()
                .addOnSuccessListener(unused -> {
                    // ✅ Enviar correo de restablecimiento de contraseña
                    primaryAuth.sendPasswordResetEmail(email)
                            .addOnSuccessListener(unused2 -> {
                                progressDialog.dismiss();
                                Toast.makeText(
                                        this,
                                        "Empresa registrada. Se envió verificación y enlace para restablecer contraseña.",
                                        Toast.LENGTH_LONG
                                ).show();
                                setResult(RESULT_OK);
                                finish();
                            })
                            .addOnFailureListener(e -> {
                                progressDialog.dismiss();
                                Toast.makeText(
                                        this,
                                        "Empresa creada, pero error enviando correo de restablecimiento: " + e.getMessage(),
                                        Toast.LENGTH_LONG
                                ).show();
                                setResult(RESULT_OK);
                                finish();
                            });
                })
                .addOnFailureListener(e -> {
                    progressDialog.dismiss();
                    Toast.makeText(
                            this,
                            "Empresa creada, pero error enviando correo de verificación: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                    setResult(RESULT_OK);
                    finish();
                });
    }

    // ================== Helpers ==================

    @NonNull
    private String getText(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }

    @NonNull
    private String getText(AutoCompleteTextView view) {
        return view.getText() == null ? "" : view.getText().toString().trim();
    }

    private Long parseLongOrNull(String s) {
        try {
            return Long.parseLong(s);
        } catch (Exception e) {
            return null;
        }
    }

    private String fechaActualLegible() {
        Locale esPE = new Locale("es", "PE");
        SimpleDateFormat sdf = new SimpleDateFormat("d 'de' MMMM 'de' yyyy, hh:mm a", esPE);
        sdf.setTimeZone(TimeZone.getTimeZone("America/Lima"));
        return sdf.format(new Date());
    }
}
