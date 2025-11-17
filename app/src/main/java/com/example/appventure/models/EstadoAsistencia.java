package com.example.appventure.models;

import java.util.Date;

/**
 * Modelo para representar el estado de check-in/check-out de un usuario
 */
public class EstadoAsistencia {

    private String userId;
    private String tourId;
    private boolean hasCheckIn;
    private boolean hasCheckOut;
    private Date fechaCheckIn;
    private Date fechaCheckOut;
    private String guiaCheckInId;
    private String guiaCheckOutId;

    public EstadoAsistencia() {}

    public EstadoAsistencia(String userId, String tourId) {
        this.userId = userId;
        this.tourId = tourId;
        this.hasCheckIn = false;
        this.hasCheckOut = false;
    }

    // Getters y Setters
    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getTourId() {
        return tourId;
    }

    public void setTourId(String tourId) {
        this.tourId = tourId;
    }

    public boolean isHasCheckIn() {
        return hasCheckIn;
    }

    public void setHasCheckIn(boolean hasCheckIn) {
        this.hasCheckIn = hasCheckIn;
    }

    public boolean isHasCheckOut() {
        return hasCheckOut;
    }

    public void setHasCheckOut(boolean hasCheckOut) {
        this.hasCheckOut = hasCheckOut;
    }

    public Date getFechaCheckIn() {
        return fechaCheckIn;
    }

    public void setFechaCheckIn(Date fechaCheckIn) {
        this.fechaCheckIn = fechaCheckIn;
    }

    public Date getFechaCheckOut() {
        return fechaCheckOut;
    }

    public void setFechaCheckOut(Date fechaCheckOut) {
        this.fechaCheckOut = fechaCheckOut;
    }

    public String getGuiaCheckInId() {
        return guiaCheckInId;
    }

    public void setGuiaCheckInId(String guiaCheckInId) {
        this.guiaCheckInId = guiaCheckInId;
    }

    public String getGuiaCheckOutId() {
        return guiaCheckOutId;
    }

    public void setGuiaCheckOutId(String guiaCheckOutId) {
        this.guiaCheckOutId = guiaCheckOutId;
    }

    /**
     * Determina el estado actual de asistencia
     */
    public EstadoAsistenciaEnum getEstado() {
        if (!hasCheckIn && !hasCheckOut) {
            return EstadoAsistenciaEnum.SIN_CHECKIN;
        } else if (hasCheckIn && !hasCheckOut) {
            return EstadoAsistenciaEnum.CHECKIN_REALIZADO;
        } else if (hasCheckIn && hasCheckOut) {
            return EstadoAsistenciaEnum.COMPLETADO;
        } else if (!hasCheckIn && hasCheckOut) {
            return EstadoAsistenciaEnum.CHECKOUT_SIN_CHECKIN;
        }
        return EstadoAsistenciaEnum.SIN_CHECKIN;
    }

    /**
     * Obtiene un mensaje descriptivo del estado
     */
    public String getMensajeEstado() {
        switch (getEstado()) {
            case SIN_CHECKIN:
                return "Sin check-in";
            case CHECKIN_REALIZADO:
                return "Check-in realizado";
            case COMPLETADO:
                return "Asistencia completa";
            case CHECKOUT_SIN_CHECKIN:
                return "Check-out sin check-in";
            default:
                return "Estado desconocido";
        }
    }

    /**
     * Verifica si el usuario puede hacer check-in
     */
    public boolean puedeHacerCheckIn() {
        return !hasCheckIn;
    }

    /**
     * Verifica si el usuario puede hacer check-out
     */
    public boolean puedeHacerCheckOut() {
        return hasCheckIn && !hasCheckOut;
    }

    /**
     * Enum para los diferentes estados de asistencia
     */
    public enum EstadoAsistenciaEnum {
        SIN_CHECKIN,
        CHECKIN_REALIZADO,
        COMPLETADO,
        CHECKOUT_SIN_CHECKIN
    }
}