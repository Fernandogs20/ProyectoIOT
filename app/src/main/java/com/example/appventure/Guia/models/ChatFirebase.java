// 1. Modelo Chat actualizado para Firebase
package com.example.appventure.Guia.models;

import com.google.firebase.Timestamp;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChatFirebase {
    private String chatId;
    private List<String> participantes;
    private String guiaId;
    private String turistaId;
    private String tourId;
    private String ultimoMensaje;
    private Timestamp ultimoMensajeTimestamp;
    private String ultimoMensajePor;
    private Timestamp fechaCreacion;
    private String estado;
    private Map<String, Integer> mensajesNoLeidos;

    // Constructor vacío requerido por Firebase
    public ChatFirebase() {}

    public ChatFirebase(String chatId, List<String> participantes, String guiaId,
                        String turistaId, String tourId) {
        this.chatId = chatId;
        this.participantes = participantes;
        this.guiaId = guiaId;
        this.turistaId = turistaId;
        this.tourId = tourId;
        this.fechaCreacion = Timestamp.now();
        this.estado = "activo";
        this.mensajesNoLeidos = new HashMap<>();
        this.mensajesNoLeidos.put(guiaId, 0);
        this.mensajesNoLeidos.put(turistaId, 0);
    }

    // Getters y Setters
    public String getChatId() { return chatId; }
    public void setChatId(String chatId) { this.chatId = chatId; }

    public List<String> getParticipantes() { return participantes; }
    public void setParticipantes(List<String> participantes) { this.participantes = participantes; }

    public String getGuiaId() { return guiaId; }
    public void setGuiaId(String guiaId) { this.guiaId = guiaId; }

    public String getTuristaId() { return turistaId; }
    public void setTuristaId(String turistaId) { this.turistaId = turistaId; }

    public String getTourId() { return tourId; }
    public void setTourId(String tourId) { this.tourId = tourId; }

    public String getUltimoMensaje() { return ultimoMensaje; }
    public void setUltimoMensaje(String ultimoMensaje) { this.ultimoMensaje = ultimoMensaje; }

    public Timestamp getUltimoMensajeTimestamp() { return ultimoMensajeTimestamp; }
    public void setUltimoMensajeTimestamp(Timestamp ultimoMensajeTimestamp) {
        this.ultimoMensajeTimestamp = ultimoMensajeTimestamp;
    }

    public String getUltimoMensajePor() { return ultimoMensajePor; }
    public void setUltimoMensajePor(String ultimoMensajePor) { this.ultimoMensajePor = ultimoMensajePor; }

    public Timestamp getFechaCreacion() { return fechaCreacion; }
    public void setFechaCreacion(Timestamp fechaCreacion) { this.fechaCreacion = fechaCreacion; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    public Map<String, Integer> getMensajesNoLeidos() { return mensajesNoLeidos; }
    public void setMensajesNoLeidos(Map<String, Integer> mensajesNoLeidos) {
        this.mensajesNoLeidos = mensajesNoLeidos;
    }
}
