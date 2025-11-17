// 2. Modelo MensajeFirebase
package com.example.appventure.Guia.models;

import com.google.firebase.Timestamp;
import java.util.HashMap;
import java.util.Map;

public class MensajeFirebase {
    private String mensajeId;
    private String texto;
    private String autorId;
    private String autorNombre;
    private Timestamp timestamp;
    private boolean leido;
    private String tipo;
    private Map<String, Object> metadata;

    // Constructor vacío requerido por Firebase
    public MensajeFirebase() {}

    public MensajeFirebase(String texto, String autorId, String autorNombre) {
        this.texto = texto;
        this.autorId = autorId;
        this.autorNombre = autorNombre;
        this.timestamp = Timestamp.now();
        this.leido = false;
        this.tipo = "texto";
        this.metadata = new HashMap<>();
        this.metadata.put("editado", false);
    }

    // Getters y Setters
    public String getMensajeId() { return mensajeId; }
    public void setMensajeId(String mensajeId) { this.mensajeId = mensajeId; }

    public String getTexto() { return texto; }
    public void setTexto(String texto) { this.texto = texto; }

    public String getAutorId() { return autorId; }
    public void setAutorId(String autorId) { this.autorId = autorId; }

    public String getAutorNombre() { return autorNombre; }
    public void setAutorNombre(String autorNombre) { this.autorNombre = autorNombre; }

    public Timestamp getTimestamp() { return timestamp; }
    public void setTimestamp(Timestamp timestamp) { this.timestamp = timestamp; }

    public boolean isLeido() { return leido; }
    public void setLeido(boolean leido) { this.leido = leido; }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }

    public Map<String, Object> getMetadata() { return metadata; }
    public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }
}
