package com.example.appventure.data;

import com.example.appventure.models.MetodoPago;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;

import java.util.*;

public class MetodosPagoRepo {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    private CollectionReference metodosPagoCol(String uid) {
        // Subcolección correcta
        return db.collection("usuarios").document(uid).collection("metodosPago");
    }

    /** Agregar tarjeta (ya llega con last4/masked/brand). */
    public Task<DocumentReference> addCard(MetodoPago m) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) throw new IllegalStateException("Usuario no autenticado");
        m.setUidUsuario(uid);

        Map<String, Object> doc = new HashMap<>();
        doc.put("uidUsuario", uid);
        doc.put("brand", m.getBrand());
        doc.put("last4", m.getLast4());
        doc.put("masked", m.getMasked());
        doc.put("holder", m.getHolder());
        doc.put("expMonth", m.getExpMonth()); // String "MM"
        doc.put("expYear", m.getExpYear());   // String "AA"
        doc.put("isDefault", m.isDefault());
        doc.put("createdAt", FieldValue.serverTimestamp());
        doc.put("updatedAt", FieldValue.serverTimestamp());

        return metodosPagoCol(uid).add(doc);
    }

    /** Escuchar mis tarjetas en tiempo real. */
    public ListenerRegistration listenMyCards(String uid, CardsListener listener) {
        return metodosPagoCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener((snap, e) -> {
                    if (e != null || snap == null) {
                        listener.onChanged(Collections.emptyList());
                        return;
                    }
                    List<MetodoPago> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        MetodoPago m = new MetodoPago();
                        m.setId(d.getId());
                        m.setUidUsuario(uid);
                        m.setBrand(d.getString("brand"));
                        m.setLast4(d.getString("last4"));
                        m.setMasked(d.getString("masked"));
                        m.setHolder(d.getString("holder"));
                        m.setExpMonth(d.getString("expMonth")); // String
                        m.setExpYear(d.getString("expYear"));   // String
                        Boolean def = d.getBoolean("isDefault");
                        m.setDefault(def != null && def);
                        out.add(m);
                    }
                    listener.onChanged(out);
                });
    }

    /** Eliminar tarjeta por id. */
    public Task<Void> deleteCard(String uid, String cardId) {
        return metodosPagoCol(uid).document(cardId).delete();
    }

    public interface CardsListener {
        void onChanged(List<MetodoPago> list);
    }
}
