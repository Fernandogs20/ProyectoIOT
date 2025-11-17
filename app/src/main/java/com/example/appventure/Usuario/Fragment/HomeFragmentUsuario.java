package com.example.appventure.Usuario.Fragment;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.appventure.R;
import com.example.appventure.Usuario.ActivityUsuarioDetalleTour;
import com.example.appventure.Usuario.Adapter.TourAdapter;
import com.example.appventure.Usuario.Adapter.TourDestacadoAdapter;
import com.example.appventure.models.Tour;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class HomeFragmentUsuario extends Fragment {
    private static final String TAG = "HomeFrag";

    // Cabecera
    private TextView txtNombre;
    private ImageView imgPerfil;
    private ListenerRegistration regUser; // para desuscribir el listener

    // Listas
    private RecyclerView rvDestacados, rvListado;
    private TourDestacadoAdapter adapterDest;
    private TourAdapter adapterList;
    private final List<Tour> listaDestacados = new ArrayList<>();
    private final List<Tour> listaTours = new ArrayList<>();

    public HomeFragmentUsuario() { }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_usuario_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // ---- Cabecera
        txtNombre = view.findViewById(R.id.txtNombre);
        imgPerfil = view.findViewById(R.id.imgPerfil);

        // ---- Botón "Ver todo"
        TextView verTodo = view.findViewById(R.id.tvVerTodo);
        verTodo.setOnClickListener(v -> {
            getParentFragmentManager()
                    .beginTransaction()
                    .replace(R.id.content_container, new BuscarFragment())
                    .addToBackStack("HOME_STACK")
                    .commit();
        });

        // ---- RecyclerView: destacados (horizontal)
        rvDestacados = view.findViewById(R.id.rvDestacados);
        rvDestacados.setLayoutManager(
                new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        );
        rvDestacados.setHasFixedSize(true);

        adapterDest = new TourDestacadoAdapter(listaDestacados, item -> {
            Intent i = new Intent(requireContext(), ActivityUsuarioDetalleTour.class);
            i.putExtra("tourId", item.getUid());
            startActivity(i);
        });
        rvDestacados.setAdapter(adapterDest);

        // ---- RecyclerView: listado (vertical)
        rvListado = view.findViewById(R.id.rvListado);
        rvListado.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvListado.setHasFixedSize(true);

        adapterList = new TourAdapter(listaTours, item -> {
            Intent i = new Intent(requireContext(), ActivityUsuarioDetalleTour.class);
            i.putExtra("tourId", item.getUid());
            startActivity(i);
        });
        rvListado.setAdapter(adapterList);

        // ---- Cargar cabecera (usuario en sesión) y los tours
        suscribirCabeceraUsuario();
        cargarToursDesdeFirestore();
    }

    /**
     * Escucha en tiempo real el documento usuarios/{uid} del usuario logueado
     * y pinta nombre + foto en la cabecera del Home.
     */
    private void suscribirCabeceraUsuario() {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null) return;

        regUser = FirebaseFirestore.getInstance()
                .collection("usuarios").document(u.getUid())
                .addSnapshotListener((doc, e) -> {
                    if (e != null || doc == null || !doc.exists()) return;

                    String nombre   = doc.getString("nombre");
                    String correo   = doc.getString("correo");
                    String fotoUrl  = doc.getString("foto");

                    String saludo = (nombre != null && !nombre.isEmpty())
                            ? "Hola, " + nombre
                            : (correo != null ? correo : "Hola");
                    txtNombre.setText(saludo);

                    if (fotoUrl != null && !fotoUrl.isEmpty()) {
                        Glide.with(requireContext())
                                .load(fotoUrl)
                                .placeholder(R.drawable.default_pfp)
                                .into(imgPerfil);
                    } else {
                        imgPerfil.setImageResource(R.drawable.default_pfp);
                    }
                });
    }

    /**
     * Carga los tours desde Firestore y separa los destacados (valoración >= 4.5).
     */
    private void cargarToursDesdeFirestore() {
        Log.d(TAG, "cargarToursDesdeFirestore: query 'tour' (solo campos para UI)");
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("tour").whereEqualTo("estado", "publicado").get()
                .addOnSuccessListener(qs -> {
                    Log.d(TAG, "onSuccess Firestore: size=" + qs.size());
                    listaTours.clear();
                    listaDestacados.clear();

                    for (QueryDocumentSnapshot doc : qs) {
                        Tour t = new Tour();
                        t.setUid(doc.getId());
                        t.setTitulo(doc.getString("titulo"));

                        Double precio = doc.getDouble("precio");
                        t.setPrecio(precio != null ? precio : 0.0);

                        Double val = doc.getDouble("valoracion");
                        t.setValoracion(val != null ? val : 0.0);

                        @SuppressWarnings("unchecked")
                        List<String> fotos = (List<String>) doc.get("fotos");
                        t.setFotos(fotos != null ? fotos : new ArrayList<>());

                        @SuppressWarnings("unchecked")
                        List<com.google.firebase.firestore.GeoPoint> ubic =
                                (List<com.google.firebase.firestore.GeoPoint>) doc.get("ubicaciones");
                        t.setUbicaciones(ubic != null ? ubic : new ArrayList<>());

                        listaTours.add(t);
                        if (t.getValoracion() >= 4.5) listaDestacados.add(t);
                    }

                    adapterList.notifyDataSetChanged();
                    adapterDest.notifyDataSetChanged();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error al obtener tours", e);
                    try {
                        android.widget.Toast.makeText(
                                requireContext(), "Error al cargar tours",
                                android.widget.Toast.LENGTH_SHORT
                        ).show();
                    } catch (Exception ignored) {}
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (regUser != null) { regUser.remove(); regUser = null; }
    }
}
