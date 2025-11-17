package com.example.appventure.Guia.fragments;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.appventure.Guia.activities.ActivityGuiaInfoPersonal;
import com.example.appventure.Guia.adapters.PerfilAdapter;
import com.example.appventure.Guia.models.PerfilItem;
import com.example.appventure.MainActivity;
import com.example.appventure.R;
import com.example.appventure.models.Usuario;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class ProfileFragmentGuia extends Fragment {

    private RecyclerView recyclerPerfil;
    private PerfilAdapter adapter;
    private TextView tvNombre, tvCorreo, tvCerrarSesion;
    private ImageView ivAvatar, ivEye;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    public ProfileFragmentGuia() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_guia_profile, container, false);

        // Firebase
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Referencias de vistas
        ivAvatar = view.findViewById(R.id.ivAvatar);
        tvNombre = view.findViewById(R.id.tvNombre);
        tvCorreo = view.findViewById(R.id.tvCorreo);
        recyclerPerfil = view.findViewById(R.id.recyclerPerfil);
        tvCerrarSesion = view.findViewById(R.id.tvCerrarSesion);
        ivEye = view.findViewById(R.id.ivEye);

        // Cargar datos del guía
        cargarDatosGuia();

        // Configurar RecyclerView
        recyclerPerfil.setLayoutManager(new LinearLayoutManager(getContext()));
        List<PerfilItem> items = new ArrayList<>();
        items.add(new PerfilItem(R.drawable.ic_wallet, "Ganancias"));
        items.add(new PerfilItem(R.drawable.ic_notification_bell, "Notificaciones"));
        items.add(new PerfilItem(R.drawable.ic_help, "Ayuda"));

        adapter = new PerfilAdapter(items, (item, position) -> {
            switch (position) {
                case 0:
                    openFragment(new GananciasFragment());
                    break;
                case 1:
                    openFragment(new NotificacionesFragment());
                    break;
                case 2:
                    openFragment(new AyudaFragment());
                    break;
            }
        });

        recyclerPerfil.setAdapter(adapter);

        // Ojito (editar perfil)
        ivEye.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), ActivityGuiaInfoPersonal.class);
            startActivity(intent);
        });

        // Cerrar sesión con confirmación
        tvCerrarSesion.setOnClickListener(v -> showLogoutDialog());

        return view;
    }

    // Cambia el fragmento dentro del contenedor principal
    private void openFragment(Fragment fragment) {
        requireActivity().getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.content_container_guia, fragment)
                .addToBackStack(null)
                .commit();
    }

    // Cargar datos del guía desde Firestore
    private void cargarDatosGuia() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            if (isAdded() && getContext() != null) {
                Toast.makeText(getContext(), "No hay usuario autenticado", Toast.LENGTH_SHORT).show();
            }
            return;
        }

        DocumentReference userRef = db.collection("usuarios").document(user.getUid());
        userRef.get().addOnSuccessListener(document -> {
            // Verificar que el Fragment sigue adjunto
            if (!isAdded() || getContext() == null) return;
            
            if (document.exists()) {
                Usuario usuario = document.toObject(Usuario.class);
                if (usuario != null) {
                    // Cargar nombre completo
                    String nombreCompleto = usuario.getNombre();
                    if (usuario.getApellido() != null && !usuario.getApellido().isEmpty()) {
                        nombreCompleto += " " + usuario.getApellido();
                    }
                    if (tvNombre != null) {
                        tvNombre.setText(nombreCompleto);
                    }

                    // Cargar correo
                    if (usuario.getCorreo() != null && tvCorreo != null) {
                        tvCorreo.setText(usuario.getCorreo());
                    }

                    if (usuario.getFoto() != null && !usuario.getFoto().isEmpty() && isAdded() && getContext() != null && ivAvatar != null) {
                        Glide.with(requireContext())
                                .load(usuario.getFoto())
                                .circleCrop()
                                .into(ivAvatar);
                    }
                }
            }
        }).addOnFailureListener(e -> {
            if (isAdded() && getContext() != null) {
                Toast.makeText(getContext(), "Error al cargar datos: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    // === Popup de confirmación de cierre de sesión ===
    private void showLogoutDialog() {
        Dialog dialog = new Dialog(requireContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_general_confirm_logout);
        dialog.setCancelable(true);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.CENTER);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.5f);
        }

        MaterialButton btnLogout = dialog.findViewById(R.id.btnLogout);
        MaterialButton btnCancel = dialog.findViewById(R.id.btnCancel);

        btnLogout.setOnClickListener(v -> {
            // 1️⃣ Cerrar sesión de Firebase
            mAuth.signOut();

            // 2️⃣ Cerrar sesión de Google (si aplica)
            try {
                GoogleSignInClient googleClient = GoogleSignIn.getClient(
                        requireContext(),
                        new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).build()
                );
                googleClient.signOut();
            } catch (Exception ignored) {}

            // 3️⃣ Ir al Login limpiando la pila
            Intent intent = new Intent(requireContext(), MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);

            Toast.makeText(requireContext(), "Sesión cerrada", Toast.LENGTH_SHORT).show();
            dialog.dismiss();

            // 4️⃣ Cerrar Activity contenedora
            requireActivity().finish();
        });

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }
}
