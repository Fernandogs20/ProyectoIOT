package com.example.appventure;

import android.app.ProgressDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;

/**
 * ForgotPasswordActivity.java
 * ---------------------------
 * Envía un correo de restablecimiento de contraseña usando Firebase Auth.
 */
public class ForgotPasswordActivity extends AppCompatActivity {

    private TextInputEditText etEmail;
    private MaterialButton btnReset;
    private FirebaseAuth mAuth;
    private ProgressDialog progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        // === Referencias UI ===
        etEmail = findViewById(R.id.editTextEmailReset);
        btnReset = findViewById(R.id.buttonResetPassword);

        // === Firebase Auth ===
        mAuth = FirebaseAuth.getInstance();
        progress = new ProgressDialog(this);
        progress.setCancelable(false);

        // === Botón principal ===
        btnReset.setOnClickListener(v -> enviarCorreo());
    }

    private void enviarCorreo() {
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";

        if (TextUtils.isEmpty(email)) {
            etEmail.setError("Ingresa tu correo electrónico");
            return;
        }

        progress.setMessage("Enviando enlace de recuperación...");
        progress.show();

        mAuth.sendPasswordResetEmail(email)
                .addOnSuccessListener(aVoid -> {
                    progress.dismiss();
                    Toast.makeText(this, "Correo de recuperación enviado. Revisa tu bandeja o spam.", Toast.LENGTH_LONG).show();
                    finish(); // vuelve al login
                })
                .addOnFailureListener(e -> {
                    progress.dismiss();
                    Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }
}
