package com.example.appventure.Guia.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.appventure.R;
import com.google.android.material.chip.Chip;

public class ToursFragmentGuia extends Fragment {

    private Chip chipProximos, chipEnCurso, chipFinalizados;
    private Chip chipActivo;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_guia_tours, container, false);

        chipProximos = view.findViewById(R.id.chip_proximos);
        chipEnCurso = view.findViewById(R.id.chip_en_curso);
        chipFinalizados = view.findViewById(R.id.chip_finalizados);

        // Cargar por defecto el fragmento de "Próximos"
        if (savedInstanceState == null) {
            chipActivo = chipProximos;
            getChildFragmentManager().beginTransaction()
                    .replace(R.id.content_container, new ToursProximosFragment())
                    .commit();
        }

        // Listener para los filtros
        chipProximos.setOnClickListener(v -> {
            if (chipActivo != chipProximos) {
                desmarcarTodos();
                chipProximos.setChecked(true);
                chipActivo = chipProximos;
                getChildFragmentManager().beginTransaction()
                        .replace(R.id.content_container, new ToursProximosFragment())
                        .commit();
            }
        });

        chipEnCurso.setOnClickListener(v -> {
            if (chipActivo != chipEnCurso) {
                desmarcarTodos();
                chipEnCurso.setChecked(true);
                chipActivo = chipEnCurso;
                getChildFragmentManager().beginTransaction()
                        .replace(R.id.content_container, new ToursEnCursoFragment())
                        .commit();
            }
        });

        chipFinalizados.setOnClickListener(v -> {
            if (chipActivo != chipFinalizados) {
                desmarcarTodos();
                chipFinalizados.setChecked(true);
                chipActivo = chipFinalizados;
                getChildFragmentManager().beginTransaction()
                        .replace(R.id.content_container, new ToursFinalizadosFragment())
                        .commit();
            }
        });

        return view;
    }

    private void desmarcarTodos() {
        chipProximos.setChecked(false);
        chipEnCurso.setChecked(false);
        chipFinalizados.setChecked(false);
    }
}