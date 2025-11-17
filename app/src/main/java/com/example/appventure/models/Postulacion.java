package com.example.appventure.models;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.IgnoreExtraProperties;

@IgnoreExtraProperties
public class Postulacion {
    private DocumentReference empresaId;
    private DocumentReference guiaId;
    private DocumentReference tourId;
    private String estado; // "pendiente", "aceptado", "rechazado"

    public Postulacion() {
        // Constructor vacío requerido por Firestore
    }

    public Postulacion(DocumentReference empresaId, DocumentReference guiaId, 
                       DocumentReference tourId, String estado) {
        this.empresaId = empresaId;
        this.guiaId = guiaId;
        this.tourId = tourId;
        this.estado = estado;
    }

    public DocumentReference getEmpresaId() {
        return empresaId;
    }

    public void setEmpresaId(DocumentReference empresaId) {
        this.empresaId = empresaId;
    }

    public DocumentReference getGuiaId() {
        return guiaId;
    }

    public void setGuiaId(DocumentReference guiaId) {
        this.guiaId = guiaId;
    }

    public DocumentReference getTourId() {
        return tourId;
    }

    public void setTourId(DocumentReference tourId) {
        this.tourId = tourId;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }
}
