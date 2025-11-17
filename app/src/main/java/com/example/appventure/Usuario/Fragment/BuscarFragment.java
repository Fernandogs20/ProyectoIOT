package com.example.appventure.Usuario.Fragment;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.R;
import com.example.appventure.Usuario.ActivityUsuarioDetalleTour;
import com.example.appventure.Usuario.Adapter.BuscarTourAdapter;
import com.example.appventure.Usuario.FiltrosTourBottomSheet;
import com.example.appventure.models.Tour;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class BuscarFragment extends Fragment {

    private static final String TAG = "BuscarFrag";

    private RecyclerView rvResultados;
    private BuscarTourAdapter adapter;

    private EditText edtBuscar;
    private ImageButton btnBack;
    private ImageButton btnFiltros;
    private TextView chipTodo;
    private TextView chipCultural;
    private TextView chipNaturaleza;

    // Lista que el adapter está mostrando actualmente
    private final List<Tour> lista = new ArrayList<>();
    // Lista original con todos los tours cargados desde Firestore
    private final List<Tour> listaOriginal = new ArrayList<>();

    // Filtro de categoría actual (lo puedes usar luego con un campo en el modelo)
    private String categoriaActual = "TODO";

    public BuscarFragment() { }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_usuario_buscar, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Referencias UI
        rvResultados = view.findViewById(R.id.rvResultados);
        edtBuscar    = view.findViewById(R.id.edtBuscar);
        btnBack      = view.findViewById(R.id.btnBack);
        btnFiltros   = view.findViewById(R.id.btnFiltros);
        chipTodo     = view.findViewById(R.id.chipTodo);
        chipCultural = view.findViewById(R.id.chipCultural);
        chipNaturaleza = view.findViewById(R.id.chipNaturaleza);

        // Recycler
        rvResultados.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvResultados.setHasFixedSize(true);

        adapter = new BuscarTourAdapter(lista, item -> {
            Intent i = new Intent(requireContext(), ActivityUsuarioDetalleTour.class);
            i.putExtra("tourId", item.getUid());   // ID del tour clickeado
            startActivity(i);
        });
        rvResultados.setAdapter(adapter);

        // Botón back
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> requireActivity().onBackPressed());
        }

        // Botón filtros (abre el BottomSheet, tú decides luego qué hacer adentro)
        if (btnFiltros != null) {
            btnFiltros.setOnClickListener(v -> {
                FiltrosTourBottomSheet sheet = new FiltrosTourBottomSheet();
                sheet.show(getParentFragmentManager(), "filtros_tour");
            });
        }

        // Buscar al presionar acción "search" del teclado
        if (edtBuscar != null) {
            edtBuscar.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    aplicarFiltros();
                    return true;
                }
                return false;
            });

            // Buscar mientras escribe
            edtBuscar.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
                @Override public void afterTextChanged(android.text.Editable s) {
                    aplicarFiltros();
                }
            });
        }

        // Chips de categoría (por ahora solo re-aplican filtros;
        // cuando tengas un campo de categoría en Tour los conectas aquí)
        if (chipTodo != null) {
            chipTodo.setOnClickListener(v -> {
                categoriaActual = "TODO";
                actualizarEstadoChips(chipTodo);
                aplicarFiltros();
            });
        }
        if (chipCultural != null) {
            chipCultural.setOnClickListener(v -> {
                categoriaActual = "CULTURAL";
                actualizarEstadoChips(chipCultural);
                aplicarFiltros();
            });
        }
        if (chipNaturaleza != null) {
            chipNaturaleza.setOnClickListener(v -> {
                categoriaActual = "NATURALEZA";
                actualizarEstadoChips(chipNaturaleza);
                aplicarFiltros();
            });
        }

        // Chip inicial seleccionado
        actualizarEstadoChips(chipTodo);

        // Cargar tours la primera vez
        cargarTodosLosTours();
    }

    private void actualizarEstadoChips(@Nullable TextView seleccionado) {
        if (getContext() == null) return;

        int colorTextoNormal = Color.parseColor("#475467");
        int colorTextoActivo = Color.WHITE;

        // Reset
        if (chipTodo != null) {
            chipTodo.setBackgroundResource(R.drawable.bg_chip_outlined);
            chipTodo.setTextColor(colorTextoNormal);
        }
        if (chipCultural != null) {
            chipCultural.setBackgroundResource(R.drawable.bg_chip_outlined);
            chipCultural.setTextColor(colorTextoNormal);
        }
        if (chipNaturaleza != null) {
            chipNaturaleza.setBackgroundResource(R.drawable.bg_chip_outlined);
            chipNaturaleza.setTextColor(colorTextoNormal);
        }

        // Seleccionado
        if (seleccionado != null) {
            seleccionado.setBackgroundResource(R.drawable.bg_chip_filled);
            seleccionado.setTextColor(colorTextoActivo);
        }
    }

    /**
     * Aplica los filtros actuales (texto + categoría)
     * sobre listaOriginal y actualiza 'lista' que es la que muestra el adapter.
     */
    private void aplicarFiltros() {
        String query = edtBuscar != null
                ? edtBuscar.getText().toString().trim().toLowerCase()
                : "";

        lista.clear();

        for (Tour t : listaOriginal) {
            boolean matchTexto = true;

            if (!query.isEmpty()) {
                String titulo = t.getTitulo() != null ? t.getTitulo().toLowerCase() : "";
                matchTexto = titulo.contains(query);
            }

            // Aquí podrías usar categoriaActual cuando tu modelo Tour tenga un campo de categoría:
            //
            // boolean matchCategoria = categoriaActual.equals("TODO")
            //      || categoriaActual.equalsIgnoreCase(t.getCategoria());
            //
            // if (matchTexto && matchCategoria) { ... }

            if (matchTexto) {
                lista.add(t);
            }
        }

        adapter.notifyDataSetChanged();
    }

    private void cargarTodosLosTours() {
        Log.d(TAG, "cargarTodosLosTours: iniciando query 'tour' (mapeo mínimo)");
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("tour")
                .whereEqualTo("estado", "publicado")
                .get()
                .addOnSuccessListener(qs -> {
                    Log.d(TAG, "onSuccess size=" + qs.size());
                    lista.clear();
                    listaOriginal.clear();

                    for (QueryDocumentSnapshot doc : qs) {
                        // ---- Mapeo mínimo para la UI ----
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
                        List<GeoPoint> ubic = (List<GeoPoint>) doc.get("ubicaciones");
                        t.setUbicaciones(ubic != null ? ubic : new ArrayList<>());

                        lista.add(t);
                        listaOriginal.add(t);
                    }

                    Log.d(TAG, "Tours cargados: " + lista.size());
                    adapter.notifyDataSetChanged();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error al obtener tours", e);
                    Toast.makeText(getContext(), "Error al cargar tours", Toast.LENGTH_SHORT).show();
                });
    }
}