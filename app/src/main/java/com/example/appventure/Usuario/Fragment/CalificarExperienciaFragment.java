package com.example.appventure.Usuario.Fragment;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.appventure.R;
import com.example.appventure.Usuario.CalificaExperienciaBottomSheet;
import com.example.appventure.Usuario.CalificaGuiaBottomSheet;
import com.example.appventure.Usuario.Model.Reserva;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class CalificarExperienciaFragment extends Fragment {

    private static final String ARG_TOUR_PATH = "tourPath";
    private static final String ARG_RESERVA   = "reserva";

    private String tourPath;
    private Reserva reserva;

    private FirebaseFirestore db;
    private FirebaseAuth auth;

    private MaterialButton btnExp;
    private MaterialButton btnGuia;

    public static CalificarExperienciaFragment newInstance(String tourPath, Reserva reserva) {
        CalificarExperienciaFragment fragment = new CalificarExperienciaFragment();
        Bundle args = new Bundle();
        args.putString(ARG_TOUR_PATH, tourPath);
        if (reserva != null) {
            args.putSerializable(ARG_RESERVA, reserva);
        }
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        db   = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        Bundle args = getArguments();
        if (args != null) {
            tourPath = args.getString(ARG_TOUR_PATH);
            Object r = args.getSerializable(ARG_RESERVA);
            if (r instanceof Reserva) {
                reserva = (Reserva) r;
            }
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        // Layout con los dos botones (experiencia y guía)
        return inflater.inflate(R.layout.fragment_usuario_calificar_experiencia_btn, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        btnExp  = view.findViewById(R.id.btnRateExperience);
        btnGuia = view.findViewById(R.id.btnRateGuide);

        // Asegurar que sean checkables (por si no lo pones en XML)
        btnExp.setCheckable(true);
        btnGuia.setCheckable(true);

        // Estado inicial: deshabilitado y unchecked (se verá “apagado”)
        btnExp.setEnabled(false);
        btnExp.setChecked(false);
        btnGuia.setEnabled(false);
        btnGuia.setChecked(false);

        FirebaseUser user = auth.getCurrentUser();
        if (user == null || TextUtils.isEmpty(tourPath)) return;

        String uid = user.getUid();
        DocumentReference userRef = db.collection("usuarios").document(uid);
        DocumentReference tourRef = db.document(tourPath);

        // ---- TOUR: habilitar si NO existe reseña del usuario ----
        tourRef.collection("resena")
                .whereEqualTo("usuario", userRef)
                .limit(1)
                .get()
                .addOnSuccessListener(qs -> {
                    if (qs.isEmpty()) {
                        btnExp.setEnabled(true);
                        btnExp.setChecked(true); // aplica colores “activos”
                        btnExp.setOnClickListener(v2 -> abrirBottomSheetExperiencia());
                    } else {
                        btnExp.setEnabled(false);
                        btnExp.setChecked(false);
                    }
                })
                .addOnFailureListener(e -> {
                    // En error, preferimos permitir (para no bloquear UX)
                    btnExp.setEnabled(true);
                    btnExp.setChecked(true);
                    btnExp.setOnClickListener(v2 -> abrirBottomSheetExperiencia());
                });

        // ---- GUÍA: leer ref 'guia' y habilitar si NO existe reseña del usuario ----
        tourRef.get()
                .addOnSuccessListener(snap -> {
                    DocumentReference guiaRef = (snap != null) ? snap.getDocumentReference("guia") : null;
                    if (guiaRef == null) { btnGuia.setEnabled(false); btnGuia.setChecked(false); return; }

                    guiaRef.collection("resenas")
                            .whereEqualTo("usuario", userRef)
                            .limit(1)
                            .get()
                            .addOnSuccessListener(qs -> {
                                if (qs.isEmpty()) {
                                    btnGuia.setEnabled(true);
                                    btnGuia.setChecked(true);
                                    btnGuia.setOnClickListener(v2 -> abrirBottomSheetGuia());
                                } else {
                                    btnGuia.setEnabled(false);
                                    btnGuia.setChecked(false);
                                }
                            })
                            .addOnFailureListener(e -> {
                                btnGuia.setEnabled(true);
                                btnGuia.setChecked(true);
                                btnGuia.setOnClickListener(v2 -> abrirBottomSheetGuia());
                            });
                })
                .addOnFailureListener(e -> {
                    btnGuia.setEnabled(false);
                    btnGuia.setChecked(false);
                });
    }


    // ------------------ BottomSheet de EXPERIENCIA (tour) ------------------ //

    private void abrirBottomSheetExperiencia() {
        CalificaExperienciaBottomSheet bs = CalificaExperienciaBottomSheet.newInstance();
        bs.setOnReviewSubmitListener((rating, comment) -> {
            guardarCalificacionTour(rating, comment);
        });
        bs.show(getParentFragmentManager(), "bs_experiencia");
    }

    // ------------------ BottomSheet de GUÍA ------------------ //

    private void abrirBottomSheetGuia() {
        CalificaGuiaBottomSheet bs = CalificaGuiaBottomSheet.newInstance();
        bs.setOnGuideReviewSubmitListener((rating, comment) -> {
            guardarCalificacionGuia(rating, comment);
        });
        bs.show(getParentFragmentManager(), "bs_guia");
    }

    // ------------------ Reseña del TOUR ------------------ //
    // tour/{idTour}/resena/{autoId}
    //   - contenido : String
    //   - usuario   : DocumentReference a usuarios/{uid}
    //   - valoracion: Number

    private void guardarCalificacionTour(int rating, String comment) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            Toast.makeText(getContext(), "Debes iniciar sesión para calificar", Toast.LENGTH_SHORT).show();
            return;
        }

        if (TextUtils.isEmpty(tourPath)) {
            Toast.makeText(getContext(), "No se pudo identificar el tour", Toast.LENGTH_SHORT).show();
            return;
        }

        String uid = user.getUid();

        DocumentReference tourRef = db.document(tourPath);
        DocumentReference userRef = db.collection("usuarios").document(uid);

        Map<String, Object> data = new HashMap<>();
        data.put("contenido",  comment);
        data.put("usuario",    userRef);
        data.put("valoracion", rating);

        tourRef.collection("resena")
                .add(data)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(getContext(),
                            "¡Gracias por tu reseña del tour!",
                            Toast.LENGTH_SHORT).show();
                    btnExp.setEnabled(false);
                    btnExp.setChecked(false);
                    // Después de reseñar, deshabilitamos el botón
                    if (btnExp != null) btnExp.setEnabled(false);
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(getContext(),
                            "Error al guardar la reseña del tour",
                            Toast.LENGTH_SHORT).show();
                });
    }

    // ------------------ Reseña del GUÍA ------------------ //
    // tour/{idTour} tiene:
    //   guia : DocumentReference -> usuarios/{idGuia}
    //
    // Guardamos en:
    //   usuarios/{idGuia}/resenas/{autoId}
    //   - contenido : String
    //   - usuario   : DocumentReference a usuarios/{uidQueReseña}
    //   - valoracion: Number

    private void guardarCalificacionGuia(int rating, String comment) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            Toast.makeText(getContext(), "Debes iniciar sesión para calificar", Toast.LENGTH_SHORT).show();
            return;
        }

        if (TextUtils.isEmpty(tourPath)) {
            Toast.makeText(getContext(), "No se pudo identificar el tour / guía", Toast.LENGTH_SHORT).show();
            return;
        }

        String uid = user.getUid();
        DocumentReference reviewerRef = db.collection("usuarios").document(uid);
        DocumentReference tourRef     = db.document(tourPath);

        tourRef.get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot == null || !snapshot.exists()) {
                        Toast.makeText(getContext(),
                                "No se encontró la información del tour",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    DocumentReference guiaRef = snapshot.getDocumentReference("guia");
                    if (guiaRef == null) {
                        Toast.makeText(getContext(),
                                "Este tour no tiene guía asociado",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    Map<String, Object> data = new HashMap<>();
                    data.put("contenido",  comment);
                    data.put("usuario",    reviewerRef);
                    data.put("valoracion", rating);

                    guiaRef.collection("resenas")
                            .add(data)
                            .addOnSuccessListener(unused -> {
                                Toast.makeText(getContext(),
                                        "¡Gracias por tu reseña del guía!",
                                        Toast.LENGTH_SHORT).show();
                                btnGuia.setEnabled(false);
                                btnGuia.setChecked(false);
                                // Después de reseñar, deshabilitamos el botón
                                if (btnGuia != null) btnGuia.setEnabled(false);
                            })
                            .addOnFailureListener(e -> {
                                Toast.makeText(getContext(),
                                        "Error al guardar la reseña del guía",
                                        Toast.LENGTH_SHORT).show();
                            });

                })
                .addOnFailureListener(e -> {
                    Toast.makeText(getContext(),
                            "Error al obtener los datos del tour",
                            Toast.LENGTH_SHORT).show();
                });
    }
}