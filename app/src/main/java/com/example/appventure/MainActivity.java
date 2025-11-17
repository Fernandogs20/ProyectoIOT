package com.example.appventure;

import android.content.Intent;
import android.util.Log;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.TextUtils;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.appventure.models.Usuario;
import com.google.android.gms.auth.api.signin.*;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.*;
import com.google.firebase.firestore.*;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class MainActivity extends AppCompatActivity {

    private TextInputEditText editTextEmail, editTextPassword;
    private MaterialButton btnLogin;
    private ImageButton btnGoogleSignIn;
    private TextView tvForgotPassword, tvRegister;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private GoogleSignInClient googleSignInClient;
    private static final int RC_SIGN_IN = 9001;
    private static final int MAX_FALLOS = 3;

    private SharedPreferences prefs;
    private Map<String, Integer> intentosPorCorreo = new HashMap<>();

    private static final long LOCKOUT_MS = 5 * 60 * 1000;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        editTextEmail = findViewById(R.id.editTextEmail);
        editTextPassword = findViewById(R.id.editTextPassword);
        btnLogin = findViewById(R.id.buttonLogin);
        tvForgotPassword = findViewById(R.id.textViewForgotPassword);
        tvRegister = findViewById(R.id.textViewRegister);

        TextView tvRegisterGuia = findViewById(R.id.textViewRegisterGuia);
        btnGoogleSignIn = findViewById(R.id.btnGoogleSignIn);

        prefs = getSharedPreferences("login_attempts", MODE_PRIVATE);

        tvRegister.setOnClickListener(v -> startActivity(new Intent(this, RegisterActivity.class)));
        tvRegisterGuia.setOnClickListener(v -> startActivity(new Intent(this, RegistroGuiaActivity.class)));
        tvForgotPassword.setOnClickListener(v -> startActivity(new Intent(this, ForgotPasswordActivity.class)));

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
        googleSignInClient = GoogleSignIn.getClient(this, gso);

        btnLogin.setOnClickListener(v -> loginUser());
        btnGoogleSignIn.setOnClickListener(v -> signInWithGoogle());
    }

    // ================================================
    // LOGIN CORREO/PASSWORD
    // ================================================
    private void loginUser() {
        String email = editTextEmail.getText() != null ? editTextEmail.getText().toString().trim() : "";
        String pass = editTextPassword.getText() != null ? editTextPassword.getText().toString().trim() : "";

        if (TextUtils.isEmpty(email)) { editTextEmail.setError("Ingresa tu correo"); return; }
        if (TextUtils.isEmpty(pass)) { editTextPassword.setError("Ingresa tu contraseña"); return; }

        if (isLocked(email)) {
            Toast.makeText(this, "Has excedido los intentos. Espera un momento.", Toast.LENGTH_SHORT).show();
            startLockCountdownUI(email);
            return;
        }

        Toast.makeText(this, "Verificando...", Toast.LENGTH_SHORT).show();

        mAuth.signInWithEmailAndPassword(email, pass)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser user = mAuth.getCurrentUser();
                    if (user == null) return;

                    resetIntentos(email);

                    db.collection("usuarios").document(user.getUid()).get()
                            .addOnSuccessListener(this::verificarEstadoYRol)
                            .addOnFailureListener(e ->
                                    Toast.makeText(this, "Error Firestore: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                })
                .addOnFailureListener(e -> manejarFalloLogin(email, e));
    }

    private void manejarFalloLogin(String email, Exception e) {
        if (!esErrorContrasenaIncorrecta(e)) return;

        int intentos = getIntentos(email) + 1;
        setIntentos(email, intentos);

        if (intentos == MAX_FALLOS) {
            crearLogLoginFallido3(email);
            setLockUntil(email, System.currentTimeMillis() + LOCKOUT_MS);
            startLockCountdownUI(email);
            resetIntentos(email);
        }
    }

    // ================================================
    // LOGIN GOOGLE
    // ================================================
    private void signInWithGoogle() {
        googleSignInClient.signOut().addOnCompleteListener(this, task -> {
            Intent signIn = googleSignInClient.getSignInIntent();
            startActivityForResult(signIn, RC_SIGN_IN);
        });
    }

    @Override
    protected void onActivityResult(int rq, int rc, Intent data) {
        super.onActivityResult(rq, rc, data);

        if (rq == RC_SIGN_IN) {
            try {
                GoogleSignInAccount acc = GoogleSignIn.getSignedInAccountFromIntent(data).getResult(ApiException.class);
                firebaseAuthWithGoogle(acc.getIdToken());
            } catch (Exception e) {
                Toast.makeText(this, "Error Google", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void firebaseAuthWithGoogle(String idToken) {
        AuthCredential cred = GoogleAuthProvider.getCredential(idToken, null);

        mAuth.signInWithCredential(cred)
                .addOnSuccessListener(r -> {
                    FirebaseUser user = mAuth.getCurrentUser();
                    if (user == null) return;

                    db.collection("usuarios").document(user.getUid())
                            .get()
                            .addOnSuccessListener(doc -> {
                                if (doc.exists()) {
                                    verificarEstadoYRol(doc);
                                } else {
                                    registrarUsuarioGoogle(user);
                                }
                            });
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Error autenticando Google: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    // ================================================
    // 🔧 AJUSTE SOLICITADO → REGISTRAR USUARIO GOOGLE
    // ================================================
    private void registrarUsuarioGoogle(FirebaseUser user) {

        String display = user.getDisplayName() != null ? user.getDisplayName() : "";
        String[] partes = display.split(" ");

        String nombre = partes.length > 0 ? partes[0] : "";
        String apellido = partes.length > 1 ? display.substring(display.indexOf(" ") + 1) : "";

        Map<String, Object> nuevo = new HashMap<>();
        nuevo.put("uid", user.getUid());
        nuevo.put("correo", user.getEmail());
        nuevo.put("nombre", nombre);
        nuevo.put("apellido", apellido);
        nuevo.put("foto", user.getPhotoUrl() != null ? user.getPhotoUrl().toString() : "");
        nuevo.put("rol", "usuario");
        nuevo.put("estado", "activo");

        // ✔ AGREGADO: REGISTRO DE FECHAS
        nuevo.put("creadoEn", FieldValue.serverTimestamp());
        nuevo.put("fechaRegistro", fechaActualLegible());

        db.collection("usuarios").document(user.getUid())
                .set(nuevo)
                .addOnSuccessListener(a -> {
                    Intent i = new Intent(this, CompletarPerfilGoogleActivity.class);
                    i.putExtra("uid", user.getUid());
                    startActivity(i);
                    finish();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Error guardando usuario Google: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    // ================================================
    // VERIFICACIÓN DE ESTADO / ROL
    // ================================================
    private void verificarEstadoYRol(@NonNull DocumentSnapshot doc) {
        if (!doc.exists()) return;

        Usuario usuario = doc.toObject(Usuario.class);
        if (usuario == null) return;

        if ("inactivo".equalsIgnoreCase(usuario.getEstado())) {
            mAuth.signOut();
            mostrarDialogoCuentaInactiva();
            return;
        }

        verificarRol(doc);
    }

    private void verificarRol(@NonNull DocumentSnapshot doc) {
        Usuario usuario = doc.toObject(Usuario.class);
        if (usuario == null) return;

        String rol = usuario.getRol() != null ? usuario.getRol() : "usuario";

        Intent intent;

        switch (rol.toLowerCase()) {
            case "usuario":
                intent = new Intent(this, BlankActivityUsuario.class);
                break;

            case "guia":
                String estadoVerif = usuario.getEstadoVerificacion() != null ?
                        usuario.getEstadoVerificacion() : "pendiente";

                if (!estadoVerif.equalsIgnoreCase("aprobado")) {
                    mAuth.signOut();
                    new AlertDialog.Builder(this)
                            .setTitle("Cuenta pendiente")
                            .setMessage("Tu cuenta de guía aún no ha sido aprobada.\nEstado: " + estadoVerif)
                            .setPositiveButton("Entendido", null)
                            .show();
                    return;
                }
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

        intent.putExtra("nombreUsuario", usuario.getNombre());
        startActivity(intent);
        finish();
    }

    private void mostrarDialogoCuentaInactiva() {
        new AlertDialog.Builder(this)
                .setTitle("Cuenta deshabilitada")
                .setMessage("Tu cuenta ha sido deshabilitada por el administrador.")
                .setPositiveButton("Entendido", null)
                .show();
    }

    @Override
    protected void onStart() {
        super.onStart();
        FirebaseUser u = mAuth.getCurrentUser();
        if (u != null)
            db.collection("usuarios").document(u.getUid())
                    .get().addOnSuccessListener(this::verificarEstadoYRol);
    }

    // ================================================
    // SISTEMA DE INTENTOS
    // ================================================
    private int getIntentos(String email) {
        String key = keyFail(email);
        return Math.max(intentosPorCorreo.getOrDefault(key, 0), prefs.getInt(key, 0));
    }

    private void setIntentos(String email, int count) {
        prefs.edit().putInt(keyFail(email), count).apply();
    }

    private void resetIntentos(String email) {
        setIntentos(email, 0);
    }

    private boolean esErrorContrasenaIncorrecta(Exception e) {
        return e instanceof FirebaseAuthException &&
                "ERROR_WRONG_PASSWORD".equals(((FirebaseAuthException) e).getErrorCode());
    }

    private String keyFail(String email) { return "failcount_" + email.toLowerCase(); }
    private String keyLock(String email) { return "lockuntil_" + email.toLowerCase(); }

    private void setLockUntil(String email, long until) {
        prefs.edit().putLong(keyLock(email), until).apply();
    }

    private long getLockUntil(String email) {
        return prefs.getLong(keyLock(email), 0L);
    }

    private boolean isLocked(String email) {
        return System.currentTimeMillis() < getLockUntil(email);
    }

    private long remainingLockMs(String email) {
        return Math.max(getLockUntil(email) - System.currentTimeMillis(), 0L);
    }

    private void startLockCountdownUI(String email) {
        long ms = remainingLockMs(email);
        if (ms <= 0) return;

        btnLogin.setEnabled(false);

        new CountDownTimer(ms, 1000) {
            @Override public void onTick(long millisUntilFinished) {
                long s = millisUntilFinished / 1000;
                long m = s / 60;
                long ss = s % 60;
                btnLogin.setText(String.format(Locale.ROOT, "Reintentar en %02d:%02d", m, ss));
            }
            @Override public void onFinish() {
                btnLogin.setEnabled(true);
                btnLogin.setText(R.string.login);
            }
        }.start();
    }

    // ================================================
    // LOGS
    // ================================================
    private void crearLogLoginFallido3(String correo) {

        Map<String, Object> log = new HashMap<>();
        log.put("categoria", "ADVERTENCIA");
        log.put("descripcion", "Intento de login fallido 3 veces");
        log.put("nombre", "Login Fallido");
        log.put("usuario", correo);
        log.put("estadoSistema", "OK");
        log.put("timestamp", new com.google.firebase.Timestamp(new Date()));
        log.put("logId", generarLogIdWarning());

        db.collection("logs").add(log);
    }

    private String generarLogIdWarning() {
        int n = (int)(System.currentTimeMillis() % 1_000_000);
        return String.format(Locale.ROOT, "LOG_ADV_%06d", n);
    }

    // ================================================
    // FECHA LEGIBLE
    // ================================================
    private String fechaActualLegible() {
        Locale esPE = new Locale("es", "PE");
        SimpleDateFormat sdf = new SimpleDateFormat("d 'de' MMMM 'de' yyyy, hh:mm a", esPE);
        sdf.setTimeZone(TimeZone.getTimeZone("America/Lima"));
        return sdf.format(new Date());
    }
}
