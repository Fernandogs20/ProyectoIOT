package com.example.appventure.Usuario;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.AddCardActivity;
import com.example.appventure.R;
import com.example.appventure.data.MetodosPagoRepo;
import com.example.appventure.models.MetodoPago;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;

public class ActivityUsuarioMetodosPago extends AppCompatActivity
        implements CardAdapter.OnItemLongClick, CardAdapter.OnSelectionChanged {

    private RecyclerView rv;
    private LinearLayout viewEmpty;   // del layout
    private View bottomDeleteBar;     // del layout
    private MaterialButton btnDeleteCancel, btnDeleteConfirm;

    private CardAdapter adapter;
    private boolean deleteMode = false;
    private int rvOriginalBottomPadding = 0;

    private final MetodosPagoRepo repo = new MetodosPagoRepo();
    private ListenerRegistration reg;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_usuario_metodos_pago);

        // Toolbar
        MaterialToolbar tb = findViewById(R.id.toolbarPagos);
        tb.setTitle(null);
        tb.setNavigationOnClickListener(v -> finish());
        if (tb.getMenu().size() == 0) tb.inflateMenu(R.menu.menu_metodos_pago);
        tb.setOnMenuItemClickListener(this::onToolbarItemSelected);

        // Vistas
        viewEmpty = findViewById(R.id.viewEmpty);
        rv = findViewById(R.id.rvCards);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rvOriginalBottomPadding = rv.getPaddingBottom();

        bottomDeleteBar  = findViewById(R.id.bottomDeleteBar);
        btnDeleteCancel  = findViewById(R.id.btnDeleteCancel);
        btnDeleteConfirm = findViewById(R.id.btnDeleteConfirm);

        // Adapter
        adapter = new CardAdapter(new ArrayList<>(), this, this);
        rv.setAdapter(adapter);

        // Botones barra inferior
        btnDeleteCancel.setOnClickListener(v -> exitDeleteMode());
        btnDeleteConfirm.setOnClickListener(v -> {
            MetodoPago sel = adapter.getSelected();
            if (sel == null) {
                Toast.makeText(this, "Selecciona una tarjeta", Toast.LENGTH_SHORT).show();
                return;
            }
            String uid = FirebaseAuth.getInstance().getUid();
            if (uid == null) {
                Toast.makeText(this, "Inicia sesión", Toast.LENGTH_SHORT).show();
                return;
            }
            btnDeleteConfirm.setEnabled(false);
            repo.deleteCard(uid, sel.getId())
                    .addOnSuccessListener(x -> {
                        Toast.makeText(this, "Tarjeta eliminada", Toast.LENGTH_SHORT).show();
                        exitDeleteMode(); // el listener recargará la lista
                    })
                    .addOnFailureListener(e -> {
                        btnDeleteConfirm.setEnabled(true);
                        Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    });
        });
    }

    @Override protected void onStart() {
        super.onStart();
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            Toast.makeText(this, "Inicia sesión", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        reg = repo.listenMyCards(uid, this::applyList);
    }

    @Override protected void onStop() {
        super.onStop();
        if (reg != null) { reg.remove(); reg = null; }
    }

    private boolean onToolbarItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_add_card) {
            startActivity(new Intent(this, AddCardActivity.class));
            return true;
        } else if (id == R.id.action_delete_card) {
            if (adapter.getItemCount() == 0) {
                Toast.makeText(this, "No tienes tarjetas para eliminar", Toast.LENGTH_SHORT).show();
                return true;
            }
            enterDeleteMode();
            return true;
        }
        return false;
    }

    /** Recibe la lista en tiempo real del repo */
    private void applyList(List<MetodoPago> list) {
        adapter.setData(list);
        boolean empty = list == null || list.isEmpty();
        viewEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        rv.setVisibility(empty ? View.GONE : View.VISIBLE);

        // Si se quedó activo el modo eliminar y ya no hay items, salimos.
        if (empty && deleteMode) exitDeleteMode();
    }

    // ========== Modo eliminar ==========
    private void enterDeleteMode() {
        if (deleteMode) return;
        deleteMode = true;
        adapter.setDeleteMode(true);
        btnDeleteConfirm.setEnabled(adapter.getSelected() != null);

        bottomDeleteBar.setVisibility(View.VISIBLE);
        bottomDeleteBar.post(() -> {
            int extra = bottomDeleteBar.getHeight();
            rv.setPadding(rv.getPaddingLeft(), rv.getPaddingTop(), rv.getPaddingRight(), rvOriginalBottomPadding + extra);
        });
        Toast.makeText(this, "Selecciona una tarjeta y confirma abajo", Toast.LENGTH_SHORT).show();
    }

    private void exitDeleteMode() {
        if (!deleteMode) return;
        deleteMode = false;
        adapter.clearSelection();
        adapter.setDeleteMode(false);
        btnDeleteConfirm.setEnabled(false);
        bottomDeleteBar.setVisibility(View.GONE);
        rv.setPadding(rv.getPaddingLeft(), rv.getPaddingTop(), rv.getPaddingRight(), rvOriginalBottomPadding);
    }

    // Long-press también borra directo (opcional, lo dejamos)
    @Override public void onLongClick(MetodoPago m) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;
        repo.deleteCard(uid, m.getId())
                .addOnSuccessListener(v -> Toast.makeText(this, "Tarjeta eliminada", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e -> Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show());
    }

    // Cuando cambia la selección en el adapter
    @Override public void onSelectionChanged(boolean hasSelection) {
        if (deleteMode) btnDeleteConfirm.setEnabled(hasSelection);
    }
}
