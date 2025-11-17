package com.example.appventure.Guia.adapters;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.FragmentActivity;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.appventure.Guia.fragments.DetalleOfertaGuiaFragment;
import com.example.appventure.R;
import com.example.appventure.models.Tour;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

public class OfertasDisponiblesAdapter extends RecyclerView.Adapter<OfertasDisponiblesAdapter.OfertaViewHolder> {

    private final List<Tour> tourList;
    private final FragmentActivity activity;

    public OfertasDisponiblesAdapter(List<Tour> tourList, FragmentActivity activity) {
        this.tourList = tourList;
        this.activity = activity;
    }

    @NonNull
    @Override
    public OfertaViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_guia_oferta, parent, false);
        return new OfertaViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull OfertaViewHolder holder, int position) {
        Tour tour = tourList.get(position);

        // Título
        holder.txtTitulo.setText(tour.getTitulo() != null ? tour.getTitulo() : "Sin título");

        // Fecha
        if (tour.getFechaInicio() != null) {
            // DEBUG: Ver qué hora llega desde Firebase
            SimpleDateFormat sdfDebugUTC = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss z", Locale.getDefault());
            sdfDebugUTC.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            android.util.Log.d("OfertasAdapter", "Tour: " + tour.getTitulo());
            android.util.Log.d("OfertasAdapter", "  Fecha en UTC: " + sdfDebugUTC.format(tour.getFechaInicio()));
            android.util.Log.d("OfertasAdapter", "  Timestamp millis: " + tour.getFechaInicio().getTime());
            
            // Crear formatter con timezone explícito de Perú
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale.getDefault());
            java.util.TimeZone timeZonePeru = java.util.TimeZone.getTimeZone("America/Lima");
            sdf.setTimeZone(timeZonePeru);
            
            // Verificar que el timezone se aplicó correctamente
            android.util.Log.d("OfertasAdapter", "  TimeZone aplicado: " + sdf.getTimeZone().getID() + " (offset: " + sdf.getTimeZone().getRawOffset() / 3600000 + "h)");
            
            String fechaPeru = sdf.format(tour.getFechaInicio());
            android.util.Log.d("OfertasAdapter", "  Fecha en Perú: " + fechaPeru);
            
            holder.txtFecha.setText(fechaPeru);
        } else {
            holder.txtFecha.setText("Sin fecha");
        }

        // Pago (precio)
        if (tour.getPrecio() > 0) {
            holder.txtPago.setText(String.format(Locale.getDefault(), "Pago: S/ %.2f", tour.getPrecio()));
        } else {
            holder.txtPago.setText("Pago: S/ 0.00");
        }

        // Rating (valoración)
        if (tour.getValoracion() > 0) {
            String ratingFormateado = String.format(Locale.getDefault(), "%.1f", tour.getValoracion());
            holder.txtRatingBottom.setText(ratingFormateado);
            holder.txtRatingBottom.setVisibility(View.VISIBLE);
        } else {
            holder.txtRatingBottom.setVisibility(View.GONE);
        }

        // Imagen (primera foto del tour)
        // Limpiar cualquier carga previa y usar un placeholder neutro mientras carga Firebase
        Glide.with(holder.itemView.getContext()).clear(holder.imgTour);
        if (tour.getFotos() != null && !tour.getFotos().isEmpty()) {
            String primeraFoto = tour.getFotos().get(0);
            Glide.with(holder.itemView.getContext())
                    .load(primeraFoto)
                    .centerCrop()
                    .placeholder(R.drawable.ic_image_placeholder)
                    .error(R.drawable.ic_image_placeholder)
                    .into(holder.imgTour);
        } else {
            holder.imgTour.setImageResource(R.drawable.ic_image_placeholder);
        }

        // Verificar si el guía tiene una postulación pendiente para este tour
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        FirebaseAuth auth = FirebaseAuth.getInstance();
        String currentUserId = auth.getCurrentUser() != null ? auth.getCurrentUser().getUid() : null;

        if (currentUserId != null && tour.getUid() != null) {
            DocumentReference guiaRef = db.collection("usuarios").document(currentUserId);
            DocumentReference tourRef = db.collection("tour").document(tour.getUid());

            db.collection("postulaciones")
                    .whereEqualTo("guiaId", guiaRef)
                    .whereEqualTo("tourId", tourRef)
                    .get()
                    .addOnSuccessListener(querySnapshot -> {
                        if (!querySnapshot.isEmpty()) {
                            String postulacionId = querySnapshot.getDocuments().get(0).getId();
                            String estado = querySnapshot.getDocuments().get(0).getString("estado");
                            if ("pendiente".equals(estado)) {
                                // Mostrar badge con texto claro para cancelar
                                holder.txtEstadoPostulacion.setText("Toca para cancelar");
                                holder.txtEstadoPostulacion.setVisibility(View.VISIBLE);
                                holder.itemView.setAlpha(0.6f);
                                
                                // Click en el badge para cancelar postulación
                                holder.txtEstadoPostulacion.setOnClickListener(v -> {
                                    mostrarDialogoCancelar(postulacionId, holder);
                                });
                                
                                // Deshabilitar click en el card completo
                                holder.itemView.setOnClickListener(null);
                            } else {
                                holder.txtEstadoPostulacion.setVisibility(View.GONE);
                                holder.itemView.setAlpha(1.0f);
                                configurarClickNormal(holder, tour);
                            }
                        } else {
                            holder.txtEstadoPostulacion.setVisibility(View.GONE);
                            holder.itemView.setAlpha(1.0f);
                            configurarClickNormal(holder, tour);
                        }
                    })
                    .addOnFailureListener(e -> {
                        // En caso de error, mantener estado normal
                        holder.txtEstadoPostulacion.setVisibility(View.GONE);
                        holder.itemView.setAlpha(1.0f);
                        configurarClickNormal(holder, tour);
                    });
        } else {
            configurarClickNormal(holder, tour);
        }
    }

    private void configurarClickNormal(OfertaViewHolder holder, Tour tour) {
        holder.itemView.setOnClickListener(v -> {
            DetalleOfertaGuiaFragment detalle = new DetalleOfertaGuiaFragment();
            Bundle args = new Bundle();
            args.putString("tourId", tour.getUid());
            args.putString("titulo", tour.getTitulo());
            detalle.setArguments(args);

            activity.getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.content_container_guia, detalle)
                    .addToBackStack(null)
                    .commit();
        });
    }

    private void mostrarDialogoCancelar(String postulacionId, OfertaViewHolder holder) {
        new android.app.AlertDialog.Builder(holder.itemView.getContext())
                .setTitle("Cancelar Postulación")
                .setMessage("¿Estás seguro de que deseas cancelar tu postulación a este tour?")
                .setPositiveButton("Sí, cancelar", (dialog, which) -> {
                    cancelarPostulacion(postulacionId, holder);
                })
                .setNegativeButton("No", null)
                .show();
    }

    private void cancelarPostulacion(String postulacionId, OfertaViewHolder holder) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        
        db.collection("postulaciones")
                .document(postulacionId)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    // Ocultar badge y restaurar estado normal
                    holder.txtEstadoPostulacion.setVisibility(View.GONE);
                    holder.itemView.setAlpha(1.0f);
                    
                    // Mostrar mensaje
                    android.widget.Toast.makeText(holder.itemView.getContext(), 
                            "Postulación cancelada", 
                            android.widget.Toast.LENGTH_SHORT).show();
                    
                    // Recargar la lista
                    notifyDataSetChanged();
                })
                .addOnFailureListener(e -> {
                    android.widget.Toast.makeText(holder.itemView.getContext(), 
                            "Error al cancelar: " + e.getMessage(), 
                            android.widget.Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public int getItemCount() {
        return tourList.size();
    }

    static class OfertaViewHolder extends RecyclerView.ViewHolder {
        ImageView imgTour;
        TextView txtTitulo, txtFecha, txtPago, txtRatingBottom, txtEstadoPostulacion;

        public OfertaViewHolder(@NonNull View itemView) {
            super(itemView);
            imgTour = itemView.findViewById(R.id.imgTour);
            txtTitulo = itemView.findViewById(R.id.txtTitulo);
            txtFecha = itemView.findViewById(R.id.txtFecha);
            txtPago = itemView.findViewById(R.id.txtPago);
            txtRatingBottom = itemView.findViewById(R.id.txtRatingBottom);
            txtEstadoPostulacion = itemView.findViewById(R.id.txtEstadoPostulacion);
        }
    }
}
