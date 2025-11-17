package com.example.appventure.Guia.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.appventure.R;
import com.example.appventure.models.Usuario;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

public class ActivityGuiaInfoPersonal extends AppCompatActivity {

    private static final int PICK_IMAGE_REQUEST = 100;

    private ImageView ivAvatar;
    private TextInputEditText etNombres, etApellidos, etEmail, etContacto, etDomicilio;
    private MaterialButton btnGuardar;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private FirebaseStorage storage;
    private DocumentReference userRef;
    private Uri imageUri;
    private String currentPhotoUrl;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_guia_info_personal);

        // Firebase
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        storage = FirebaseStorage.getInstance();

        // Toolbar con back
        MaterialToolbar toolbar = findViewById(R.id.toolbarInfo);
        toolbar.setNavigationOnClickListener(v -> onBackPressed());

        ivAvatar = findViewById(R.id.ivAvatar);
        etNombres   = findViewById(R.id.etNombres);
        etApellidos = findViewById(R.id.etApellidos);
        etEmail     = findViewById(R.id.etEmail);
        etContacto  = findViewById(R.id.etContacto);
        etDomicilio = findViewById(R.id.etDomicilio);
        btnGuardar  = findViewById(R.id.btnGuardar);

        // Inicialmente deshabilitados
        habilitarCampos(false);

        // Cargar datos desde Firestore
        cargarDatosGuia();

        // Click en avatar para cambiar foto (solo en modo edición)
        ivAvatar.setOnClickListener(v -> {
            if (etNombres.isEnabled()) {
                abrirSelectorDeImagen();
            }
        });

        // Botón Editar
        findViewById(R.id.btnEdit).setOnClickListener(v -> {
            habilitarCampos(true);
            btnGuardar.setEnabled(true);
            btnGuardar.setBackgroundTintList(
                    getResources().getColorStateList(R.color.teal_700)
            );
            btnGuardar.setTextColor(getResources().getColor(android.R.color.white));
        });

        // Botón Guardar
        btnGuardar.setOnClickListener(v -> guardarCambios());
    }

    private void habilitarCampos(boolean enable) {
        etNombres.setEnabled(enable);
        etApellidos.setEnabled(enable);
        etEmail.setEnabled(enable);
        etContacto.setEnabled(enable);
        etDomicilio.setEnabled(enable);
    }

    private void abrirSelectorDeImagen() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setType("image/*");
        startActivityForResult(intent, PICK_IMAGE_REQUEST);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGE_REQUEST && resultCode == RESULT_OK && data != null && data.getData() != null) {
            imageUri = data.getData();
            Glide.with(this).load(imageUri).circleCrop().into(ivAvatar);
        }
    }

    private void cargarDatosGuia() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            Toast.makeText(this, "No hay usuario autenticado", Toast.LENGTH_SHORT).show();
            return;
        }

        userRef = db.collection("usuarios").document(user.getUid());
        userRef.get().addOnSuccessListener(document -> {
            if (document.exists()) {
                Usuario usuario = document.toObject(Usuario.class);
                if (usuario != null) {
                    etNombres.setText(usuario.getNombre());
                    etApellidos.setText(usuario.getApellido());
                    etEmail.setText(usuario.getCorreo());
                    if (usuario.getContacto() != null)
                        etContacto.setText(String.valueOf(usuario.getContacto()));
                    etDomicilio.setText(usuario.getDomicilio());

                    // Cargar foto de perfil
                    currentPhotoUrl = usuario.getFoto();
                    if (currentPhotoUrl != null && !currentPhotoUrl.isEmpty()) {
                        Glide.with(this).load(currentPhotoUrl).circleCrop().into(ivAvatar);
                    }
                }
            }
        }).addOnFailureListener(e ->
                Toast.makeText(this, "Error al cargar datos: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void guardarCambios() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null || userRef == null) {
            Toast.makeText(this, "No se puede guardar sin usuario autenticado", Toast.LENGTH_SHORT).show();
            return;
        }

        String nombres = etNombres.getText() != null ? etNombres.getText().toString().trim() : "";
        String apellidos = etApellidos.getText() != null ? etApellidos.getText().toString().trim() : "";
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        String contactoStr = etContacto.getText() != null ? etContacto.getText().toString().trim() : "";
        String domicilio = etDomicilio.getText() != null ? etDomicilio.getText().toString().trim() : "";

        if (nombres.isEmpty() || apellidos.isEmpty() || email.isEmpty()) {
            Toast.makeText(this, "Por favor completa todos los campos obligatorios", Toast.LENGTH_SHORT).show();
            return;
        }

        Long contacto = null;
        try {
            if (!contactoStr.isEmpty())
                contacto = Long.parseLong(contactoStr);
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Contacto inválido", Toast.LENGTH_SHORT).show();
            return;
        }

        // Si hay nueva imagen, subirla primero
        if (imageUri != null) {
            subirImagenYActualizar(nombres, apellidos, email, contacto, domicilio);
        } else {
            actualizarDatosFirestore(nombres, apellidos, email, contacto, domicilio, currentPhotoUrl);
        }
    }

    private void subirImagenYActualizar(String nombres, String apellidos, String email, Long contacto, String domicilio) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) return;

        StorageReference storageRef = storage.getReference()
                .child("fotos_perfil/foto_" + user.getUid() + ".jpg");

        storageRef.putFile(imageUri)
                .addOnSuccessListener(taskSnapshot -> storageRef.getDownloadUrl().addOnSuccessListener(uri -> {
                    String fotoUrl = uri.toString();
                    actualizarDatosFirestore(nombres, apellidos, email, contacto, domicilio, fotoUrl);
                }))
                .addOnFailureListener(e -> Toast.makeText(this, "Error al subir imagen: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void actualizarDatosFirestore(String nombres, String apellidos, String email, Long contacto, String domicilio, String fotoUrl) {
        userRef.update(
                "nombre", nombres,
                "apellido", apellidos,
                "correo", email,
                "contacto", contacto,
                "domicilio", domicilio,
                "foto", fotoUrl
        ).addOnSuccessListener(aVoid -> {
            Toast.makeText(this, "Datos actualizados correctamente", Toast.LENGTH_SHORT).show();
            currentPhotoUrl = fotoUrl;
            imageUri = null;
            habilitarCampos(false);
            btnGuardar.setEnabled(false);
            btnGuardar.setBackgroundTintList(
                    getResources().getColorStateList(android.R.color.darker_gray)
            );
            btnGuardar.setTextColor(getResources().getColor(android.R.color.black));
        }).addOnFailureListener(e ->
                Toast.makeText(this, "Error al guardar: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }
}
