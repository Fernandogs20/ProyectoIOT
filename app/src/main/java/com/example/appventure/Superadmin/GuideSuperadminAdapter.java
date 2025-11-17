package com.example.appventure.Superadmin;

import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.appventure.R;
import com.example.appventure.models.Usuario;

import java.util.List;

public class GuideSuperadminAdapter extends RecyclerView.Adapter<GuideSuperadminAdapter.GuideViewHolder> {

    private List<Usuario> guides;
    private OnGuideActionListener listener;

    public interface OnGuideActionListener {
        void onGuideClick(Usuario guia);
        void onApproveGuide(Usuario guia);
        void onRejectGuide(Usuario guia);
    }

    public GuideSuperadminAdapter(List<Usuario> guides, OnGuideActionListener listener) {
        this.guides = guides;
        this.listener = listener;
    }

    @NonNull
    @Override
    public GuideViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_guide_admin, parent, false);
        return new GuideViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull GuideViewHolder holder, int position) {
        holder.bind(guides.get(position), listener);
    }

    @Override
    public int getItemCount() {
        return guides.size();
    }

    public void updateGuideList(List<Usuario> newGuides) {
        this.guides = newGuides;
        notifyDataSetChanged();
    }

    static class GuideViewHolder extends RecyclerView.ViewHolder {
        private ImageView imageViewProfile, buttonApprove, buttonReject;
        private TextView textViewName, textViewLocation, textViewLanguages, chipStatus;
        private LinearLayout layoutActionButtons;

        public GuideViewHolder(@NonNull View itemView) {
            super(itemView);
            imageViewProfile = itemView.findViewById(R.id.imageViewProfile);
            textViewName = itemView.findViewById(R.id.textViewName);
            textViewLocation = itemView.findViewById(R.id.textViewLocation);
            textViewLanguages = itemView.findViewById(R.id.textViewLanguages);
            chipStatus = itemView.findViewById(R.id.chipStatus);
            layoutActionButtons = itemView.findViewById(R.id.layoutActionButtons);
            buttonApprove = itemView.findViewById(R.id.buttonApprove);
            buttonReject = itemView.findViewById(R.id.buttonReject);
        }

        public void bind(Usuario guia, OnGuideActionListener listener) {
            textViewName.setText(guia.getNombreCompleto());
            textViewLocation.setText(guia.getDomicilio() != null ? guia.getDomicilio() : "Sin domicilio");
            textViewLanguages.setText(guia.getIdiomas() != null ? String.join(", ", guia.getIdiomas()) : "—");

            String estado = guia.getEstadoVerificacion() != null
                    ? capitalize(guia.getEstadoVerificacion())
                    : "Pendiente";

            chipStatus.setText(estado);
            updateStatusChip(chipStatus, estado);

            // Imagen
            if (guia.getFoto() != null && !guia.getFoto().isEmpty()) {
                Glide.with(itemView.getContext())
                        .load(guia.getFoto())
                        .placeholder(R.drawable.default_pfp)
                        .into(imageViewProfile);
            } else {
                imageViewProfile.setImageResource(R.drawable.default_pfp);
            }

            // Mostrar botones según estado
            layoutActionButtons.setVisibility(View.VISIBLE);
            switch (estado.toLowerCase()) {
                case "pendiente":
                    buttonApprove.setVisibility(View.VISIBLE);
                    buttonReject.setVisibility(View.VISIBLE);
                    break;
                case "aprobado":
                    buttonApprove.setVisibility(View.GONE);
                    buttonReject.setVisibility(View.VISIBLE);
                    break;
                case "rechazado":
                    buttonApprove.setVisibility(View.VISIBLE);
                    buttonReject.setVisibility(View.GONE);
                    break;
            }

            // Listeners
            itemView.setOnClickListener(v -> listener.onGuideClick(guia));
            buttonApprove.setOnClickListener(v -> listener.onApproveGuide(guia));
            buttonReject.setOnClickListener(v -> listener.onRejectGuide(guia));
        }

        private void updateStatusChip(TextView chip, String estado) {
            switch (estado.toLowerCase()) {
                case "pendiente":
                    chip.setBackgroundResource(R.drawable.bg_chip_status_pending);
                    break;
                case "aprobado":
                    chip.setBackgroundResource(R.drawable.bg_chip_status_active);
                    break;
                case "rechazado":
                    chip.setBackgroundResource(R.drawable.bg_chip_status_inactive);
                    break;
                default:
                    chip.setBackgroundResource(R.drawable.bg_chip_status_pending);
            }
        }

        private String capitalize(String s) {
            if (s == null || s.isEmpty()) return "";
            return s.substring(0, 1).toUpperCase() + s.substring(1).toLowerCase();
        }
    }
}
