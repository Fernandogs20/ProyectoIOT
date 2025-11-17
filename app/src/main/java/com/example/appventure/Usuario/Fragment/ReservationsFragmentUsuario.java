package com.example.appventure.Usuario.Fragment;

import android.content.Intent;
import android.content.res.ColorStateList;

import com.example.appventure.Usuario.ActivityUsuarioDetalleTour;
import com.example.appventure.Usuario.Adapter.ReservasListaAdapter;
import com.example.appventure.Usuario.DetalleReservaActivity;
import com.example.appventure.Usuario.Model.Reserva;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.chip.Chip;
import com.google.android.material.color.MaterialColors;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;


import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.R;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Fragmento de "Mis reservas" (Usuario).
 * El chip inactivo queda TRANSPARENTE para que se vea el fondo tipo "pill".
 * No se crean drawables ni colores nuevos.
 */
public class ReservationsFragmentUsuario extends Fragment {

    private RecyclerView recyclerReservas;
    private Chip chipPendientes, chipHistorial;
    private ReservasListaAdapter adapter;

    private final List<Reserva> listaReservas = new ArrayList<>();
    private final List<String> tourPaths = new ArrayList<>();

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();

    private final Locale LOCALE_PE = new Locale("es", "PE");
    private final SimpleDateFormat FECHA_FMT = new SimpleDateFormat("dd MMM yyyy", LOCALE_PE);

    public ReservationsFragmentUsuario() { }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_usuario_reservas_selector, container, false);

        recyclerReservas = view.findViewById(R.id.recyclerReservas);
        chipPendientes = view.findViewById(R.id.chip_pendientes);
        chipHistorial  = view.findViewById(R.id.chip_historial);

        recyclerReservas.setLayoutManager(new LinearLayoutManager(getContext()));

        adapter = new ReservasListaAdapter(listaReservas, new ReservasListaAdapter.OnReservaClick() {
            @Override
            public void onClick(Reserva reserva, int position) {
                String modo = chipPendientes.isChecked() ? "QR" : "RATE";
                String tourPath = (position >= 0 && position < tourPaths.size()) ? tourPaths.get(position) : null;

                Intent intent = new Intent(getContext(), DetalleReservaActivity.class);
                intent.putExtra("modo", modo);
                if (tourPath != null) intent.putExtra("tourPath", tourPath);
                intent.putExtra("reserva", reserva);
                startActivity(intent);
            }
        });

        recyclerReservas.setAdapter(adapter);

        chipPendientes.setChecked(true);
        cargarPorEstado("publicado");

        ChipGroup chipGroup = view.findViewById(R.id.chipGroupReservas);
        chipGroup.setOnCheckedStateChangeListener(new ChipGroup.OnCheckedStateChangeListener() {
            @Override
            public void onCheckedChanged(@NonNull ChipGroup group, @NonNull List<Integer> checkedIds) {
                if (checkedIds.contains(R.id.chip_pendientes)) {
                    cargarPorEstado("publicado");
                } else if (checkedIds.contains(R.id.chip_historial)) {
                    cargarPorEstado("finalizado");
                }
            }
        });

        return view;
    }

    private void cargarPorEstado(@NonNull final String estadoObjetivo) {
        String uid = (auth.getCurrentUser() != null) ? auth.getCurrentUser().getUid() : null;
        if (uid == null) {
            Toast.makeText(getContext(), "Inicia sesión para ver tus reservas", Toast.LENGTH_SHORT).show();
            listaReservas.clear();
            tourPaths.clear();
            adapter.notifyDataSetChanged();
            return;
        }

        db.collection("usuarios").document(uid).get()
                .addOnSuccessListener(new OnSuccessListener<DocumentSnapshot>() {
                    @Override
                    public void onSuccess(DocumentSnapshot userSnap) {
                        List<DocumentReference> refs = null;
                        Object raw = userSnap.get("tours");
                        if (raw instanceof List<?>) {
                            refs = new ArrayList<DocumentReference>();
                            for (Object o : (List<?>) raw) {
                                if (o instanceof DocumentReference) refs.add((DocumentReference) o);
                            }
                        }

                        listaReservas.clear();
                        tourPaths.clear();
                        adapter.notifyDataSetChanged();

                        if (refs == null || refs.isEmpty()) return;

                        final List<Reserva> acumulado = new ArrayList<Reserva>();
                        final AtomicInteger pendientes = new AtomicInteger(refs.size());

                        for (final DocumentReference tourRef : refs) {
                            tourRef.get().addOnCompleteListener(new OnCompleteListener<DocumentSnapshot>() {
                                @Override
                                public void onComplete(@NonNull Task<DocumentSnapshot> task) {
                                    try {
                                        if (task.isSuccessful()) {
                                            DocumentSnapshot tour = task.getResult();
                                            if (tour != null && tour.exists()) {
                                                String estado = safeString(tour.get("estado"));
                                                if (estadoObjetivo.equalsIgnoreCase(estado)) {
                                                    final Reserva r = mapTourToReserva(tour);
                                                    acumulado.add(r);
                                                    tourPaths.add(tourRef.getPath());

                                                    Object empRaw = tour.get("empresa");
                                                    if (empRaw instanceof DocumentReference) {
                                                        ((DocumentReference) empRaw).get()
                                                                .addOnSuccessListener(new OnSuccessListener<DocumentSnapshot>() {
                                                                    @Override
                                                                    public void onSuccess(DocumentSnapshot empSnap) {
                                                                        String nomEmpresa = empSnap != null
                                                                                ? emptyDash(safeString(empSnap.get("nombre")))
                                                                                : "-";
                                                                        r.setEmpresa(nomEmpresa);
                                                                        int pos = acumulado.indexOf(r);
                                                                        if (pos >= 0) adapter.notifyItemChanged(pos);
                                                                    }
                                                                });
                                                    }
                                                }
                                            }
                                        }
                                    } finally {
                                        if (pendientes.decrementAndGet() == 0) {
                                            listaReservas.clear();
                                            listaReservas.addAll(acumulado);
                                            adapter.notifyDataSetChanged();
                                        }
                                    }
                                }
                            });
                        }
                    }
                })
                .addOnFailureListener(new OnFailureListener() {
                    @Override
                    public void onFailure(@NonNull Exception e) {
                        Toast.makeText(getContext(), "Error cargando reservas", Toast.LENGTH_SHORT).show();
                        listaReservas.clear();
                        tourPaths.clear();
                        adapter.notifyDataSetChanged();
                    }
                });
    }

    private Reserva mapTourToReserva(@NonNull DocumentSnapshot tour) {
        Reserva r = new Reserva();

        r.setNombreLugar(emptyDash(safeString(tour.get("titulo"))));

        String ubicStr = "-";
        try {
            List<?> ubicaciones = (List<?>) tour.get("ubicaciones");
            if (ubicaciones != null && !ubicaciones.isEmpty()
                    && ubicaciones.get(0) instanceof com.google.firebase.firestore.GeoPoint) {
                com.google.firebase.firestore.GeoPoint gp =
                        (com.google.firebase.firestore.GeoPoint) ubicaciones.get(0);
                ubicStr = formatUbicacionFromGeoPoint(gp);
            }
        } catch (Exception ignored) { }
        r.setUbicacion(ubicStr);

        String fechaFmt = "-";
        Object fRaw = tour.get("fechaInicio");
        if (fRaw instanceof Timestamp) {
            fechaFmt = FECHA_FMT.format(((Timestamp) fRaw).toDate());
        } else if (fRaw instanceof Number) {
            fechaFmt = FECHA_FMT.format(((Number) fRaw).longValue());
        } else if (fRaw instanceof String) {
            fechaFmt = (String) fRaw;
        }
        r.setFecha(emptyDash(fechaFmt));

        String ratingStr = "-";
        Object valRaw = tour.get("valoracion");
        if (valRaw instanceof Number) ratingStr = String.format(LOCALE_PE, "%.1f", ((Number) valRaw).doubleValue());
        r.setRating(ratingStr);

        r.setEmpresa("-");
        r.setPersonas(1);
        r.setId(tour.getId());

        String foto0 = null;
        try {
            List<?> fotos = (List<?>) tour.get("fotos");
            if (fotos != null && !fotos.isEmpty() && fotos.get(0) instanceof String) {
                foto0 = (String) fotos.get(0);
            }
        } catch (Exception ignored) { }
        r.setImagenUrl(foto0);

        return r;
    }

    private String formatUbicacionFromGeoPoint(@NonNull com.google.firebase.firestore.GeoPoint gp) {
        try {
            android.location.Geocoder geo = new android.location.Geocoder(getContext(), new Locale("es","PE"));
            List<android.location.Address> res = geo.getFromLocation(gp.getLatitude(), gp.getLongitude(), 1);
            if (res != null && !res.isEmpty()) {
                android.location.Address a = res.get(0);
                String ciudad = textOrDash(a.getLocality());
                if ("-".equals(ciudad)) ciudad = textOrDash(a.getSubLocality());
                String region = textOrDash(a.getAdminArea());
                if (!"-".equals(ciudad) && !"-".equals(region)) return ciudad + " — " + region;
                if (!"-".equals(region)) return region;
                if (!"-".equals(ciudad)) return ciudad;
            }
        } catch (Exception ignored) { }
        return String.format(Locale.US, "%.4f, %.4f", gp.getLatitude(), gp.getLongitude());
    }

    private static String textOrDash(String s) { return (s == null || s.trim().isEmpty()) ? "-" : s.trim(); }
    private static String safeString(Object o) { return (o == null) ? null : String.valueOf(o); }
    private static String emptyDash(String s) { return (s == null || s.trim().isEmpty()) ? "-" : s.trim(); }
}