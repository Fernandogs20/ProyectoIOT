package com.example.appventure;

import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.Date;

import de.hdodenhof.circleimageview.CircleImageView;

public class RegisterActivity extends AppCompatActivity {

    private TextInputEditText etNombre, etApellidos, etEmail, etPassword, etContacto, etDomicilio;
    private MaterialButton btnRegistrar, btnSeleccionarFoto;
    private CircleImageView imagePerfil;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private FirebaseStorage storage;

    private Uri selectedImageUri = null;
    private ProgressDialog progress;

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
        setContentView(R.layout.activity_register);

        etNombre = findViewById(R.id.editTextNombre);
        etApellidos = findViewById(R.id.editTextApellidos);
        etEmail = findViewById(R.id.editTextEmailRegister);
        etPassword = findViewById(R.id.editTextPasswordRegister);
        etContacto = findViewById(R.id.editTextContacto);
        etDomicilio = findViewById(R.id.editTextDomicilio);
        btnRegistrar = findViewById(R.id.buttonRegistrar);
        btnSeleccionarFoto = findViewById(R.id.btnSeleccionarFoto);
        imagePerfil = findViewById(R.id.imagePerfil);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        storage = FirebaseStorage.getInstance();

        progress = new ProgressDialog(this);
        progress.setCancelable(false);

        btnRegistrar.setOnClickListener(v -> attemptRegister());
        btnSeleccionarFoto.setOnClickListener(v -> pickImageLauncher.launch("image/*"));

        findViewById(R.id.textViewIrLogin).setOnClickListener(v -> {
            Intent i = new Intent(RegisterActivity.this, MainActivity.class);
            startActivity(i);
            finish();
        });
    }

    private void attemptRegister() {
        String nombre = safe(etNombre);
        String apellido = safe(etApellidos);
        String email = safe(etEmail);
        String pass = safe(etPassword);
        String contacto = safe(etContacto);
        String domicilio = safe(etDomicilio);

        if (nombre.isEmpty() || email.isEmpty() || pass.isEmpty()) {
            Toast.makeText(this, "Completa todos los campos obligatorios", Toast.LENGTH_SHORT).show();
            return;
        }

        progress.setMessage("Creando cuenta...");
        progress.show();

        mAuth.createUserWithEmailAndPassword(email, pass)
                .addOnSuccessListener(result -> {
                    FirebaseUser firebaseUser = mAuth.getCurrentUser();
                    if (firebaseUser == null) {
                        progress.dismiss();
                        return;
                    }

                    if (selectedImageUri != null) {
                        StorageReference ref = storage.getReference()
                                .child("fotos_perfil/" + firebaseUser.getUid() + ".jpg");

                        ref.putFile(selectedImageUri)
                                .continueWithTask(task -> ref.getDownloadUrl())
                                .addOnSuccessListener(uri ->
                                        guardarUsuario(firebaseUser, nombre, apellido, email, contacto, domicilio, uri.toString()))
                                .addOnFailureListener(e -> {
                                    progress.dismiss();
                                    Toast.makeText(this, "Error subiendo foto", Toast.LENGTH_SHORT).show();
                                });

                    } else {
                        guardarUsuario(firebaseUser, nombre, apellido, email, contacto, domicilio, "");
                    }
                })
                .addOnFailureListener(e -> {
                    progress.dismiss();
                    Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void guardarUsuario(FirebaseUser user, String nombre, String apellido, String email,
                                String contacto, String domicilio, String fotoUrl) {

        user.sendEmailVerification()
                .addOnSuccessListener(v -> {

                    Map<String, Object> usuario = new HashMap<>();
                    usuario.put("uid", user.getUid());
                    usuario.put("nombre", nombre);
                    usuario.put("apellido", apellido);
                    usuario.put("correo", email);
                    usuario.put("contacto", !contacto.isEmpty() ? Long.parseLong(contacto) : null);
                    usuario.put("domicilio", domicilio);
                    usuario.put("estado", "activo");
                    usuario.put("foto", fotoUrl);
                    usuario.put("rol", "usuario");
                    usuario.put("tipoDocumento", "");
                    usuario.put("numeroDocumento", null);
                    usuario.put("tours", new ArrayList<>());
                    usuario.put("creadoEn", FieldValue.serverTimestamp());
                    usuario.put("fechaRegistro", fechaActualLegible());

                    db.collection("usuarios").document(user.getUid())
                            .set(usuario)
                            .addOnSuccessListener(a -> {
                                progress.dismiss();
                                showVerifyDialog();
                            })
                            .addOnFailureListener(e -> {
                                progress.dismiss();
                                Toast.makeText(this, "Error guardando", Toast.LENGTH_SHORT).show();
                            });

                })
                .addOnFailureListener(e -> {
                    progress.dismiss();
                    Toast.makeText(this, "Error enviando verificación", Toast.LENGTH_SHORT).show();
                });
    }

    private void showVerifyDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Verifica tu correo")
                .setMessage("Te enviamos un correo de verificación.")
                .setPositiveButton("Ok", (d, w) -> finish())
                .show();
    }

    private String safe(TextInputEditText et) {
        return et.getText() != null ? et.getText().toString().trim() : "";
    }

    private String fechaActualLegible() {
        Locale esPE = new Locale("es", "PE");
        SimpleDateFormat sdf = new SimpleDateFormat("d 'de' MMMM 'de' yyyy, hh:mm a", esPE);
        sdf.setTimeZone(TimeZone.getTimeZone("America/Lima"));
        return sdf.format(new Date());
    }
}
