package com.example.appventure.Usuario;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.appventure.R;
import com.example.appventure.models.Usuario;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.util.HashMap;
import java.util.Map;

public class ActivityUsuarioInfoPersonal extends AppCompatActivity {

    private TextInputEditText etNombres, etApellidos, etEmail, etContacto, etDomicilio;
    private TextInputLayout tilNombres, tilApellidos, tilEmail, tilContacto, tilDomicilio;
    private MaterialButton btnGuardar;
    private ImageView ivAvatar;
    private boolean editMode = false;

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private FirebaseStorage storage;
    private FirebaseUser user;
    private DocumentReference userRef;
    private Uri fotoUriSeleccionada;

    // Selector de imagen (galería)
    private final ActivityResultLauncher<Intent> selectorImagen =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    fotoUriSeleccionada = result.getData().getData();
                    if (fotoUriSeleccionada != null) {
                        Glide.with(this).load(fotoUriSeleccionada).into(ivAvatar);
                        subirFotoAFirebase();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_usuario_info_personal);

        // === Toolbar ===
        MaterialToolbar toolbar = findViewById(R.id.toolbarInfo);
        toolbar.setNavigationOnClickListener(v -> finish());

        ImageButton btnEdit = findViewById(R.id.btnEdit);
        btnEdit.setOnClickListener(v -> setEditMode(!editMode));

        // === Referencias de UI ===
        ivAvatar = findViewById(R.id.ivAvatar);
        tilNombres   = findViewById(R.id.tilNombres);
        tilApellidos = findViewById(R.id.tilApellidos);
        tilEmail     = findViewById(R.id.tilEmail);
        tilContacto  = findViewById(R.id.tilContacto);
        tilDomicilio = findViewById(R.id.tilDomicilio);

        etNombres   = findViewById(R.id.etNombres);
        etApellidos = findViewById(R.id.etApellidos);
        etEmail     = findViewById(R.id.etEmail);
        etContacto  = findViewById(R.id.etContacto);
        etDomicilio = findViewById(R.id.etDomicilio);
        btnGuardar  = findViewById(R.id.btnGuardar);

        // === Firebase ===
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        storage = FirebaseStorage.getInstance();
        user = auth.getCurrentUser();

        if (user != null) {
            userRef = db.collection("usuarios").document(user.getUid());
            cargarDatosUsuario();
        } else {
            Toast.makeText(this, "No hay sesión activa", Toast.LENGTH_SHORT).show();
            finish();
        }

        // === Listeners ===
        btnGuardar.setOnClickListener(v -> guardarCambios());
        ivAvatar.setOnClickListener(v -> seleccionarFoto());
        setEditMode(false);
    }

    // 🔹 Cargar datos desde Firestore
    private void cargarDatosUsuario() {
        userRef.get().addOnSuccessListener(document -> {
            if (document.exists()) {
                Usuario usuario = document.toObject(Usuario.class);
                if (usuario != null) {
                    etNombres.setText(usuario.getNombre());
                    etApellidos.setText(usuario.getApellido());
                    etEmail.setText(usuario.getCorreo());
                    etDomicilio.setText(usuario.getDomicilio());
                    if (usuario.getContacto() != null)
                        etContacto.setText(String.valueOf(usuario.getContacto()));

                    if (usuario.getFoto() != null && !usuario.getFoto().isEmpty()) {
                        Glide.with(this)
                                .load(usuario.getFoto())
                                .placeholder(R.drawable.default_pfp)
                                .into(ivAvatar);
                    }
                }
            } else {
                Toast.makeText(this, "Datos no encontrados", Toast.LENGTH_SHORT).show();
            }
        }).addOnFailureListener(e ->
                Toast.makeText(this, "Error al cargar: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    // 🔹 Guardar cambios de texto
    private void guardarCambios() {
        if (userRef == null) return;

        String nuevosNombres   = etNombres.getText().toString().trim();
        String nuevosApellidos = etApellidos.getText().toString().trim();
        String nuevoCorreo     = etEmail.getText().toString().trim();
        String nuevoDomicilio  = etDomicilio.getText().toString().trim();
        String nuevoContacto   = etContacto.getText().toString().trim();

        Long contactoLong = null;
        try { contactoLong = Long.parseLong(nuevoContacto); } catch (Exception ignored) {}

        Map<String, Object> actualizacion = new HashMap<>();
        actualizacion.put("nombre", nuevosNombres);
        actualizacion.put("apellido", nuevosApellidos);
        actualizacion.put("correo", nuevoCorreo);
        actualizacion.put("domicilio", nuevoDomicilio);
        actualizacion.put("contacto", contactoLong);

        userRef.update(actualizacion)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Datos actualizados correctamente", Toast.LENGTH_SHORT).show();
                    setEditMode(false);
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Error al actualizar: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    // 🔹 Seleccionar imagen de galería
    private void seleccionarFoto() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setType("image/*");
        selectorImagen.launch(intent);
    }

    // 🔹 Subir imagen a Firebase Storage y actualizar Firestore
    private void subirFotoAFirebase() {
        if (fotoUriSeleccionada == null || user == null) return;

        String nombreArchivo = "foto_" + user.getUid() + ".jpg";
        StorageReference ref = storage.getReference()
                .child("fotos_perfil")
                .child(nombreArchivo);

        ref.putFile(fotoUriSeleccionada)
                .addOnSuccessListener(taskSnapshot -> ref.getDownloadUrl().addOnSuccessListener(uri -> {
                    String urlDescarga = uri.toString();
                    userRef.update("foto", urlDescarga)
                            .addOnSuccessListener(aVoid -> {
                                Glide.with(this).load(urlDescarga).into(ivAvatar);
                                Toast.makeText(this, "Foto actualizada", Toast.LENGTH_SHORT).show();
                            })
                            .addOnFailureListener(e ->
                                    Toast.makeText(this, "Error al actualizar foto: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                }))
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Error al subir imagen: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    // 🔹 Alternar modo edición
    private void setEditMode(boolean enable) {
        editMode = enable;
        setFieldEnabled(etNombres,  tilNombres,  enable);
        setFieldEnabled(etApellidos,tilApellidos,enable);
        setFieldEnabled(etEmail,    tilEmail,    enable);
        setFieldEnabled(etContacto, tilContacto, enable);
        setFieldEnabled(etDomicilio, tilDomicilio, enable);

        btnGuardar.setEnabled(enable);
        int bg = Color.parseColor(enable ? "#0A6D6D" : "#EAF0F7");
        int fg = Color.parseColor(enable ? "#FFFFFF" : "#9FA5B0");
        btnGuardar.setBackgroundTintList(ColorStateList.valueOf(bg));
        btnGuardar.setTextColor(fg);
    }

    private void setFieldEnabled(TextInputEditText et, TextInputLayout til, boolean enable) {
        et.setEnabled(enable);
        et.setFocusable(enable);
        et.setFocusableInTouchMode(enable);
        et.setCursorVisible(enable);
        til.setBoxBackgroundColor(enable ? Color.WHITE : Color.parseColor("#F4F5F7"));
    }
}
