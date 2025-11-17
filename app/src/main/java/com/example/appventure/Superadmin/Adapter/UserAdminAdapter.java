package com.example.appventure.Superadmin.Adapter;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.R;
import com.example.appventure.Superadmin.Model.User;

import java.util.ArrayList;
import java.util.List;

public class UserAdminAdapter extends RecyclerView.Adapter<UserAdminAdapter.UserViewHolder> {

    private List<User> userList;
    private List<User> userListFiltered;
    private OnUserActionListener listener;

    public interface OnUserActionListener {
        void onEditUser(User user);
        void onToggleUserStatus(User user);
        void onUserDetails(User user);
    }

    public UserAdminAdapter(List<User> userList) {
        this.userList = userList;
        this.userListFiltered = new ArrayList<>(userList);
    }

    public void setOnUserActionListener(OnUserActionListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public UserViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_user_admin, parent, false);
        return new UserViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull UserViewHolder holder, int position) {
        User user = userListFiltered.get(position);
        holder.bind(user);
    }

    @Override
    public int getItemCount() {
        return userListFiltered.size();
    }

    // Método para filtrar por búsqueda
    public void filter(String query) {
        userListFiltered.clear();
        if (query.isEmpty()) {
            userListFiltered.addAll(userList);
        } else {
            String lowerCaseQuery = query.toLowerCase();
            for (User user : userList) {
                if (user.getNombre().toLowerCase().contains(lowerCaseQuery) ||
                        user.getEmail().toLowerCase().contains(lowerCaseQuery)) {
                    userListFiltered.add(user);
                }
            }
        }
        notifyDataSetChanged();
    }

    // Método para filtrar por rol (si quisieras usarlo)
    public void filterByRole(String role) {
        userListFiltered.clear();
        if (role.equals("Todos")) {
            userListFiltered.addAll(userList);
        } else {
            for (User user : userList) {
                if (user.getRol().equalsIgnoreCase(role)) {
                    userListFiltered.add(user);
                }
            }
        }
        notifyDataSetChanged();
    }

    // Método para actualizar la lista completa
    public void updateUserList(List<User> newUserList) {
        this.userList = newUserList;
        this.userListFiltered = new ArrayList<>(newUserList);
        notifyDataSetChanged();
    }

    class UserViewHolder extends RecyclerView.ViewHolder {
        private ImageView ivUserAvatar;
        private TextView tvUserName;
        private TextView tvUserEmail;
        private TextView tvUserRole;
        private TextView tvUserStatus;
        private TextView tvUserRegistration;
        private ImageView ivUserMenu;

        public UserViewHolder(@NonNull View itemView) {
            super(itemView);
            ivUserAvatar = itemView.findViewById(R.id.ivUserAvatar);
            tvUserName = itemView.findViewById(R.id.tvUserName);
            tvUserEmail = itemView.findViewById(R.id.tvUserEmail);
            tvUserRole = itemView.findViewById(R.id.tvUserRole);
            tvUserStatus = itemView.findViewById(R.id.tvUserStatus);
            tvUserRegistration = itemView.findViewById(R.id.tvUserRegistration);
            ivUserMenu = itemView.findViewById(R.id.ivUserMenu);
        }

        public void bind(User user) {
            // Asignar datos básicos
            tvUserName.setText(user.getNombre());
            tvUserEmail.setText(user.getEmail());
            tvUserRole.setText(user.getRol());
            tvUserStatus.setText(user.getEstadoTexto());
            tvUserRegistration.setText("Registrado: " + formatDate(user.getFechaRegistro()));

            // Avatar por defecto
            ivUserAvatar.setImageResource(R.drawable.default_pfp);

            // Estado: activo / inactivo
            if (user.isActivo()) {
                tvUserStatus.setBackgroundResource(R.drawable.bg_chip_status_active);
            } else {
                tvUserStatus.setBackgroundResource(R.drawable.bg_chip_status_inactive);
            }

            // Rol: color distinto según el tipo
            tvUserRole.setBackgroundResource(R.drawable.bg_chip_role);

            String rol = user.getRol() != null ? user.getRol() : "";
            int colorRes;

            switch (rol.toLowerCase()) {
                case "usuario":
                    colorRes = android.R.color.holo_blue_light;
                    break;
                case "guía":
                case "guia":
                    colorRes = android.R.color.holo_green_light;
                    break;
                case "empresa":
                    colorRes = android.R.color.holo_purple;
                    break;
                case "superadmin":
                    colorRes = android.R.color.holo_orange_light;
                    break;
                default:
                    colorRes = android.R.color.darker_gray;
                    break;
            }

            int color = ContextCompat.getColor(itemView.getContext(), colorRes);
            ViewCompat.setBackgroundTintList(tvUserRole, ColorStateList.valueOf(color));
            tvUserRole.setTextColor(ContextCompat.getColor(itemView.getContext(), android.R.color.white));

            // Menú popup con debounce
            ivUserMenu.setOnClickListener(v -> {
                v.setEnabled(false);
                showPopupMenu(v, user);
                v.postDelayed(() -> v.setEnabled(true), 500);
            });

            // Click en card para ver detalles
            itemView.setOnClickListener(v -> {
                try {
                    if (listener != null && user != null) {
                        android.util.Log.d("UserAdminAdapter", "Card clicked for user: " + user.getNombre());
                        listener.onUserDetails(user);
                    } else {
                        android.util.Log.w("UserAdminAdapter", "Listener or user is null");
                    }
                } catch (Exception e) {
                    android.util.Log.e("UserAdminAdapter", "Error handling card click", e);
                }
            });
        }

        private void showPopupMenu(View view, User user) {
            try {
                if (view == null || view.getContext() == null || user == null) {
                    android.util.Log.w("UserAdminAdapter", "showPopupMenu: Invalid parameters");
                    return;
                }

                PopupMenu popup = new PopupMenu(view.getContext(), view);

                try {
                    popup.getMenuInflater().inflate(R.menu.menu_user_admin, popup.getMenu());
                } catch (Exception e) {
                    android.util.Log.e("UserAdminAdapter", "Error inflating popup menu", e);
                    return;
                }

                try {
                    android.view.MenuItem toggleItem = popup.getMenu().findItem(R.id.action_toggle_status);
                    if (toggleItem != null) {
                        if (user.isActivo()) {
                            toggleItem.setTitle("Desactivar");
                        } else {
                            toggleItem.setTitle("Activar");
                        }
                    }
                } catch (Exception e) {
                    android.util.Log.e("UserAdminAdapter", "Error setting menu item title", e);
                }

                popup.setOnMenuItemClickListener(item -> {
                    try {
                        if (listener == null) {
                            android.util.Log.w("UserAdminAdapter", "Listener is null");
                            return false;
                        }

                        int itemId = item.getItemId();
                        android.util.Log.d("UserAdminAdapter", "Menu item clicked: " + itemId);

                        if (itemId == R.id.action_edit_user) {
                            listener.onEditUser(user);
                            return true;
                        } else if (itemId == R.id.action_toggle_status) {
                            listener.onToggleUserStatus(user);
                            return true;
                        }
                    } catch (Exception e) {
                        android.util.Log.e("UserAdminAdapter", "Error handling menu click", e);
                    }
                    return false;
                });

                popup.setOnDismissListener(menu ->
                        android.util.Log.d("UserAdminAdapter", "PopupMenu dismissed"));

                try {
                    popup.show();
                    android.util.Log.d("UserAdminAdapter", "PopupMenu shown successfully");
                } catch (Exception e) {
                    android.util.Log.e("UserAdminAdapter", "Error showing popup menu", e);
                }

            } catch (Exception e) {
                android.util.Log.e("UserAdminAdapter", "General error in showPopupMenu", e);
            }
        }
    }

    // Método para formatear fechas de manera consistente
    private String formatDate(String date) {
        try {
            if (date == null || date.trim().isEmpty()) {
                return "Fecha no disponible";
            }

            if (date.matches("\\d{4}-\\d{2}-\\d{2}")) {
                String[] parts = date.split("-");
                if (parts.length == 3) {
                    String year = parts[0];
                    String month = parts[1];
                    String day = parts[2];

                    String[] monthNames = {
                            "Ene", "Feb", "Mar", "Abr", "May", "Jun",
                            "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
                    };

                    int monthNum = Integer.parseInt(month);
                    String monthName = (monthNum >= 1 && monthNum <= 12) ?
                            monthNames[monthNum - 1] : month;

                    int dayNum = Integer.parseInt(day);

                    return dayNum + "/" + monthName + "/" + year;
                }
            }

            return date;

        } catch (Exception e) {
            return date != null ? date : "Fecha no disponible";
        }
    }
}
