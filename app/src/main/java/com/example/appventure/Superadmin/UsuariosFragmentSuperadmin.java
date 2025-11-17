package com.example.appventure.Superadmin;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.R;
import com.example.appventure.Superadmin.Adapter.UserAdminAdapter;
import com.example.appventure.Superadmin.Model.User;
import com.example.appventure.models.Usuario;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class UsuariosFragmentSuperadmin extends Fragment implements UserAdminAdapter.OnUserActionListener {

    private static final int REQUEST_EDIT_USER = 1001;

    private RecyclerView recyclerViewUsuarios;
    private TextInputEditText editTextSearch;
    private ChipGroup chipGroupFilters;
    private LinearLayout llPlaceholder;

    private Chip chipTodos, chipUsuarios, chipGuias, chipAdministradores, chipActivos, chipInactivos;

    private UserAdminAdapter adapter;
    private List<User> allUsers;
    private List<User> filteredUsers;
    private FirebaseFirestore db;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_superadmin_usuarios, container, false);

        initViews(view);
        setupRecyclerView();
        setupSearchAndFilters();
        loadUsersFromFirestore();

        return view;
    }

    private void initViews(View view) {
        recyclerViewUsuarios = view.findViewById(R.id.recyclerViewUsuarios);
        editTextSearch = view.findViewById(R.id.editTextSearch);
        chipGroupFilters = view.findViewById(R.id.chipGroupFilters);
        llPlaceholder = view.findViewById(R.id.llPlaceholder);

        chipTodos = view.findViewById(R.id.chipTodos);
        chipUsuarios = view.findViewById(R.id.chipUsuarios);
        chipGuias = view.findViewById(R.id.chipGuias);
        chipAdministradores = view.findViewById(R.id.chipAdministradores);
        chipActivos = view.findViewById(R.id.chipActivos);
        chipInactivos = view.findViewById(R.id.chipInactivos);

        android.widget.ImageButton fabAddAdmin = view.findViewById(R.id.fabAddAdmin);
        fabAddAdmin.setOnClickListener(v -> openCreateAdminActivity());

        db = FirebaseFirestore.getInstance();
    }

    private void setupRecyclerView() {
        recyclerViewUsuarios.setLayoutManager(new LinearLayoutManager(getContext()));

        allUsers = new ArrayList<>();
        filteredUsers = new ArrayList<>();
        adapter = new UserAdminAdapter(filteredUsers);
        adapter.setOnUserActionListener(this);
        recyclerViewUsuarios.setAdapter(adapter);
    }

    private void setupSearchAndFilters() {
        editTextSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterUsers();
            }
        });

        chipTodos.setOnCheckedChangeListener((button, isChecked) -> {
            if (isChecked) {
                chipUsuarios.setChecked(false);
                chipGuias.setChecked(false);
                chipAdministradores.setChecked(false);
            }
            filterUsers();
        });

        chipUsuarios.setOnCheckedChangeListener((button, isChecked) -> {
            if (isChecked) chipTodos.setChecked(false);
            filterUsers();
        });

        chipGuias.setOnCheckedChangeListener((button, isChecked) -> {
            if (isChecked) chipTodos.setChecked(false);
            filterUsers();
        });

        chipAdministradores.setOnCheckedChangeListener((button, isChecked) -> {
            if (isChecked) chipTodos.setChecked(false);
            filterUsers();
        });

        chipActivos.setOnCheckedChangeListener((button, isChecked) -> filterUsers());
        chipInactivos.setOnCheckedChangeListener((button, isChecked) -> filterUsers());
    }

    /** === Carga en tiempo real desde Firestore === **/
    private void loadUsersFromFirestore() {
        db.collection("usuarios").addSnapshotListener((querySnapshot, e) -> {
            if (e != null) {
                Toast.makeText(getContext(), "Error al cargar usuarios: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                return;
            }

            if (querySnapshot == null || querySnapshot.isEmpty()) {
                llPlaceholder.setVisibility(View.VISIBLE);
                recyclerViewUsuarios.setVisibility(View.GONE);
                return;
            }

            allUsers.clear();

            for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                Usuario usuario = doc.toObject(Usuario.class);
                if (usuario != null) {
                    String id = usuario.getUid() != null ? usuario.getUid() : doc.getId();
                    String nombreCompleto = usuario.getNombreCompleto();
                    String correo = usuario.getCorreo() != null ? usuario.getCorreo() : "Sin correo";
                    String telefono = usuario.getContacto() != null ? usuario.getContacto().toString() : "Sin teléfono";

                    String rolRaw = usuario.getRol() != null ? usuario.getRol() : "sin rol";
                    String rolMostrar;
                    switch (rolRaw.toLowerCase()) {
                        case "usuario":
                            rolMostrar = "Usuario";
                            break;
                        case "guia":
                            rolMostrar = "Guía";
                            break;
                        case "admin_empresa":
                            rolMostrar = "Empresa";
                            break;
                        case "superadmin":
                            rolMostrar = "SuperAdmin";
                            break;
                        default:
                            rolMostrar = capitalizeFirst(rolRaw);
                            break;
                    }

                    boolean activo = !"inactivo".equalsIgnoreCase(usuario.getEstado());
                    String fechaRegistro = doc.contains("fechaRegistro") ?
                            doc.getString("fechaRegistro") : "No disponible";
                    String foto = usuario.getFoto() != null ? usuario.getFoto() : "";

                    User userItem = new User(
                            id,
                            nombreCompleto,
                            correo,
                            telefono,
                            rolMostrar,
                            activo,
                            fechaRegistro,
                            foto
                    );

                    allUsers.add(userItem);
                }
            }

            filterUsers(); // aplica los filtros activos
        });
    }

    private String capitalizeFirst(String text) {
        if (text == null || text.isEmpty()) return "";
        return text.substring(0, 1).toUpperCase() + text.substring(1).toLowerCase();
    }

    private void filterUsers() {
        String searchText = editTextSearch.getText().toString().toLowerCase().trim();
        filteredUsers.clear();

        for (User user : allUsers) {
            boolean matchesSearch = searchText.isEmpty() ||
                    user.getNombre().toLowerCase().contains(searchText) ||
                    user.getEmail().toLowerCase().contains(searchText) ||
                    user.getRol().toLowerCase().contains(searchText);

            boolean matchesRoleFilter;
            if (chipTodos.isChecked()) {
                matchesRoleFilter = true;
            } else if (chipUsuarios.isChecked()) {
                matchesRoleFilter = user.getRol().equalsIgnoreCase("Usuario");
            } else if (chipGuias.isChecked()) {
                matchesRoleFilter = user.getRol().equalsIgnoreCase("Guía") ||
                        user.getRol().equalsIgnoreCase("Guia");
            } else if (chipAdministradores.isChecked()) {
                // Aquí usamos el chip para filtrar EMPRESAS (admin_empresa)
                matchesRoleFilter = user.getRol().equalsIgnoreCase("Empresa");
            } else {
                matchesRoleFilter = true;
            }

            boolean matchesStatusFilter = true;
            if (chipActivos.isChecked() || chipInactivos.isChecked()) {
                matchesStatusFilter = false;
                if (chipActivos.isChecked() && user.isActivo()) matchesStatusFilter = true;
                if (chipInactivos.isChecked() && !user.isActivo()) matchesStatusFilter = true;
            }

            if (matchesSearch && matchesRoleFilter && matchesStatusFilter) filteredUsers.add(user);
        }

        adapter.updateUserList(filteredUsers);
        updateVisibility();
    }

    private void updateVisibility() {
        if (filteredUsers.isEmpty()) {
            recyclerViewUsuarios.setVisibility(View.GONE);
            llPlaceholder.setVisibility(View.VISIBLE);
        } else {
            recyclerViewUsuarios.setVisibility(View.VISIBLE);
            llPlaceholder.setVisibility(View.GONE);
        }
    }

    /** === Acciones del adaptador === **/
    @Override
    public void onEditUser(User user) {
        navigateToUserDetail(user);
    }

    /** === Activar / Desactivar usuario en Firestore === **/
    @Override
    public void onToggleUserStatus(User user) {
        boolean nuevoEstado = !user.isActivo();
        String estadoStr = nuevoEstado ? "activo" : "inactivo";
        user.setActivo(nuevoEstado);

        db.collection("usuarios").document(user.getId())
                .update("estado", estadoStr)
                .addOnSuccessListener(aVoid ->
                        Toast.makeText(getContext(),
                                "Usuario " + user.getNombre() + " " + (nuevoEstado ? "activado" : "desactivado"),
                                Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e ->
                        Toast.makeText(getContext(), "Error al actualizar estado: " + e.getMessage(), Toast.LENGTH_SHORT).show());

        adapter.notifyDataSetChanged();
    }

    @Override
    public void onUserDetails(User user) {
        if (user == null || getContext() == null) {
            Toast.makeText(getContext(), "Usuario no válido", Toast.LENGTH_SHORT).show();
            return;
        }
        navigateToUserDetailSimple(user);
    }

    private void navigateToUserDetailSimple(User user) {
        Intent intent = new Intent(getContext(), UserDetailActivity.class);
        intent.putExtra(UserDetailActivity.EXTRA_USER_ID, user.getId());
        String[] parts = user.getNombre().split(" ");
        String nombres = parts.length > 0 ? parts[0] : "";
        String apellidos = parts.length > 1 ?
                String.join(" ", java.util.Arrays.copyOfRange(parts, 1, parts.length)) : "";
        intent.putExtra(UserDetailActivity.EXTRA_USER_NOMBRES, nombres);
        intent.putExtra(UserDetailActivity.EXTRA_USER_APELLIDOS, apellidos);
        intent.putExtra(UserDetailActivity.EXTRA_USER_EMAIL, user.getEmail());
        intent.putExtra(UserDetailActivity.EXTRA_USER_CELULAR, user.getTelefono());
        intent.putExtra(UserDetailActivity.EXTRA_USER_ROL, user.getRol());
        intent.putExtra(UserDetailActivity.EXTRA_USER_ACTIVO, user.isActivo());
        intent.putExtra(UserDetailActivity.EXTRA_USER_FECHA_REGISTRO, user.getFechaRegistro());
        startActivity(intent);
    }

    private void navigateToUserDetail(User user) {
        navigateToUserDetailSimple(user);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_EDIT_USER && resultCode == Activity.RESULT_OK && data != null) {
            String userId = data.getStringExtra(UserDetailActivity.EXTRA_USER_ID);
            String newCelular = data.getStringExtra(UserDetailActivity.EXTRA_USER_CELULAR);
            String newEmail = data.getStringExtra(UserDetailActivity.EXTRA_USER_EMAIL);

            for (User u : allUsers) {
                if (u.getId().equals(userId)) {
                    u.setTelefono(newCelular);
                    u.setEmail(newEmail);
                    break;
                }
            }
            filterUsers();
        }
    }

    private void openCreateAdminActivity() {
        Intent intent = new Intent(getActivity(), CreateAdminActivitySuperadmin.class);
        startActivity(intent);
    }
}
