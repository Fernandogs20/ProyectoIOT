package com.example.appventure.Usuario.Fragment;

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

import com.bumptech.glide.Glide;
import com.example.appventure.MainActivity; // <= LoginActivity en tu app (ajústalo si tu login es otra Activity)
import com.example.appventure.R;
import com.example.appventure.Usuario.ActivityUsuarioAyuda;
import com.example.appventure.Usuario.ActivityUsuarioInfoPersonal;
import com.example.appventure.Usuario.ActivityUsuarioMetodosPago;
import com.example.appventure.Usuario.ActivityUsuarioNotiConf;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

public class ProfileFragmentUsuario extends Fragment {

    private TextView tvNombre, tvCorreo;
    private ImageView ivAvatar;

    public ProfileFragmentUsuario() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_usuario_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(v, savedInstanceState);

        tvNombre = v.findViewById(R.id.tvNombre);
        tvCorreo = v.findViewById(R.id.tvCorreo);
        ivAvatar = v.findViewById(R.id.ivAvatar);

        View itemMetodosPago    = v.findViewById(R.id.itemMetodosPago);
        View itemNotificaciones = v.findViewById(R.id.itemNotificaciones);
        View itemAyuda          = v.findViewById(R.id.itemAyuda);
        View ivEye              = v.findViewById(R.id.ivEye);

        if (itemMetodosPago != null)
            itemMetodosPago.setOnClickListener(view ->
                    startActivity(new Intent(requireContext(), ActivityUsuarioMetodosPago.class)));

        if (itemNotificaciones != null)
            itemNotificaciones.setOnClickListener(view ->
                    startActivity(new Intent(requireContext(), ActivityUsuarioNotiConf.class)));

        if (itemAyuda != null)
            itemAyuda.setOnClickListener(view ->
                    startActivity(new Intent(requireContext(), ActivityUsuarioAyuda.class)));

        if (ivEye != null)
            ivEye.setOnClickListener(view ->
                    startActivity(new Intent(requireContext(), ActivityUsuarioInfoPersonal.class)));

        TextView tvCerrarSesion = v.findViewById(R.id.tvCerrarSesion);
        if (tvCerrarSesion != null)
            tvCerrarSesion.setOnClickListener(view -> showLogoutDialog());

        cargarDatosCabecera();
    }

    private void cargarDatosCabecera() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference ref = db.collection("usuarios").document(user.getUid());

        ref.get().addOnSuccessListener(doc -> {
            if (doc.exists()) {
                String nombre = doc.getString("nombre");
                String correo = doc.getString("correo");
                String foto = doc.getString("foto");

                if (nombre != null) tvNombre.setText(nombre);
                if (correo != null) tvCorreo.setText(correo);
                if (foto != null && !foto.isEmpty())
                    Glide.with(requireContext()).load(foto).into(ivAvatar);
            }
        }).addOnFailureListener(e ->
                Toast.makeText(requireContext(),
                        "Error al cargar perfil: " + e.getMessage(),
                        Toast.LENGTH_SHORT).show());
    }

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
            // 1) Cerrar sesión Firebase
            FirebaseAuth.getInstance().signOut();

            // (Opcional) Si alguna vez activas Google Sign-In:
            // GoogleSignInClient gsc = GoogleSignIn.getClient(requireContext(),
            //        new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).build());
            // gsc.signOut();

            // 2) Ir al Login LIMPIANDO el back stack
            Intent i = new Intent(requireContext(), MainActivity.class); // reemplaza por tu LoginActivity si fuera otra
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);

            Toast.makeText(requireContext(), "Sesión cerrada", Toast.LENGTH_SHORT).show();
            dialog.dismiss();

            // 3) Cierra la Activity que contiene este fragment (por seguridad adicional)
            requireActivity().finish();
        });

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }
}
