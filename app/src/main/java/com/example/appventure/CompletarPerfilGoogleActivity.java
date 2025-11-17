package com.example.appventure;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.appventure.models.Usuario;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class CompletarPerfilGoogleActivity extends AppCompatActivity {

    private TextInputEditText etTelefono, etDireccion, etTipoDoc, etNumDoc;
    private MaterialButton btnGuardar;
    private FirebaseFirestore db;
    private String uid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_completar_perfil_google);

        etTelefono = findViewById(R.id.etTelefono);
        etDireccion = findViewById(R.id.etDireccion);
        etTipoDoc   = findViewById(R.id.etTipoDoc);
        etNumDoc    = findViewById(R.id.etNumDoc);
        btnGuardar  = findViewById(R.id.btnGuardar);

        db  = FirebaseFirestore.getInstance();
        uid = getIntent().getStringExtra("uid");
        if (uid == null) {
            // Fallback por si no vino en el Intent
            if (FirebaseAuth.getInstance().getCurrentUser() != null) {
                uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
            }
        }

        btnGuardar.setOnClickListener(v -> guardarInfo());
    }

    private void guardarInfo() {
        // --- Validaciones mínimas ---
        String telefonoStr   = safeText(etTelefono);
        String domicilio     = safeText(etDireccion);
        String tipoDocumento = safeText(etTipoDoc);
        String numDocStr     = safeText(etNumDoc);

        boolean hasError = false;

        if (TextUtils.isEmpty(telefonoStr)) {
            etTelefono.setError("Obligatorio");
            hasError = true;
        }
        if (TextUtils.isEmpty(domicilio)) {
            etDireccion.setError("Obligatorio");
            hasError = true;
        }
        if (TextUtils.isEmpty(tipoDocumento)) {
            etTipoDoc.setError("Obligatorio");
            hasError = true;
        }
        if (TextUtils.isEmpty(numDocStr)) {
            etNumDoc.setError("Obligatorio");
            hasError = true;
        }

        Long contacto = parseLongOrNull(telefonoStr);
        if (contacto == null) {
            etTelefono.setError("Número inválido");
            hasError = true;
        }

        Long numeroDocumento = parseLongOrNull(numDocStr);
        if (numeroDocumento == null) {
            etNumDoc.setError("Número inválido");
            hasError = true;
        }

        if (hasError) return;
        if (uid == null) {
            Toast.makeText(this, "No se encontró el usuario actual", Toast.LENGTH_SHORT).show();
            return;
        }

        // --- Construir updates con los NOMBRES EXACTOS de tu modelo ---
        // contacto (Long), domicilio (String), tipoDocumento (String), numeroDocumento (Long)
        // tours: si no existiera, lo dejamos en lista vacía para respetar el tipo
        db.collection("usuarios").document(uid)
                .update(
                        "contacto", contacto,
                        "domicilio", domicilio,
                        "tipoDocumento", tipoDocumento,
                        "numeroDocumento", numeroDocumento
                )
                .addOnSuccessListener(aVoid -> {
                    // Asegurar que 'tours' exista como lista (si no existe)
                    db.collection("usuarios").document(uid).get()
                            .addOnSuccessListener(this::ensureToursAndRedirect)
                            .addOnFailureListener(e ->
                                    Toast.makeText(this, "Guardado, pero error leyendo usuario: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Error al guardar: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void ensureToursAndRedirect(@NonNull DocumentSnapshot doc) {
        if (!doc.exists()) {
            Toast.makeText(this, "Usuario no encontrado en Firestore", Toast.LENGTH_SHORT).show();
            return;
        }

        // Si el campo 'tours' no existe, lo creamos como lista vacía.
        if (!doc.contains("tours")) {
            db.collection("usuarios").document(uid)
                    .update("tours", new ArrayList<DocumentReference>())
                    .addOnSuccessListener(v -> redirectByRole(doc))
                    .addOnFailureListener(e -> {
                        // Si falla la creación de la lista, igual redirigimos (no es crítico)
                        redirectByRole(doc);
                    });
        } else {
            redirectByRole(doc);
        }
    }

    private void redirectByRole(@NonNull DocumentSnapshot doc) {
        Usuario usuario = doc.toObject(Usuario.class);
        if (usuario == null) {
            Toast.makeText(this, "Error mapeando datos de usuario", Toast.LENGTH_SHORT).show();
            return;
        }

        String rol = usuario.getRol();
        if (rol == null) rol = "usuario";

        Intent intent;
        switch (rol.toLowerCase()) {
            case "usuario":
                intent = new Intent(this, BlankActivityUsuario.class);
                break;
            case "guia":
                intent = new Intent(this, BlankActivityGuia.class);
                break;
            case "admin_empresa":
                intent = new Intent(this, BlankActivityAdminEmpresa.class);
                break;
            case "superadmin":
                intent = new Intent(this, BlankActivitySuperadmin.class);
                break;
            default:
                Toast.makeText(this, "Rol desconocido: " + rol, Toast.LENGTH_SHORT).show();
                return;
        }

        // 🔹 Limpiamos el stack anterior y evitamos volver atrás
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);

        // 🔹 Pasamos nombre (opcional)
        intent.putExtra("nombreUsuario", usuario.getNombre());

        startActivity(intent);
        finish();
    }


    // --------- Helpers ---------
    private static String safeText(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }

    private static Long parseLongOrNull(String s) {
        try {
            return Long.parseLong(s);
        } catch (Exception e) {
            return null;
        }
    }
}
